package com.cvdcms.service;

import com.cvdcms.repository.DispatchTicketRepository;
import com.cvdcms.repository.ReceptionAuditRepository;
import com.cvdcms.repository.ReceptionCheckInAppointmentRepository;
import com.cvdcms.repository.ReceptionProfileRepository;
import com.cvdcms.repository.ReceptionVisitRepository;
import com.cvdcms.security.ReceptionAccess;
import com.cvdcms.util.ReceptionTransitionPolicy;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.util.PatientSearchPolicy;
import com.cvdcms.repository.AppointmentBookingLockRepository;
import com.cvdcms.repository.AppointmentLockSnapshot;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.SystemAuditLogRepository;
import com.cvdcms.service.AppointmentLifecycleService;
import com.cvdcms.service.AppointmentPolicyService;
import com.cvdcms.service.ClinicalExaminationBootstrapService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ReceptionService {
    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final ReceptionAccess access;
    private final ReceptionProfileRepository profiles;
    private final ReceptionCheckInAppointmentRepository appointments;
    private final ReceptionVisitRepository visits;
    private final ReceptionAuditRepository audits;
    private final BranchRepository branches;
    private final ObjectMapper mapper;
    private final AppointmentBookingLockRepository lockedBranches;
    private final AppointmentLifecycleService lifecycle;
    private final SystemAuditLogRepository histories;
    private final AppointmentPolicyService policyService;
    private final ClinicalExaminationBootstrapService examinations;
    @Autowired(required = false)
    private DispatchTicketRepository tickets;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.StaffShiftRepository staffShifts;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.LeaveRequestRepository leaveRequests;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.ClinicResourceRepository clinicResources;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.ClinicQueueCoordinatorService queueCoordinator;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.DoctorClinicalCapabilityService capabilityService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private StaffProfileRepository staffProfiles;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private OverdueVisitCleanupService overdueVisitCleanupService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.SystemNotificationRepository notificationRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Clock clock = Clock.system(CLINIC_ZONE);

    @org.springframework.beans.factory.annotation.Value("${reception.early-checkin-buffer-minutes:30}")
    private int earlyCheckInBufferMinutes = 30;

    public void setEarlyCheckInBufferMinutes(int minutes) {
        this.earlyCheckInBufferMinutes = Math.max(0, minutes);
    }

    private void ensureWithinOperatingHours(Branch branch, LocalTime nowTime, boolean emergency, String closedMessage) {
        if (emergency || branch == null || nowTime == null) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        if (!branch.isWorkingOn(today)) {
            throw error(HttpStatus.CONFLICT,
                    "Cơ sở " + branch.getBranchName()
                            + " không mở cửa tiếp nhận khám vào hôm nay. Chỉ ca Cấp cứu mới được tiếp nhận vào ngày nghỉ.");
        }
        if (branch.getOpeningTime() != null) {
            int buffer = Math.max(0, earlyCheckInBufferMinutes);
            LocalTime earliest = branch.getOpeningTime().toSecondOfDay() >= buffer * 60L
                    ? branch.getOpeningTime().minusMinutes(buffer)
                    : LocalTime.MIN;
            if (nowTime.isBefore(earliest)) {
                throw error(HttpStatus.CONFLICT,
                        "Chưa đến giờ tiếp nhận khám (tiếp nhận từ " + earliest
                                + ", giờ mở cửa " + branch.getOpeningTime()
                                + "). Chỉ ca Cấp cứu mới được tiếp nhận ngoài khung giờ này.");
            }
        }
        if (branch.getClosingTime() != null && !nowTime.isBefore(branch.getClosingTime())) {
            throw error(HttpStatus.CONFLICT, closedMessage);
        }
    }

    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    @Autowired
    public ReceptionService(ReceptionAccess access, ReceptionProfileRepository profiles,
                            ReceptionCheckInAppointmentRepository appointments,
                            ReceptionVisitRepository visits,
                            ReceptionAuditRepository audits, BranchRepository branches,
                            ObjectMapper mapper, AppointmentBookingLockRepository lockedBranches,
                            AppointmentLifecycleService lifecycle, SystemAuditLogRepository histories,
                            AppointmentPolicyService policyService,
                            ClinicalExaminationBootstrapService examinations) {
        this.access = access;
        this.profiles = profiles;
        this.appointments = appointments;
        this.visits = visits;
        this.audits = audits;
        this.branches = branches;
        this.mapper = mapper;
        this.lockedBranches = lockedBranches;
        this.lifecycle = lifecycle;
        this.histories = histories;
        this.policyService = policyService;
        this.examinations = examinations;
    }

    public ReceptionService(ReceptionAccess access, ReceptionProfileRepository profiles,
                            ReceptionCheckInAppointmentRepository appointments,
                            ReceptionVisitRepository visits,
                            ReceptionAuditRepository audits, BranchRepository branches,
                            ObjectMapper mapper, AppointmentBookingLockRepository lockedBranches,
                            AppointmentLifecycleService lifecycle, SystemAuditLogRepository histories) {
        this(access, profiles, appointments, visits, audits, branches, mapper,
                lockedBranches, lifecycle, histories, null, null);
    }

    public void setTickets(DispatchTicketRepository tickets) {
        this.tickets = tickets;
    }

    public VisitResult checkInAppointment(HttpSession session, Long appointmentId, String symptoms, String requestKey) {
        return checkInAppointment(session, appointmentId, symptoms, requestKey, false, false);
    }

    public VisitResult checkInAppointment(HttpSession session, Long appointmentId, String symptoms, String requestKey,
                                         boolean priority, boolean emergency) {
        requireKey(requestKey);
        LockedCheckInContext ctx = lockAppointmentForCheckIn(session, appointmentId);
        Branch branch = ctx.branch();
        PatientProfile patient = ctx.patient();
        Appointment appointment = ctx.appointment();

        Visit existing = visits.findByAppointmentId(appointmentId).orElse(null);
        if (existing != null && existing.getStatus() != VisitStatus.CANCELLED) return result(existing);

        var prior = visits.findByCheckinKeyToken(requestKey);
        if (prior.isPresent()) {
            Visit priorVisit = prior.get();
            if (priorVisit != null && appointmentId.equals(priorVisit.getAppointmentId())
                    && priorVisit.getStatus() != VisitStatus.CANCELLED) {
                return result(priorVisit);
            }
            throw error(HttpStatus.CONFLICT, "Mã yêu cầu check-in đã dùng cho lượt khám khác.");
        }

        verifyPostLockCheckInState(ctx);

        if (!appointment.getAppointmentDate().equals(today())) {
            throw error(HttpStatus.CONFLICT, "Chỉ check-in lịch hẹn trong ngày tại chi nhánh đã đặt. Hãy đổi lịch trước.");
        }

        LocalDateTime nowDateTime = LocalDateTime.now(clock);
        LocalTime nowTime = nowDateTime.toLocalTime();
        ensureWithinOperatingHours(branch, nowTime, false,
                "Phòng khám đã đóng cửa trong ngày hôm nay, không thể tiếp nhận khám.");
        if (policyService != null && policyService.sessionEnded(branch, appointment.getAppointmentDate(),
                appointment.getPreferredSession(), nowDateTime)) {
            throw error(HttpStatus.CONFLICT, "Ca khám đã kết thúc trong ngày hôm nay, không thể tiếp nhận khám.");
        }

        // Enforce state transition rules (strictly rejects direct PENDING -> CHECKED_IN)
        ReceptionTransitionPolicy.appointment(appointment.getStatus(), AppointmentStatus.CHECKED_IN);
        boolean bookedAndOnTime = evaluateGracePeriodAndRejectExpired(appointment, nowDateTime);
        String resolvedSymptoms = symptoms(symptoms, appointment.getInitialSymptoms());
        if (emergency && resolvedSymptoms.length() < 10) {
            throw error(HttpStatus.BAD_REQUEST, "Ca cấp cứu cần ghi rõ triệu chứng hoặc lý do ưu tiên (ít nhất 10 ký tự).");
        }
        String before = appointment.getStatus().name();
        String oldSnapshot = snapshot(appointment);
        lifecycle.transition(appointment, AppointmentStatus.CHECKED_IN, AppointmentLifecycleAction.CHECK_IN);

        rejectActiveVisit(patient);

        Visit visit = newVisit(patient, branch, emergency ? VisitType.EMERGENCY : VisitType.APPOINTMENT, appointmentId,
                resolvedSymptoms, nowDateTime, emergency, bookedAndOnTime);
        if (appointment.getAssignedRoom() != null) {
            visit.setRoomId(appointment.getAssignedRoom().getRoomId());
        }
        if (appointment.getAssignedChair() != null) {
            visit.setChairId(appointment.getAssignedChair().getChairId());
        }
        if (priority || emergency) {
            visit.setNotes(visit.getNotes() == null ? "[ƯU TIÊN]" : "[ƯU TIÊN] · " + visit.getNotes());
        }
        visits.saveAndFlush(visit);
        assignDoctorOnAppointmentCheckIn(branch, visit, appointment, nowDateTime);
        storeKey(requestKey, visit);

        appointments.save(appointment);

        Long actorId = access.require(session).user().getUserId();
        if (queueCoordinator != null) {
            queueCoordinator.issueTicketForVisitIfEligible(visit.getVisitId(), actorId);
        }
        boolean arrivedEarly = appointment.getExpectedTime() != null
                && nowDateTime.isBefore(LocalDateTime.of(appointment.getAppointmentDate(), appointment.getExpectedTime())
                        .minusMinutes(com.cvdcms.service.AppointmentSlotService.GRACE_PERIOD_MINUTES));
        String checkInReason = bookedAndOnTime
                ? "Check-in đúng giờ tại quầy tiếp đón"
                : arrivedEarly
                    ? "Check-in sớm hơn 15 phút trước giờ hẹn (chưa thuộc nhóm ưu tiên đúng giờ)"
                    : "Check-in tại quầy tiếp đón (trễ grace period / không giờ hẹn cố định)";
        recordHistory(appointment, actorId, "CHECK_IN", oldSnapshot, snapshot(appointment), checkInReason);

        audit(session, branch, emergency ? "CHECK_IN_EMERGENCY_APPOINTMENT" : "CHECK_IN_APPOINTMENT", visit,
                Map.of("appointmentId", appointmentId, "profileId", patient.getProfileId(),
                        "appointmentStatusBefore", before, "visitStatus", "WAITING",
                        "isBookedAndOnTime", bookedAndOnTime, "emergency", emergency));
        publishQueueEvent("APPOINTMENT_CHECKED_IN", branch.getBranchId(),
                visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null,
                visit.getVisitId(), appointmentId, visit.getStatus().name(),
                "Check-in lịch hẹn #" + appointment.getAppointmentCode(), nowDateTime);
        notifyCheckInSuccess(visit, appointment);
        return result(visit);
    }

    public VisitResult confirmAndCheckIn(HttpSession session, Long appointmentId, String symptoms, String requestKey) {
        return confirmAndCheckIn(session, appointmentId, symptoms, requestKey, false, false);
    }

    public VisitResult confirmAndCheckIn(HttpSession session, Long appointmentId, String symptoms, String requestKey,
                                        boolean priority, boolean emergency) {
        requireKey(requestKey);
        LockedCheckInContext ctx = lockAppointmentForCheckIn(session, appointmentId);
        Branch branch = ctx.branch();
        PatientProfile patient = ctx.patient();
        Appointment appointment = ctx.appointment();

        Visit existing = visits.findByAppointmentId(appointmentId).orElse(null);
        if (existing != null && existing.getStatus() != VisitStatus.CANCELLED) return result(existing);

        Visit priorVisit = visits.findByCheckinKeyToken(requestKey).orElse(null);
        if (priorVisit != null) {
            if (appointmentId.equals(priorVisit.getAppointmentId()) && priorVisit.getStatus() != VisitStatus.CANCELLED) {
                return result(priorVisit);
            }
            throw error(HttpStatus.CONFLICT, "Mã yêu cầu check-in đã dùng cho lượt khám khác.");
        }

        verifyPostLockCheckInState(ctx);

        if (!appointment.getAppointmentDate().equals(today())) {
            throw error(HttpStatus.CONFLICT, "Chỉ check-in lịch hẹn trong ngày tại chi nhánh đã đặt. Hãy đổi lịch trước.");
        }

        LocalDateTime nowDateTime = LocalDateTime.now(clock);
        LocalTime nowTime = nowDateTime.toLocalTime();
        ensureWithinOperatingHours(branch, nowTime, false,
                "Phòng khám đã đóng cửa trong ngày hôm nay, không thể tiếp nhận khám.");
        if (policyService != null && policyService.sessionEnded(branch, appointment.getAppointmentDate(),
                appointment.getPreferredSession(), nowDateTime)) {
            throw error(HttpStatus.CONFLICT, "Ca khám đã kết thúc trong ngày hôm nay, không thể tiếp nhận khám.");
        }

        rejectActiveVisit(patient);

        Long actorId = access.require(session).user().getUserId();
        String initialStatus = appointment.getStatus().name();

        if (appointment.getStatus() == AppointmentStatus.PENDING) {
            // Revalidate via policy service (allowCapacityOverlap=true since appointment already exists at desk)
            if (policyService != null) {
                Long doctorId = Boolean.TRUE.equals(appointment.getIsDoctorRequested()) && appointment.getDoctor() != null
                        ? appointment.getDoctor().getStaffId()
                        : null;
                policyService.ensureBookable(branch, patient, appointment.getAppointmentDate(),
                        appointment.getPreferredSession(), doctorId, appointment.getAppointmentId(),
                        AppointmentActorType.RECEPTIONIST, true);
            }

            String pendingSnapshot = snapshot(appointment);
            // Step 1: PENDING -> CONFIRMED
            lifecycle.transition(appointment, AppointmentStatus.CONFIRMED, AppointmentLifecycleAction.CONFIRM);
            recordHistory(appointment, actorId, "CONFIRM", pendingSnapshot, snapshot(appointment),
                    "Lễ tân xác nhận lịch khi bệnh nhân có mặt tại phòng khám");
            appointments.saveAndFlush(appointment);
        } else if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw error(HttpStatus.CONFLICT, "Trạng thái lịch hẹn (" + appointment.getStatus() + ") không cho phép xác nhận và tiếp đón.");
        }

        boolean bookedAndOnTime = evaluateGracePeriodAndRejectExpired(appointment, nowDateTime);
        String resolvedSymptoms = symptoms(symptoms, appointment.getInitialSymptoms());
        if (emergency && resolvedSymptoms.length() < 10) {
            throw error(HttpStatus.BAD_REQUEST, "Ca cấp cứu cần ghi rõ triệu chứng hoặc lý do ưu tiên (ít nhất 10 ký tự).");
        }

        // Step 2: CONFIRMED -> CHECKED_IN
        String confirmedSnapshot = snapshot(appointment);
        lifecycle.transition(appointment, AppointmentStatus.CHECKED_IN, AppointmentLifecycleAction.CHECK_IN);
        recordHistory(appointment, actorId, "CHECK_IN", confirmedSnapshot, snapshot(appointment),
                "Tiếp đón và tạo lượt khám sau khi xác nhận");

        Visit visit = newVisit(patient, branch, emergency ? VisitType.EMERGENCY : VisitType.APPOINTMENT, appointmentId,
                resolvedSymptoms, nowDateTime, emergency, bookedAndOnTime);
        if (appointment.getAssignedRoom() != null) {
            visit.setRoomId(appointment.getAssignedRoom().getRoomId());
        }
        if (appointment.getAssignedChair() != null) {
            visit.setChairId(appointment.getAssignedChair().getChairId());
        }
        if (priority || emergency) {
            visit.setNotes(visit.getNotes() == null ? "[ƯU TIÊN]" : "[ƯU TIÊN] · " + visit.getNotes());
        }
        visits.saveAndFlush(visit);
        assignDoctorOnAppointmentCheckIn(branch, visit, appointment, nowDateTime);
        storeKey(requestKey, visit);

        appointments.save(appointment);

        Long confirmActorId = access.require(session).user().getUserId();
        if (queueCoordinator != null) {
            queueCoordinator.issueTicketForVisitIfEligible(visit.getVisitId(), confirmActorId);
        }

        audit(session, branch, emergency ? "CONFIRM_AND_CHECK_IN_EMERGENCY" : "CONFIRM_AND_CHECK_IN", visit,
                Map.of("appointmentId", appointmentId, "profileId", patient.getProfileId(),
                        "appointmentStatusBefore", initialStatus, "visitStatus", "WAITING",
                        "isBookedAndOnTime", bookedAndOnTime, "emergency", emergency));
        publishQueueEvent("APPOINTMENT_CHECKED_IN", branch.getBranchId(),
                visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null,
                visit.getVisitId(), appointmentId, visit.getStatus().name(),
                "Xác nhận & Check-in lịch hẹn #" + appointment.getAppointmentCode(), nowDateTime);
        notifyCheckInSuccess(visit, appointment);
        return result(visit);
    }

    @Transactional
    public VisitResult revertCheckIn(HttpSession session, Long appointmentId) {
        Appointment reference = appointments.findById(appointmentId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
        Branch branch = allowedBranch(session, reference.getBranch().getBranchId());

        PatientProfile patient = lockedActiveProfile(reference.getPatientProfile().getProfileId());
        lockBranchForBooking(branch.getBranchId());
        Appointment appointment = appointments.lockById(appointmentId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));

        if (appointment.getStatus() != AppointmentStatus.CHECKED_IN) {
            throw error(HttpStatus.CONFLICT, "Chỉ có thể hoàn tác lịch hẹn đang ở trạng thái Đã check-in.");
        }

        Visit visit = visits.findByAppointmentId(appointmentId).orElse(null);
        if (visit != null) {
            if (!canRevertVisit(visit)) {
                throw error(HttpStatus.CONFLICT, "Lượt khám đã được chuyển sang điều phối ghế / cấp số hàng chờ hoặc đang khám, không thể hoàn tác tại bước tiếp đón.");
            }
            visit.setStatus(VisitStatus.CANCELLED);
            visits.saveAndFlush(visit);
            if (examinations != null) {
                examinations.cleanupOnRevertCheckIn(visit.getVisitId());
            }

            // Hủy toàn bộ QueueTicket liên quan để tránh ghost ticket trên hàng chờ và màn hình TV
            boolean hadCalledTicket = false;
            if (tickets != null) {
                List<QueueTicket> visitTickets = tickets.findAllByVisitAndType(visit.getVisitId(), QueueType.EXAM);
                for (QueueTicket t : visitTickets) {
                    if (t.getStatus() == QueueStatus.CALLED) {
                        hadCalledTicket = true;
                    }
                    t.setStatus(QueueStatus.CANCELLED);
                }
                if (!visitTickets.isEmpty()) {
                    tickets.saveAll(visitTickets);
                }
            }
            visit.setCheckinKeyToken(null);
            visits.save(visit);
            if (hadCalledTicket && queueCoordinator != null && visit.getPrimaryDoctor() != null) {
                Long actorUserId = access.require(session).user().getUserId();
                queueCoordinator.autoCallNextForDoctorIfIdle(branch.getBranchId(), visit.getPrimaryDoctor().getStaffId(), actorUserId);
            }
        }

        String oldSnapshot = snapshot(appointment);
        ReceptionTransitionPolicy.appointment(appointment.getStatus(), AppointmentStatus.CONFIRMED);
        lifecycle.transition(appointment, AppointmentStatus.CONFIRMED, AppointmentLifecycleAction.REVERT_CHECK_IN);
        appointments.save(appointment);

        Long actorId = access.require(session).user().getUserId();
        recordHistory(appointment, actorId, "REVERT_CHECK_IN", oldSnapshot, snapshot(appointment),
                "Hoàn tác tiếp đón: Bệnh nhân chưa đến hoặc bấm nhầm");

        audit(session, branch, "REVERT_CHECK_IN_APPOINTMENT", visit,
                Map.of("appointmentId", appointmentId, "profileId", patient.getProfileId(),
                        "appointmentStatusAfter", "CONFIRMED"));
        return visit != null ? result(visit) : new VisitResult(appointment.getAppointmentId(), appointment.getAppointmentCode(), patient.getFullName(), branch.getBranchName(), VisitType.APPOINTMENT, VisitStatus.CANCELLED, appointment.getCreatedAt());
    }

    @Transactional
    public void updateAppointmentNote(HttpSession session, Long appointmentId, String note) {
        Appointment reference = appointments.findById(appointmentId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
        allowedBranch(session, reference.getBranch().getBranchId());

        Appointment appointment = appointments.lockById(appointmentId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));

        if (appointment.getStatus() == AppointmentStatus.CHECKED_IN) {
            throw error(HttpStatus.CONFLICT, "Lịch hẹn đã tiếp đón không thể sửa chú thích trực tiếp ở đây.");
        }

        String trimmed = note != null ? note.trim() : "";
        if (trimmed.length() > 500) {
            throw error(HttpStatus.BAD_REQUEST, "Chú thích tối đa 500 ký tự.");
        }
        appointment.setInitialSymptoms(trimmed);
        appointments.save(appointment);
    }

    public VisitResult checkInWalkIn(HttpSession session, Long branchId, Long profileId,
                                    String symptoms, boolean emergency, String requestKey) {
        return checkInWalkIn(session, branchId, profileId, symptoms, emergency, false, requestKey);
    }

    public VisitResult checkInWalkIn(HttpSession session, Long branchId, Long profileId,
                                    String symptoms, boolean emergency, boolean priority, String requestKey) {
        requireKey(requestKey);
        Branch branch = allowedBranch(session, branchId);
        PatientProfile patient = lockedActiveProfile(profileId);
        lockBranchForBooking(branchId);

        var prior = visits.findByCheckinKeyToken(requestKey);
        if (prior.isPresent()) {
            Visit existing = prior.get();
            if (!existing.getPatientProfile().getProfileId().equals(profileId)
                    || !existing.getBranch().getBranchId().equals(branchId)) {
                throw error(HttpStatus.CONFLICT, "Mã yêu cầu check-in đã dùng cho bệnh nhân khác.");
            }
            return result(existing);
        }

        rejectActiveVisit(patient);
        String initialSymptoms = symptoms(symptoms, null);
        if (emergency && initialSymptoms.length() < 10) {
            throw error(HttpStatus.BAD_REQUEST, "Ca cấp cứu cần ghi rõ triệu chứng hoặc lý do ưu tiên (ít nhất 10 ký tự).");
        }

        // Walk-in / Emergency does NOT create or mutate any Appointment
        LocalDateTime nowDateTime = LocalDateTime.now(clock);
        ensureWithinOperatingHours(branch, nowDateTime.toLocalTime(), emergency,
                "Phòng khám đã hết giờ tiếp nhận khách vãng lai hôm nay.");
        Visit visit = newVisit(patient, branch, emergency ? VisitType.EMERGENCY : VisitType.WALK_IN,
                null, initialSymptoms, nowDateTime, emergency, false);
        if (priority || emergency) {
            visit.setNotes(visit.getNotes() == null ? "[ƯU TIÊN]" : "[ƯU TIÊN] " + visit.getNotes());
        }
        visits.saveAndFlush(visit);
        storeKey(requestKey, visit);

        Long walkInActorId = access.require(session).user().getUserId();
        if (queueCoordinator != null) {
            queueCoordinator.issueTicketForVisitIfEligible(visit.getVisitId(), walkInActorId);
        }

        audit(session, branch, emergency ? "CHECK_IN_EMERGENCY" : "CHECK_IN_WALK_IN", visit,
                Map.of("profileId", profileId, "visitStatus", "WAITING", "visitType", visit.getVisitType().name(),
                        "initialSymptoms", initialSymptoms, "isEmergency", emergency, "isBookedAndOnTime", false));
        publishQueueEvent(emergency ? "EMERGENCY_ADDED" : "WALK_IN_ADDED", branchId,
                visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null,
                visit.getVisitId(), null, visit.getStatus().name(),
                "Tiếp nhận " + (emergency ? "cấp cứu" : "vãng lai") + " " + patient.getFullName(), nowDateTime);
        notifyCheckInSuccess(visit, null);
        return result(visit);
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(HttpSession session, Long requestedBranchId, String query) {
        return dashboard(session, requestedBranchId, query, null, null);
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(HttpSession session, Long requestedBranchId, String query, LocalDate requestedDay) {
        return dashboard(session, requestedBranchId, query, requestedDay, null);
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard(HttpSession session, Long requestedBranchId, String query, LocalDate requestedDay, String datePreset) {
        var scope = access.require(session);
        List<Branch> options = branches.findByIsActiveTrueOrderByBranchNameAsc().stream()
                .filter(b -> scope.permits(b.getBranchId())).toList();
        if (options.isEmpty()) {
            throw error(HttpStatus.FORBIDDEN, "Không có chi nhánh tiếp đón đang hoạt động.");
        }
        Long branchId = requestedBranchId;
        if (branchId == null && session != null) {
            Object sId = session.getAttribute("currentBranchId");
            if (sId instanceof Long sid && options.stream().anyMatch(b -> b.getBranchId().equals(sid))) {
                branchId = sid;
            }
        }
        if (branchId == null) {
            branchId = options.get(0).getBranchId();
        }
        if (session != null) {
            session.setAttribute("currentBranchId", branchId);
        }
        Branch branch = allowedBranch(session, branchId);

        String effectivePreset = (datePreset != null && !datePreset.isBlank()) ? datePreset.trim().toUpperCase() : null;
        LocalDate effectiveDay = requestedDay;
        if (effectivePreset == null) {
            effectivePreset = (requestedDay != null) ? "DAY" : "TODAY";
        }

        LocalDate appointmentDay = (effectiveDay != null) ? effectiveDay : today();
        List<Visit> historyVisits;

        if ("ALL".equalsIgnoreCase(effectivePreset)) {
            historyVisits = visits.forAllDays(branchId);
            effectiveDay = null;
        } else if ("THIS_WEEK".equalsIgnoreCase(effectivePreset)) {
            LocalDate mon = today().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
            historyVisits = visits.forDay(branchId, mon.atStartOfDay(), today().plusDays(1).atStartOfDay());
            effectiveDay = today();
        } else if ("THIS_MONTH".equalsIgnoreCase(effectivePreset)) {
            LocalDate firstOfMonth = today().withDayOfMonth(1);
            historyVisits = visits.forDay(branchId, firstOfMonth.atStartOfDay(), today().plusDays(1).atStartOfDay());
            effectiveDay = today();
        } else {
            LocalDate targetDay = (effectiveDay != null) ? effectiveDay : today();
            historyVisits = visits.forDay(branchId, targetDay.atStartOfDay(), targetDay.plusDays(1).atStartOfDay());
            effectiveDay = targetDay;
            if (targetDay.isEqual(today())) {
                effectivePreset = "TODAY";
            }
        }

        Map<Long, QueueTicket> ticketMap = new HashMap<>();
        if (tickets != null) {
            try {
                LocalDate ticketDay = (effectiveDay != null) ? effectiveDay : today();
                tickets.board(branchId, ticketDay, QueueType.EXAM).forEach(t -> {
                    if (t.getVisit() != null) {
                        ticketMap.put(t.getVisit().getVisitId(), t);
                    }
                });
            } catch (Exception ignored) {}
        }

        List<Appointment> dayAppointments = appointments.forDay(branchId, appointmentDay,
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN));
        Map<Long, Appointment> appointmentById = new HashMap<>();
        for (Appointment a : dayAppointments) {
            appointmentById.put(a.getAppointmentId(), a);
        }
        Map<Long, Visit> visitByAppointmentId = new HashMap<>();
        for (Visit v : historyVisits) {
            if (v.getAppointmentId() != null && v.getStatus() != VisitStatus.CANCELLED) {
                visitByAppointmentId.putIfAbsent(v.getAppointmentId(), v);
            }
        }
        List<AppointmentRow> appointmentRows = dayAppointments
                .stream().map(a -> appointmentRow(a, visitByAppointmentId.get(a.getAppointmentId()), ticketMap)).toList();

        Comparator<VisitRow> triageComparator = Comparator
                .comparingInt((VisitRow v) -> getVisitRowStatusRank(v.status()))
                .thenComparingInt(VisitRow::queueTierRank)
                .thenComparing(VisitRow::checkedInAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(VisitRow::id, Comparator.nullsLast(Comparator.naturalOrder()));

        List<VisitRow> visitRows = historyVisits
                .stream()
                .filter(v -> v != null && v.getStatus() != VisitStatus.CANCELLED)
                .map(v -> visitRow(v, ticketMap, appointmentById))
                .sorted(triageComparator)
                .toList();
        String term = PatientSearchPolicy.normalize(query);
        List<PatientRow> matches = List.of();
        String walkInWarning = null;
        if (!term.isEmpty()) {
            try {
                matches = executeWalkInPatientSearch(scope.admin() ? null : List.of(branchId), term);
            } catch (ResponseStatusException ex) {
                if (ex.getStatusCode() == HttpStatus.CONFLICT) {
                    walkInWarning = ex.getReason();
                } else {
                    throw ex;
                }
            }
        }
        return new Dashboard(branchId, branch.getBranchName(), effectiveDay, options, appointmentRows, visitRows,
                matches, term, UUID.randomUUID().toString(), effectivePreset, walkInWarning);
    }

    private int getVisitRowStatusRank(VisitStatus status) {
        if (status == null) return 2;
        return switch (status) {
            case IN_EXAM, IN_TREATMENT -> 0; // Đang khám / điều trị
            case WAITING -> 1; // Đang chờ khám
            case WAITING_PAYMENT, COMPLETED -> 2; // Đã xong / chờ thanh toán
            case CANCELLED -> 3; // Đã hủy
            default -> 2;
        };
    }

    @Transactional(readOnly = true)
    public List<PatientRow> searchPatients(HttpSession session, String query) {
        return searchPatients(session, null, query);
    }

    @Transactional(readOnly = true)
    public List<PatientRow> searchPatients(HttpSession session, Long requestedBranchId, String query) {
        ReceptionAccess.Scope scope = access.require(session);
        List<Long> scopedBranchIds = resolveWalkInSearchBranches(session, scope, requestedBranchId);
        return executeWalkInPatientSearch(scopedBranchIds, PatientSearchPolicy.normalize(query));
    }

    private List<Long> resolveWalkInSearchBranches(HttpSession session,
                                                   ReceptionAccess.Scope scope,
                                                   Long requestedBranchId) {
        if (requestedBranchId != null) {
            if (!scope.permits(requestedBranchId)) {
                throw error(HttpStatus.FORBIDDEN, "Không được tìm kiếm bệnh nhân ở chi nhánh này.");
            }
            Branch branch = branches.findById(requestedBranchId)
                    .filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                    .orElseThrow(() -> error(HttpStatus.FORBIDDEN, "Chi nhánh không tồn tại hoặc đã ngừng hoạt động."));
            return scope.admin() ? null : List.of(branch.getBranchId());
        }
        if (scope.admin()) {
            return null;
        }
        List<Long> allowedIds = scope.branchIds();
        if (allowedIds == null || allowedIds.isEmpty()) {
            throw error(HttpStatus.FORBIDDEN, "Tài khoản chưa được phân công chi nhánh tiếp đón hợp lệ.");
        }
        if (session != null && session.getAttribute("currentBranchId") instanceof Long sid && scope.permits(sid)) {
            Optional<Branch> sessionBranch = branches.findById(sid).filter(b -> Boolean.TRUE.equals(b.getIsActive()));
            if (sessionBranch.isPresent()) {
                return List.of(sessionBranch.get().getBranchId());
            }
        }
        for (Long candidateId : allowedIds) {
            if (candidateId == null) {
                continue;
            }
            Optional<Branch> candidate = branches.findById(candidateId).filter(b -> Boolean.TRUE.equals(b.getIsActive()));
            if (candidate.isPresent()) {
                return List.of(candidate.get().getBranchId());
            }
        }
        throw error(HttpStatus.FORBIDDEN, "Không có chi nhánh tiếp đón đang hoạt động.");
    }

    private List<PatientRow> executeWalkInPatientSearch(List<Long> scopedBranchIds, String term) {
        if (term.isEmpty()) {
            List<PatientProfile> list = scopedBranchIds == null
                    ? profiles.findRecentActive(PageRequest.of(0, 20))
                    : profiles.findRecentActiveByBranches(scopedBranchIds, PageRequest.of(0, 20));
            return list.stream().map(this::patientRow).toList();
        }
        PatientSearchPolicy.ExactIdentifierType exactType = PatientSearchPolicy.classifyExactIdentifier(term);
        if (exactType != PatientSearchPolicy.ExactIdentifierType.NONE) {
            List<PatientProfile> exactCandidates = switch (exactType) {
                case PHONE -> profiles.findExactActiveByPhone(term);
                case ID_CARD -> profiles.findExactActiveByIdCard(term);
                case PATIENT_CODE -> profiles.findExactActiveByPatientCode(term);
                case NONE -> List.of();
            };
            Optional<PatientProfile> matched = PatientSearchPolicy.resolveSingleConsistentExactMatch(
                    exactType, term, exactCandidates);
            if (matched.isEmpty()) {
                return List.of();
            }
            PatientProfile profile = matched.get();
            boolean inScope = scopedBranchIds == null || isProfileAccessibleInWalkInBranches(profile, scopedBranchIds);
            return List.of(inScope ? patientRow(profile) : crossBranchPatientRow(profile));
        }
        List<PatientProfile> list = scopedBranchIds == null
                ? profiles.search(term, PageRequest.of(0, 20))
                : profiles.searchByBranches(scopedBranchIds, term, PageRequest.of(0, 20));
        return list.stream().map(this::patientRow).toList();
    }

    private boolean isProfileAccessibleInWalkInBranches(PatientProfile p, List<Long> branchIds) {
        if (p.getPreferredBranch() != null && p.getPreferredBranch().getBranchId() != null
                && branchIds.contains(p.getPreferredBranch().getBranchId())) {
            return true;
        }
        return p.getProfileId() != null && profiles.isProfileAccessibleInBranches(p.getProfileId(), branchIds);
    }

    private void lockBranchForBooking(Long branchId) {
        if (lockedBranches != null && branchId != null) {
            Branch lockedBranch = lockedBranches.findByIdForBooking(branchId)
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Chi nhánh không tồn tại."));
            refreshIfManaged(lockedBranch);
            if (!Boolean.TRUE.equals(lockedBranch.getIsActive())) {
                throw error(HttpStatus.FORBIDDEN, "Không được check-in tại chi nhánh này.");
            }
        }
    }

    private PatientProfile lockedActiveProfile(Long id) {
        PatientProfile patient = profiles.lockById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân. Tạo hồ sơ ở FT03 trước."));
        refreshIfManaged(patient);
        if (!"ACTIVE".equalsIgnoreCase(patient.getStatus())) {
            throw error(HttpStatus.CONFLICT, "Hồ sơ bệnh nhân không hoạt động.");
        }
        return patient;
    }

    private record LockedCheckInContext(
            AppointmentLockSnapshot snapshot,
            Branch branch,
            PatientProfile patient,
            StaffProfile lockedDoctor,
            Appointment appointment
    ) { }

    private LockedCheckInContext lockAppointmentForCheckIn(HttpSession session, Long appointmentId) {
        AppointmentLockSnapshot snap = appointments.findLockSnapshotById(appointmentId)
                .orElseGet(() -> appointments.findById(appointmentId).map(AppointmentLockSnapshot::from).orElse(null));
        if (snap == null || snap.branchId() == null || snap.patientProfileId() == null) {
            throw error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn.");
        }
        Branch branch = allowedBranch(session, snap.branchId());

        // Global lock hierarchy: 1. PatientProfile -> 2. Branch -> 3. StaffProfile (nếu có doctor) -> 4. Appointment
        PatientProfile patient = lockedActiveProfile(snap.patientProfileId());
        lockBranchForBooking(branch.getBranchId());
        StaffProfile lockedDoctor = null;
        if (snap.doctorId() != null && staffProfiles != null) {
            Optional<StaffProfile> lockedDocOpt = staffProfiles.lockById(snap.doctorId());
            if (lockedDocOpt.isPresent()) {
                lockedDoctor = lockedDocOpt.get();
                refreshIfManaged(lockedDoctor);
            } else if (entityManager != null) {
                throw error(HttpStatus.CONFLICT, "Bác sĩ phụ trách lịch hẹn không còn tồn tại hoặc đã thay đổi.");
            }
        }
        if (snap.doctorId() != null && staffShifts != null && snap.appointmentDate() != null) {
            // Global lock hierarchy: StaffProfile -> StaffShift -> Appointment
            staffShifts.lockByStaffAndDateAndStatusOrderByIdAsc(snap.doctorId(), snap.appointmentDate(), "ACTIVE");
        }
        Appointment appointment = appointments.lockById(appointmentId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
        refreshIfManaged(appointment);

        if (appointment.getPatientProfile() == null
                || !appointment.getPatientProfile().getProfileId().equals(patient.getProfileId())
                || appointment.getBranch() == null
                || !appointment.getBranch().getBranchId().equals(branch.getBranchId())) {
            throw error(HttpStatus.CONFLICT, "Lịch hẹn đã thay đổi. Vui lòng tải lại trang.");
        }
        return new LockedCheckInContext(snap, branch, patient, lockedDoctor, appointment);
    }

    private void verifyPostLockCheckInState(LockedCheckInContext ctx) {
        if (!ctx.snapshot().matchesLockedState(ctx.appointment())) {
            throw error(HttpStatus.CONFLICT, "Lịch hẹn đã thay đổi trong lúc xử lý. Vui lòng tải lại trang.");
        }
        Appointment appt = ctx.appointment();
        if (!Boolean.TRUE.equals(appt.getIsDoctorRequested())) {
            return;
        }
        if (appt.getResourceStatus() == com.cvdcms.entity.enums.AppointmentResourceStatus.NEEDS_REASSIGNMENT) {
            throw error(HttpStatus.CONFLICT,
                    "Lịch hẹn yêu cầu bác sĩ riêng đang cần phân bổ lại (NEEDS_REASSIGNMENT). Vui lòng đổi bác sĩ hoặc cập nhật lịch hẹn trước khi check-in.");
        }
        if (appt.getDoctor() != null && ctx.lockedDoctor() != null
                && ctx.lockedDoctor().getStatus() != StaffStatus.ACTIVE) {
            throw error(HttpStatus.CONFLICT,
                    "Bác sĩ phụ trách lịch hẹn hiện không còn hoạt động (NEEDS_REASSIGNMENT). Vui lòng đổi bác sĩ hoặc cập nhật lịch hẹn trước khi tiếp đón.");
        }
        if (appt.getDoctor() != null && appt.getAppointmentDate() != null) {
            Long doctorId = appt.getDoctor().getStaffId();
            Long branchId = ctx.branch() != null ? ctx.branch().getBranchId() : null;
            LocalDate date = appt.getAppointmentDate();

            if (leaveRequests != null) {
                List<LeaveRequest> approvedLeaves = leaveRequests.findApprovedForStaffOnDate(
                        doctorId, date, LeaveStatus.APPROVED);
                if (approvedLeaves != null) {
                    boolean leaveBlocked = approvedLeaves.stream().anyMatch(l ->
                            (l.getBranch() == null || branchId == null || branchId.equals(l.getBranch().getBranchId()))
                                    && shiftCodeMatchesAppointment(l.getShiftCode(), appt, ctx.branch()));
                    if (leaveBlocked) {
                        throw error(HttpStatus.CONFLICT,
                                "Bác sĩ phụ trách đang nghỉ phép trong ca khám này (NEEDS_REASSIGNMENT). Vui lòng đổi bác sĩ hoặc đề xuất dời lịch trước khi check-in.");
                    }
                }
            }

            if (staffShifts != null && branchId != null) {
                List<StaffShift> allDoctorDaySchedules = staffShifts.findByStaff_StaffIdAndShiftDateBetween(doctorId, date, date);
                boolean hasOnLeaveShift = allDoctorDaySchedules != null && allDoctorDaySchedules.stream().anyMatch(s ->
                        "ON_LEAVE".equalsIgnoreCase(s.getStatus())
                                && s.getBranch() != null && branchId.equals(s.getBranch().getBranchId())
                                && shiftRangeMatchesAppointment(s.getStartTime(), s.getEndTime(), appt, ctx.branch()));
                if (hasOnLeaveShift) {
                    throw error(HttpStatus.CONFLICT,
                            "Ca làm việc của bác sĩ phụ trách đã chuyển sang Nghỉ phép (NEEDS_REASSIGNMENT). Vui lòng đổi bác sĩ hoặc đề xuất dời lịch trước khi check-in.");
                }

                List<StaffShift> scheduledShifts = staffShifts.findByStaffAndDateAndStatus(doctorId, date, "ACTIVE");
                boolean hasMatchingActiveShift = scheduledShifts != null && scheduledShifts.stream().anyMatch(s ->
                        s.getBranch() != null && branchId.equals(s.getBranch().getBranchId())
                                && Boolean.TRUE.equals(s.getBranch().getIsActive())
                                && shiftRangeMatchesAppointment(s.getStartTime(), s.getEndTime(), appt, ctx.branch()));
                if (!hasMatchingActiveShift) {
                    throw error(HttpStatus.CONFLICT,
                            "Bác sĩ phụ trách không có ca trực hợp lệ cho lịch hẹn này (NEEDS_REASSIGNMENT). Vui lòng đổi bác sĩ hoặc đề xuất dời lịch trước khi check-in.");
                }
            }
        }
    }

    private boolean shiftCodeMatchesAppointment(ShiftCode shiftCode, Appointment appt, Branch branch) {
        if (shiftCode == null) {
            return true;
        }
        return shiftRangeMatchesAppointment(shiftCode.getDefaultStartTime(), shiftCode.getDefaultEndTime(), appt, branch);
    }

    private boolean shiftRangeMatchesAppointment(LocalTime shiftStart, LocalTime shiftEnd, Appointment appt, Branch branch) {
        if (shiftStart == null || shiftEnd == null) {
            return true;
        }
        if (appt.getExpectedTime() != null) {
            return !appt.getExpectedTime().isBefore(shiftStart) && appt.getExpectedTime().isBefore(shiftEnd);
        }
        PreferredSession session = appt.getPreferredSession();
        if (session != null && session != PreferredSession.ANY && policyService != null && branch != null) {
            AppointmentPolicyService.SessionRange range = policyService.sessionRange(branch, session);
            if (range != null && range.start() != null && range.end() != null) {
                return shiftStart.isBefore(range.end()) && shiftEnd.isAfter(range.start());
            }
        }
        return true;
    }

    private void refreshIfManaged(Object entity) {
        if (entityManager != null && entity != null && entityManager.contains(entity)) {
            entityManager.refresh(entity);
        }
    }

    private Branch allowedBranch(HttpSession session, Long branchId) {
        var scope = access.require(session);
        Branch branch = branches.findById(branchId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        if (!Boolean.TRUE.equals(branch.getIsActive()) || !scope.permits(branchId)) {
            throw error(HttpStatus.FORBIDDEN, "Không được check-in tại chi nhánh này.");
        }
        return branch;
    }

    private void rejectActiveVisit(PatientProfile patient) {
        LocalDate today = today();
        LocalDateTime startOfToday = today.atStartOfDay();
        LocalDateTime endOfToday = today.plusDays(1).atStartOfDay();
        if (overdueVisitCleanupService != null && patient != null && patient.getProfileId() != null) {
            overdueVisitCleanupService.closeOverdueVisitsForPatient(patient.getProfileId(), LocalDateTime.now(clock));
        }
        var allActive = visits.activeForProfile(patient.getProfileId(), ReceptionTransitionPolicy.activeVisits());
        var activeToday = allActive.stream()
                .filter(v -> v.getCheckInAt() == null || (!v.getCheckInAt().isBefore(startOfToday) && v.getCheckInAt().isBefore(endOfToday)))
                .toList();
        if (!activeToday.isEmpty()) {
            throw error(HttpStatus.CONFLICT, "Bệnh nhân đã có lượt khám đang hoạt động: " + activeToday.get(0).getVisitCode());
        }
        for (Visit past : allActive) {
            if (past.getCheckInAt() != null && past.getCheckInAt().isBefore(startOfToday)
                    && past.getStatus() != VisitStatus.WAITING_PAYMENT
                    && past.getStatus() != VisitStatus.COMPLETED
                    && past.getStatus() != VisitStatus.CANCELLED) {
                past.setStatus(VisitStatus.CANCELLED);
                past.setNotes((past.getNotes() != null ? past.getNotes() + " | " : "") + "Tự động đóng lượt khám chưa hoàn tất từ ngày trước (" + past.getCheckInAt().toLocalDate() + ")");
                visits.save(past);
            }
        }
    }

    private Visit newVisit(PatientProfile patient, Branch branch, VisitType type, Long appointmentId,
                           String initialSymptoms, LocalDateTime checkInTime,
                           boolean isEmergency, boolean isBookedAndOnTime) {
        Visit visit = new Visit();
        visit.setVisitCode("V" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        visit.setPatientProfile(patient);
        visit.setBranch(branch);
        visit.setAppointmentId(appointmentId);
        visit.setVisitType(type);
        visit.setIsEmergency(isEmergency || type == VisitType.EMERGENCY);
        visit.setIsBookedAndOnTime(isBookedAndOnTime);
        visit.setCheckInAt(checkInTime != null ? checkInTime : LocalDateTime.now(clock));
        visit.setInitialSymptoms(initialSymptoms);
        visit.setStatus(VisitStatus.WAITING);
        return visit;
    }

    /**
     * Đối chiếu thời gian check-in của server với expected_time theo cơ chế Grace Period:
     * - [expected_time - 15 phút, expected_time + 15 phút] -> đúng giờ (giữ nguyên slot khám, Priority 2).
     * - Đến sớm hơn 15 phút (< expected_time - 15 phút) -> chờ tới giờ hẹn (EARLY_WAITING).
     * - Trễ 16..45 phút sau expected_time -> tự động hạ trạng thái "Chờ lấp chỗ trống" (Standby / Walk-in, is_booked_and_on_time = false).
     * - Trễ > 45 phút sau expected_time -> quá hạn NO_SHOW, không cho check-in bằng lịch hẹn cũ (giải phóng ghế).
     */
    private boolean evaluateGracePeriodAndRejectExpired(Appointment appointment, LocalDateTime checkInTime) {
        if (appointment.getAppointmentDate() == null) {
            return false;
        }
        if (appointment.getExpectedTime() == null) {
            // Lịch hẹn linh động cả ca: đúng ngày và nằm trong khung giờ ca đã đăng ký (cho phép đến sớm tối đa 15 phút) -> Đúng giờ (Priority 2)
            if (!appointment.getAppointmentDate().equals(checkInTime.toLocalDate())) {
                return false;
            }
            if (policyService != null && appointment.getBranch() != null && appointment.getPreferredSession() != null) {
                var range = policyService.sessionRange(appointment.getBranch(), appointment.getPreferredSession());
                if (range != null && range.start() != null && range.end() != null) {
                    LocalTime checkTime = checkInTime.toLocalTime();
                    LocalTime earliest = range.start().minusMinutes(com.cvdcms.service.AppointmentSlotService.GRACE_PERIOD_MINUTES);
                    return !checkTime.isBefore(earliest) && !checkTime.isAfter(range.end());
                }
            }
            return true;
        }
        LocalDateTime expectedDateTime = LocalDateTime.of(appointment.getAppointmentDate(), appointment.getExpectedTime());
        if (checkInTime.isAfter(expectedDateTime.plusMinutes(com.cvdcms.service.AppointmentSlotService.NO_SHOW_CUTOFF_MINUTES))) {
            throw error(HttpStatus.CONFLICT,
                    "Lịch hẹn đã trễ quá 45 phút so với giờ hẹn dự kiến (NO_SHOW – đã giải phóng ghế). Vui lòng chuyển ca tiếp theo hoặc tiếp nhận theo luồng Khám sơ bộ / Walk-in mới.");
        }
        LocalDateTime earliestOnTime = expectedDateTime.minusMinutes(com.cvdcms.service.AppointmentSlotService.GRACE_PERIOD_MINUTES);
        LocalDateTime latestOnTime = expectedDateTime.plusMinutes(com.cvdcms.service.AppointmentSlotService.GRACE_PERIOD_MINUTES);
        return !checkInTime.isBefore(earliestOnTime) && !checkInTime.isAfter(latestOnTime);
    }

    private void assignDoctorOnAppointmentCheckIn(Branch branch, Visit visit, Appointment appointment, LocalDateTime nowDateTime) {
        if (appointment != null && Boolean.TRUE.equals(appointment.getIsDoctorRequested()) && appointment.getDoctor() != null) {
            visit.setPrimaryDoctor(appointment.getDoctor());
            fillRoomAndChairFromDoctorShiftIfMissing(branch, visit, appointment.getDoctor(), nowDateTime);
            visits.saveAndFlush(visit);
            if (examinations != null) {
                examinations.ensureForAssignedVisit(visit.getVisitId());
            }
            return;
        }
        autoAssignDoctorOnCheckIn(branch, visit, appointment, nowDateTime);
    }

    private void fillRoomAndChairFromDoctorShiftIfMissing(Branch branch, Visit visit, StaffProfile doctor, LocalDateTime nowDateTime) {
        if (staffShifts == null || branch == null || visit == null || doctor == null || doctor.getStaffId() == null) {
            return;
        }
        if (visit.getRoomId() != null && visit.getChairId() != null) {
            return;
        }
        try {
            LocalDate day = nowDateTime.toLocalDate();
            LocalTime now = nowDateTime.toLocalTime();
            List<StaffShift> docShifts = staffShifts.findByStaffAndDateAndStatus(doctor.getStaffId(), day, "ACTIVE").stream()
                    .filter(s -> s.getBranch() != null && Objects.equals(branch.getBranchId(), s.getBranch().getBranchId()))
                    .filter(s -> s.getRoomResourceId() != null)
                    .toList();
            StaffShift activeShift = docShifts.stream()
                    .filter(s -> s.getStartTime() != null && s.getEndTime() != null
                            && !now.isBefore(s.getStartTime()) && !now.isAfter(s.getEndTime()))
                    .sorted(Comparator.comparing((StaffShift s) -> !isShiftCheckedIn(s)))
                    .findFirst()
                    .orElse(docShifts.isEmpty() ? null : docShifts.get(0));
            if (activeShift != null) {
                if (visit.getRoomId() == null && activeShift.getRoomResourceId() != null) {
                    visit.setRoomId(activeShift.getRoomResourceId());
                }
                if (visit.getChairId() == null && activeShift.getChairResourceId() != null) {
                    visit.setChairId(activeShift.getChairResourceId());
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static boolean isShiftCheckedIn(StaffShift s) {
        if (s == null) return false;
        if ("CHECKED_IN".equalsIgnoreCase(s.getAttendanceStatus())) {
            return true;
        }
        return s.getActualCheckIn() != null && s.getActualCheckOut() == null;
    }

    private static boolean matchesPreferredSession(StaffShift s, PreferredSession session) {
        if (s == null || session == null || session == PreferredSession.ANY) {
            return true;
        }
        ShiftCode code = s.getShiftCode();
        if (code == ShiftCode.FULL_DAY) {
            return true;
        }
        return switch (session) {
            case MORNING -> code == ShiftCode.MORNING;
            case AFTERNOON -> code == ShiftCode.AFTERNOON;
            case EVENING -> code == ShiftCode.EVENING;
            default -> true;
        };
    }

    private void autoAssignDoctorOnCheckIn(Branch branch, Visit visit, LocalDateTime nowDateTime) {
        autoAssignDoctorOnCheckIn(branch, visit, null, nowDateTime);
    }

    private void autoAssignDoctorOnCheckIn(Branch branch, Visit visit, Appointment appointment, LocalDateTime nowDateTime) {
        if (staffShifts == null || branch == null || visit == null || visit.getPrimaryDoctor() != null) {
            return;
        }
        try {
            LocalDate day = nowDateTime.toLocalDate();
            LocalTime now = nowDateTime.toLocalTime();
            List<StaffShift> todaySchedules = staffShifts.findByBranchAndDateAndStatus(branch.getBranchId(), day, "ACTIVE");
            if (todaySchedules == null || todaySchedules.isEmpty()) {
                fallbackAssignAppointmentDoctorIfPresent(branch, visit, appointment, nowDateTime);
                return;
            }
            List<LeaveRequest> approvedLeaves = leaveRequests != null
                    ? leaveRequests.findApprovedOn(branch.getBranchId(), day, LeaveStatus.APPROVED)
                    : List.of();
            Long targetServiceId = null;
            if (appointment != null && appointment.getService() != null) {
                targetServiceId = appointment.getService().getServiceId();
            } else if (visit.getAppointmentId() != null) {
                targetServiceId = appointments.findById(visit.getAppointmentId())
                        .map(Appointment::getService)
                        .map(com.cvdcms.entity.Service::getServiceId)
                        .orElse(null);
            }
            boolean hasShiftRoomAssigns = todaySchedules.stream().anyMatch(s -> s.getRoomResourceId() != null);

            Map<Long, StaffShift> onDutyShiftByDoctor = collectEligibleDoctorShifts(
                    branch, day, todaySchedules, approvedLeaves, targetServiceId, hasShiftRoomAssigns,
                    s -> s.getStartTime() != null && s.getEndTime() != null
                            && !now.isBefore(s.getStartTime()) && !now.isAfter(s.getEndTime()));

            if (onDutyShiftByDoctor.isEmpty() && appointment != null) {
                LocalTime expectedTime = appointment.getExpectedTime();
                PreferredSession prefSession = appointment.getPreferredSession();
                onDutyShiftByDoctor = collectEligibleDoctorShifts(
                        branch, day, todaySchedules, approvedLeaves, targetServiceId, hasShiftRoomAssigns,
                        s -> {
                            if (expectedTime != null && s.getStartTime() != null && s.getEndTime() != null
                                    && !expectedTime.isBefore(s.getStartTime()) && !expectedTime.isAfter(s.getEndTime())) {
                                return true;
                            }
                            return prefSession != null && prefSession != PreferredSession.ANY
                                    && matchesPreferredSession(s, prefSession);
                        });
            }

            if (onDutyShiftByDoctor.isEmpty()) {
                fallbackAssignAppointmentDoctorIfPresent(branch, visit, appointment, nowDateTime);
                return;
            }

            // Ưu tiên nhóm bác sĩ đã chấm công vào ca (CHECKED_IN); nếu chưa ai chấm công thì vẫn phân theo lịch trực hợp lệ
            Map<Long, StaffShift> checkedInPool = new LinkedHashMap<>();
            for (Map.Entry<Long, StaffShift> entry : onDutyShiftByDoctor.entrySet()) {
                if (isShiftCheckedIn(entry.getValue())) {
                    checkedInPool.put(entry.getKey(), entry.getValue());
                }
            }
            Map<Long, StaffShift> candidatePool = !checkedInPool.isEmpty() ? checkedInPool : onDutyShiftByDoctor;

            // Cân bằng tải dựa trên số ca đang chờ / đang khám trong ngày của từng bác sĩ (ít người hơn được ưu tiên)
            Map<Long, Long> waitingCounts = new HashMap<>();
            for (Visit dayVisit : visits.forDay(branch.getBranchId(), day.atStartOfDay(), day.plusDays(1).atStartOfDay())) {
                if (dayVisit.getVisitId() != null && dayVisit.getVisitId().equals(visit.getVisitId())) {
                    continue;
                }
                if (dayVisit.getPrimaryDoctor() != null
                        && (dayVisit.getStatus() == VisitStatus.WAITING
                        || dayVisit.getStatus() == VisitStatus.IN_EXAM
                        || dayVisit.getStatus() == VisitStatus.IN_TREATMENT)) {
                    waitingCounts.merge(dayVisit.getPrimaryDoctor().getStaffId(), 1L, Long::sum);
                }
            }
            StaffShift chosenShift = candidatePool.values().stream()
                    .min(Comparator.comparingLong((StaffShift s) -> waitingCounts.getOrDefault(s.getStaff().getStaffId(), 0L))
                            .thenComparingLong(s -> s.getStaff().getStaffId()))
                    .orElse(null);
            if (chosenShift != null && chosenShift.getStaff() != null) {
                StaffProfile chosen = chosenShift.getStaff();
                visit.setPrimaryDoctor(chosen);
                if (visit.getRoomId() == null && chosenShift.getRoomResourceId() != null) {
                    visit.setRoomId(chosenShift.getRoomResourceId());
                }
                if (visit.getChairId() == null && chosenShift.getChairResourceId() != null) {
                    visit.setChairId(chosenShift.getChairResourceId());
                }
                visits.saveAndFlush(visit);
                if (appointment != null && appointment.getDoctor() == null) {
                    appointment.setDoctor(chosen);
                }
                if (examinations != null) {
                    examinations.ensureForAssignedVisit(visit.getVisitId());
                }
            }
        } catch (Exception ignored) {
            // Không làm gián đoạn luồng check-in nếu thiếu dữ liệu lịch trực chi tiết
        }
    }

    private Map<Long, StaffShift> collectEligibleDoctorShifts(
            Branch branch,
            LocalDate day,
            List<StaffShift> todaySchedules,
            List<LeaveRequest> approvedLeaves,
            Long targetServiceId,
            boolean hasShiftRoomAssigns,
            java.util.function.Predicate<StaffShift> timeMatcher) {
        Map<Long, StaffShift> eligible = new LinkedHashMap<>();
        for (StaffShift s : todaySchedules) {
            StaffProfile doc = s.getStaff();
            if (doc == null || s.getStartTime() == null || s.getEndTime() == null) continue;
            if (doc.getStatus() != null && doc.getStatus() != StaffStatus.ACTIVE) continue;
            if (!doc.getActiveBranchIds(day).contains(branch.getBranchId())) continue;
            boolean isDoc = com.cvdcms.security.RbacCatalog.hasRole(doc.getUser(), "DOCTOR", "BAC_SI")
                    || (doc.getStaffCode() != null && doc.getStaffCode().toUpperCase(Locale.ROOT).startsWith("BS"));
            if (!isDoc) continue;
            if (!timeMatcher.test(s)) continue;
            boolean onLeave = approvedLeaves.stream().anyMatch(l ->
                    l.getStaff() != null && doc.getStaffId().equals(l.getStaff().getStaffId())
                            && (l.getShiftCode() == null || l.getShiftCode() == s.getShiftCode()));
            if (onLeave) continue;
            if (hasShiftRoomAssigns) {
                if (s.getRoomResourceId() == null) continue;
                ClinicResource room = clinicResources != null
                        ? clinicResources.findByResourceIdAndResourceType(s.getRoomResourceId(), ClinicResourceType.ROOM).orElse(null)
                        : null;
                if (room != null && targetServiceId == null
                        && (room.getRoomType() == RoomType.XRAY || room.getRoomType() == RoomType.LAB)) {
                    continue;
                }
                if (room != null && targetServiceId != null && capabilityService != null) {
                    if (!capabilityService.doesRoomMatchServiceRequirement(room, targetServiceId)) {
                        continue;
                    }
                    Set<Long> restricted = capabilityService.resolveRestrictedRoomIds(branch.getBranchId(), doc.getStaffId(), targetServiceId);
                    if (restricted != null && !restricted.contains(s.getRoomResourceId())) {
                        continue;
                    }
                }
            }
            if (capabilityService != null) {
                if (targetServiceId != null) {
                    if (!capabilityService.checkDoctorServicePermission(branch.getBranchId(), doc.getStaffId(), targetServiceId).allowed()) {
                        continue;
                    }
                } else if (!capabilityService.canDoctorServeGeneralExamVisit(branch.getBranchId(), doc.getStaffId())) {
                    continue;
                }
            }
            StaffShift existing = eligible.get(doc.getStaffId());
            if (existing == null || (!isShiftCheckedIn(existing) && isShiftCheckedIn(s))) {
                eligible.put(doc.getStaffId(), s);
            }
        }
        return eligible;
    }

    private void fallbackAssignAppointmentDoctorIfPresent(Branch branch, Visit visit, Appointment appointment, LocalDateTime nowDateTime) {
        if (appointment == null || appointment.getDoctor() == null || visit.getPrimaryDoctor() != null) {
            return;
        }
        visit.setPrimaryDoctor(appointment.getDoctor());
        fillRoomAndChairFromDoctorShiftIfMissing(branch, visit, appointment.getDoctor(), nowDateTime);
        visits.saveAndFlush(visit);
        if (examinations != null) {
            examinations.ensureForAssignedVisit(visit.getVisitId());
        }
    }

    private void publishQueueEvent(String eventType, Long branchId, Long doctorId, Long visitId,
                                   Long appointmentId, String status, String summary, LocalDateTime occurredAt) {
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new com.cvdcms.event.ClinicQueueDomainEvent(
                    eventType, branchId, doctorId, visitId, appointmentId, status, summary, occurredAt));
        }
    }

    private void storeKey(String requestKey, Visit visit) {
        if (visit == null || requestKey == null || requestKey.isBlank()) return;
        visit.setCheckinKeyToken(requestKey);
        visits.save(visit);
    }

    private void audit(HttpSession session, Branch branch, String action, Visit visit, Map<String, ?> values) {
        SystemAuditLog log = new SystemAuditLog();
        log.setUser(access.require(session).user());
        log.setBranch(branch);
        log.setAction(action);
        log.setEntityTable("visits");
        log.setEntityId(visit.getVisitId());
        try {
            log.setNewValuesJson(mapper.writeValueAsString(values));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể ghi nhật ký check-in.", e);
        }
        audits.save(log);
    }

    private void recordHistory(Appointment a, Long actorId, String action, String oldVal, String newVal, String reason) {
        if (histories == null) return;
        histories.save(AuditService.buildAppointmentHistory(
                a, actorId != null ? actorId : 1L, action, oldVal, newVal, reason));
    }

    private String snapshot(Appointment a) {
        return a.getAppointmentDate() + "|" + a.getPreferredSession()
                + "|doctor=" + (a.getDoctor() != null ? a.getDoctor().getStaffId() : "none")
                + "|status=" + a.getStatus();
    }

    private void requireKey(String value) {
        try {
            UUID.fromString(value);
        } catch (RuntimeException e) {
            throw error(HttpStatus.BAD_REQUEST, "Mã yêu cầu check-in không hợp lệ.");
        }
    }

    private String symptoms(String supplied, String fallback) {
        String value = supplied == null || supplied.isBlank() ? fallback : supplied.trim();
        if (value == null || value.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "Vui lòng ghi nhận triệu chứng hoặc lý do đến khám.");
        }
        if (value.length() > 500) {
            throw error(HttpStatus.BAD_REQUEST, "Triệu chứng tối đa 500 ký tự.");
        }
        return value.trim();
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private ResponseStatusException error(HttpStatus status, String reason) {
        return new ResponseStatusException(status, reason);
    }

    private VisitResult result(Visit v) {
        return new VisitResult(v.getVisitId(), v.getVisitCode(), v.getPatientProfile().getFullName(),
                v.getBranch().getBranchName(), v.getVisitType(), v.getStatus(), v.getCheckInAt());
    }

    private PatientRow patientRow(PatientProfile p) {
        return new PatientRow(p.getProfileId(), p.getPatientCode(), p.getFullName(), p.getDob(), p.getPhoneNumber(),
                Boolean.TRUE.equals(p.getHasAllergies()), p.getAllergyDetails(),
                Boolean.TRUE.equals(p.getHasUnderlyingDisease()), p.getUnderlyingDiseaseDetails(), false);
    }

    private PatientRow crossBranchPatientRow(PatientProfile p) {
        return new PatientRow(p.getProfileId(), p.getPatientCode(), p.getFullName(), p.getDob(), p.getPhoneNumber(),
                false, null, false, null, true);
    }

    private boolean canRevertVisit(Visit visit) {
        if (visit == null) return true;
        if (visit.getStatus() != VisitStatus.WAITING) return false;
        if (visit.getRoomId() != null || visit.getChairId() != null) return false;
        if (tickets != null) {
            try {
                List<QueueTicket> visitTickets = tickets.findAllByVisitAndType(visit.getVisitId(), QueueType.EXAM);
                boolean isAlreadyBeingExamined = visitTickets != null && visitTickets.stream()
                        .anyMatch(t -> t.getStatus() == QueueStatus.IN_SERVICE || t.getStatus() == QueueStatus.DONE);
                if (isAlreadyBeingExamined) return false;
            } catch (Exception ignored) {}
        }
        return true;
    }

    private AppointmentRow appointmentRow(Appointment a) {
        return appointmentRow(a, null, Map.of());
    }

    private AppointmentRow appointmentRow(Appointment a, Visit linkedVisit, Map<Long, QueueTicket> ticketMap) {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        long lateMinutes = 0;
        if (a.getExpectedTime() != null && a.getStatus() != AppointmentStatus.CHECKED_IN && a.getAppointmentDate() != null) {
            if (a.getAppointmentDate().isBefore(today)) {
                lateMinutes = Duration.between(a.getAppointmentDate().atTime(a.getExpectedTime()), LocalDateTime.now(CLINIC_ZONE)).toMinutes();
            } else if (a.getAppointmentDate().isEqual(today)) {
                lateMinutes = Math.max(0, Duration.between(a.getExpectedTime(), LocalTime.now(CLINIC_ZONE)).toMinutes());
            }
        }
        boolean canRevert = false;
        if (a.getStatus() == AppointmentStatus.CHECKED_IN) {
            Visit v = linkedVisit != null ? linkedVisit : visits.findByAppointmentId(a.getAppointmentId()).orElse(null);
            if (v == null) {
                canRevert = true;
            } else {
                canRevert = canRevertVisit(v);
            }
        }
        int snapshotDuration = a.getDurationMinutes() != null && a.getDurationMinutes() > 0 ? a.getDurationMinutes() : 30;
        int serviceDuration = (a.getService() != null && a.getService().getEstimatedDurationMinutes() != null
                && a.getService().getEstimatedDurationMinutes() > 0)
                ? a.getService().getEstimatedDurationMinutes() : 30;
        int requiredDurationMin = Math.max(snapshotDuration, serviceDuration);
        LocalTime sessionEnd = resolveSessionEndTime(a);
        long remainingSessionMin = 999L;
        if (a.getAppointmentDate() != null && a.getAppointmentDate().isEqual(today) && sessionEnd != null) {
            remainingSessionMin = Duration.between(LocalTime.now(CLINIC_ZONE), sessionEnd).toMinutes();
        }
        boolean nearEndOfShiftOverflow = a.getStatus() != AppointmentStatus.CHECKED_IN
                && remainingSessionMin < requiredDurationMin
                && remainingSessionMin > -120;
        String serviceName = a.getService() != null ? a.getService().getServiceName() : "Khám & tư vấn tổng quát";
        return new AppointmentRow(a.getAppointmentId(), a.getAppointmentCode(), patientRow(a.getPatientProfile()),
                a.getExpectedTime(), a.getInitialSymptoms(),
                a.getDoctor() == null ? "Chưa chỉ định" : a.getDoctor().getFullName(),
                a.getStatus(), UUID.randomUUID().toString(), lateMinutes, canRevert,
                serviceName, requiredDurationMin, Math.max(0, remainingSessionMin), nearEndOfShiftOverflow);
    }

    private LocalTime resolveSessionEndTime(Appointment a) {
        if (a == null) {
            return LocalTime.of(17, 30);
        }
        PreferredSession session = a.getPreferredSession();
        if (staffShifts != null && a.getAppointmentDate() != null) {
            Long branchId = a.getBranch() != null ? a.getBranch().getBranchId() : null;
            List<StaffShift> candidates = List.of();
            if (a.getDoctor() != null && a.getDoctor().getStaffId() != null) {
                candidates = staffShifts.findByStaffAndDateAndStatus(a.getDoctor().getStaffId(), a.getAppointmentDate(), "ACTIVE");
            } else if (branchId != null) {
                candidates = staffShifts.findByBranchAndDateAndStatus(branchId, a.getAppointmentDate(), "ACTIVE");
            }
            if (candidates != null && !candidates.isEmpty()) {
                List<StaffShift> matching = candidates.stream()
                        .filter(s -> s != null && s.getEndTime() != null)
                        .filter(s -> branchId == null || s.getBranch() == null || branchId.equals(s.getBranch().getBranchId()))
                        .filter(s -> matchesPreferredSession(s, session))
                        .toList();
                LocalTime expected = a.getExpectedTime();
                if (expected != null) {
                    Optional<LocalTime> exactEnd = matching.stream()
                            .filter(s -> s.getStartTime() != null && !expected.isBefore(s.getStartTime()) && !expected.isAfter(s.getEndTime()))
                            .map(StaffShift::getEndTime)
                            .max(Comparator.naturalOrder());
                    if (exactEnd.isPresent()) {
                        return exactEnd.get();
                    }
                }
                Optional<LocalTime> sessionMaxEnd = matching.stream()
                        .map(StaffShift::getEndTime)
                        .max(Comparator.naturalOrder());
                if (sessionMaxEnd.isPresent()) {
                    return sessionMaxEnd.get();
                }
            }
        }
        if (session == PreferredSession.EVENING && a.getBranch() != null && a.getBranch().getClosingTime() != null) {
            return a.getBranch().getClosingTime();
        }
        return resolveSessionEndTime(session);
    }

    private LocalTime resolveSessionEndTime(com.cvdcms.entity.enums.PreferredSession session) {
        if (session == null) return LocalTime.of(17, 30);
        return switch (session) {
            case MORNING -> LocalTime.of(12, 0);
            case AFTERNOON -> LocalTime.of(17, 30);
            case EVENING -> LocalTime.of(21, 30);
            default -> LocalTime.of(17, 30);
        };
    }

    /**
     * TC-EDGE-02 Phương án 1: Chuyển lịch hẹn sang ca tiếp theo (Sáng -> Chiều, Chiều -> Tối, Tối -> Sáng hôm sau)
     * khi khách đến trễ gần hết ca trực và không đủ thời lượng làm thủ thuật chính.
     */
    @Transactional
    public String rescheduleToNextSession(HttpSession session, Long appointmentId) {
        ReceptionAccess.Scope scope = access.require(session);
        Appointment appointment = appointments.findById(appointmentId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
        Long branchId = appointment.getBranch().getBranchId();
        if (!scope.permits(branchId)) {
            throw error(HttpStatus.FORBIDDEN, "Không có quyền thao tác tại chi nhánh này.");
        }
        if (appointment.getStatus() == AppointmentStatus.CHECKED_IN
                || appointment.getStatus() == AppointmentStatus.COMPLETED
                || appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw error(HttpStatus.CONFLICT, "Không thể chuyển ca cho lịch hẹn ở trạng thái " + appointment.getStatus() + ".");
        }

        String oldSnap = snapshot(appointment);
        com.cvdcms.entity.enums.PreferredSession currentSession = appointment.getPreferredSession() != null
                ? appointment.getPreferredSession()
                : com.cvdcms.entity.enums.PreferredSession.MORNING;
        LocalDate newDate = appointment.getAppointmentDate() != null ? appointment.getAppointmentDate() : LocalDate.now(CLINIC_ZONE);
        com.cvdcms.entity.enums.PreferredSession nextSession;
        LocalTime nextTime;
        String nextLabel;
        switch (currentSession) {
            case MORNING -> {
                nextSession = com.cvdcms.entity.enums.PreferredSession.AFTERNOON;
                nextTime = LocalTime.of(13, 30);
                nextLabel = "Ca Chiều (13:30) hôm nay";
            }
            case AFTERNOON -> {
                nextSession = com.cvdcms.entity.enums.PreferredSession.EVENING;
                nextTime = LocalTime.of(18, 0);
                nextLabel = "Ca Tối (18:00) hôm nay";
            }
            case EVENING -> {
                newDate = newDate.plusDays(1);
                nextSession = com.cvdcms.entity.enums.PreferredSession.MORNING;
                nextTime = LocalTime.of(8, 30);
                nextLabel = "Ca Sáng (08:30) ngày mai";
            }
            default -> {
                nextSession = com.cvdcms.entity.enums.PreferredSession.AFTERNOON;
                nextTime = LocalTime.of(13, 30);
                nextLabel = "Ca Chiều (13:30) hôm nay";
            }
        }
        appointment.setAppointmentDate(newDate);
        appointment.setPreferredSession(nextSession);
        appointment.setExpectedTime(nextTime);
        appointment.syncExpectedEndTime();
        if (appointment.getStatus() == AppointmentStatus.PENDING || appointment.getStatus() == AppointmentStatus.NO_SHOW) {
            appointment.setStatus(AppointmentStatus.CONFIRMED);
        }
        appointments.saveAndFlush(appointment);
        recordHistory(appointment, scope.user().getUserId(), "RESCHEDULE_NEXT_SESSION",
                oldSnap, snapshot(appointment), "Chuyển sang " + nextLabel + " do khách đến gần hết ca trực");
        return "Đã chuyển lịch hẹn " + appointment.getAppointmentCode() + " sang " + nextLabel + ".";
    }

    /**
     * TC-EDGE-02 Phương án 2: Chỉ khám tổng quát / tư vấn sơ bộ (~20 phút) trong thời gian còn lại của ca
     * và ghi chú hẹn thủ thuật chính (mài răng / bọc sứ...) vào hôm sau.
     */
    @Transactional
    public VisitResult checkInQuickConsultation(HttpSession session, Long appointmentId, String symptoms, String requestKey) {
        ReceptionAccess.Scope scope = access.require(session);
        Appointment appointment = appointments.findById(appointmentId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
        Long branchId = appointment.getBranch().getBranchId();
        if (!scope.permits(branchId)) {
            throw error(HttpStatus.FORBIDDEN, "Không có quyền thao tác tại chi nhánh này.");
        }
        Branch branch = lockedBranches != null
                ? lockedBranches.findByIdForBooking(branchId).orElse(appointment.getBranch())
                : appointment.getBranch();

        LocalDateTime nowDateTime = LocalDateTime.now(CLINIC_ZONE);
        String baseSymptoms = symptoms != null && !symptoms.isBlank()
                ? symptoms.trim()
                : (appointment.getInitialSymptoms() != null ? appointment.getInitialSymptoms().trim() : "Khám tổng quát / tư vấn sơ bộ");
        String resolvedSymptoms = "[Tư vấn sơ bộ ~20p - Hẹn thủ thuật hôm sau] " + baseSymptoms;
        if (resolvedSymptoms.length() > 500) {
            resolvedSymptoms = resolvedSymptoms.substring(0, 500);
        }

        Visit visit = newVisit(appointment.getPatientProfile(), branch, VisitType.WALK_IN,
                appointment.getAppointmentId(), resolvedSymptoms, nowDateTime, false, false);
        visit.setPrimaryDoctor(appointment.getDoctor());
        visit.setNotes("[TC-EDGE-02] Bệnh nhân đến gần hết ca trực – chỉ khám tổng quát/tư vấn sơ bộ ~20 phút, hẹn thực hiện thủ thuật chính vào hôm sau.");
        autoAssignDoctorOnCheckIn(branch, visit, nowDateTime);
        visits.saveAndFlush(visit);

        if (appointment.getStatus() == AppointmentStatus.PENDING || appointment.getStatus() == AppointmentStatus.CONFIRMED) {
            appointment.setStatus(AppointmentStatus.CHECKED_IN);
            appointments.saveAndFlush(appointment);
        }
        if (queueCoordinator != null) {
            queueCoordinator.issueTicketForVisitIfEligible(visit.getVisitId(), scope.user().getUserId());
        }
        audit(session, branch, "QUICK_CONSULT_CHECK_IN", visit,
                Map.of("appointmentId", appointmentId, "visitCode", visit.getVisitCode(), "mode", "QUICK_CONSULT_20M"));
        notifyCheckInSuccess(visit, appointment);
        return result(visit);
    }

    private void notifyCheckInSuccess(Visit visit, Appointment appointment) {
        if (notificationRepository == null || visit == null) {
            return;
        }
        try {
            PatientProfile patient = visit.getPatientProfile();
            Branch branch = visit.getBranch();
            StaffProfile doctor = visit.getPrimaryDoctor() != null
                    ? visit.getPrimaryDoctor()
                    : (appointment != null ? appointment.getDoctor() : null);

            String visitCode = visit.getVisitCode() != null ? visit.getVisitCode() : ("#" + visit.getVisitId());
            String branchName = branch != null && branch.getBranchName() != null ? branch.getBranchName() : "phòng khám";
            Long branchId = branch != null ? branch.getBranchId() : null;
            String docName = doctor != null && doctor.getFullName() != null ? doctor.getFullName() : null;
            String apptSuffix = (appointment != null && appointment.getAppointmentCode() != null)
                    ? " (Lịch hẹn #" + appointment.getAppointmentCode() + ")"
                    : "";

            if (patient != null && patient.getUser() != null) {
                SystemNotification patientNotif = new SystemNotification();
                patientNotif.setUser(patient.getUser());
                patientNotif.setTitle("Tiếp đón thành công — Lượt khám " + visitCode);
                patientNotif.setMessage("Quý khách đã được tiếp đón tại " + branchName + apptSuffix
                        + (docName != null ? " với Bác sĩ " + docName : "")
                        + ". Vui lòng chờ gọi tên vào phòng khám.");
                patientNotif.setNotificationType(NotificationType.APPOINTMENT);
                patientNotif.setActionUrl("/portal/appointments");
                patientNotif.setBranchId(branchId);
                notificationRepository.save(patientNotif);
            }

            if (doctor != null && doctor.getUser() != null) {
                String patientName = patient != null && patient.getFullName() != null ? patient.getFullName() : "Bệnh nhân";
                SystemNotification docNotif = new SystemNotification();
                docNotif.setUser(doctor.getUser());
                docNotif.setTitle("Bệnh nhân đã tiếp đón — Lượt khám " + visitCode);
                docNotif.setMessage("Bệnh nhân " + patientName + " đã hoàn tất check-in tại " + branchName
                        + apptSuffix + " và đang chờ khám.");
                docNotif.setNotificationType(NotificationType.APPOINTMENT);
                docNotif.setActionUrl("/doctor/daily-visits");
                docNotif.setBranchId(branchId);
                notificationRepository.save(docNotif);
            }
        } catch (Exception ignored) {
        }
    }

    private VisitRow visitRow(Visit v, Map<Long, QueueTicket> ticketMap) {
        return visitRow(v, ticketMap, Map.of());
    }

    private VisitRow visitRow(Visit v, Map<Long, QueueTicket> ticketMap, Map<Long, Appointment> appointmentById) {
        QueueTicket t = ticketMap != null ? ticketMap.get(v.getVisitId()) : null;
        String doctorName = v.getPrimaryDoctor() != null ? v.getPrimaryDoctor().getFullName()
                : (t != null && t.getVisit() != null && t.getVisit().getPrimaryDoctor() != null ? t.getVisit().getPrimaryDoctor().getFullName() : null);
        boolean isEmergency = Boolean.TRUE.equals(v.getIsEmergency())
                || v.getVisitType() == VisitType.EMERGENCY
                || (t != null && Boolean.TRUE.equals(t.getIsEmergency()));
        boolean isBookedOnTime = Boolean.TRUE.equals(v.getIsBookedAndOnTime());
        boolean isEarlyWaiting = false;
        if (!isEmergency && !isBookedOnTime && v.getVisitType() == VisitType.APPOINTMENT) {
            Appointment linkedAppt = null;
            if (v.getAppointmentId() != null) {
                linkedAppt = appointmentById != null ? appointmentById.get(v.getAppointmentId()) : null;
                if (linkedAppt == null && appointments != null) {
                    linkedAppt = appointments.findById(v.getAppointmentId()).orElse(null);
                }
            }
            boolean isFlexibleSessionAppt = (linkedAppt != null && linkedAppt.getExpectedTime() == null)
                    || (t != null && t.getPriorityReason() != null
                        && t.getPriorityReason().toLowerCase(Locale.ROOT).contains("linh hoạt"));
            if (isFlexibleSessionAppt) {
                isBookedOnTime = true;
            } else if (t != null && t.getPriorityReason() != null
                    && t.getPriorityReason().toUpperCase(Locale.ROOT).contains("EARLY_WAITING")) {
                isEarlyWaiting = true;
            } else if (v.getCheckInAt() != null && linkedAppt != null
                    && linkedAppt.getExpectedTime() != null && linkedAppt.getAppointmentDate() != null) {
                LocalDateTime earlyCutoff = LocalDateTime.of(linkedAppt.getAppointmentDate(), linkedAppt.getExpectedTime())
                        .minusMinutes(com.cvdcms.service.AppointmentSlotService.GRACE_PERIOD_MINUTES);
                isEarlyWaiting = v.getCheckInAt().isBefore(earlyCutoff);
            }
        }
        boolean isPriority = isEmergency || isBookedOnTime
                || (t != null && Boolean.TRUE.equals(t.getIsPriority()))
                || (v.getNotes() != null && v.getNotes().contains("ƯU TIÊN"));
        boolean canRevert = v.getAppointmentId() != null && canRevertVisit(v);
        return new VisitRow(v.getVisitId(), v.getVisitCode(), patientRow(v.getPatientProfile()),
                v.getVisitType(), v.getStatus(), v.getCheckInAt(), v.getInitialSymptoms(),
                t != null ? t.getTicketId() : null,
                t != null ? t.getDisplayNumber() : null,
                doctorName,
                isPriority,
                isEmergency,
                isBookedOnTime,
                isEarlyWaiting,
                v.getAppointmentId(),
                canRevert);
    }

    private VisitRow visitRow(Visit v) {
        return new VisitRow(v.getVisitId(), v.getVisitCode(), patientRow(v.getPatientProfile()),
                v.getVisitType(), v.getStatus(), v.getCheckInAt(), v.getInitialSymptoms());
    }

    public record VisitResult(Long id, String code, String patientName, String branchName,
                              VisitType type, VisitStatus status, LocalDateTime checkedInAt) { }
    public record PatientRow(Long id, String code, String name, LocalDate dob, String phone,
                             boolean allergies, String allergyDetails, boolean underlyingDisease,
                             String underlyingDiseaseDetails, boolean crossBranch) {
        public PatientRow(Long id, String code, String name, LocalDate dob, String phone,
                          boolean allergies, String allergyDetails, boolean underlyingDisease,
                          String underlyingDiseaseDetails) {
            this(id, code, name, dob, phone, allergies, allergyDetails, underlyingDisease, underlyingDiseaseDetails, false);
        }
    }
    public record AppointmentRow(Long id, String code, PatientRow patient, LocalTime expectedTime,
                                 String symptoms, String doctorName, AppointmentStatus status, String requestKey,
                                 long lateMinutes, boolean canRevert,
                                 String serviceName, int requiredDurationMinutes, long remainingSessionMinutes,
                                 boolean nearEndOfShiftOverflow) {
        public AppointmentRow(Long id, String code, PatientRow patient, LocalTime expectedTime,
                              String symptoms, String doctorName, AppointmentStatus status, String requestKey,
                              long lateMinutes, boolean canRevert) {
            this(id, code, patient, expectedTime, symptoms, doctorName, status, requestKey, lateMinutes, canRevert,
                    "Khám & tư vấn tổng quát", 30, 999L, false);
        }
        public AppointmentRow(Long id, String code, PatientRow patient, LocalTime expectedTime,
                              String symptoms, String doctorName, AppointmentStatus status, String requestKey,
                              long lateMinutes) {
            this(id, code, patient, expectedTime, symptoms, doctorName, status, requestKey, lateMinutes,
                    status == AppointmentStatus.CHECKED_IN, "Khám & tư vấn tổng quát", 30, 999L, false);
        }
    }
    public record VisitRow(Long id, String code, PatientRow patient, VisitType type,
                           VisitStatus status, LocalDateTime checkedInAt, String symptoms,
                           Long ticketId, String ticketDisplayNumber, String doctorName,
                           boolean priority, boolean emergency, boolean bookedAndOnTime,
                           boolean earlyWaiting, Long appointmentId, boolean canRevert) {
        public VisitRow(Long id, String code, PatientRow patient, VisitType type,
                        VisitStatus status, LocalDateTime checkedInAt, String symptoms,
                        Long ticketId, String ticketDisplayNumber, String doctorName,
                        boolean priority, boolean emergency, boolean bookedAndOnTime,
                        boolean earlyWaiting) {
            this(id, code, patient, type, status, checkedInAt, symptoms, ticketId, ticketDisplayNumber,
                    doctorName, priority, emergency, bookedAndOnTime, earlyWaiting, null, false);
        }
        public VisitRow(Long id, String code, PatientRow patient, VisitType type,
                        VisitStatus status, LocalDateTime checkedInAt, String symptoms,
                        Long ticketId, String ticketDisplayNumber, String doctorName,
                        boolean priority, boolean emergency, boolean bookedAndOnTime) {
            this(id, code, patient, type, status, checkedInAt, symptoms, ticketId, ticketDisplayNumber,
                    doctorName, priority, emergency, bookedAndOnTime, false);
        }
        public VisitRow(Long id, String code, PatientRow patient, VisitType type,
                        VisitStatus status, LocalDateTime checkedInAt, String symptoms,
                        Long ticketId, String ticketDisplayNumber, String doctorName,
                        boolean priority, boolean emergency) {
            this(id, code, patient, type, status, checkedInAt, symptoms, ticketId, ticketDisplayNumber,
                    doctorName, priority, emergency, false, false);
        }
        public VisitRow(Long id, String code, PatientRow patient, VisitType type,
                        VisitStatus status, LocalDateTime checkedInAt, String symptoms) {
            this(id, code, patient, type, status, checkedInAt, symptoms, null, null, null, false, false, false, false);
        }
        public int queueTierRank() {
            if (emergency) return 1;
            if (bookedAndOnTime) return 2;
            if (type == VisitType.WALK_IN) return 3;
            return 4;
        }
    }


    public record Dashboard(Long branchId, String branchName, LocalDate day, List<Branch> branches,
                            List<AppointmentRow> appointments, List<VisitRow> visits, List<PatientRow> matches,
                            String query, String walkInKey, String datePreset, String walkInWarning) {
        public Dashboard(Long branchId, String branchName, LocalDate day, List<Branch> branches,
                         List<AppointmentRow> appointments, List<VisitRow> visits, List<PatientRow> matches,
                         String query, String walkInKey, String datePreset) {
            this(branchId, branchName, day, branches, appointments, visits, matches, query, walkInKey, datePreset, null);
        }
        public Dashboard(Long branchId, String branchName, LocalDate day, List<Branch> branches,
                         List<AppointmentRow> appointments, List<VisitRow> visits, List<PatientRow> matches,
                         String query, String walkInKey) {
            this(branchId, branchName, day, branches, appointments, visits, matches, query, walkInKey, "TODAY", null);
        }
    }
}
