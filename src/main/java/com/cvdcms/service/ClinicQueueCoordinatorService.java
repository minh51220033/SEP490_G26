package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.event.ClinicQueueDomainEvent;
import com.cvdcms.repository.*;
import com.cvdcms.security.UrlIdCodec;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Điều phối trung tâm cho hàng đợi khám trong ngày:
 * - Quy chuẩn sắp xếp 4 cấp ưu tiên + thứ tự cấp số ổn định dùng chung cho Lễ tân & Bác sĩ
 * - Tự động cấp số khám theo quy tắc hiện có (idempotent, không cấp trùng khi tải lại/check-in lại)
 * - Tự động gọi đúng 1 bệnh nhân đầu hàng khi bàn trống & sẵn sàng
 * - Bác sĩ bấm "Vào khám" (tự xác định lượt đang gọi, mở lại nếu đang khám) & "Vắng mặt"
 * - Báo cấp cứu tức thì (lưu người báo, thời điểm, lý do; không ghi đè ca đang khám hay gọi vượt khi bàn bận)
 */
@Service
public class ClinicQueueCoordinatorService {

    public static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Logger log = LoggerFactory.getLogger(ClinicQueueCoordinatorService.class);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final Set<QueueStatus> ACTIVE_DESK_STATUSES = Set.of(QueueStatus.CALLED, QueueStatus.IN_SERVICE);
    private static final Set<VisitStatus> WAITING_VISIT_STATUSES = Set.of(VisitStatus.WAITING, VisitStatus.WAITING_RESULT);
    private static final Set<VisitStatus> ACTIVE_EXAM_VISIT_STATUSES = Set.of(VisitStatus.IN_EXAM, VisitStatus.IN_TREATMENT);

    /**
     * TODO: Tạm thời cho phép tài khoản ADMIN xem trạng thái bàn & bấm Vào khám/Vắng mặt khi test nhanh.
     * Đặt thành false sau khi test xong để khóa quyền ADMIN không vào ca khám thay bác sĩ.
     */
    private static final boolean ALLOW_ADMIN_DESK_ACCESS_FOR_TESTING = true;

    private final BranchRepository branches;
    private final ClinicalQueueTicketRepository tickets;
    private final VisitRepository visits;
    private final ClinicResourceRepository resources;
    private final StaffProfileRepository staffProfiles;
    private final SystemAuditLogRepository audits;
    private final UserRepository users;
    private final ClinicalExaminationBootstrapService examinations;
    private final UrlIdCodec urlIdCodec;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Autowired(required = false)
    private AppointmentRepository appointmentRepository;

    @Autowired(required = false)
    private StaffShiftRepository staffShifts;

    @Autowired(required = false)
    private LeaveRequestRepository leaveRequests;

    @Autowired(required = false)
    private OverdueVisitCleanupService overdueVisitCleanupService;

    @Autowired(required = false)
    private DoctorClinicalCapabilityService capabilityService;

    @Autowired(required = false)
    private PerformedWorkflowStore workflowExecutionRepository;

    @Autowired(required = false)
    private PerformedServiceRepository performedServiceRepository;

    @Autowired(required = false)
    private DoctorNotificationService doctorNotificationService;

    @org.springframework.beans.factory.annotation.Value("${app.clinic.chair-turnover-minutes:5}")
    private int defaultChairTurnoverMinutes = 5;

    private Clock clock = Clock.system(CLINIC_ZONE);

    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    @Autowired
    public ClinicQueueCoordinatorService(
            BranchRepository branches,
            ClinicalQueueTicketRepository tickets,
            VisitRepository visits,
            ClinicResourceRepository resources,
            StaffProfileRepository staffProfiles,
            SystemAuditLogRepository audits,
            UserRepository users,
            ClinicalExaminationBootstrapService examinations,
            UrlIdCodec urlIdCodec,
            @Autowired(required = false) ObjectMapper objectMapper) {
        this.branches = branches;
        this.tickets = tickets;
        this.visits = visits;
        this.resources = resources;
        this.staffProfiles = staffProfiles;
        this.audits = audits;
        this.users = users;
        this.examinations = examinations;
        this.urlIdCodec = urlIdCodec != null ? urlIdCodec : UrlIdCodec.shared();
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    // -------------------------------------------------------------------------
    // Canonical Queue Ordering (shared by Reception Board & Doctor Daily Visits)
    // -------------------------------------------------------------------------

    public boolean isLateBookingReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return false;
        }
        String upper = reason.trim().toUpperCase(Locale.ROOT);
        return upper.contains("LATE_BOOKING") || upper.contains("TRỄ") || upper.contains("TRE");
    }

    public boolean isEarlyWaitingReason(String reason) {
        if (reason == null || reason.isBlank() || isLateBookingReason(reason)) {
            return false;
        }
        String upper = reason.trim().toUpperCase(Locale.ROOT);
        return upper.contains("EARLY_WAITING") || upper.contains("ĐẾN SỚM") || upper.contains("DEN SOM")
                || upper.contains("KHÔNG GIỜ CỐ ĐỊNH");
    }

    /**
     * Tách bệnh nhân đặt giờ cố định đến sớm (>15 phút trước expectedTime) khỏi hàng gọi lượt
     * cho đến khi đồng hồ bước vào cửa sổ [expectedTime - 15 phút, ...].
     */
    public boolean isWaitingBeforeWindow(QueueTicket ticket, LocalDateTime now) {
        if (ticket == null || ticket.getStatus() != QueueStatus.WAITING || ticket.getVisit() == null || now == null) {
            return false;
        }
        Visit v = ticket.getVisit();
        boolean emergency = Boolean.TRUE.equals(ticket.getIsEmergency())
                || Boolean.TRUE.equals(v.getIsEmergency())
                || v.getVisitType() == VisitType.EMERGENCY;
        if (emergency || isHandoverTicket(ticket) || v.getActualStartTime() != null
                || v.getAppointmentId() == null || appointmentRepository == null) {
            return false;
        }
        return appointmentRepository.findById(v.getAppointmentId())
                .map(appt -> {
                    if (appt.getExpectedTime() == null || appt.getAppointmentDate() == null) {
                        return false;
                    }
                    LocalDateTime windowStart = LocalDateTime.of(appt.getAppointmentDate(), appt.getExpectedTime())
                            .minusMinutes(AppointmentSlotService.GRACE_PERIOD_MINUTES);
                    return now.isBefore(windowStart);
                })
                .orElse(false);
    }

    /**
     * 4 tiers:
     * 1 = Cấp cứu (EMERGENCY)
     * 2 = Đặt lịch đúng giờ / Ưu tiên (ON_TIME / PRIORITY)
     * 3 = Vãng lai / Đặt lịch đến sớm chờ giờ hẹn (WALK_IN / EARLY_WAITING)
     * 4 = Đặt lịch đến trễ (LATE_BOOKING)
     */
    public int queueTierRank(QueueTicket ticket) {
        Visit v = ticket != null ? ticket.getVisit() : null;
        return resolveTierRank(ticket, v);
    }

    public int visitTierRank(Visit visit, QueueTicket ticket) {
        return resolveTierRank(ticket, visit);
    }

    private int resolveTierRank(QueueTicket ticket, Visit visit) {
        boolean emergency = (ticket != null && Boolean.TRUE.equals(ticket.getIsEmergency()))
                || (visit != null && (Boolean.TRUE.equals(visit.getIsEmergency()) || visit.getVisitType() == VisitType.EMERGENCY));
        if (emergency) {
            return 1;
        }
        int score = ticket != null && ticket.getPriorityScore() != null ? ticket.getPriorityScore() : -1;
        if (ticket != null && isLateBookingReason(ticket.getPriorityReason())) {
            return 4;
        }
        if (ticket != null && isEarlyWaitingReason(ticket.getPriorityReason())) {
            return 3;
        }
        if (visit != null) {
            if (Boolean.TRUE.equals(visit.getIsBookedAndOnTime())
                    && (visit.getAppointmentId() != null || visit.getVisitType() == VisitType.APPOINTMENT)) {
                return 2;
            }
            if (ticket != null && Boolean.TRUE.equals(ticket.getIsPriority()) && score >= 75) {
                return 2;
            }
            if (visit.getAppointmentId() == null && visit.getVisitType() != VisitType.APPOINTMENT) {
                return 3;
            }
            if (score >= 75) {
                return 2;
            }
            if (ticket != null && Boolean.TRUE.equals(ticket.getIsPriority())) {
                return 2;
            }
            if (score >= 50 || isEarlyBookedVisit(visit)) {
                return 3;
            }
            return 4;
        }
        if (ticket != null && (Boolean.TRUE.equals(ticket.getIsPriority()) || score >= 75)) {
            return 2;
        }
        return 3;
    }

    private boolean isEarlyBookedVisit(Visit visit) {
        if (visit == null || visit.getAppointmentId() == null || appointmentRepository == null) {
            return false;
        }
        return appointmentRepository.findById(visit.getAppointmentId())
                .map(appt -> classifyBookedArrival(appt, visit.getCheckInAt()) == BookedArrivalClass.EARLY_WAITING)
                .orElse(false);
    }

    private enum BookedArrivalClass { ON_TIME, EARLY_WAITING, LATE_BOOKING }

    private boolean isFlexibleBookedVisit(Visit visit) {
        if (visit == null || visit.getAppointmentId() == null || appointmentRepository == null) {
            return false;
        }
        return appointmentRepository.findById(visit.getAppointmentId())
                .map(appt -> appt.getExpectedTime() == null)
                .orElse(false);
    }

    private BookedArrivalClass classifyBookedArrival(Visit visit) {
        if (Boolean.TRUE.equals(visit.getIsBookedAndOnTime())) {
            return BookedArrivalClass.ON_TIME;
        }
        if (visit.getAppointmentId() != null && appointmentRepository != null) {
            Optional<Appointment> apptOpt = appointmentRepository.findById(visit.getAppointmentId());
            if (apptOpt.isPresent()) {
                return classifyBookedArrival(apptOpt.get(), visit.getCheckInAt());
            }
        }
        return BookedArrivalClass.LATE_BOOKING;
    }

    private BookedArrivalClass classifyBookedArrival(Appointment appt, LocalDateTime checkInAt) {
        if (appt == null || appt.getExpectedTime() == null || appt.getAppointmentDate() == null || checkInAt == null) {
            // Lịch chưa chốt giờ cố định giữ phân loại mức 4 (score 25) theo quy ước hiện hành
            return BookedArrivalClass.LATE_BOOKING;
        }
        LocalDateTime expected = LocalDateTime.of(appt.getAppointmentDate(), appt.getExpectedTime());
        LocalDateTime earliestOnTime = expected.minusMinutes(AppointmentSlotService.GRACE_PERIOD_MINUTES);
        LocalDateTime latestOnTime = expected.plusMinutes(AppointmentSlotService.GRACE_PERIOD_MINUTES);
        if (checkInAt.isBefore(earliestOnTime)) {
            return BookedArrivalClass.EARLY_WAITING;
        }
        if (!checkInAt.isAfter(latestOnTime)) {
            return BookedArrivalClass.ON_TIME;
        }
        return BookedArrivalClass.LATE_BOOKING;
    }

    public int effectivePriorityScore(QueueTicket ticket, Visit visit) {
        if (ticket != null && ticket.getPriorityScore() != null) {
            return ticket.getPriorityScore();
        }
        return switch (resolveTierRank(ticket, visit)) {
            case 1 -> 100;
            case 2 -> 75;
            case 3 -> 50;
            default -> 25;
        };
    }

    /**
     * Comparator chuẩn cho mọi lượt đang chờ:
     * 1. Cấp cứu (Tier 1)
     * 2. Chờ đọc kết quả cận lâm sàng (WAITING_RESULT)
     * 3. Nhóm ưu tiên (Đặt lịch đúng giờ -> Vãng lai -> Đặt lịch trễ)
     * 4. Điểm ưu tiên giảm dần (trong cùng nhóm)
     * 5. Có phiếu ưu tiên (P- trước số thường)
     * 6. Thứ tự số phiếu đã cấp (ticketNumber tăng dần -> P-01 luôn trước P-02)
     * 7. Thời điểm cấp số / check-in tăng dần
     * 8. ticketId / visitId tăng dần
     */
    public Comparator<QueueTicket> waitingQueueComparator() {
        return (a, b) -> {
            Visit va = a != null ? a.getVisit() : null;
            Visit vb = b != null ? b.getVisit() : null;
            return compareVisitsForWaitingOrder(va, a, vb, b);
        };
    }

    public int compareVisitsForWaitingOrder(Visit v1, QueueTicket t1, Visit v2, QueueTicket t2) {
        int r1 = resolveTierRank(t1, v1);
        int r2 = resolveTierRank(t2, v2);
        int e1 = r1 == 1 ? 0 : 1;
        int e2 = r2 == 1 ? 0 : 1;
        if (e1 != e2) return Integer.compare(e1, e2);

        int wr1 = (v1 != null && v1.getStatus() == VisitStatus.WAITING_RESULT) ? 0 : 1;
        int wr2 = (v2 != null && v2.getStatus() == VisitStatus.WAITING_RESULT) ? 0 : 1;
        if (wr1 != wr2) return Integer.compare(wr1, wr2);

        int ho1 = isHandoverTicket(t1) ? 0 : 1;
        int ho2 = isHandoverTicket(t2) ? 0 : 1;
        if (ho1 != ho2) return Integer.compare(ho1, ho2);

        if (r1 != r2) return Integer.compare(r1, r2);

        int s1 = effectivePriorityScore(t1, v1);
        int s2 = effectivePriorityScore(t2, v2);
        if (s1 != s2) return Integer.compare(s2, s1);

        int p1 = (t1 != null && Boolean.TRUE.equals(t1.getIsPriority())) ? 0 : 1;
        int p2 = (t2 != null && Boolean.TRUE.equals(t2.getIsPriority())) ? 0 : 1;
        if (p1 != p2) return Integer.compare(p1, p2);

        Integer n1 = t1 != null ? t1.getTicketNumber() : null;
        Integer n2 = t2 != null ? t2.getTicketNumber() : null;
        if (n1 != null || n2 != null) {
            if (n1 == null) return 1;
            if (n2 == null) return -1;
            int cmpNum = Integer.compare(n1, n2);
            if (cmpNum != 0) return cmpNum;
        }

        LocalDateTime time1 = resolveQueueTime(v1, t1);
        LocalDateTime time2 = resolveQueueTime(v2, t2);
        if (time1 != null || time2 != null) {
            if (time1 == null) return 1;
            if (time2 == null) return -1;
            int cmpTime = time1.compareTo(time2);
            if (cmpTime != 0) return cmpTime;
        }

        Long tid1 = t1 != null ? t1.getTicketId() : null;
        Long tid2 = t2 != null ? t2.getTicketId() : null;
        if (tid1 != null || tid2 != null) {
            if (tid1 == null) return 1;
            if (tid2 == null) return -1;
            int cmpTid = Long.compare(tid1, tid2);
            if (cmpTid != 0) return cmpTid;
        }

        Long vid1 = v1 != null ? v1.getVisitId() : null;
        Long vid2 = v2 != null ? v2.getVisitId() : null;
        if (vid1 == null && vid2 == null) return 0;
        if (vid1 == null) return 1;
        if (vid2 == null) return -1;
        return Long.compare(vid1, vid2);
    }

    private LocalDateTime resolveQueueTime(Visit visit, QueueTicket ticket) {
        if (ticket != null && ticket.getIssuedAt() != null) {
            return ticket.getIssuedAt();
        }
        if (visit != null && visit.getCheckInAt() != null) {
            return visit.getCheckInAt();
        }
        return ticket != null ? ticket.getResumedAt() : null;
    }

    /**
     * Đồng bộ một lần khi hệ thống khởi động: nếu bàn bác sĩ đang rảnh hoàn toàn (0 CALLED, 0 IN_SERVICE, 0 IN_EXAM)
     * nhưng đang có bệnh nhân chờ từ trước (WAITING), tự động gọi đúng người đầu hàng.
     * Không chạy khi mở/làm mới trang (tuân thủ quy tắc GET chỉ đọc).
     */
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void reconcileTodayWaitingQueuesOnStartup() {
        if (overdueVisitCleanupService != null) {
            try {
                overdueVisitCleanupService.closeOverdueVisits(LocalDateTime.now(CLINIC_ZONE));
            } catch (Exception ex) {
                log.warn("Không thể tự động đóng ca khám quá hạn khi khởi động: {}", ex.getMessage());
            }
        }
        if (transactionManager == null) {
            return;
        }
        try {
            LocalDate today = LocalDate.now(CLINIC_ZONE);
            new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                    .executeWithoutResult(status -> reconcileLegacyCalledTicketsWithoutResources(today));
            Set<Long> seenBranches = new LinkedHashSet<>();
            new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                    .executeWithoutResult(status -> {
                        for (Branch br : branches.findAll()) {
                            if (br != null && br.getBranchId() != null && Boolean.TRUE.equals(br.getIsActive())) {
                                seenBranches.add(br.getBranchId());
                            }
                        }
                    });
            for (Long bId : seenBranches) {
                new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                        .executeWithoutResult(status -> autoCallNextForAnyIdleDoctor(bId, null));
            }
        } catch (Exception ex) {
            log.warn("Không thể đồng bộ tự gọi số khi khởi động: {}", ex.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // Auto-issue Ticket & Auto-call Next Patient
    // -------------------------------------------------------------------------

    /**
     * Cấp số khám tự động cho lượt khám nếu đủ điều kiện và chưa có số đang hoạt động.
     * Tuyệt đối idempotent: gọi lại nhiều lần không sinh thêm số.
     * Nếu bàn bác sĩ đang trống (0 CALLED, 0 IN_SERVICE), tự động gọi ngay lượt đầu hàng.
     */
    @Transactional
    public QueueTicket issueTicketForVisitIfEligible(Long visitId, Long actorUserId) {
        if (visitId == null) {
            return null;
        }
        Visit snapshot = visits.findById(visitId).orElse(null);
        if (snapshot == null || snapshot.getBranch() == null) {
            return null;
        }
        Long branchId = snapshot.getBranch().getBranchId();
        Branch branch = branches.findByIdForUpdate(branchId).orElse(snapshot.getBranch());
        Visit visit = visits.lockById(visitId).orElse(snapshot);
        LocalDate today = LocalDate.now(clock);
        if (!Boolean.TRUE.equals(branch.getIsActive())
                || visit.getCheckInAt() == null
                || !visit.getCheckInAt().toLocalDate().equals(today)
                || !WAITING_VISIT_STATUSES.contains(visit.getStatus())) {
            return null;
        }
        User actor = actorUserId != null ? users.findById(actorUserId).orElse(null) : null;
        Long doctorId = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;

        QueueTicket existingActive = findLatestActiveOrPausedTicket(visitId);
        if (existingActive != null) {
            if (doctorId != null) {
                autoCallNextForDoctorIfIdleLocked(branchId, doctorId, actor, today);
            } else {
                autoCallNextForAnyIdleDoctorLocked(branchId, actor, today);
            }
            return existingActive;
        }

        boolean emergency = Boolean.TRUE.equals(visit.getIsEmergency()) || visit.getVisitType() == VisitType.EMERGENCY;
        boolean returningParaclinical = visit.getStatus() == VisitStatus.WAITING_RESULT;
        boolean bookedOnTime = Boolean.TRUE.equals(visit.getIsBookedAndOnTime())
                && (visit.getAppointmentId() != null || visit.getVisitType() == VisitType.APPOINTMENT);
        boolean bookedVisit = visit.getAppointmentId() != null || visit.getVisitType() == VisitType.APPOINTMENT;
        BookedArrivalClass arrivalClass = bookedVisit && !bookedOnTime ? classifyBookedArrival(visit) : BookedArrivalClass.ON_TIME;
        boolean flexibleBooked = bookedVisit && !bookedOnTime && isFlexibleBookedVisit(visit);
        boolean earlyWaiting = bookedVisit && !bookedOnTime && !flexibleBooked && arrivalClass == BookedArrivalClass.EARLY_WAITING;
        boolean walkIn = !bookedVisit;
        boolean walkInPriority = walkIn && !emergency
                && visit.getNotes() != null && visit.getNotes().contains("[ƯU TIÊN]");
        boolean priority = emergency || returningParaclinical || bookedOnTime || walkInPriority;

        String priorityReason = null;
        if (emergency) {
            String sym = visit.getInitialSymptoms() != null ? visit.getInitialSymptoms().trim() : "";
            priorityReason = sym.isEmpty() ? "Ca cấp cứu ưu tiên xử lý ngay" : sym;
        } else if (returningParaclinical) {
            priorityReason = "Bệnh nhân quay lại sau cận lâm sàng chờ đọc kết quả";
        } else if (bookedOnTime) {
            priorityReason = "ON_TIME: Bệnh nhân đặt lịch hẹn check-in đúng giờ";
        } else if (walkInPriority) {
            priorityReason = "WALK_IN_PRIORITY: Bệnh nhân vãng lai thuộc diện ưu tiên";
        } else if (flexibleBooked) {
            priorityReason = "Lịch hẹn linh hoạt trong buổi";
        } else if (earlyWaiting) {
            priorityReason = "EARLY_WAITING: Bệnh nhân đặt lịch đến sớm chờ tới giờ hẹn";
        } else if (bookedVisit) {
            priorityReason = "LATE_BOOKING: Chờ lấp chỗ trống (Standby / Walk-in - trễ 16-45 phút)";
        }

        QueueTicket reusableCancelled = tickets.findByVisitIdAndTypeOrderByDesc(visitId, QueueType.EXAM).stream()
                .filter(t -> t.getStatus() == QueueStatus.CANCELLED)
                .findFirst()
                .orElse(null);

        QueueTicket ticket = reusableCancelled != null ? reusableCancelled : new QueueTicket();
        int nextNumber = tickets.maxTicketNumber(branchId, today, QueueType.EXAM, priority) + 1;
        if (nextNumber > 999) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đã hết dải số trong ngày.");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        ticket.setVisit(visit);
        ticket.setBranch(branch);
        ticket.setQueueDate(today);
        ticket.setQueueType(QueueType.EXAM);
        ticket.setTicketNumber(nextNumber);
        ticket.setDisplayNumber((priority ? "P-" : "") + String.format("%02d", nextNumber));
        ticket.setStatus(QueueStatus.WAITING);
        ticket.setCalledAt(null);
        ticket.setIsPriority(priority);
        ticket.setIsEmergency(emergency);
        ticket.setPriorityScore(emergency ? 100
                : (bookedOnTime || returningParaclinical ? 75
                : (walkInPriority ? 60
                : (walkIn || earlyWaiting || flexibleBooked ? 50 : 25))));
        ticket.setPriorityReason(trimTo255(priorityReason));
        ticket.setIssuedAt(now);
        ticket.setPausedAt(null);
        ticket.setResumedAt(null);
        ticket.setPauseReason(null);
        ticket.setCompletedAt(null);

        QueueTicket saved = tickets.saveAndFlush(ticket);
        saveAudit(actor, branch, "queue_tickets", saved.getTicketId(), "AUTO_ISSUE_EXAM_TICKET",
                Map.of(),
                Map.of("visitId", visitId, "displayNumber", saved.getDisplayNumber(),
                        "priorityScore", saved.getPriorityScore(), "isEmergency", emergency));

        publishEvent("TICKET_ISSUED", branchId, doctorId, visitId, visit.getAppointmentId(),
                saved.getStatus().name(),
                "Hệ thống tự cấp số " + saved.getDisplayNumber() + " cho " + patientName(visit),
                now);

        if (doctorId != null) {
            autoCallNextForDoctorIfIdleLocked(branchId, doctorId, actor, today);
        } else {
            autoCallNextForAnyIdleDoctorLocked(branchId, actor, today);
        }
        return saved;
    }

    @Transactional
    public int autoCallNextForAnyIdleDoctor(Long branchId, Long actorUserId) {
        if (branchId == null) {
            return 0;
        }
        Branch branch = branches.findByIdForUpdate(branchId).orElse(null);
        if (branch == null || !Boolean.TRUE.equals(branch.getIsActive())) {
            return 0;
        }
        User actor = actorUserId != null ? users.findById(actorUserId).orElse(null) : null;
        return autoCallNextForAnyIdleDoctorLocked(branchId, actor, LocalDate.now(clock));
    }

    private int autoCallNextForAnyIdleDoctorLocked(Long branchId, User actor, LocalDate today) {
        List<Long> candidateDoctorIds = resolveEligibleDoctorIdsForBranch(branchId, today);
        int called = 0;
        for (Long docId : candidateDoctorIds) {
            if (autoCallNextForDoctorIfIdleLocked(branchId, docId, actor, today).isPresent()) {
                called++;
            }
        }
        return called;
    }

    private boolean isDoctorRoleName(String roleName) {
        if (roleName == null || roleName.isBlank()) {
            return false;
        }
        String upper = roleName.trim().toUpperCase(Locale.ROOT);
        return upper.equals("BAC_SI") || upper.equals("ROLE_BAC_SI")
                || upper.equals("DOCTOR") || upper.equals("ROLE_DOCTOR");
    }

    /**
     * Xác minh nhân sự thực sự có vai trò Bác sĩ (BAC_SI / DOCTOR) đang hoạt động tại chi nhánh.
     * Tuyệt đối chặn Lễ tân, Kế toán, Thủ kho hoặc nhân sự hỗ trợ ca được xếp vào ghế khám / phụ trách bệnh nhân.
     */
    private boolean isActiveDoctorAtBranch(Long branchId, Long staffId) {
        if (staffId == null) {
            return false;
        }
        StaffProfile staff = staffProfiles != null ? staffProfiles.findById(staffId).orElse(null) : null;
        return isActiveDoctorAtBranch(branchId, staff);
    }

    private boolean isActiveDoctorAtBranch(Long branchId, StaffProfile staff) {
        if (staff == null || staff.getStaffId() == null) {
            return false;
        }
        if (staff.getStatus() != null && staff.getStatus() != StaffStatus.ACTIVE) {
            return false;
        }
        if (branchId != null && !staff.getActiveBranchIds().contains(branchId)) {
            boolean matchesUserBranch = staff.getUser() != null && staff.getUser().getBranch() != null
                    && Objects.equals(branchId, staff.getUser().getBranch().getBranchId());
            if (!matchesUserBranch) {
                return false;
            }
        }
        var branchAssigns = staff.getBranchAssignmentsList();
        if (branchId != null && branchAssigns != null && !branchAssigns.isEmpty()) {
            boolean matchedDoctorRole = branchAssigns.stream().anyMatch(a ->
                    a != null && Objects.equals(branchId, a.getBranchId())
                            && (a.getStatus() == null || a.getStatus() == AssignmentStatus.ACTIVE)
                            && a.getRoleCode() != null && isDoctorRoleName(a.getRoleCode()));
            if (matchedDoctorRole) {
                return true;
            }
        }
        if (staff.getUser() != null && staff.getUser().getRoles() != null && !staff.getUser().getRoles().isEmpty()) {
            return staff.getUser().getRoles().stream()
                    .anyMatch(r -> r != null && !Boolean.FALSE.equals(r.getIsActive()) && isDoctorRoleName(r.getRoleName()));
        }
        return true;
    }

    private List<Long> resolveEligibleDoctorIdsForBranch(Long branchId, LocalDate today) {
        Set<Long> doctorIds = new LinkedHashSet<>();
        if (staffShifts != null) {
            List<StaffShift> activeTodayShifts = staffShifts.findByBranchAndDateAndStatus(branchId, today, "ACTIVE");
            List<StaffShift> roomShifts = activeTodayShifts.stream()
                    .filter(s -> s.getRoomResourceId() != null)
                    .toList();
            if (!roomShifts.isEmpty()) {
                java.time.LocalTime nowTime = java.time.LocalTime.now(clock);
                for (StaffShift shift : roomShifts) {
                    if (shift.getStaff() == null || shift.getStaff().getStaffId() == null) {
                        continue;
                    }
                    if (!isActiveDoctorAtBranch(branchId, shift.getStaff())) {
                        continue;
                    }
                    if (shift.getStartTime() != null && shift.getEndTime() != null
                            && shift.getStartTime().isBefore(shift.getEndTime())) {
                        if (nowTime.isBefore(shift.getStartTime()) || nowTime.isAfter(shift.getEndTime())) {
                            continue;
                        }
                    }
                    doctorIds.add(shift.getStaff().getStaffId());
                }
                return doctorIds.stream().sorted().toList();
            }
            for (StaffShift ss : activeTodayShifts) {
                if (ss.getStaff() != null && ss.getStaff().getStaffId() != null
                        && isActiveDoctorAtBranch(branchId, ss.getStaff())) {
                    doctorIds.add(ss.getStaff().getStaffId());
                }
            }
        }
        if (doctorIds.isEmpty()) {
            for (StaffProfile sp : staffProfiles.findByStatus(StaffStatus.ACTIVE)) {
                if (sp != null && sp.getStaffId() != null && isActiveDoctorAtBranch(branchId, sp)) {
                    doctorIds.add(sp.getStaffId());
                }
            }
        }
        return doctorIds.stream().sorted().toList();
    }

    @Transactional
    public Optional<QueueTicket> autoCallNextForDoctorIfIdle(Long branchId, Long doctorId, Long actorUserId) {
        if (branchId == null || doctorId == null) {
            return Optional.empty();
        }
        Branch branch = branches.findByIdForUpdate(branchId).orElse(null);
        if (branch == null || !Boolean.TRUE.equals(branch.getIsActive())) {
            return Optional.empty();
        }
        User actor = actorUserId != null ? users.findById(actorUserId).orElse(null) : null;
        return autoCallNextForDoctorIfIdleLocked(branchId, doctorId, actor, LocalDate.now(clock));
    }

    /**
     * Phải được gọi trong transaction đã giữ pessimistic write lock trên Branch.
     */
    private Optional<QueueTicket> autoCallNextForDoctorIfIdleLocked(Long branchId, Long doctorId, User actor, LocalDate today) {
        if (branchId == null || doctorId == null) {
            return Optional.empty();
        }
        Branch branch = branches.findById(branchId).orElse(null);
        if (branch == null || !Boolean.TRUE.equals(branch.getIsActive())) {
            return Optional.empty();
        }
        StaffProfile doctor = staffProfiles.findById(doctorId).orElse(null);
        if (!isDoctorEligibleToCallToday(branchId, doctor, today)) {
            return Optional.empty();
        }

        List<QueueTicket> doctorTickets = findDoctorDeskTickets(branchId, today, doctorId);
        boolean deskBusy = doctorTickets.stream().anyMatch(t -> ACTIVE_DESK_STATUSES.contains(t.getStatus()))
                || !findActiveExamsForDoctorToday(branchId, doctorId, today).isEmpty();
        if (deskBusy) {
            return Optional.empty();
        }

        LocalDateTime nowCheck = LocalDateTime.now(clock);
        List<QueueTicket> orderedCandidates = tickets.findForBoard(branchId, today, QueueType.EXAM).stream()
                .filter(t -> t.getStatus() == QueueStatus.WAITING
                        && t.getVisit() != null
                        && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus())
                        && !isWaitingBeforeWindow(t, nowCheck)
                        && canDoctorServeVisit(branchId, doctorId, t.getVisit(), today))
                .sorted(waitingQueueComparator())
                .toList();
        if (orderedCandidates.isEmpty()) {
            return Optional.empty();
        }

        for (QueueTicket candidate : orderedCandidates) {
            QueueTicket lockedTicket = tickets.lockById(candidate.getTicketId()).orElse(null);
            if (lockedTicket == null || lockedTicket.getStatus() != QueueStatus.WAITING || lockedTicket.getVisit() == null) {
                continue;
            }
            Visit lockedVisit = visits.lockById(lockedTicket.getVisit().getVisitId()).orElse(lockedTicket.getVisit());
            if (!WAITING_VISIT_STATUSES.contains(lockedVisit.getStatus())) {
                continue;
            }
            if (!canDoctorServeVisit(branchId, doctorId, lockedVisit, today) || doctor == null) {
                continue;
            }
            if (tickets.countOtherForDoctor(branchId, today, QueueType.EXAM, doctorId, ACTIVE_DESK_STATUSES, lockedTicket.getTicketId()) > 0) {
                return Optional.empty();
            }

            if (!allocateChairForCallLocked(branchId, lockedVisit, doctorId, today)
                    || lockedVisit.getRoomId() == null || lockedVisit.getChairId() == null) {
                String waitingNote = "Chờ tài nguyên: Chưa có phòng/ghế/thiết bị phù hợp khả dụng";
                if (!waitingNote.equals(lockedTicket.getPauseReason())) {
                    lockedTicket.setPauseReason(waitingNote);
                    tickets.saveAndFlush(lockedTicket);
                }
                continue;
            }
            if (lockedTicket.getPauseReason() != null && lockedTicket.getPauseReason().startsWith("Chờ tài nguyên:")) {
                lockedTicket.setPauseReason(null);
            }

            Long currentDocId = lockedVisit.getPrimaryDoctor() != null ? lockedVisit.getPrimaryDoctor().getStaffId() : null;
            if (!doctorId.equals(currentDocId)) {
                lockedVisit.setPrimaryDoctor(doctor);
                visits.saveAndFlush(lockedVisit);
                examinations.syncDoctorOnQueueTransfer(lockedVisit.getVisitId(), doctor);
            }

            LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
            lockedTicket.setStatus(QueueStatus.CALLED);
            lockedTicket.setCalledAt(now);
            tickets.saveAndFlush(lockedTicket);

            saveAudit(actor, branch, "queue_tickets", lockedTicket.getTicketId(), "QUEUE_AUTO_CALL",
                    Map.of("status", "WAITING"),
                    Map.of("status", "CALLED", "displayNumber", lockedTicket.getDisplayNumber(),
                            "visitId", lockedVisit.getVisitId(), "doctorId", doctorId, "calledAt", now.toString()));

            publishEvent("QUEUE_CALLED", branchId, doctorId, lockedVisit.getVisitId(), lockedVisit.getAppointmentId(),
                    "CALLED",
                    "Đang gọi " + lockedTicket.getDisplayNumber() + " – " + patientName(lockedVisit),
                    now);
            log.info("Auto-called ticket {} for doctor {} at branch {}", lockedTicket.getDisplayNumber(), doctorId, branchId);
            return Optional.of(lockedTicket);
        }
        return Optional.empty();
    }

    // -------------------------------------------------------------------------
    // Receptionist: Emergency Reporting (without overriding busy desk)
    // -------------------------------------------------------------------------

    @Transactional
    public QueueTicket reportEmergency(Long branchId, Long ticketId, User actor, String reason) {
        if (reason == null || reason.trim().length() < 10 || reason.trim().length() > 255) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cần ghi lý do cấp cứu từ 10 đến 255 ký tự.");
        }
        String cleanReason = reason.trim();
        Branch branch = branches.findByIdForUpdate(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        QueueTicket ticket = tickets.lockById(ticketId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy số khám."));
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        if (!Objects.equals(ticket.getBranch().getBranchId(), branchId)
                || !today.equals(ticket.getQueueDate())
                || ticket.getQueueType() != QueueType.EXAM) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ báo cấp cứu cho lượt khám hôm nay tại chi nhánh.");
        }
        Visit visit = visits.lockById(ticket.getVisit().getVisitId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));

        QueueStatus before = ticket.getStatus();
        if ((before != QueueStatus.WAITING && before != QueueStatus.PAUSED && before != QueueStatus.CALLED)
                || !WAITING_VISIT_STATUSES.contains(visit.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ báo cấp cứu cho lượt chưa bắt đầu khám.");
        }

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        ticket.setIsEmergency(true);
        ticket.setIsPriority(true);
        ticket.setPriorityScore(100);
        String emergencyReason = isHandoverTicket(ticket)
                ? trimTo255("HANDOVER: [CẤP CỨU] " + cleanReason)
                : cleanReason;
        ticket.setPriorityReason(emergencyReason);
        if (before == QueueStatus.PAUSED) {
            ticket.setStatus(QueueStatus.WAITING);
            ticket.setResumedAt(now);
        }
        visit.setVisitType(VisitType.EMERGENCY);
        visit.setIsEmergency(true);
        visits.saveAndFlush(visit);
        tickets.saveAndFlush(ticket);

        String reporterName = resolveActorDisplayName(actor);
        Long doctorId = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;

        Map<String, Object> newMeta = new LinkedHashMap<>();
        newMeta.put("status", ticket.getStatus().name());
        newMeta.put("isEmergency", true);
        newMeta.put("priorityScore", 100);
        newMeta.put("reason", cleanReason);
        newMeta.put("displayNumber", ticket.getDisplayNumber());
        newMeta.put("visitId", visit.getVisitId());
        newMeta.put("patientName", patientName(visit));
        newMeta.put("doctorId", doctorId != null ? doctorId : 0L);
        newMeta.put("reportedBy", reporterName);
        newMeta.put("reportedByUserId", actor != null && actor.getUserId() != null ? actor.getUserId() : 0L);
        newMeta.put("reportedAt", now.format(DATE_TIME_FMT));

        saveAudit(actor, branch, "queue_tickets", ticket.getTicketId(), "QUEUE_EMERGENCY",
                Map.of("status", before.name(), "isEmergency", false),
                newMeta);

        publishEvent("EMERGENCY_REPORTED", branchId, doctorId, visit.getVisitId(), visit.getAppointmentId(),
                ticket.getStatus().name(),
                "CẢNH BÁO CẤP CỨU [" + ticket.getDisplayNumber() + " – " + patientName(visit) + "]: "
                        + cleanReason + " (Báo bởi: " + reporterName + " lúc " + now.format(TIME_FMT) + ")",
                now);

        if (doctorId != null) {
            autoCallNextForDoctorIfIdleLocked(branchId, doctorId, actor, today);
        }
        return ticket;
    }

    // -------------------------------------------------------------------------
    // Doctor Actions: Desk Status, Enter Exam ("Vào khám"), Absent ("Vắng mặt"), Complete
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public DoctorDeskStatusDTO getDoctorDeskStatus(User actor, Long requestedBranchId) {
        if (actor == null || actor.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        LocalDate today = LocalDate.now(clock);
        boolean isAdmin = users.hasActiveAdminRole(actor.getUserId());
        DeskTarget target = resolveDeskTargetForActor(actor, requestedBranchId, today, false);
        if (target == null) {
            Long fallbackBranch = requestedBranchId != null ? requestedBranchId
                    : branches.findByIsActiveTrueOrderByBranchNameAsc().stream()
                            .map(Branch::getBranchId).findFirst().orElse(null);
            String adminBanner = ALLOW_ADMIN_DESK_ACCESS_FOR_TESTING
                    ? "Không có bệnh nhân đang chờ"
                    : buildAdminDeskHintBanner(fallbackBranch, today, actor.getUsername());
            return new DoctorDeskStatusDTO(null, actor.getUsername(), fallbackBranch,
                    null, null, 0, false, false, adminBanner, List.of());
        }

        StaffProfile doctor = target.doctor();
        Long branchId = target.branchId();
        Long doctorId = doctor.getStaffId();

        List<QueueTicket> doctorTickets = findDoctorDeskTickets(branchId, today, doctorId);

        QueueTicket inServiceTicket = doctorTickets.stream()
                .filter(t -> t.getStatus() == QueueStatus.IN_SERVICE
                        && t.getVisit() != null
                        && (ACTIVE_EXAM_VISIT_STATUSES.contains(t.getVisit().getStatus())
                                || t.getVisit().getStatus() == VisitStatus.WAITING_PARACLINICAL
                                || t.getVisit().getStatus() == VisitStatus.WAITING_RESULT))
                .findFirst()
                .orElse(null);

        QueueTicket calledTicket = doctorTickets.stream()
                .filter(t -> t.getStatus() == QueueStatus.CALLED
                        && t.getVisit() != null
                        && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus()))
                .findFirst()
                .orElse(null);

        LocalDateTime nowDesk = LocalDateTime.now(clock);
        List<QueueTicket> allWaitingTickets = doctorTickets.stream()
                .filter(t -> t.getStatus() == QueueStatus.WAITING
                        && t.getVisit() != null
                        && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus()))
                .toList();
        List<QueueTicket> waitingList = allWaitingTickets.stream()
                .filter(t -> !isWaitingBeforeWindow(t, nowDesk))
                .sorted(waitingQueueComparator())
                .toList();
        long earlyWaitingCount = allWaitingTickets.stream()
                .filter(t -> isWaitingBeforeWindow(t, nowDesk))
                .count();

        Visit reopenedActiveVisit = null;
        if (inServiceTicket == null) {
            reopenedActiveVisit = findActiveExamsForDoctorToday(branchId, doctorId, today)
                    .stream()
                    .findFirst()
                    .orElse(null);
        }

        DeskTicketSummary inServiceSummary = toDeskSummary(inServiceTicket);
        DeskTicketSummary calledSummary = toDeskSummary(calledTicket);
        boolean eligibleNow = isDoctorEligibleToCallToday(branchId, doctor, today);
        boolean hasCallableWaiting = eligibleNow && waitingList.stream()
                .anyMatch(t -> canDoctorServeVisit(branchId, doctorId, t.getVisit(), today));
        String waitingBlockReason = waitingList.stream()
                .map(QueueTicket::getPauseReason)
                .filter(r -> r != null && !r.isBlank())
                .findFirst()
                .orElse(null);
        String bannerText;
        if (reopenedActiveVisit != null) {
            String baseReopen = "Đang mở lại ca " + reopenedActiveVisit.getVisitCode()
                    + " – " + patientName(reopenedActiveVisit);
            bannerText = calledSummary != null
                    ? baseReopen + " (Giữ lượt " + calledSummary.displayNumber() + " – " + calledSummary.patientName() + ")"
                    : baseReopen + " (Chờ hoàn tất lại)";
        } else if (inServiceSummary != null) {
            String baseInService = "Đang khám " + inServiceSummary.displayNumber() + " – " + inServiceSummary.patientName();
            bannerText = calledSummary != null
                    ? baseInService + " (Hoàn tất ca này để gọi tiếp lượt " + calledSummary.displayNumber() + " – " + calledSummary.patientName() + ")"
                    : baseInService;
        } else if (calledSummary != null) {
            bannerText = "Đang gọi " + calledSummary.displayNumber() + " – " + calledSummary.patientName();
        } else if (waitingList.isEmpty()) {
            if (earlyWaitingCount > 0) {
                bannerText = "Chưa có lượt đủ điều kiện gọi (" + earlyWaitingCount + " bệnh nhân đến sớm đang chờ tới giờ hẹn)";
            } else {
                bannerText = isAdmin && !ALLOW_ADMIN_DESK_ACCESS_FOR_TESTING
                        ? buildAdminDeskHintBanner(branchId, today, doctor.getFullName())
                        : "Không có bệnh nhân đang chờ";
            }
        } else {
            if (!eligibleNow) {
                String unclosedPastShift = findUnclosedPastShiftLabel(branchId, doctor, today);
                if (unclosedPastShift != null) {
                    bannerText = "Bạn chưa check-out ca trước (" + unclosedPastShift
                            + "). Vui lòng chấm công kết thúc ca cũ rồi check-in ca hiện tại — " + waitingList.size() + " lượt chờ";
                } else {
                    bannerText = "Vui lòng chấm công vào ca trực (hoặc ca đã kết thúc) — " + waitingList.size() + " lượt chờ";
                }
            } else if (waitingBlockReason != null) {
                bannerText = waitingBlockReason + " (" + waitingList.size() + " lượt chờ)";
            } else if (hasCallableWaiting) {
                bannerText = "Sẵn sàng vào khám (" + waitingList.size() + " lượt chờ)";
            } else {
                bannerText = "Chưa có lượt đang gọi (" + waitingList.size() + " lượt chờ)";
            }
        }
        List<EmergencyAlertDTO> emergencyAlerts = findActiveEmergencyAlerts(branchId, doctorId, today, doctorTickets);
        return new DoctorDeskStatusDTO(
                doctorId,
                doctor.getFullName(),
                branchId,
                inServiceSummary,
                calledSummary,
                waitingList.size(),
                reopenedActiveVisit != null || calledSummary != null || inServiceSummary != null || hasCallableWaiting,
                calledSummary != null && inServiceSummary == null && reopenedActiveVisit == null,
                bannerText,
                emergencyAlerts);
    }

    private List<QueueTicket> findDoctorDeskTickets(Long branchId, LocalDate today, Long doctorId) {
        List<QueueTicket> doctorTickets = new ArrayList<>(tickets.findForDoctorOnDay(branchId, today, QueueType.EXAM, doctorId));
        Set<Long> seenExamVisitIds = new HashSet<>();
        for (QueueTicket t : doctorTickets) {
            if (t.getVisit() != null && t.getStatus() != QueueStatus.CANCELLED) {
                seenExamVisitIds.add(t.getVisit().getVisitId());
            }
        }
        for (QueueTicket lt : tickets.findForDoctorOnDay(branchId, today, QueueType.TREATMENT, doctorId)) {
            if (lt.getVisit() != null
                    && lt.getStatus() != QueueStatus.CANCELLED
                    && lt.getStatus() != QueueStatus.DONE
                    && !seenExamVisitIds.contains(lt.getVisit().getVisitId())) {
                doctorTickets.add(lt);
            }
        }
        return doctorTickets;
    }

    @Transactional
    public EnterExamResult enterExaminationForDoctor(User actor, Long requestedBranchId) {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        DeskTarget target = resolveDeskTargetForActor(actor, requestedBranchId, today, true);
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Không có bệnh nhân đang chờ tại bàn khám.");
        }
        StaffProfile doctor = target.doctor();
        Long branchId = target.branchId();
        Branch branch = branches.findByIdForUpdate(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        Long doctorId = doctor.getStaffId();

        // Chuẩn hóa an toàn các phiếu TREATMENT còn mở (từ dữ liệu seed/cũ) sang EXAM
        for (QueueTicket lt : tickets.findForDoctorOnDay(branchId, today, QueueType.TREATMENT, doctorId)) {
            if (lt.getVisit() == null
                    || lt.getStatus() == QueueStatus.CANCELLED
                    || lt.getStatus() == QueueStatus.DONE) {
                continue;
            }
            boolean hasExamTicket = tickets.findByVisitVisitIdAndQueueType(lt.getVisit().getVisitId(), QueueType.EXAM)
                    .stream().anyMatch(et -> et.getStatus() != QueueStatus.CANCELLED);
            if (!hasExamTicket) {
                boolean pri = Boolean.TRUE.equals(lt.getIsPriority());
                int nextNum = tickets.maxTicketNumber(branchId, today, QueueType.EXAM, pri) + 1;
                lt.setQueueType(QueueType.EXAM);
                lt.setTicketNumber(nextNum);
                tickets.saveAndFlush(lt);
            }
        }

        List<QueueTicket> doctorTickets = findDoctorDeskTickets(branchId, today, doctorId);

        // 1. Idempotency: nếu đang có ca IN_SERVICE của bàn này, mở lại chính ca đó (kể cả khi vừa xong CLS)
        Optional<QueueTicket> existingInService = doctorTickets.stream()
                .filter(t -> t.getStatus() == QueueStatus.IN_SERVICE
                        && t.getVisit() != null
                        && (ACTIVE_EXAM_VISIT_STATUSES.contains(t.getVisit().getStatus())
                                || t.getVisit().getStatus() == VisitStatus.WAITING_PARACLINICAL
                                || t.getVisit().getStatus() == VisitStatus.WAITING_RESULT))
                .findFirst();
        if (existingInService.isPresent()) {
            QueueTicket activeTicket = existingInService.get();
            Visit activeVisit = activeTicket.getVisit();
            if (activeVisit.getStatus() == VisitStatus.WAITING_RESULT) {
                activeVisit.setStatus(VisitStatus.IN_EXAM);
                visits.saveAndFlush(activeVisit);
            }
            examinations.ensureForAssignedVisit(activeVisit.getVisitId());
            return new EnterExamResult(activeVisit, activeTicket, urlIdCodec.encodeVisit(activeVisit.getVisitId()), true);
        }

        // 1b. Nếu đang có ca IN_EXAM/IN_TREATMENT mở lại trong ngày, bấm Vào khám sẽ mở thẳng lại ca đó để hoàn tất
        List<Visit> activeDoctorVisits = findActiveExamsForDoctorToday(branchId, doctorId, today);
        if (!activeDoctorVisits.isEmpty()) {
            Visit reopenedActive = activeDoctorVisits.get(0);
            QueueTicket reopenedTicket = doctorTickets.stream()
                    .filter(t -> t.getVisit() != null && reopenedActive.getVisitId().equals(t.getVisit().getVisitId()))
                    .findFirst()
                    .orElse(null);
            examinations.ensureForAssignedVisit(reopenedActive.getVisitId());
            return new EnterExamResult(reopenedActive, reopenedTicket, urlIdCodec.encodeVisit(reopenedActive.getVisitId()), true);
        }

        // 1c. Chặn vào ca khám mới nếu bác sĩ chưa chấm công vào ca trực (hoặc ca trực chưa mở/đã kết thúc)
        // Riêng ca Cấp cứu (EMERGENCY) ngoài giờ / giờ nghỉ trưa: vẫn cho phép bác sĩ đã chấm công trong ngày tiếp nhận ngay
        boolean hasEmergencyWaitingOrCalled = doctorTickets.stream()
                .anyMatch(t -> (t.getStatus() == QueueStatus.CALLED || t.getStatus() == QueueStatus.WAITING)
                        && (Boolean.TRUE.equals(t.getIsEmergency())
                                || (t.getVisit() != null && (Boolean.TRUE.equals(t.getVisit().getIsEmergency())
                                        || t.getVisit().getVisitType() == VisitType.EMERGENCY))));
        boolean eligibleToCall = isDoctorEligibleToCallToday(branchId, doctor, today)
                || (hasEmergencyWaitingOrCalled && hasCheckedInShiftToday(branchId, doctorId, today));
        if (!eligibleToCall) {
            String unclosedPastShift = findUnclosedPastShiftLabel(branchId, doctor, today);
            if (unclosedPastShift != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Bạn chưa check-out ca trực trước (" + unclosedPastShift
                                + "). Vui lòng chấm công kết thúc ca cũ rồi check-in ca hiện tại trước khi bắt đầu khám.");
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vui lòng chấm công vào ca trực trước khi bắt đầu khám.");
        }

        // 2. Xác định đúng lượt đang ở trạng thái Đang gọi (CALLED) của bàn này; nếu bàn rảnh và còn WAITING thì tự gọi ngay
        QueueTicket calledSnapshot = doctorTickets.stream()
                .filter(t -> t.getStatus() == QueueStatus.CALLED
                        && t.getVisit() != null
                        && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus()))
                .findFirst()
                .orElse(null);

        if (calledSnapshot == null) {
            calledSnapshot = autoCallNextForDoctorIfIdleLocked(branchId, doctorId, actor, today).orElse(null);
        }

        if (calledSnapshot == null) {
            List<QueueTicket> latestWaiting = tickets.findForDoctorOnDay(branchId, today, QueueType.EXAM, doctorId)
                    .stream()
                    .filter(t -> t.getStatus() == QueueStatus.WAITING
                            && t.getVisit() != null
                            && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus()))
                    .toList();
            String pauseReason = latestWaiting.stream()
                    .map(QueueTicket::getPauseReason)
                    .filter(r -> r != null && !r.isBlank())
                    .findFirst()
                    .orElse(null);
            String msg;
            if (pauseReason != null) {
                msg = pauseReason;
            } else {
                msg = latestWaiting.isEmpty()
                        ? "Không có bệnh nhân đang chờ tại bàn khám."
                        : "Hiện chưa có bệnh nhân ở trạng thái Đang gọi để vào khám.";
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, msg);
        }

        QueueTicket ticket = tickets.lockById(calledSnapshot.getTicketId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phiếu gọi số."));
        Visit visit = visits.lockById(ticket.getVisit().getVisitId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));

        if (ticket.getStatus() == QueueStatus.IN_SERVICE && ACTIVE_EXAM_VISIT_STATUSES.contains(visit.getStatus())) {
            examinations.ensureForAssignedVisit(visit.getVisitId());
            return new EnterExamResult(visit, ticket, urlIdCodec.encodeVisit(visit.getVisitId()), true);
        }
        if (ticket.getStatus() != QueueStatus.CALLED || !WAITING_VISIT_STATUSES.contains(visit.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trạng thái lượt gọi vừa thay đổi. Vui lòng làm mới danh sách.");
        }

        // Đảm bảo ghế/phòng khám hợp lệ nếu chi nhánh có cấu hình ghế
        allocateChairIfConfigured(branchId, visit);

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        visit.setStatus(VisitStatus.IN_EXAM);
        if (visit.getActualStartTime() == null) {
            visit.setActualStartTime(now);
        }
        visits.saveAndFlush(visit);

        ticket.setStatus(QueueStatus.IN_SERVICE);
        tickets.saveAndFlush(ticket);

        examinations.ensureForAssignedVisit(visit.getVisitId());

        saveAudit(actor, branch, "queue_tickets", ticket.getTicketId(), "QUEUE_START",
                Map.of("status", "CALLED"),
                Map.of("status", "IN_SERVICE", "visitId", visit.getVisitId(), "doctorId", doctorId,
                        "displayNumber", ticket.getDisplayNumber()));

        publishEvent("QUEUE_STARTED", branchId, doctorId, visit.getVisitId(), visit.getAppointmentId(),
                "IN_SERVICE",
                "Bác sĩ " + doctor.getFullName() + " đã tiếp nhận " + ticket.getDisplayNumber() + " – " + patientName(visit),
                now);

        return new EnterExamResult(visit, ticket, urlIdCodec.encodeVisit(visit.getVisitId()), false);
    }

    @Transactional
    public AbsentResult markCalledPatientAbsent(User actor, Long requestedBranchId, Long expectedTicketId, String reason) {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        DeskTarget target = resolveDeskTargetForActor(actor, requestedBranchId, today, true);
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Hiện không có lượt đang gọi hợp lệ để ghi nhận vắng mặt.");
        }
        StaffProfile doctor = target.doctor();
        Long branchId = target.branchId();
        Branch branch = branches.findByIdForUpdate(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        Long doctorId = doctor.getStaffId();

        List<QueueTicket> doctorTickets = findDoctorDeskTickets(branchId, today, doctorId);
        QueueTicket calledSnapshot = doctorTickets.stream()
                .filter(t -> t.getStatus() == QueueStatus.CALLED
                        && t.getVisit() != null
                        && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Hiện không có lượt đang gọi hợp lệ để ghi nhận vắng mặt."));

        if (expectedTicketId == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Thiếu mã lượt đang gọi để xác nhận vắng mặt. Vui lòng làm mới danh sách bàn khám.");
        }
        if (!Objects.equals(expectedTicketId, calledSnapshot.getTicketId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Lượt đang gọi đã thay đổi, vui lòng kiểm tra lại trước khi đánh dấu vắng mặt.");
        }

        QueueTicket ticket = tickets.lockById(calledSnapshot.getTicketId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phiếu gọi số."));
        Visit visit = visits.lockById(ticket.getVisit().getVisitId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));

        if (!Objects.equals(expectedTicketId, ticket.getTicketId())
                || ticket.getStatus() != QueueStatus.CALLED
                || !WAITING_VISIT_STATUSES.contains(visit.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ ghi nhận vắng mặt cho đúng lượt đang ở trạng thái Đang gọi.");
        }

        String cleanReason = (reason == null || reason.isBlank()) ? "Bệnh nhân vắng mặt khi gọi số" : reason.trim();
        if (cleanReason.length() > 220) {
            cleanReason = cleanReason.substring(0, 220);
        }

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        ticket.setStatus(QueueStatus.PAUSED);
        ticket.setPausedAt(now);
        ticket.setPauseReason(trimTo255("Vắng mặt: " + cleanReason));
        tickets.saveAndFlush(ticket);

        String traceNote = "[Vắng mặt lúc " + now.format(DATE_TIME_FMT) + " - BS " + doctor.getFullName() + ": " + cleanReason + "]";
        visit.setChairId(null);
        visit.setRoomId(null);
        visit.setNotes(visit.getNotes() == null || visit.getNotes().isBlank()
                ? traceNote
                : visit.getNotes().trim() + " | " + traceNote);
        visits.saveAndFlush(visit);

        String actorName = resolveActorDisplayName(actor);
        saveAudit(actor, branch, "queue_tickets", ticket.getTicketId(), "QUEUE_MARK_ABSENT",
                Map.of("status", "CALLED", "displayNumber", ticket.getDisplayNumber(), "visitId", visit.getVisitId()),
                Map.of("status", "PAUSED", "absent", true, "reason", cleanReason,
                        "reportedBy", actorName, "reportedAt", now.format(DATE_TIME_FMT),
                        "doctorId", doctorId, "visitId", visit.getVisitId()));

        publishEvent("QUEUE_MARKED_ABSENT", branchId, doctorId, visit.getVisitId(), visit.getAppointmentId(),
                "PAUSED",
                "Ghi nhận vắng mặt " + ticket.getDisplayNumber() + " – " + patientName(visit),
                now);

        Optional<QueueTicket> nextCalled = autoCallNextForDoctorIfIdleLocked(branchId, doctorId, actor, today);
        return new AbsentResult(ticket, nextCalled.orElse(null));
    }

    /**
     * Hoàn tất phiếu hàng đợi hiện tại của lượt khám và tự động gọi ĐÚNG 1 người tiếp theo nếu bàn đang trống.
     * Nếu đã có lượt Đang gọi khác (ví dụ khi hoàn tất lại ca cũ được mở trước thanh toán), KHÔNG gọi trùng hay làm mất lượt đang gọi.
     */
    @Transactional
    public Optional<QueueTicket> completeVisitAndAutoCallNext(Visit visit, User actor) {
        if (visit == null || visit.getVisitId() == null || visit.getBranch() == null) {
            return Optional.empty();
        }
        Long branchId = visit.getBranch().getBranchId();
        Branch branch = branches.findByIdForUpdate(branchId).orElse(visit.getBranch());
        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        visits.saveAndFlush(visit);

        if (visit.getChairId() != null) {
            int turnMin = Math.max(5, Math.max(defaultChairTurnoverMinutes, resolveTurnoverMinutes(visit)));
            resources.findByResourceIdAndResourceType(visit.getChairId(), ClinicResourceType.DENTAL_CHAIR).ifPresent(chair -> {
                if (chair.getChairStatus() == ChairStatus.IN_USE) {
                    chair.setChairStatus(ChairStatus.TURNOVER);
                    chair.setTurnoverStartedAt(now);
                    chair.setTurnoverDurationMinutes(turnMin);
                    resources.saveAndFlush(chair);
                }
            });
        }

        List<QueueTicket> visitTickets = tickets.findByVisitVisitIdInAndQueueTypeOrderByTicketIdDesc(
                List.of(visit.getVisitId()), QueueType.EXAM);
        boolean closedActiveTicket = false;
        for (QueueTicket t : visitTickets) {
            if (t.getStatus() == QueueStatus.IN_SERVICE || t.getStatus() == QueueStatus.CALLED) {
                t.setStatus(QueueStatus.DONE);
                t.setCompletedAt(now);
                tickets.saveAndFlush(t);
                closedActiveTicket = true;
            }
        }

        Long doctorId = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
        if (closedActiveTicket) {
            publishEvent("QUEUE_DONE", branchId, doctorId, visit.getVisitId(), visit.getAppointmentId(),
                    "DONE", "Hoàn tất ca khám " + visit.getVisitCode(), now);
        }

        if (doctorId != null && closedActiveTicket) {
            return autoCallNextForDoctorIfIdleLocked(branchId, doctorId, actor, LocalDate.now(clock));
        }
        return Optional.empty();
    }

    private int resolveTurnoverMinutes(Visit visit) {
        if (visit != null && visit.getAppointmentId() != null && appointmentRepository != null) {
            var apptOpt = appointmentRepository.findById(visit.getAppointmentId());
            if (apptOpt.isPresent()) {
                Appointment appt = apptOpt.get();
                if (appt.getTurnoverDurationMinutes() != null) {
                    return Math.max(5, appt.getTurnoverDurationMinutes());
                }
                if (appt.getService() != null && appt.getService().getTurnoverDurationMinutes() != null) {
                    return Math.max(5, appt.getService().getTurnoverDurationMinutes());
                }
            }
        }
        return 5;
    }

    /**
     * Bộ đếm vệ sinh ghế (Turnover Countdown Timer): tự động mở khóa ghế TURNOVER -> AVAILABLE
     * sau khi đủ tối thiểu 5 phút (hoặc turnoverDurationMinutes) và tự động gọi ca tiếp theo.
     */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 30000)
    @Transactional
    public int releaseExpiredTurnoverChairs() {
        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        List<ClinicResource> turnoverChairs = resources.findByResourceType(ClinicResourceType.DENTAL_CHAIR).stream()
                .filter(c -> c.getChairStatus() == ChairStatus.TURNOVER)
                .toList();
        if (turnoverChairs.isEmpty()) {
            return 0;
        }
        int released = 0;
        Set<Long> affectedBranches = new LinkedHashSet<>();
        for (ClinicResource chair : turnoverChairs) {
            if (chair == null || chair.getTurnoverStartedAt() == null) {
                continue;
            }
            int durationMin = chair.getTurnoverDurationMinutes() != null && chair.getTurnoverDurationMinutes() >= 5
                    ? chair.getTurnoverDurationMinutes() : 5;
            if (!now.isBefore(chair.getTurnoverStartedAt().plusMinutes(durationMin))) {
                chair.setChairStatus(ChairStatus.AVAILABLE);
                chair.setTurnoverStartedAt(null);
                chair.setTurnoverDurationMinutes(null);
                resources.saveAndFlush(chair);
                released++;
                if (chair.getBranch() != null && chair.getBranch().getBranchId() != null) {
                    affectedBranches.add(chair.getBranch().getBranchId());
                }
            }
        }
        for (Long branchId : affectedBranches) {
            autoCallNextForAnyIdleDoctor(branchId, null);
        }
        return released;
    }

    /**
     * Ưu tiên tự động khi bệnh nhân quay lại từ Cận lâm sàng (X-quang / CT ConeBeam):
     * Đưa bệnh nhân vào vị trí kế tiếp ngay sau ca đang khám trên ghế của bác sĩ chỉ định.
     */
    @Transactional
    public void promoteReturningParaclinicalPatient(Long visitId, StaffProfile orderingDoctor) {
        if (visitId == null) return;
        Visit initial = visits.findById(visitId).orElse(null);
        Long branchId = (initial != null && initial.getBranch() != null)
                ? initial.getBranch().getBranchId()
                : null;
        if (branchId == null) return;
        branches.findByIdForUpdate(branchId);
        Visit visit = visits.lockById(visitId).orElse(null);
        if (visit == null || visit.getBranch() == null) return;
        if (visit.getPrimaryDoctor() == null && orderingDoctor != null) {
            visit.setPrimaryDoctor(orderingDoctor);
        }
        if (visit.getStatus() != VisitStatus.IN_EXAM) {
            visit.setStatus(VisitStatus.WAITING_RESULT);
        }
        visits.saveAndFlush(visit);

        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        List<QueueTicket> existingList = tickets.findByVisitIdAndTypeOrderByDesc(visitId, QueueType.EXAM);
        QueueTicket target = existingList.stream()
                .filter(t -> t.getStatus() == QueueStatus.WAITING
                        || t.getStatus() == QueueStatus.PAUSED
                        || t.getStatus() == QueueStatus.CALLED)
                .findFirst()
                .orElse(null);

        String reason = "Quay lại sau Cận lâm sàng (X-quang/CT ConeBeam) – ưu tiên đọc kết quả kế tiếp";
        if (target != null) {
            if (target.getStatus() == QueueStatus.PAUSED) {
                target.setStatus(QueueStatus.WAITING);
                target.setPausedAt(null);
                target.setResumedAt(null);
            }
            target.setIsPriority(true);
            int curScore = target.getPriorityScore() != null ? target.getPriorityScore() : 0;
            target.setPriorityScore(Math.max(90, curScore));
            target.setPriorityReason(reason);
            tickets.saveAndFlush(target);
        } else {
            boolean alreadyInService = existingList.stream().anyMatch(t -> t.getStatus() == QueueStatus.IN_SERVICE);
            if (!alreadyInService) {
                QueueTicket ticket = new QueueTicket();
                int nextNum = tickets.maxTicketNumber(branchId, today, QueueType.EXAM, true) + 1;
                ticket.setVisit(visit);
                ticket.setBranch(visit.getBranch());
                ticket.setQueueDate(today);
                ticket.setQueueType(QueueType.EXAM);
                ticket.setTicketNumber(nextNum);
                ticket.setDisplayNumber("P-" + String.format("%02d", nextNum));
                ticket.setStatus(QueueStatus.WAITING);
                ticket.setIsPriority(true);
                ticket.setIsEmergency(Boolean.TRUE.equals(visit.getIsEmergency()));
                ticket.setPriorityScore(90);
                ticket.setPriorityReason(reason);
                ticket.setIssuedAt(now);
                tickets.saveAndFlush(ticket);
            }
        }

        Long doctorId = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
        publishEvent("PARACLINICAL_RETURN_PROMOTED", branchId, doctorId, visitId, visit.getAppointmentId(),
                "WAITING_RESULT", "Bệnh nhân quay lại từ Cận lâm sàng – tự động xếp vị trí kế tiếp", now);
        if (doctorId != null) {
            autoCallNextForDoctorIfIdleLocked(branchId, doctorId, null, today);
        }
    }

    /**
     * Kích hoạt các phiếu EARLY_WAITING đã bước vào cửa sổ giờ hẹn [expectedTime - 15 phút, ...]
     * sang hàng đợi đủ điều kiện gọi lượt (ON_TIME) và tự gọi nếu bàn bác sĩ đang rảnh.
     */
    @Transactional
    public int promoteEligibleEarlyWaitingTickets(LocalDateTime now) {
        LocalDateTime effectiveNow = now != null ? now : LocalDateTime.now(clock);
        LocalDate today = effectiveNow.toLocalDate();
        int promoted = 0;
        Set<String> candidatePairs = new LinkedHashSet<>();
        Set<Long> candidateBranches = new LinkedHashSet<>();
        for (QueueTicket t : tickets.findWaitingWithDoctorOnDay(today, QueueType.EXAM)) {
            if (t == null || t.getVisit() == null || !isEarlyWaitingReason(t.getPriorityReason())) {
                continue;
            }
            if (!WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus())) {
                continue;
            }
            if (isWaitingBeforeWindow(t, effectiveNow)) {
                continue;
            }
            Branch branch = t.getBranch();
            StaffProfile doc = t.getVisit().getPrimaryDoctor();
            if (branch == null || branch.getBranchId() == null) {
                continue;
            }
            QueueTicket lockedTicket = tickets.lockById(t.getTicketId()).orElse(null);
            if (lockedTicket == null || lockedTicket.getStatus() != QueueStatus.WAITING || lockedTicket.getVisit() == null) {
                continue;
            }
            Visit lockedVisit = visits.lockById(lockedTicket.getVisit().getVisitId()).orElse(lockedTicket.getVisit());
            if (!WAITING_VISIT_STATUSES.contains(lockedVisit.getStatus())
                    || !isEarlyWaitingReason(lockedTicket.getPriorityReason())
                    || isWaitingBeforeWindow(lockedTicket, effectiveNow)) {
                continue;
            }
            lockedVisit.setIsBookedAndOnTime(true);
            visits.saveAndFlush(lockedVisit);
            if (!Boolean.TRUE.equals(lockedTicket.getIsPriority())) {
                int nextPriorityNum = tickets.maxTicketNumber(branch.getBranchId(), today, QueueType.EXAM, true) + 1;
                lockedTicket.setIsPriority(true);
                lockedTicket.setTicketNumber(nextPriorityNum);
                lockedTicket.setDisplayNumber("P-" + String.format("%02d", nextPriorityNum));
            }
            lockedTicket.setPriorityScore(75);
            lockedTicket.setPriorityReason("ON_TIME: Bệnh nhân đặt lịch đến sớm đã bước vào khung giờ hẹn");
            tickets.saveAndFlush(lockedTicket);
            promoted++;
            if (doc != null && doc.getStaffId() != null) {
                candidatePairs.add(branch.getBranchId() + ":" + doc.getStaffId());
            } else {
                candidateBranches.add(branch.getBranchId());
            }
        }
        for (String pair : candidatePairs) {
            String[] parts = pair.split(":");
            autoCallNextForDoctorIfIdle(Long.parseLong(parts[0]), Long.parseLong(parts[1]), null);
        }
        for (Long bId : candidateBranches) {
            autoCallNextForAnyIdleDoctor(bId, null);
        }
        return promoted;
    }

    // -------------------------------------------------------------------------
    // Internal Helpers
    // -------------------------------------------------------------------------

    private List<Visit> findActiveExamsForDoctorToday(Long branchId, Long doctorId, LocalDate day) {
        LocalDateTime startOfDay = day.atStartOfDay();
        LocalDateTime endOfDay = day.plusDays(1).atStartOfDay();
        return visits.findActiveExamsForDoctorAtBranchOnDay(
                branchId, doctorId, ACTIVE_EXAM_VISIT_STATUSES, startOfDay, endOfDay);
    }

    private boolean allocateChairForCallLocked(Long branchId, Visit visit, LocalDate today) {
        Long visitDocId = visit != null && visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
        return allocateChairForCallLocked(branchId, visit, visitDocId, today);
    }

    private boolean allocateChairForCallLocked(Long branchId, Visit visit, Long doctorId, LocalDate today) {
        List<ClinicResource> branchChairs = resources.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                branchId, ClinicResourceType.DENTAL_CHAIR);
        if (branchChairs.isEmpty()) {
            return true;
        }
        List<Long> chairIds = branchChairs.stream()
                .map(ClinicResource::getChairId)
                .filter(Objects::nonNull)
                .sorted()
                .toList();
        Map<Long, ClinicResource> lockedById = new HashMap<>();
        if (!chairIds.isEmpty()) {
            for (ClinicResource locked : resources.findByIdInAndTypeForUpdateOrderByResourceIdAsc(
                    chairIds, ClinicResourceType.DENTAL_CHAIR)) {
                lockedById.put(locked.getChairId(), locked);
            }
        }
        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.plusDays(1).atStartOfDay();

        ClinicResource chosen = null;
        Long visitDocId = doctorId != null
                ? doctorId
                : (visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null);
        QueueTicket activeTicketForCall = visit.getVisitId() != null ? findLatestActiveOrPausedTicket(visit.getVisitId()) : null;
        boolean isHandover = isHandoverTicket(activeTicketForCall);
        Long svcIdForRoom = isHandover ? null : resolvePrimaryServiceIdForVisit(visit);
        Set<Long> restrictedRoomIds = capabilityService != null
                ? capabilityService.resolveRestrictedRoomIds(branchId, visitDocId, svcIdForRoom)
                : null;
        if (isHandover && visit.getRoomId() != null && restrictedRoomIds != null && !restrictedRoomIds.contains(visit.getRoomId())) {
            ClinicResource targetHandoverRoom = resources.findByResourceIdAndResourceType(
                    visit.getRoomId(), ClinicResourceType.ROOM).orElse(null);
            if (targetHandoverRoom != null && targetHandoverRoom.getBranch() != null
                    && Objects.equals(branchId, targetHandoverRoom.getBranch().getBranchId())
                    && targetHandoverRoom.getRoomStatus() == RoomStatus.ACTIVE) {
                restrictedRoomIds = new LinkedHashSet<>(restrictedRoomIds);
                restrictedRoomIds.add(visit.getRoomId());
            }
        }
        boolean blockedByEmptyRoomIntersection = restrictedRoomIds != null && restrictedRoomIds.isEmpty();

        if (!blockedByEmptyRoomIntersection) {
            List<StaffShift> branchShiftsToday = staffShifts != null
                    ? staffShifts.findByBranchAndDateAndStatus(branchId, today, "ACTIVE").stream()
                            .filter(s -> s.getRoomResourceId() != null)
                            .toList()
                    : List.of();
            boolean branchUsesShiftRoomAssignments = !branchShiftsToday.isEmpty();
            StaffShift activeShift = resolveActiveDoctorShift(branchId, visitDocId, today);
            Set<Long> chairsPinnedToOtherDoctors = resolveChairsPinnedToOtherDoctors(branchShiftsToday, visitDocId);

            if (branchUsesShiftRoomAssignments) {
                if (activeShift != null) {
                    if (activeShift.getChairResourceId() != null) {
                        ClinicResource preferredChair = lockedById.getOrDefault(
                                activeShift.getChairResourceId(),
                                resources.findByResourceIdAndResourceType(activeShift.getChairResourceId(), ClinicResourceType.DENTAL_CHAIR).orElse(null));
                        if (isChairFreeForCall(branchId, preferredChair, visit, today, startOfDay, endOfDay)
                                && (restrictedRoomIds == null || (preferredChair.getRoom() != null && restrictedRoomIds.contains(preferredChair.getRoom().getRoomId())))) {
                            chosen = preferredChair;
                        }
                    } else if (activeShift.getRoomResourceId() != null) {
                        Long shiftRoomId = activeShift.getRoomResourceId();
                        if (restrictedRoomIds == null || restrictedRoomIds.contains(shiftRoomId)) {
                            if (visit.getChairId() != null && !chairsPinnedToOtherDoctors.contains(visit.getChairId())) {
                                ClinicResource existing = lockedById.getOrDefault(visit.getChairId(),
                                        resources.findByResourceIdAndResourceType(visit.getChairId(), ClinicResourceType.DENTAL_CHAIR).orElse(null));
                                if (existing != null && existing.getRoom() != null
                                        && Objects.equals(shiftRoomId, existing.getRoom().getRoomId())
                                        && isChairFreeForCall(branchId, existing, visit, today, startOfDay, endOfDay)) {
                                    chosen = existing;
                                }
                            }
                            if (chosen == null) {
                                for (ClinicResource c : branchChairs) {
                                    ClinicResource locked = lockedById.getOrDefault(c.getChairId(), c);
                                    if (locked.getRoom() != null && Objects.equals(shiftRoomId, locked.getRoom().getRoomId())
                                            && !chairsPinnedToOtherDoctors.contains(locked.getChairId())
                                            && isChairFreeForCall(branchId, locked, visit, today, startOfDay, endOfDay)) {
                                        chosen = locked;
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
                if (chosen == null && isHandover && visit.getRoomId() != null) {
                    Long handoverRoomId = visit.getRoomId();
                    for (ClinicResource c : branchChairs) {
                        ClinicResource locked = lockedById.getOrDefault(c.getChairId(), c);
                        if (locked.getRoom() != null && Objects.equals(handoverRoomId, locked.getRoom().getRoomId())
                                && !chairsPinnedToOtherDoctors.contains(locked.getChairId())
                                && isChairFreeForCall(branchId, locked, visit, today, startOfDay, endOfDay)) {
                            chosen = locked;
                            break;
                        }
                    }
                }
            } else {
                if (visit.getChairId() != null && !chairsPinnedToOtherDoctors.contains(visit.getChairId())) {
                    ClinicResource existing = lockedById.getOrDefault(visit.getChairId(),
                            resources.findByResourceIdAndResourceType(visit.getChairId(), ClinicResourceType.DENTAL_CHAIR).orElse(null));
                    if (isChairFreeForCall(branchId, existing, visit, today, startOfDay, endOfDay)
                            && (restrictedRoomIds == null || (existing.getRoom() != null && restrictedRoomIds.contains(existing.getRoom().getRoomId())))) {
                        chosen = existing;
                    }
                }
                if (chosen == null && visit.getRoomId() != null) {
                    Long explicitRoomId = visit.getRoomId();
                    if (restrictedRoomIds == null || restrictedRoomIds.contains(explicitRoomId)) {
                        for (ClinicResource c : branchChairs) {
                            ClinicResource locked = lockedById.getOrDefault(c.getChairId(), c);
                            if (locked.getRoom() != null && Objects.equals(explicitRoomId, locked.getRoom().getRoomId())
                                    && !chairsPinnedToOtherDoctors.contains(locked.getChairId())
                                    && isChairFreeForCall(branchId, locked, visit, today, startOfDay, endOfDay)) {
                                chosen = locked;
                                break;
                            }
                        }
                    }
                }
                if (chosen == null) {
                    for (ClinicResource c : branchChairs) {
                        ClinicResource locked = lockedById.getOrDefault(c.getChairId(), c);
                        if ((restrictedRoomIds == null || (locked.getRoom() != null && restrictedRoomIds.contains(locked.getRoom().getRoomId())))
                                && !chairsPinnedToOtherDoctors.contains(locked.getChairId())
                                && isChairFreeForCall(branchId, locked, visit, today, startOfDay, endOfDay)) {
                            chosen = locked;
                            break;
                        }
                    }
                }
            }
        }
        if (chosen == null) {
            String waitingReason = "[Chờ tài nguyên: Chưa có phòng/ghế khả dụng]";
            if (visit.getNotes() == null || !visit.getNotes().contains(waitingReason)) {
                visit.setNotes(visit.getNotes() == null || visit.getNotes().isBlank()
                        ? waitingReason
                        : visit.getNotes().trim() + " | " + waitingReason);
                visits.saveAndFlush(visit);
            }
            log.info("Hold WAITING for visit {} at branch {}: no AVAILABLE chair free for call", visit.getVisitId(), branchId);
            return false;
        }
        visit.setChairId(chosen.getChairId());
        visit.setRoomId(chosen.getRoom().getRoomId());
        visits.saveAndFlush(visit);
        return true;
    }

    private Long resolvePrimaryServiceIdForVisit(Visit visit) {
        if (visit == null) {
            return null;
        }
        if (visit.getAppointmentId() != null && appointmentRepository != null) {
            Appointment appt = appointmentRepository.findById(visit.getAppointmentId()).orElse(null);
            if (appt != null && appt.getService() != null && appt.getService().getServiceId() != null) {
                return appt.getService().getServiceId();
            }
        }
        if (workflowExecutionRepository != null && visit.getVisitId() != null) {
            for (PerformedService ex : workflowExecutionRepository.findByVisitId(visit.getVisitId())) {
                var wf = ex.getExecutionAndResult() != null ? ex.getExecutionAndResult().getWorkflow() : null;
                if (wf != null && (wf.getStatus() == WorkflowExecutionStatus.IN_PROGRESS || wf.getStatus() == WorkflowExecutionStatus.PAUSED)
                        && ex.getService() != null) {
                    return ex.getService().getServiceId();
                }
            }
        }
        if (performedServiceRepository != null && visit.getVisitId() != null) {
            for (PerformedService ps : performedServiceRepository.findByVisitIdWithDetails(visit.getVisitId())) {
                if (ps.getService() != null && ps.getService().getServiceId() != null
                        && ps.getStatus() != PerformedServiceStatus.COMPLETED
                        && ps.getStatus() != PerformedServiceStatus.CANCELLED) {
                    return ps.getService().getServiceId();
                }
            }
        }
        return null;
    }

    private boolean isHandoverTicket(QueueTicket ticket) {
        return ticket != null
                && ticket.getPriorityReason() != null
                && ticket.getPriorityReason().startsWith("HANDOVER:");
    }

    private boolean canDoctorServeVisit(Long branchId, Long candidateDoctorId, Visit visit, LocalDate today) {
        if (visit == null || candidateDoctorId == null) {
            return false;
        }
        if (!isActiveDoctorAtBranch(branchId, candidateDoctorId)) {
            return false;
        }
        QueueTicket activeTicket = visit.getVisitId() != null ? findLatestActiveOrPausedTicket(visit.getVisitId()) : null;
        if (isHandoverTicket(activeTicket) && visit.getPrimaryDoctor() != null
                && visit.getPrimaryDoctor().getStaffId() != null) {
            return Objects.equals(candidateDoctorId, visit.getPrimaryDoctor().getStaffId());
        }
        Appointment appt = null;
        if (visit.getAppointmentId() != null && appointmentRepository != null) {
            appt = appointmentRepository.findById(visit.getAppointmentId()).orElse(null);
            if (appt != null && Boolean.TRUE.equals(appt.getIsDoctorRequested()) && appt.getDoctor() != null) {
                Long assignedDocId = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
                if (assignedDocId == null || Objects.equals(assignedDocId, appt.getDoctor().getStaffId())) {
                    if (!Objects.equals(candidateDoctorId, appt.getDoctor().getStaffId())) {
                        return false;
                    }
                } else if (!Objects.equals(candidateDoctorId, assignedDocId)) {
                    return false;
                }
            }
        }
        Long targetServiceId = resolvePrimaryServiceIdForVisit(visit);
        if (targetServiceId != null) {
            if (capabilityService != null) {
                if (!capabilityService.checkDoctorServicePermission(branchId, candidateDoctorId, targetServiceId).allowed()) {
                    return false;
                }
                StaffShift activeShift = resolveActiveDoctorShift(branchId, candidateDoctorId, today);
                if (activeShift != null && activeShift.getRoomResourceId() != null) {
                    Set<Long> restricted = capabilityService.resolveRestrictedRoomIds(branchId, candidateDoctorId, targetServiceId);
                    if (restricted != null && !restricted.contains(activeShift.getRoomResourceId())) {
                        return false;
                    }
                }
            } else {
                StaffProfile docProfile = staffProfiles.findById(candidateDoctorId).orElse(null);
                if (docProfile != null) {
                    var docPerms = docProfile.getActiveServicePermissions();
                    if (!docPerms.isEmpty()) {
                        boolean permitted = docPerms.stream()
                                .anyMatch(p -> Objects.equals(targetServiceId, p.getServiceId()));
                        if (!permitted) {
                            return false;
                        }
                    }
                }
            }
        } else {
            // Lượt khám tổng quát / vãng lai (chưa gắn dịch vụ cận lâm sàng):
            // Chặn bác sĩ chỉ có quyền cận lâm sàng (X-quang / Xét nghiệm) hoặc chỉ trực phòng XRAY/LAB.
            if (capabilityService != null && !capabilityService.canDoctorServeGeneralExamVisit(branchId, candidateDoctorId)) {
                return false;
            }
            StaffShift activeShift = resolveActiveDoctorShift(branchId, candidateDoctorId, today);
            if (activeShift != null && activeShift.getRoomResourceId() != null) {
                ClinicResource shiftRoom = resources.findByResourceIdAndResourceType(
                        activeShift.getRoomResourceId(), ClinicResourceType.ROOM).orElse(null);
                if (shiftRoom != null
                        && (shiftRoom.getRoomType() == RoomType.XRAY || shiftRoom.getRoomType() == RoomType.LAB)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isWaterfallPullable(Long branchId, Visit visit, Long candidateDoctorId, LocalDate today) {
        return canDoctorServeVisit(branchId, candidateDoctorId, visit, today);
    }

    private static boolean isShiftCheckedIn(StaffShift s) {
        if (s == null) return false;
        String att = s.getAttendanceStatus() == null ? "" : s.getAttendanceStatus().trim().toUpperCase(java.util.Locale.ROOT);
        if ("ABSENT".equals(att) || "ON_LEAVE".equals(att) || "EARLY_LEAVE".equals(att) || "CHECKED_OUT".equals(att)) {
            return false;
        }
        return s.getActualCheckIn() != null
                || "CHECKED_IN".equals(att)
                || "ON_TIME".equals(att)
                || "LATE".equals(att);
    }

    private boolean hasCheckedInShiftToday(Long branchId, Long doctorId, LocalDate today) {
        if (staffShifts == null || branchId == null || doctorId == null || today == null) {
            return false;
        }
        return staffShifts.findByBranchAndDateAndStatus(branchId, today, "ACTIVE").stream()
                .filter(s -> s.getStaff() != null && Objects.equals(doctorId, s.getStaff().getStaffId()))
                .anyMatch(ClinicQueueCoordinatorService::isShiftCheckedIn);
    }

    private String findUnclosedPastShiftLabel(Long branchId, StaffProfile doctor, LocalDate today) {
        if (staffShifts == null || doctor == null || doctor.getStaffId() == null || today == null) {
            return null;
        }
        java.time.LocalTime nowTime = java.time.LocalTime.now(clock);
        java.time.format.DateTimeFormatter tf = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        List<StaffShift> doctorShifts = staffShifts.findByStaffAndDateAndStatus(doctor.getStaffId(), today, "ACTIVE");
        for (StaffShift s : doctorShifts) {
            if (s == null || !isShiftCheckedIn(s)) {
                continue;
            }
            if (s.getEndTime() != null && nowTime.isAfter(s.getEndTime())) {
                String shiftName = s.getShiftCode() != null ? s.getShiftCode().getDefaultName() : "Ca trước";
                String timeWindow = (s.getStartTime() != null ? s.getStartTime().format(tf) + "–" : "") + s.getEndTime().format(tf);
                return shiftName + " " + timeWindow;
            }
        }
        return null;
    }

    /**
     * Kiểm tra bác sĩ có đúng vai trò BAC_SI/DOCTOR, đang hoạt động, không nghỉ phép đã duyệt,
     * đã chấm công vào ca và có phân ca trực hợp lệ trong khung giờ hiện tại không.
     */
    public boolean isDoctorEligibleToCallToday(Long branchId, StaffProfile doctor, LocalDate today) {
        if (doctor != null && doctor.getStatus() != StaffStatus.ACTIVE) {
            return false;
        }
        if (doctor == null || doctor.getStaffId() == null || branchId == null || today == null) {
            return true;
        }
        if (!isActiveDoctorAtBranch(branchId, doctor)) {
            return false;
        }
        Long doctorId = doctor.getStaffId();
        List<LeaveRequest> approvedLeaves = leaveRequests != null
                ? leaveRequests.findApprovedForStaffOnDate(doctorId, today, LeaveStatus.APPROVED)
                : List.of();
        boolean fullDayLeave = approvedLeaves.stream()
                .anyMatch(l -> l.getShiftCode() == null && (l.getBranch() == null || Objects.equals(l.getBranch().getBranchId(), branchId)));
        if (fullDayLeave) {
            return false;
        }
        java.time.LocalTime nowTime = java.time.LocalTime.now(clock);
        if (staffShifts != null) {
            List<StaffShift> branchDayShifts = staffShifts.findByBranchAndDateAndStatus(branchId, today, "ACTIVE");
            List<StaffShift> branchRoomShifts = branchDayShifts.stream()
                    .filter(s -> s.getRoomResourceId() != null)
                    .toList();
            if (!branchRoomShifts.isEmpty()) {
                boolean hasActiveAssignedShift = branchRoomShifts.stream()
                        .filter(s -> s.getStaff() != null && Objects.equals(doctorId, s.getStaff().getStaffId()))
                        .anyMatch(s -> {
                            if (!isShiftCheckedIn(s)) {
                                return false;
                            }
                            boolean onLeave = approvedLeaves.stream().anyMatch(l ->
                                    (l.getBranch() == null || Objects.equals(branchId, l.getBranch().getBranchId()))
                                            && l.getShiftCode() != null
                                            && l.getShiftCode() == s.getShiftCode());
                            if (onLeave) {
                                return false;
                            }
                            java.time.LocalTime st = s.getStartTime();
                            java.time.LocalTime en = s.getEndTime();
                            if (st != null && en != null && st.isBefore(en)) {
                                return !nowTime.isBefore(st) && !nowTime.isAfter(en);
                            }
                            return true;
                        });
                if (!hasActiveAssignedShift) {
                    return false;
                }
            } else if (!branchDayShifts.isEmpty()) {
                List<StaffShift> doctorShifts = branchDayShifts.stream()
                        .filter(s -> s.getStaff() != null && Objects.equals(s.getStaff().getStaffId(), doctorId))
                        .toList();
                if (doctorShifts.isEmpty()) {
                    return false;
                }
                boolean hasActiveUnleavedShift = doctorShifts.stream().anyMatch(s -> {
                    if (!isShiftCheckedIn(s)) {
                        return false;
                    }
                    boolean onLeave = approvedLeaves.stream().anyMatch(l ->
                            (l.getBranch() == null || Objects.equals(branchId, l.getBranch().getBranchId()))
                                    && l.getShiftCode() != null
                                    && l.getShiftCode() == s.getShiftCode());
                    if (onLeave) {
                        return false;
                    }
                    java.time.LocalTime st = s.getStartTime();
                    java.time.LocalTime en = s.getEndTime();
                    if (st != null && en != null && st.isBefore(en)) {
                        return !nowTime.isBefore(st) && !nowTime.isAfter(en);
                    }
                    return true;
                });
                if (!hasActiveUnleavedShift) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Phát hiện và xử lý an toàn các phiếu CALLED thiếu room_id/chair_id HOẶC bị gán nhầm nhân sự không phải bác sĩ / không đủ điều kiện chuyên môn:
     * giải phóng ghế/phòng và trả về WAITING để hệ thống gọi đúng bác sĩ phù hợp.
     */
    @Transactional
    public int reconcileLegacyCalledTicketsWithoutResources(LocalDate day) {
        if (day == null) {
            return 0;
        }
        int handled = 0;
        List<QueueTicket> calledTickets = tickets.findCalledOnDay(day, QueueType.EXAM);
        for (QueueTicket t : calledTickets) {
            if (t == null || t.getVisit() == null || t.getBranch() == null || t.getBranch().getBranchId() == null) {
                continue;
            }
            Long branchId = t.getBranch().getBranchId();
            Visit v = t.getVisit();
            StaffProfile curDoc = v.getPrimaryDoctor();
            boolean missingResources = v.getRoomId() == null || v.getChairId() == null;
            boolean invalidDoctor = curDoc == null
                    || !isDoctorEligibleToCallToday(branchId, curDoc, day)
                    || !canDoctorServeVisit(branchId, curDoc.getStaffId(), v, day);
            if (!missingResources && !invalidDoctor) {
                continue;
            }
            branches.findByIdForUpdate(branchId).orElse(null);
            QueueTicket lockedTicket = tickets.lockById(t.getTicketId()).orElse(null);
            if (lockedTicket == null || lockedTicket.getStatus() != QueueStatus.CALLED || lockedTicket.getVisit() == null) {
                continue;
            }
            Visit lockedVisit = visits.lockById(lockedTicket.getVisit().getVisitId()).orElse(lockedTicket.getVisit());
            StaffProfile doc = lockedVisit.getPrimaryDoctor();
            boolean eligibleDoc = doc != null
                    && isDoctorEligibleToCallToday(branchId, doc, day)
                    && canDoctorServeVisit(branchId, doc.getStaffId(), lockedVisit, day);
            if (eligibleDoc && allocateChairForCallLocked(branchId, lockedVisit, day)
                    && lockedVisit.getRoomId() != null && lockedVisit.getChairId() != null) {
                handled++;
                continue;
            }
            lockedTicket.setStatus(QueueStatus.WAITING);
            lockedTicket.setCalledAt(null);
            tickets.saveAndFlush(lockedTicket);
            lockedVisit.setChairId(null);
            lockedVisit.setRoomId(null);
            if (!eligibleDoc && !isDoctorRequestedVisit(lockedVisit) && !isHandoverTicket(lockedTicket)) {
                lockedVisit.setPrimaryDoctor(null);
            }
            String note = "[Tạm hoàn gọi số: Chưa đủ phòng/ghế hoặc bác sĩ hợp lệ]";
            if (lockedVisit.getNotes() == null || !lockedVisit.getNotes().contains(note)) {
                lockedVisit.setNotes(lockedVisit.getNotes() == null || lockedVisit.getNotes().isBlank()
                        ? note
                        : lockedVisit.getNotes().trim() + " | " + note);
            }
            visits.saveAndFlush(lockedVisit);
            handled++;
        }
        return handled;
    }

    private boolean isChairFreeForCall(Long branchId, ClinicResource chair, Visit visit, LocalDate today,
                                       LocalDateTime startOfDay, LocalDateTime endOfDay) {
        if (chair == null || chair.getBranch() == null
                || !Objects.equals(chair.getBranch().getBranchId(), branchId)
                || chair.getRoom() == null
                || chair.getRoom().getRoomStatus() != RoomStatus.ACTIVE
                || chair.getChairStatus() != ChairStatus.AVAILABLE) {
            return false;
        }
        if (visits.countOccupiedChairOnDay(chair.getChairId(), visit.getVisitId(), ACTIVE_EXAM_VISIT_STATUSES, startOfDay, endOfDay) > 0) {
            return false;
        }
        return visits.countHoldingChairByTicketsOnDay(branchId, today, ACTIVE_DESK_STATUSES, chair.getChairId(), visit.getVisitId()) == 0;
    }

    private void allocateChairIfConfigured(Long branchId, Visit visit) {
        List<ClinicResource> branchChairs = resources.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                branchId, ClinicResourceType.DENTAL_CHAIR);
        if (branchChairs.isEmpty()) {
            return;
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.plusDays(1).atStartOfDay();

        ClinicResource chosen = pickAvailableChairForToday(branchId, visit, branchChairs, startOfDay, endOfDay, false);
        if (chosen == null) {
            chosen = pickAvailableChairForToday(branchId, visit, branchChairs, startOfDay, endOfDay, true);
        }
        if (chosen == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ghế khám hiện đang có ca khác hoặc chưa sẵn sàng. Vui lòng điều phối lại ghế trống.");
        }
        chosen.setChairStatus(ChairStatus.IN_USE);
        resources.saveAndFlush(chosen);
        visit.setChairId(chosen.getChairId());
        visit.setRoomId(chosen.getRoom().getRoomId());
    }

    private Set<Long> resolveChairsPinnedToOtherDoctors(List<StaffShift> branchShiftsToday, Long doctorId) {
        Set<Long> pinned = new HashSet<>();
        if (branchShiftsToday == null || branchShiftsToday.isEmpty()) {
            return pinned;
        }
        java.time.LocalTime nowTime = java.time.LocalTime.now(clock);
        for (StaffShift shift : branchShiftsToday) {
            if (shift.getChairResourceId() == null || shift.getStaff() == null) {
                continue;
            }
            if (Objects.equals(doctorId, shift.getStaff().getStaffId())) {
                continue;
            }
            if (shift.getStartTime() != null && shift.getEndTime() != null
                    && shift.getStartTime().isBefore(shift.getEndTime())) {
                if (nowTime.isBefore(shift.getStartTime()) || nowTime.isAfter(shift.getEndTime())) {
                    continue;
                }
            }
            pinned.add(shift.getChairResourceId());
        }
        return pinned;
    }

    private ClinicResource pickAvailableChairForToday(Long branchId, Visit visit, List<ClinicResource> branchChairs,
                                                      LocalDateTime startOfDay, LocalDateTime endOfDay,
                                                      boolean reclaimStalePreviousDayInUse) {
        Long visitDocId = visit != null && visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
        Long svcIdForRoom = resolvePrimaryServiceIdForVisit(visit);
        Set<Long> restrictedRoomIds = capabilityService != null
                ? capabilityService.resolveRestrictedRoomIds(branchId, visitDocId, svcIdForRoom)
                : null;
        if (restrictedRoomIds != null && restrictedRoomIds.isEmpty()) {
            return null;
        }
        LocalDate day = startOfDay.toLocalDate();
        List<StaffShift> branchShiftsToday = staffShifts != null
                ? staffShifts.findByBranchAndDateAndStatus(branchId, day, "ACTIVE").stream()
                        .filter(s -> s.getRoomResourceId() != null)
                        .toList()
                : List.of();
        boolean branchUsesShiftRoomAssignments = !branchShiftsToday.isEmpty();
        Set<Long> chairsPinnedToOtherDoctors = resolveChairsPinnedToOtherDoctors(branchShiftsToday, visitDocId);
        StaffShift activeShift = resolveActiveDoctorShift(branchId, visit, day);

        if (branchUsesShiftRoomAssignments) {
            if (activeShift == null) {
                return null;
            }
            if (activeShift.getChairResourceId() != null) {
                ClinicResource preferred = resources.findByResourceIdAndResourceType(
                        activeShift.getChairResourceId(), ClinicResourceType.DENTAL_CHAIR).orElse(null);
                if (isChairUsableForToday(branchId, preferred, visit, startOfDay, endOfDay, reclaimStalePreviousDayInUse)
                        && (restrictedRoomIds == null || (preferred.getRoom() != null && restrictedRoomIds.contains(preferred.getRoom().getRoomId())))) {
                    return preferred;
                }
                return null;
            }
            Long shiftRoomId = activeShift.getRoomResourceId();
            if (shiftRoomId == null || (restrictedRoomIds != null && !restrictedRoomIds.contains(shiftRoomId))) {
                return null;
            }
            if (!reclaimStalePreviousDayInUse && visit.getChairId() != null && !chairsPinnedToOtherDoctors.contains(visit.getChairId())) {
                ClinicResource current = resources.findByResourceIdAndResourceType(visit.getChairId(), ClinicResourceType.DENTAL_CHAIR).orElse(null);
                if (current != null && current.getRoom() != null && Objects.equals(shiftRoomId, current.getRoom().getRoomId())
                        && isChairUsableForToday(branchId, current, visit, startOfDay, endOfDay, false)) {
                    return current;
                }
            }
            for (ClinicResource c : branchChairs) {
                if (c.getRoom() != null && Objects.equals(shiftRoomId, c.getRoom().getRoomId())
                        && !chairsPinnedToOtherDoctors.contains(c.getChairId())
                        && isChairUsableForToday(branchId, c, visit, startOfDay, endOfDay, reclaimStalePreviousDayInUse)) {
                    return c;
                }
            }
            return null;
        }

        if (!reclaimStalePreviousDayInUse && visit.getChairId() != null && !chairsPinnedToOtherDoctors.contains(visit.getChairId())) {
            ClinicResource current = resources.findByResourceIdAndResourceType(visit.getChairId(), ClinicResourceType.DENTAL_CHAIR).orElse(null);
            if (isChairUsableForToday(branchId, current, visit, startOfDay, endOfDay, false)
                    && (restrictedRoomIds == null || (current.getRoom() != null && restrictedRoomIds.contains(current.getRoom().getRoomId())))) {
                return current;
            }
        }
        Long preferredRoomId = visit.getRoomId();
        for (ClinicResource c : branchChairs) {
            if (isChairUsableForToday(branchId, c, visit, startOfDay, endOfDay, reclaimStalePreviousDayInUse)
                    && !chairsPinnedToOtherDoctors.contains(c.getChairId())
                    && (restrictedRoomIds == null || (c.getRoom() != null && restrictedRoomIds.contains(c.getRoom().getRoomId())))
                    && (preferredRoomId == null || (c.getRoom() != null && Objects.equals(preferredRoomId, c.getRoom().getRoomId())))) {
                return c;
            }
        }
        if (preferredRoomId != null) {
            for (ClinicResource c : branchChairs) {
                if (isChairUsableForToday(branchId, c, visit, startOfDay, endOfDay, reclaimStalePreviousDayInUse)
                        && !chairsPinnedToOtherDoctors.contains(c.getChairId())
                        && (restrictedRoomIds == null || (c.getRoom() != null && restrictedRoomIds.contains(c.getRoom().getRoomId())))) {
                    return c;
                }
            }
        }
        return null;
    }

    private StaffShift resolveActiveDoctorShift(Long branchId, Visit visit, LocalDate today) {
        Long doctorId = (visit != null && visit.getPrimaryDoctor() != null)
                ? visit.getPrimaryDoctor().getStaffId()
                : null;
        return resolveActiveDoctorShift(branchId, doctorId, today);
    }

    private StaffShift resolveActiveDoctorShift(Long branchId, Long doctorId, LocalDate today) {
        if (staffShifts == null || doctorId == null) {
            return null;
        }
        List<StaffShift> shiftsToday = staffShifts
                .findByStaffAndDateAndStatus(doctorId, today, "ACTIVE")
                .stream()
                .filter(d -> d.getBranch() != null && Objects.equals(branchId, d.getBranch().getBranchId())
                        && d.getRoomResourceId() != null)
                .toList();
        if (shiftsToday.isEmpty()) {
            return null;
        }
        java.time.LocalTime nowTime = java.time.LocalTime.now(clock);
        for (StaffShift d : shiftsToday) {
            if (d.getStartTime() != null && d.getEndTime() != null
                    && !nowTime.isBefore(d.getStartTime()) && !nowTime.isAfter(d.getEndTime())) {
                return d;
            }
        }
        for (StaffShift d : shiftsToday) {
            if (d.getEndTime() != null && !nowTime.isAfter(d.getEndTime())) {
                return d;
            }
        }
        return null;
    }

    private boolean isChairUsableForToday(Long branchId, ClinicResource chair, Visit visit,
                                          LocalDateTime startOfDay, LocalDateTime endOfDay,
                                          boolean reclaimStalePreviousDayInUse) {
        if (chair == null || chair.getBranch() == null
                || !Objects.equals(chair.getBranch().getBranchId(), branchId)
                || chair.getRoom() == null
                || chair.getRoom().getRoomStatus() != RoomStatus.ACTIVE) {
            return false;
        }
        if (visits.countOccupiedChairOnDay(chair.getChairId(), visit.getVisitId(), ACTIVE_EXAM_VISIT_STATUSES, startOfDay, endOfDay) > 0) {
            return false;
        }
        if (visits.countHoldingChairByTicketsOnDay(branchId, startOfDay.toLocalDate(), ACTIVE_DESK_STATUSES, chair.getChairId(), visit.getVisitId()) > 0) {
            return false;
        }
        if (chair.getChairStatus() == ChairStatus.AVAILABLE) {
            return true;
        }
        return reclaimStalePreviousDayInUse
                && chair.getChairStatus() == ChairStatus.IN_USE
                && visits.countOccupiedChairBefore(chair.getChairId(), visit.getVisitId(), ACTIVE_EXAM_VISIT_STATUSES, startOfDay) > 0;
    }

    private QueueTicket findLatestActiveOrPausedTicket(Long visitId) {
        return tickets.findByVisitVisitIdInAndQueueTypeOrderByTicketIdDesc(List.of(visitId), QueueType.EXAM)
                .stream()
                .filter(t -> t.getStatus() != QueueStatus.DONE && t.getStatus() != QueueStatus.CANCELLED)
                .findFirst()
                .orElse(null);
    }

    private StaffProfile requireActingDoctor(User actor) {
        if (actor == null || actor.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        return staffProfiles.findByUserUserId(actor.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản hiện tại không gắn hồ sơ bác sĩ."));
    }

    private Long resolveDoctorBranchId(User actor, StaffProfile doctor, Long requestedBranchId) {
        List<Long> branchIds = new ArrayList<>(doctor.getActiveBranchIds());
        if (branchIds.isEmpty() && actor != null && actor.getBranch() != null && actor.getBranch().getBranchId() != null) {
            branchIds = List.of(actor.getBranch().getBranchId());
        }
        if (requestedBranchId != null) {
            if (!branchIds.isEmpty() && !branchIds.contains(requestedBranchId) && !users.hasActiveAdminRole(actor.getUserId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bác sĩ không phụ trách chi nhánh này.");
            }
            return requestedBranchId;
        }
        List<QueueTicket> docTicketsToday = tickets.findForDoctorAcrossAllBranchesOnDay(
                LocalDate.now(CLINIC_ZONE), QueueType.EXAM, doctor.getStaffId());
        for (QueueTicket t : docTicketsToday) {
            if (t.getBranch() != null && t.getBranch().getBranchId() != null
                    && t.getStatus() != QueueStatus.CANCELLED && t.getStatus() != QueueStatus.DONE) {
                Long bId = t.getBranch().getBranchId();
                if (branchIds.isEmpty() || branchIds.contains(bId) || users.hasActiveAdminRole(actor.getUserId())) {
                    return bId;
                }
            }
        }
        if (!branchIds.isEmpty()) {
            return branchIds.get(0);
        }
        if (actor.getBranch() != null) {
            return actor.getBranch().getBranchId();
        }
        return branches.findByIsActiveTrueOrderByBranchNameAsc().stream()
                .map(Branch::getBranchId)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Không xác định được chi nhánh làm việc."));
    }

    private List<EmergencyAlertDTO> findActiveEmergencyAlerts(Long branchId, Long doctorId, LocalDate today, List<QueueTicket> doctorTickets) {
        List<QueueTicket> activeEmergencyTickets = doctorTickets.stream()
                .filter(t -> Boolean.TRUE.equals(t.getIsEmergency())
                        && (t.getStatus() == QueueStatus.WAITING || t.getStatus() == QueueStatus.CALLED)
                        && t.getVisit() != null
                        && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus()))
                .toList();
        if (activeEmergencyTickets.isEmpty()) {
            return List.of();
        }

        List<Long> ticketIds = activeEmergencyTickets.stream().map(QueueTicket::getTicketId).toList();
        List<SystemAuditLog> logs = audits.findLatestForEntities("queue_tickets", ticketIds, "QUEUE_EMERGENCY");
        Map<Long, SystemAuditLog> latestLogByTicket = new HashMap<>();
        for (SystemAuditLog logRow : logs) {
            if (logRow.getEntityId() != null) {
                latestLogByTicket.putIfAbsent(logRow.getEntityId(), logRow);
            }
        }

        List<EmergencyAlertDTO> alerts = new ArrayList<>();
        for (QueueTicket et : activeEmergencyTickets) {
            SystemAuditLog auditRow = latestLogByTicket.get(et.getTicketId());
            String reportedBy = auditRow != null && auditRow.getUser() != null
                    ? resolveActorDisplayName(auditRow.getUser())
                    : "Lễ tân / Hệ thống";
            String reportedAt = auditRow != null && auditRow.getCreatedAt() != null
                    ? auditRow.getCreatedAt().format(DATE_TIME_FMT)
                    : (et.getIssuedAt() != null ? et.getIssuedAt().format(TIME_FMT) : "");
            String reason = et.getPriorityReason() != null ? et.getPriorityReason() : et.getVisit().getInitialSymptoms();
            if (auditRow != null && auditRow.getNewValuesJson() != null) {
                try {
                    String rawJson = auditRow.getNewValuesJson().trim();
                    if (rawJson.startsWith("\"") && rawJson.endsWith("\"")) {
                        rawJson = objectMapper.readValue(rawJson, String.class);
                    }
                    Map<String, Object> meta = objectMapper.readValue(rawJson, new TypeReference<>() {});
                    Object rb = meta.get("reportedBy");
                    Object ra = meta.get("reportedAt");
                    Object rs = meta.get("reason");
                    if (rb != null && !rb.toString().isBlank()) reportedBy = rb.toString();
                    if (ra != null && !ra.toString().isBlank()) reportedAt = ra.toString();
                    if (rs != null && !rs.toString().isBlank()) reason = rs.toString();
                } catch (Exception ignored) {
                }
            }
            alerts.add(new EmergencyAlertDTO(
                    et.getTicketId(),
                    et.getVisit().getVisitId(),
                    et.getDisplayNumber(),
                    patientName(et.getVisit()),
                    reason != null ? reason : "Cấp cứu ưu tiên",
                    reportedBy,
                    reportedAt,
                    et.getStatus().name()));
        }
        return alerts;
    }

    private record DeskTarget(StaffProfile doctor, Long branchId) {
    }

    private DeskTarget resolveDeskTargetForActor(User actor, Long requestedBranchId, LocalDate today, boolean strictRequireForAdmin) {
        if (actor == null || actor.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        boolean isAdmin = users.hasActiveAdminRole(actor.getUserId());
        Optional<StaffProfile> ownOpt = staffProfiles.findByUserUserId(actor.getUserId());
        if (ownOpt.isPresent()) {
            StaffProfile own = ownOpt.get();
            Long branchId = resolveDoctorBranchId(actor, own, requestedBranchId);
            if (!isAdmin || !ALLOW_ADMIN_DESK_ACCESS_FOR_TESTING) {
                return new DeskTarget(own, branchId);
            }
            List<QueueTicket> ownTickets = tickets.findForDoctorOnDay(branchId, today, QueueType.EXAM, own.getStaffId());
            boolean ownHasWork = ownTickets.stream().anyMatch(t -> t.getStatus() != QueueStatus.CANCELLED && t.getStatus() != QueueStatus.DONE)
                    || !findActiveExamsForDoctorToday(branchId, own.getStaffId(), today).isEmpty();
            if (ownHasWork) {
                return new DeskTarget(own, branchId);
            }
        }

        if (!isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản hiện tại không gắn hồ sơ bác sĩ.");
        }
        if (!ALLOW_ADMIN_DESK_ACCESS_FOR_TESTING) {
            if (strictRequireForAdmin) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản hiện tại không gắn hồ sơ bác sĩ.");
            }
            return null;
        }
        DeskTarget adminTarget = findAdminTestingDeskTarget(requestedBranchId, today);
        if (adminTarget == null && strictRequireForAdmin && ownOpt.isPresent()) {
            StaffProfile own = ownOpt.get();
            return new DeskTarget(own, resolveDoctorBranchId(actor, own, requestedBranchId));
        }
        return adminTarget;
    }

    // TODO: Xóa helper này (cùng ALLOW_ADMIN_DESK_ACCESS_FOR_TESTING) khi hoàn tất test nhanh bằng Admin
    private DeskTarget findAdminTestingDeskTarget(Long requestedBranchId, LocalDate today) {
        List<Long> candidateBranches = new ArrayList<>();
        if (requestedBranchId != null) {
            candidateBranches.add(requestedBranchId);
        } else {
            for (Branch b : branches.findByIsActiveTrueOrderByBranchNameAsc()) {
                candidateBranches.add(b.getBranchId());
            }
        }

        QueueTicket fallbackCalled = null;
        QueueTicket fallbackInService = null;
        QueueTicket fallbackWaiting = null;
        for (Long bId : candidateBranches) {
            List<QueueTicket> board = tickets.findForBoard(bId, today, QueueType.EXAM);
            for (QueueTicket t : board) {
                if (t.getVisit() == null || t.getVisit().getPrimaryDoctor() == null) {
                    continue;
                }
                if (t.getStatus() == QueueStatus.CALLED && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus())) {
                    fallbackCalled = t;
                    break;
                } else if (fallbackInService == null && t.getStatus() == QueueStatus.IN_SERVICE
                        && (ACTIVE_EXAM_VISIT_STATUSES.contains(t.getVisit().getStatus())
                                || t.getVisit().getStatus() == VisitStatus.WAITING_PARACLINICAL
                                || t.getVisit().getStatus() == VisitStatus.WAITING_RESULT)) {
                    fallbackInService = t;
                } else if (fallbackWaiting == null && t.getStatus() == QueueStatus.WAITING && WAITING_VISIT_STATUSES.contains(t.getVisit().getStatus())) {
                    fallbackWaiting = t;
                }
            }
            if (fallbackCalled != null) {
                break;
            }
        }
        QueueTicket picked = fallbackCalled != null ? fallbackCalled
                : (fallbackInService != null ? fallbackInService : fallbackWaiting);
        if (picked != null) {
            return new DeskTarget(picked.getVisit().getPrimaryDoctor(), picked.getBranch().getBranchId());
        }
        return null;
    }

    private String buildAdminDeskHintBanner(Long branchId, LocalDate today, String currentAccountName) {
        List<QueueTicket> board = new ArrayList<>();
        if (branchId != null) {
            board.addAll(tickets.findForBoard(branchId, today, QueueType.EXAM));
        }
        QueueTicket activeOther = findFirstDeskActiveTicket(board);
        if (activeOther == null) {
            for (Branch b : branches.findByIsActiveTrueOrderByBranchNameAsc()) {
                if (branchId != null && branchId.equals(b.getBranchId())) {
                    continue;
                }
                activeOther = findFirstDeskActiveTicket(tickets.findForBoard(b.getBranchId(), today, QueueType.EXAM));
                if (activeOther != null) {
                    break;
                }
            }
        }
        if (activeOther != null) {
            String docName = activeOther.getVisit().getPrimaryDoctor().getFullName();
            String label = activeOther.getStatus() == QueueStatus.CALLED ? "đang gọi" : "đang khám";
            return "Tài khoản hiện tại (" + currentAccountName + ") chưa phải BS phụ trách – Bàn "
                    + docName + " " + label + " " + activeOther.getDisplayNumber() + " – " + patientName(activeOther.getVisit());
        }
        return "Không có bệnh nhân đang chờ (TK hiện tại: " + currentAccountName + ")";
    }

    private QueueTicket findFirstDeskActiveTicket(List<QueueTicket> board) {
        if (board == null || board.isEmpty()) {
            return null;
        }
        return board.stream()
                .filter(t -> (t.getStatus() == QueueStatus.CALLED || t.getStatus() == QueueStatus.IN_SERVICE)
                        && t.getVisit() != null
                        && t.getVisit().getPrimaryDoctor() != null)
                .findFirst()
                .orElse(null);
    }

    private DeskTicketSummary toDeskSummary(QueueTicket ticket) {
        if (ticket == null || ticket.getVisit() == null) {
            return null;
        }
        Visit v = ticket.getVisit();
        PatientProfile p = v.getPatientProfile();
        return new DeskTicketSummary(
                ticket.getTicketId(),
                v.getVisitId(),
                urlIdCodec.encodeVisit(v.getVisitId()),
                v.getVisitCode(),
                ticket.getDisplayNumber(),
                p != null ? p.getPatientCode() : "",
                p != null ? p.getFullName() : "",
                ticket.getStatus().name(),
                Boolean.TRUE.equals(ticket.getIsEmergency()),
                ticket.getPriorityReason(),
                ticket.getCalledAt() != null ? ticket.getCalledAt().format(TIME_FMT) : null);
    }

    private String resolveActorDisplayName(User actor) {
        if (actor == null) return "Hệ thống";
        if (actor.getUserId() != null) {
            Optional<StaffProfile> sp = staffProfiles.findByUserUserId(actor.getUserId());
            if (sp.isPresent() && sp.get().getFullName() != null && !sp.get().getFullName().isBlank()) {
                return sp.get().getFullName();
            }
        }
        return actor.getUsername() != null ? actor.getUsername() : "Nhân viên #" + actor.getUserId();
    }

    private String patientName(Visit visit) {
        return visit != null && visit.getPatientProfile() != null && visit.getPatientProfile().getFullName() != null
                ? visit.getPatientProfile().getFullName() : "";
    }

    private String trimTo255(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.length() > 255 ? t.substring(0, 255) : t;
    }

    private void saveAudit(User actor, Branch branch, String table, Long entityId, String action,
                           Map<String, Object> oldVals, Map<String, Object> newVals) {
        try {
            SystemAuditLog logRow = new SystemAuditLog();
            logRow.setUser(actor);
            logRow.setBranch(branch);
            logRow.setEntityTable(table);
            logRow.setEntityId(entityId);
            logRow.setAction(action);
            logRow.setOldValuesJson(objectMapper.writeValueAsString(oldVals));
            logRow.setNewValuesJson(objectMapper.writeValueAsString(newVals));
            audits.save(logRow);
        } catch (Exception ex) {
            log.warn("Could not write audit log {} for {} #{}: {}", action, table, entityId, ex.getMessage());
        }
    }

    private void publishEvent(String eventType, Long branchId, Long doctorId, Long visitId, Long appointmentId,
                              String status, String message, LocalDateTime timestamp) {
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new ClinicQueueDomainEvent(
                    eventType, branchId, doctorId, visitId, appointmentId, status, message, timestamp));
        }
    }

    // -------------------------------------------------------------------------
    // Doctor Handover (Chuyển BS qua Hàng đợi & Màn hình TV)
    // -------------------------------------------------------------------------

    private static final java.util.regex.Pattern HANDOVER_LINE_PATTERN = java.util.regex.Pattern.compile(
            "\\[HANDOVER fromId=(\\d+) fromName=\"([^\"]*)\" toId=(\\d+) toName=\"([^\"]*)\" returnToId=([^\\s]+) service=\"([^\"]*)\" at=\"([^\"]*)\"]\\s*(.*)");

    public List<DoctorClinicalCapabilityService.HandoverRecordDTO> parseHandoverRecords(String notes) {
        if (notes == null || notes.isBlank()) {
            return List.of();
        }
        List<DoctorClinicalCapabilityService.HandoverRecordDTO> list = new ArrayList<>();
        String[] lines = notes.split("\\r?\\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (!line.startsWith("[HANDOVER ")) {
                continue;
            }
            java.util.regex.Matcher m = HANDOVER_LINE_PATTERN.matcher(line);
            if (m.matches()) {
                Long fromId = Long.parseLong(m.group(1));
                String fromName = m.group(2);
                Long toId = Long.parseLong(m.group(3));
                String toName = m.group(4);
                Long returnToId = "none".equalsIgnoreCase(m.group(5)) ? null : Long.valueOf(m.group(5));
                String serviceName = m.group(6);
                String ts = m.group(7);
                String note = m.group(8) != null ? m.group(8).trim() : "";
                list.add(new DoctorClinicalCapabilityService.HandoverRecordDTO(
                        fromId, fromName, toId, toName, returnToId, serviceName, ts, note));
            }
        }
        return list;
    }

    @Transactional(readOnly = true)
    public DoctorClinicalCapabilityService.HandoverOptionsDTO getHandoverOptions(User actor, Long visitId, Long serviceId) {
        Visit visit = visits.findWithDetailsById(visitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));
        if (visit.getBranch() == null || visit.getBranch().getBranchId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lượt khám chưa gắn chi nhánh.");
        }
        Long branchId = visit.getBranch().getBranchId();
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        Long currentDoctorId = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
        String currentDoctorName = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getFullName() : "Chưa phân công";
        String currentRoomName = visit.getRoomId() != null
                ? resources.findByResourceIdAndResourceType(visit.getRoomId(), ClinicResourceType.ROOM)
                        .map(ClinicResource::getRoomName).orElse("Phòng #" + visit.getRoomId())
                : null;

        List<DoctorClinicalCapabilityService.HandoverRecordDTO> history = parseHandoverRecords(visit.getNotes());
        Long suggestedReturnId = history.stream()
                .map(DoctorClinicalCapabilityService.HandoverRecordDTO::returnToDoctorId)
                .filter(Objects::nonNull)
                .filter(id -> !Objects.equals(id, currentDoctorId))
                .findFirst()
                .orElse(null);

        Map<Long, StaffProfile> branchDoctors = new LinkedHashMap<>();
        for (StaffProfile sp : staffProfiles.findByStatus(StaffStatus.ACTIVE)) {
            if (sp != null && sp.getStaffId() != null && isActiveDoctorAtBranch(branchId, sp)) {
                branchDoctors.putIfAbsent(sp.getStaffId(), sp);
            }
        }

        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.plusDays(1).atStartOfDay();
        List<QueueTicket> boardTickets = tickets.findForBoard(branchId, today, QueueType.EXAM);
        List<Visit> activeBranchVisits = visits.findRecentVisitsByStatusesAndBranch(
                ACTIVE_EXAM_VISIT_STATUSES.stream().toList(), branchId).stream()
                .filter(av -> av.getCheckInAt() != null
                        && !av.getCheckInAt().isBefore(startOfDay)
                        && av.getCheckInAt().isBefore(endOfDay))
                .toList();

        Map<Long, String> occupiedRoomPatient = new HashMap<>();
        Set<Long> calledChairIds = new HashSet<>();
        for (Visit av : activeBranchVisits) {
            if (av.getVisitId().equals(visitId)) {
                continue;
            }
            if (av.getRoomId() != null) {
                String docSuffix = av.getPrimaryDoctor() != null ? (" — " + av.getPrimaryDoctor().getFullName()) : "";
                occupiedRoomPatient.putIfAbsent(av.getRoomId(), patientName(av) + docSuffix);
            }
        }
        for (QueueTicket qt : boardTickets) {
            if (qt.getVisit() == null || qt.getVisit().getVisitId().equals(visitId)) {
                continue;
            }
            if (ACTIVE_DESK_STATUSES.contains(qt.getStatus()) && qt.getVisit().getRoomId() != null) {
                String docSuffix = qt.getVisit().getPrimaryDoctor() != null ? (" — " + qt.getVisit().getPrimaryDoctor().getFullName()) : "";
                occupiedRoomPatient.putIfAbsent(qt.getVisit().getRoomId(), patientName(qt.getVisit()) + docSuffix);
            }
            if (qt.getStatus() == QueueStatus.CALLED && qt.getVisit().getChairId() != null) {
                calledChairIds.add(qt.getVisit().getChairId());
            }
        }

        List<DoctorClinicalCapabilityService.EligibleDoctorDTO> doctorDTOs = new ArrayList<>();
        Map<Long, Boolean> primaryOrPinnedByDocId = new HashMap<>();
        String suggestedReturnName = null;
        for (StaffProfile doc : branchDoctors.values()) {
            if (Objects.equals(doc.getStaffId(), currentDoctorId)) {
                continue;
            }
            if (!isDoctorEligibleToCallToday(branchId, doc, today)) {
                continue;
            }
            StaffShift docShift = resolveActiveDoctorShift(branchId, doc.getStaffId(), today);
            boolean isPrimaryOrPinned = docShift != null && docShift.getChairResourceId() != null;
            primaryOrPinnedByDocId.put(doc.getStaffId(), isPrimaryOrPinned);
            boolean eligibleForService = capabilityService == null
                    || serviceId == null
                    || capabilityService.checkDoctorServicePermission(branchId, doc.getStaffId(), serviceId).allowed();

            String busyPatient = null;
            int waitCount = 0;
            for (Visit av : activeBranchVisits) {
                if (av.getPrimaryDoctor() != null && Objects.equals(av.getPrimaryDoctor().getStaffId(), doc.getStaffId())) {
                    busyPatient = patientName(av);
                    break;
                }
            }
            for (QueueTicket qt : boardTickets) {
                if (qt.getVisit() == null || qt.getVisit().getPrimaryDoctor() == null
                        || !Objects.equals(qt.getVisit().getPrimaryDoctor().getStaffId(), doc.getStaffId())) {
                    continue;
                }
                if (ACTIVE_DESK_STATUSES.contains(qt.getStatus()) && busyPatient == null) {
                    busyPatient = patientName(qt.getVisit());
                } else if (qt.getStatus() == QueueStatus.WAITING && WAITING_VISIT_STATUSES.contains(qt.getVisit().getStatus())) {
                    waitCount++;
                }
            }

            List<Long> assignedRoomIds = new ArrayList<>();
            List<String> assignedRoomNames = new ArrayList<>();
            if (docShift != null && docShift.getRoomResourceId() != null) {
                resources.findByResourceIdAndResourceType(docShift.getRoomResourceId(), ClinicResourceType.ROOM)
                        .filter(rm -> rm.getRoomStatus() == RoomStatus.ACTIVE)
                        .ifPresent(rm -> {
                            assignedRoomIds.add(rm.getRoomId());
                            assignedRoomNames.add(rm.getRoomName());
                        });
            }

            boolean isSugReturn = Objects.equals(doc.getStaffId(), suggestedReturnId);
            if (isSugReturn) {
                suggestedReturnName = doc.getFullName();
            }
            String reason = !eligibleForService
                    ? "Chưa được phân quyền chuyên môn dịch vụ này"
                    : (busyPatient != null ? "Đang khám: " + busyPatient : "Sẵn sàng tiếp nhận");

            doctorDTOs.add(new DoctorClinicalCapabilityService.EligibleDoctorDTO(
                    doc.getStaffId(),
                    doc.getStaffCode(),
                    doc.getFullName(),
                    doc.getSpecialty(),
                    doc.getPositionTitle(),
                    eligibleForService,
                    busyPatient != null,
                    busyPatient,
                    waitCount,
                    assignedRoomIds,
                    assignedRoomNames,
                    isSugReturn,
                    reason
            ));
        }

        doctorDTOs.sort(Comparator
                .comparing((DoctorClinicalCapabilityService.EligibleDoctorDTO d) -> !d.suggestedReturn())
                .thenComparing(d -> !d.eligibleForService())
                .thenComparing(DoctorClinicalCapabilityService.EligibleDoctorDTO::busy)
                .thenComparing(d -> !Boolean.TRUE.equals(primaryOrPinnedByDocId.get(d.staffId())))
                .thenComparingInt(DoctorClinicalCapabilityService.EligibleDoctorDTO::waitingCount)
                .thenComparing(d -> d.fullName() != null ? d.fullName() : ""));

        Set<Long> serviceAllowedRooms = (capabilityService != null && serviceId != null)
                ? capabilityService.resolveRestrictedRoomIds(branchId, null, serviceId)
                : null;
        List<DoctorClinicalCapabilityService.RoomOccupancyDTO> roomDTOs = new ArrayList<>();
        for (ClinicResource room : resources.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                branchId, ClinicResourceType.ROOM, RoomStatus.ACTIVE.name())) {
            List<ClinicResource> roomChairs = resources.findByParentResourceResourceIdAndResourceTypeOrderByResourceCodeAsc(
                    room.getRoomId(), ClinicResourceType.DENTAL_CHAIR);
            int totalChairs = roomChairs.size();
            int freeChairs = 0;
            for (ClinicResource c : roomChairs) {
                if (c.getChairStatus() == ChairStatus.AVAILABLE && !calledChairIds.contains(c.getChairId())) {
                    freeChairs++;
                }
            }
            String occBy = occupiedRoomPatient.get(room.getRoomId());
            boolean occupied = occBy != null || (totalChairs > 0 && freeChairs == 0);
            boolean matchesService = serviceAllowedRooms == null || serviceAllowedRooms.contains(room.getRoomId());
            String floor = room.getFloorLabel() != null && !room.getFloorLabel().isBlank()
                    ? room.getFloorLabel()
                    : ("Tầng " + (room.getFloorOrder() != null ? room.getFloorOrder() : 1));
            roomDTOs.add(new DoctorClinicalCapabilityService.RoomOccupancyDTO(
                    room.getRoomId(),
                    room.getRoomCode(),
                    room.getRoomName(),
                    capabilityService != null ? capabilityService.roomTypeLabel(room.getRoomType()) : room.getRoomType().name(),
                    floor,
                    occupied,
                    occBy,
                    freeChairs,
                    totalChairs,
                    false,
                    matchesService
            ));
        }

        return new DoctorClinicalCapabilityService.HandoverOptionsDTO(
                visit.getVisitId(),
                visit.getVisitCode(),
                currentDoctorId,
                currentDoctorName,
                visit.getRoomId(),
                currentRoomName,
                serviceId,
                null,
                suggestedReturnId,
                suggestedReturnName,
                doctorDTOs,
                roomDTOs,
                history
        );
    }

    @Transactional
    public DoctorClinicalCapabilityService.HandoverResultDTO handoverVisitToDoctor(
            User actor,
            Long visitId,
            Long targetDoctorId,
            Long targetRoomId,
            Long serviceId,
            String serviceName,
            String handoverNote,
            boolean returnToSenderAfterComplete) {
        if (visitId == null || targetDoctorId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn bác sĩ tiếp nhận.");
        }
        String cleanNote = handoverNote != null ? handoverNote.trim().replaceAll("\\s+", " ") : "";
        if (cleanNote.length() > 300) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ghi chú bàn giao không được vượt quá 300 ký tự.");
        }

        Visit snapshot = visits.findById(visitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));
        if (snapshot.getBranch() == null || snapshot.getBranch().getBranchId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lượt khám chưa gắn chi nhánh.");
        }
        Long branchId = snapshot.getBranch().getBranchId();
        Branch branch = branches.findByIdForUpdate(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        Visit visit = visits.lockById(visitId).orElse(snapshot);

        if (visit.getStatus() == VisitStatus.WAITING_PAYMENT
                || visit.getStatus() == VisitStatus.COMPLETED
                || visit.getStatus() == VisitStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lượt khám đã đóng hoặc chờ thanh toán, không thể chuyển bác sĩ.");
        }
        if (visit.getStatus() == VisitStatus.WAITING_PARACLINICAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ca khám đang chờ thực hiện cận lâm sàng tại phòng khám, không thể chuyển bác sĩ.");
        }

        LocalDate today = LocalDate.now(CLINIC_ZONE);
        StaffProfile outgoingDoctor = visit.getPrimaryDoctor();
        if (outgoingDoctor != null && Objects.equals(outgoingDoctor.getStaffId(), targetDoctorId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bệnh nhân hiện đang thuộc phụ trách của bác sĩ này.");
        }

        StaffProfile targetDoctor = staffProfiles.findById(targetDoctorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bác sĩ tiếp nhận."));
        if (!isDoctorEligibleToCallToday(branchId, targetDoctor, today)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Bác sĩ " + targetDoctor.getFullName() + " hiện không hoạt động hoặc không có lịch trực hôm nay.");
        }
        if (serviceId != null && capabilityService != null) {
            var capCheck = capabilityService.checkDoctorServicePermission(branchId, targetDoctorId, serviceId);
            if (!capCheck.allowed()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Bác sĩ " + targetDoctor.getFullName() + " chưa có quyền chuyên môn cho dịch vụ đã chọn.");
            }
        }

        ClinicResource targetRoom = null;
        if (targetRoomId != null) {
            targetRoom = resources.findByResourceIdAndResourceType(targetRoomId, ClinicResourceType.ROOM)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phòng đã chọn."));
            if (targetRoom.getBranch() == null || !Objects.equals(targetRoom.getBranch().getBranchId(), branchId)
                    || targetRoom.getRoomStatus() != RoomStatus.ACTIVE) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Phòng được chọn không hợp lệ hoặc ngừng hoạt động.");
            }
            if (capabilityService != null) {
                var roomCap = capabilityService.checkDoctorAndRoomCapability(branchId, targetDoctorId, targetRoomId, serviceId);
                if (!roomCap.allowed()) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, roomCap.message());
                }
            }
        }

        // 1. Giải phóng ghế cũ đang giữ bởi bác sĩ A
        Long oldChairId = visit.getChairId();
        if (oldChairId != null) {
            resources.findByIdInAndTypeForUpdateOrderByResourceIdAsc(List.of(oldChairId), ClinicResourceType.DENTAL_CHAIR)
                    .stream().findFirst().ifPresent(oldChair -> {
                if (oldChair.getChairStatus() == ChairStatus.IN_USE) {
                    oldChair.setChairStatus(ChairStatus.AVAILABLE);
                    resources.saveAndFlush(oldChair);
                }
            });
        }

        Long fromId = outgoingDoctor != null ? outgoingDoctor.getStaffId() : 0L;
        String fromName = outgoingDoctor != null ? outgoingDoctor.getFullName() : resolveActorDisplayName(actor);
        String toName = targetDoctor.getFullName();
        Long returnToId = returnToSenderAfterComplete && outgoingDoctor != null ? outgoingDoctor.getStaffId() : null;
        String safeService = serviceName != null ? serviceName.replace("\"", "'").trim() : "";
        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        String ts = now.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"));

        String handoverLine = String.format(
                "[HANDOVER fromId=%d fromName=\"%s\" toId=%d toName=\"%s\" returnToId=%s service=\"%s\" at=\"%s\"] %s",
                fromId,
                fromName.replace("\"", "'"),
                targetDoctorId,
                toName.replace("\"", "'"),
                returnToId != null ? String.valueOf(returnToId) : "none",
                safeService,
                ts,
                cleanNote);

        visit.setChairId(null);
        visit.setRoomId(targetRoom != null ? targetRoom.getRoomId() : null);
        visit.setPrimaryDoctor(targetDoctor);
        boolean keepWaitingResult = visit.getStatus() == VisitStatus.WAITING_RESULT;
        visit.setStatus(keepWaitingResult ? VisitStatus.WAITING_RESULT : VisitStatus.WAITING);
        String existingNotes = visit.getNotes() != null ? visit.getNotes().trim() : "";
        visit.setNotes(existingNotes.isEmpty() ? handoverLine : existingNotes + "\n" + handoverLine);
        visits.saveAndFlush(visit);

        examinations.syncDoctorOnQueueTransfer(visitId, targetDoctor);

        // 2. Đẩy vé vào hàng đợi ưu tiên của đích danh BS B (giữ nguyên ticketNumber & isPriority để tránh đụng unique key)
        QueueTicket ticket = findLatestActiveOrPausedTicket(visitId);
        if (ticket != null && !today.equals(ticket.getQueueDate())) {
            ticket.setStatus(QueueStatus.CANCELLED);
            tickets.saveAndFlush(ticket);
            ticket = null;
        }
        if (ticket == null) {
            int nextNumber = tickets.maxTicketNumber(branchId, today, QueueType.EXAM, false) + 1;
            ticket = new QueueTicket();
            ticket.setBranch(branch);
            ticket.setVisit(visit);
            ticket.setQueueType(QueueType.EXAM);
            ticket.setQueueDate(today);
            ticket.setTicketNumber(nextNumber);
            ticket.setDisplayNumber(String.format("%02d", nextNumber));
            ticket.setIsPriority(false);
            boolean isEmerg = Boolean.TRUE.equals(visit.getIsEmergency()) || visit.getVisitType() == VisitType.EMERGENCY;
            ticket.setIsEmergency(isEmerg);
            ticket.setIssuedAt(now);
            ticket.setStatus(QueueStatus.WAITING);
        } else {
            ticket = tickets.lockById(ticket.getTicketId()).orElse(ticket);
        }
        ticket.setStatus(QueueStatus.WAITING);
        ticket.setCalledAt(null);
        ticket.setPauseReason(null);
        ticket.setResumedAt(now);
        ticket.setPriorityScore(85);
        String reasonSummary = "HANDOVER: BS " + fromName + " chuyển → BS " + toName
                + (safeService.isEmpty() ? "" : " (" + safeService + ")");
        ticket.setPriorityReason(trimTo255(reasonSummary));
        tickets.saveAndFlush(ticket);

        saveAudit(actor, branch, "visits", visitId, "VISIT_DOCTOR_HANDOVER",
                Map.of("doctorId", fromId, "doctorName", fromName),
                Map.of("doctorId", targetDoctorId, "doctorName", toName,
                        "roomId", targetRoom != null ? targetRoom.getRoomId() : 0L,
                        "note", cleanNote, "returnToId", returnToId != null ? returnToId : 0L));

        publishEvent("QUEUE_HANDOVER", branchId, targetDoctorId, visitId, visit.getAppointmentId(),
                "WAITING",
                "BS " + fromName + " chuyển bệnh nhân " + patientName(visit) + " sang BS " + toName,
                now);

        if (doctorNotificationService != null && targetDoctor.getUser() != null && targetDoctor.getUser().getUserId() != null) {
            String notifTitle = "Nhận ca chuyển BS: " + patientName(visit);
            String notifMsg = "BS " + fromName + " chuyển lượt khám " + visit.getVisitCode()
                    + (safeService.isEmpty() ? "" : (" (Dịch vụ: " + safeService + ")"))
                    + (cleanNote.isEmpty() ? "" : (" · Lời dặn: " + cleanNote));
            doctorNotificationService.notifyDoctor(
                    targetDoctor.getUser().getUserId(),
                    branchId,
                    com.cvdcms.entity.enums.NotificationType.SYSTEM,
                    notifTitle,
                    notifMsg,
                    "HIGH",
                    "/doctor/daily-visits"
            );
        }

        // 3. Tự động gọi lượt tiếp theo cho cả BS A (nếu đang trống) và BS B (nếu B rảnh)
        Optional<QueueTicket> nextForOutgoing = outgoingDoctor != null
                ? autoCallNextForDoctorIfIdleLocked(branchId, outgoingDoctor.getStaffId(), actor, today)
                : Optional.empty();
        Optional<QueueTicket> calledForTarget = autoCallNextForDoctorIfIdleLocked(branchId, targetDoctorId, actor, today);

        StringBuilder msg = new StringBuilder("Đã chuyển bệnh nhân sang hàng đợi của BS ").append(toName);
        if (calledForTarget.isPresent() && calledForTarget.get().getVisit() != null
                && Objects.equals(calledForTarget.get().getVisit().getVisitId(), visitId)) {
            msg.append(" (Bác sĩ đang trống bàn, hệ thống đã tự gọi vào phòng ngay)");
        } else {
            msg.append(" (đang xếp ưu tiên trên hàng đợi & hiển thị trên TV)");
        }
        if (nextForOutgoing.isPresent()) {
            msg.append(". Bàn của bạn đã tự động gọi lượt tiếp theo: ").append(nextForOutgoing.get().getDisplayNumber());
        }

        return new DoctorClinicalCapabilityService.HandoverResultDTO(
                true,
                visitId,
                targetDoctorId,
                toName,
                targetRoom != null ? targetRoom.getRoomId() : null,
                targetRoom != null ? targetRoom.getRoomName() : null,
                calledForTarget.isPresent() && calledForTarget.get().getVisit() != null
                        && Objects.equals(calledForTarget.get().getVisit().getVisitId(), visitId),
                nextForOutgoing.map(QueueTicket::getDisplayNumber).orElse(null),
                msg.toString()
        );
    }

    // -------------------------------------------------------------------------
    // Public DTOs / Results
    // -------------------------------------------------------------------------

    public record DeskTicketSummary(
            Long ticketId,
            Long visitId,
            String visitToken,
            String visitCode,
            String displayNumber,
            String patientCode,
            String patientName,
            String queueStatus,
            boolean emergency,
            String priorityReason,
            String calledAt) {
    }

    public record EmergencyAlertDTO(
            Long ticketId,
            Long visitId,
            String displayNumber,
            String patientName,
            String reason,
            String reportedBy,
            String reportedAt,
            String queueStatus) {
    }

    public record DoctorDeskStatusDTO(
            Long doctorId,
            String doctorName,
            Long branchId,
            DeskTicketSummary inServiceVisit,
            DeskTicketSummary calledVisit,
            int waitingCount,
            boolean canEnterExam,
            boolean canMarkAbsent,
            String bannerText,
            List<EmergencyAlertDTO> emergencyAlerts) {
    }

    public record EnterExamResult(Visit visit, QueueTicket ticket, String visitToken, boolean reopenedActiveSession) {
    }

    @org.springframework.transaction.event.TransactionalEventListener(
            phase = org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true)
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void onDoctorScheduleChanged(ClinicQueueDomainEvent event) {
        if (event == null || !"DOCTOR_SCHEDULE_CHANGED".equals(event.eventType())
                || !"LEAVE_APPROVED".equals(event.status())
                || event.doctorId() == null) {
            return;
        }
        reconcileQueueForDoctorLeave(event.branchId(), event.doctorId(), LocalDate.now(clock));
    }

    @Transactional
    public int reconcileQueueForDoctorLeave(Long branchId, Long doctorId, LocalDate today) {
        if (doctorId == null || today == null) {
            return 0;
        }
        StaffProfile doctor = staffProfiles.findById(doctorId).orElse(null);
        Set<Long> targetBranchIds = new LinkedHashSet<>();
        if (branchId != null) {
            targetBranchIds.add(branchId);
        } else {
            for (QueueTicket t : tickets.findForDoctorAcrossAllBranchesOnDay(today, QueueType.EXAM, doctorId)) {
                if (t.getBranch() != null && t.getBranch().getBranchId() != null) {
                    targetBranchIds.add(t.getBranch().getBranchId());
                }
            }
        }
        int reconciled = 0;
        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.plusDays(1).atStartOfDay();
        for (Long bId : targetBranchIds) {
            branches.findByIdForUpdate(bId);
            if (isDoctorEligibleToCallToday(bId, doctor, today)) {
                continue;
            }
            List<QueueTicket> docTickets = tickets.findForDoctorOnDay(bId, today, QueueType.EXAM, doctorId);
            boolean releasedToGeneralQueue = false;
            for (QueueTicket t : docTickets) {
                if (t == null || t.getTicketId() == null) {
                    continue;
                }
                QueueTicket lockedTicket = tickets.lockById(t.getTicketId()).orElse(null);
                if (lockedTicket == null || lockedTicket.getVisit() == null) {
                    continue;
                }
                if (lockedTicket.getStatus() != QueueStatus.CALLED
                        && lockedTicket.getStatus() != QueueStatus.WAITING) {
                    continue;
                }
                Visit lockedVisit = visits.lockById(lockedTicket.getVisit().getVisitId()).orElse(lockedTicket.getVisit());
                if (ACTIVE_EXAM_VISIT_STATUSES.contains(lockedVisit.getStatus())) {
                    continue;
                }
                boolean pinned = isHandoverTicket(lockedTicket) || isDoctorRequestedVisit(lockedVisit);
                if (lockedTicket.getStatus() == QueueStatus.CALLED) {
                    Long heldChairId = lockedVisit.getChairId();
                    lockedVisit.setChairId(null);
                    lockedVisit.setRoomId(null);
                    lockedTicket.setStatus(QueueStatus.WAITING);
                    lockedTicket.setCalledAt(null);
                    if (heldChairId != null) {
                        ClinicResource ch = resources.findByIdInAndTypeForUpdateOrderByResourceIdAsc(
                                List.of(heldChairId), ClinicResourceType.DENTAL_CHAIR).stream().findFirst().orElse(null);
                        if (ch != null && ch.getChairStatus() == ChairStatus.IN_USE
                                && visits.countOccupiedChairOnDay(heldChairId, lockedVisit.getVisitId(),
                                        ACTIVE_EXAM_VISIT_STATUSES, startOfDay, endOfDay) == 0) {
                            ch.setChairStatus(ChairStatus.AVAILABLE);
                            resources.saveAndFlush(ch);
                        }
                    }
                    if (pinned) {
                        lockedTicket.setPauseReason("Bác sĩ nghỉ phép - cần lễ tân phân bổ lại");
                    } else {
                        lockedVisit.setPrimaryDoctor(null);
                        lockedTicket.setPauseReason(null);
                        releasedToGeneralQueue = true;
                    }
                    visits.saveAndFlush(lockedVisit);
                    tickets.saveAndFlush(lockedTicket);
                    reconciled++;
                } else if (lockedTicket.getStatus() == QueueStatus.WAITING) {
                    if (pinned) {
                        lockedTicket.setPauseReason("Bác sĩ nghỉ phép - cần lễ tân phân bổ lại");
                        tickets.saveAndFlush(lockedTicket);
                    } else {
                        lockedVisit.setPrimaryDoctor(null);
                        visits.saveAndFlush(lockedVisit);
                        releasedToGeneralQueue = true;
                    }
                    reconciled++;
                }
            }
            if (releasedToGeneralQueue) {
                autoCallNextForAnyIdleDoctorLocked(bId, null, today);
            }
        }
        return reconciled;
    }

    private boolean isDoctorRequestedVisit(Visit visit) {
        if (visit == null || visit.getAppointmentId() == null || appointmentRepository == null) {
            return false;
        }
        return appointmentRepository.findById(visit.getAppointmentId())
                .map(a -> Boolean.TRUE.equals(a.getIsDoctorRequested()))
                .orElse(false);
    }

    public record AbsentResult(QueueTicket absentTicket, QueueTicket nextCalledTicket) {
    }
}
