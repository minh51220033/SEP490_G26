package com.cvdcms.service;

import com.cvdcms.repository.ClinicResourceRepository;
import com.cvdcms.repository.DispatchBranchRepository;
import com.cvdcms.repository.DispatchDoctorRepository;
import com.cvdcms.repository.DispatchTicketRepository;
import com.cvdcms.repository.DispatchVisitRepository;
import com.cvdcms.repository.ReceptionAuditRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.security.ReceptionAccess;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.AppointmentRepository;
import com.cvdcms.service.ClinicalExaminationBootstrapService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DispatchService {
    public static final int MAX_DOCTOR_QUEUE_LIMIT = 8;
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private Clock clock = Clock.system(ZONE);
    private final ReceptionAccess access;
    private final DispatchVisitRepository visits;
    private final DispatchDoctorRepository doctors;
    private final StaffShiftRepository staffShifts;
    private final ClinicResourceRepository resources;
    private final DispatchTicketRepository tickets;
    private final DispatchBranchRepository branches;
    private final ReceptionAuditRepository audits;
    private final AppointmentRepository appointments;
    private final ClinicalExaminationBootstrapService examinations;
    private final ObjectMapper mapper;

    @Autowired(required = false)
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    private com.cvdcms.service.ClinicQueueCoordinatorService queueCoordinator;

    @Autowired(required = false)
    private com.cvdcms.service.DoctorClinicalCapabilityService capabilityService;

    public void setClock(Clock clock) {
        this.clock = clock != null ? clock : Clock.system(ZONE);
    }

    @Autowired
    public DispatchService(ReceptionAccess access, DispatchVisitRepository visits, DispatchDoctorRepository doctors,
            StaffShiftRepository staffShifts, ClinicResourceRepository resources,
            DispatchTicketRepository tickets, DispatchBranchRepository branches, ReceptionAuditRepository audits,
            AppointmentRepository appointments, ClinicalExaminationBootstrapService examinations,
            @Autowired(required = false) ObjectMapper mapper) {
        this.access = access; this.visits = visits; this.doctors = doctors; this.staffShifts = staffShifts;
        this.resources = resources; this.tickets = tickets; this.branches = branches; this.audits = audits;
        this.appointments = appointments;
        this.examinations = examinations;
        this.mapper = mapper != null ? mapper : new ObjectMapper();
    }

    public DispatchService(ReceptionAccess access, DispatchVisitRepository visits, DispatchDoctorRepository doctors,
            StaffShiftRepository staffShifts, ClinicResourceRepository resources,
            DispatchTicketRepository tickets, DispatchBranchRepository branches, ReceptionAuditRepository audits,
            AppointmentRepository appointments, ClinicalExaminationBootstrapService examinations) {
        this(access, visits, doctors, staffShifts, resources, tickets, branches, audits, appointments, examinations, new ObjectMapper());
    }

    @Transactional
    public Board board(HttpSession session, Long requestedBranch) {
        return board(session, requestedBranch, null);
    }

    @Transactional
    public Board board(HttpSession session, Long requestedBranch, LocalDate requestedDay) {
        return board(session, requestedBranch, requestedDay, "DAY", false);
    }

    @Transactional
    public Board board(HttpSession session, Long requestedBranch, LocalDate requestedDay, String datePreset, boolean includeAllStatuses) {
        var scope = access.require(session);
        List<Branch> options = branches.findAll().stream()
                .filter(b -> Boolean.TRUE.equals(b.getIsActive()) && scope.permits(b.getBranchId()))
                .sorted(Comparator.comparing(Branch::getBranchName)).toList();
        if (options.isEmpty()) throw fail(HttpStatus.FORBIDDEN, "Không có chi nhánh được phân công.");
        Long branchId = requestedBranch == null ? options.get(0).getBranchId() : requestedBranch;
        checkBranch(session, branchId);
        LocalDate day = requestedDay != null ? requestedDay : LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        String preset = datePreset == null ? "DAY" : datePreset.trim().toUpperCase();
        List<Visit> dayVisits;
        if ("THIS_WEEK".equals(preset)) {
            LocalDate startOfWeek = day.with(DayOfWeek.MONDAY);
            dayVisits = visits.today(branchId, startOfWeek.atStartOfDay(), startOfWeek.plusDays(7).atStartOfDay());
        } else if ("THIS_MONTH".equals(preset)) {
            LocalDate startOfMonth = day.withDayOfMonth(1);
            dayVisits = visits.today(branchId, startOfMonth.atStartOfDay(), startOfMonth.plusMonths(1).atStartOfDay());
        } else if ("ALL".equals(preset)) {
            dayVisits = visits.allByBranch(branchId);
        } else {
            dayVisits = visits.today(branchId, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        }
        List<StaffShift> todaySchedules = staffShifts.findByBranchAndDateAndStatus(branchId, day, "ACTIVE");
        Map<Long, LocalTime> shiftStarts = new HashMap<>();
        Map<Long, List<StaffShift>> doctorSchedules = todaySchedules.stream()
                .filter(s -> s.getStaff() != null && s.getStartTime() != null)
                .collect(Collectors.groupingBy(s -> s.getStaff().getStaffId()));
        for (Map.Entry<Long, List<StaffShift>> entry : doctorSchedules.entrySet()) {
            List<StaffShift> list = entry.getValue();
            StaffShift active = list.stream()
                    .filter(s -> {
                        LocalTime st = s.getStartTime();
                        LocalTime et = s.getEndTime();
                        return st != null && et != null && !now.isBefore(st) && !now.isAfter(et);
                    })
                    .findFirst()
                    .orElseGet(() -> list.stream()
                            .filter(s -> s.getStartTime() != null && s.getStartTime().isAfter(now))
                            .min(Comparator.comparing(StaffShift::getStartTime))
                            .orElse(list.get(0)));
            if (active != null && active.getStartTime() != null) {
                shiftStarts.put(entry.getKey(), active.getStartTime());
            }
        }
        List<StaffProfile> availableDoctors = findAvailableDoctors(branchId, day, now);
        Map<Long, StaffProfile> doctorMap = new LinkedHashMap<>();
        for (StaffProfile d : availableDoctors) {
            doctorMap.put(d.getStaffId(), d);
        }
        for (Visit v : dayVisits) {
            if (v != null && v.getStatus() != VisitStatus.CANCELLED
                    && (includeAllStatuses || isWaitingDispatchVisit(v))
                    && v.getPrimaryDoctor() != null) {
                doctorMap.putIfAbsent(v.getPrimaryDoctor().getStaffId(), v.getPrimaryDoctor());
            }
        }
        List<DoctorOption> doctorRows = doctorMap.values().stream()
                .map(d -> {
                    long w = load(d.getStaffId(), branchId, day, -1L);
                    LocalTime st = shiftStarts.get(d.getStaffId());
                    String stStr = st != null ? st.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) : null;
                    return new DoctorOption(d.getStaffId(), d.getFullName(), w, w >= MAX_DOCTOR_QUEUE_LIMIT, stStr, MAX_DOCTOR_QUEUE_LIMIT);
                })
                .sorted(Comparator.comparingLong(DoctorOption::waiting).thenComparing(DoctorOption::name)).toList();
        Map<Long, DoctorRequest> requests = new HashMap<>();
        List<Long> appointmentIds = dayVisits.stream().map(Visit::getAppointmentId).filter(Objects::nonNull).distinct().toList();
        appointments.findAllById(appointmentIds).forEach(a -> {
            if (a.getDoctor() != null) requests.put(a.getAppointmentId(),
                    new DoctorRequest(a.getDoctor().getStaffId(), a.getDoctor().getFullName(),
                            doctorRows.stream().anyMatch(d -> d.id().equals(a.getDoctor().getStaffId()))));
        });
        List<QueueTicket> dayTickets = new ArrayList<>(tickets.board(branchId, day, QueueType.EXAM));
        Map<Long, String> issued = new HashMap<>();
        Map<Long, Long> ticketIds = new HashMap<>();
        dayTickets.forEach(t -> {
            if (t.getVisit() != null) {
                issued.put(t.getVisit().getVisitId(), t.getDisplayNumber());
                ticketIds.put(t.getVisit().getVisitId(), t.getTicketId());
            }
        });

        List<TicketRow> queue = dayTickets.stream().map(this::ticketRow).toList();
        List<ClinicResource> activeRooms = resources.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                branchId, ClinicResourceType.ROOM, RoomStatus.ACTIVE.name());
        List<ClinicResource> branchChairs = resources.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                branchId, ClinicResourceType.DENTAL_CHAIR);

        Map<Long, String> roomLookup = new HashMap<>();
        for (ClinicResource r : activeRooms) {
            roomLookup.put(r.getRoomId(), r.getRoomName());
        }
        Map<Long, String> chairLookup = new HashMap<>();
        Map<Long, String> chairRoomLookup = new HashMap<>();
        for (ClinicResource c : branchChairs) {
            chairLookup.put(c.getChairId(), c.getChairName());
            if (c.getRoom() != null && c.getRoom().getRoomName() != null) {
                chairRoomLookup.put(c.getChairId(), c.getRoom().getRoomName());
            }
        }
        String defaultRoomName = !activeRooms.isEmpty() ? activeRooms.get(0).getRoomName() : "Phòng khám Nha khoa";

        // Khi includeAllStatuses = true, giữ tất cả lượt khám không bị hủy để lọc Trạng thái Đang khám / Hoàn thành.
        // Đẩy các lượt đang chờ (WAITING / WAITING_RESULT) lên trước, và đẩy vãng lai chưa gán BS xuống sau trong nhóm chờ.
        List<Visit> sortedVisits = dayVisits.stream()
                .filter(v -> includeAllStatuses ? (v != null && v.getStatus() != VisitStatus.CANCELLED) : Board.isWaitingDispatchVisit(v))
                .sorted(Comparator.comparing((Visit v) -> Board.isWaitingDispatchVisit(v) ? 0 : 1)
                        .thenComparing((Visit v) -> v.getPrimaryDoctor() == null ? 1 : 0)
                        .thenComparingInt((Visit v) -> DispatchService.visitQueueTierRank(v) == 1 ? 0 : 1)
                        .thenComparing((Visit v) -> v.getStatus() == VisitStatus.WAITING_RESULT ? 0 : 1)
                        .thenComparingInt(DispatchService::visitQueueTierRank)
                        .thenComparing(Visit::getCheckInAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Visit::getVisitId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        // Tính toán thứ tự vào khám cụ thể theo từng bác sĩ (Doctor Queue Order) & Map Phòng/Ghế
        Map<Long, DoctorQueueInfo> queueInfo = new HashMap<>();
        Map<Long, Integer> doctorWaitingCounter = new HashMap<>();
        Map<Long, String> visitRoomNames = new HashMap<>();
        Map<Long, String> visitChairNames = new HashMap<>();

        for (Visit v : sortedVisits) {
            String rName = v.getRoomId() != null ? roomLookup.get(v.getRoomId()) : null;
            if (rName == null && v.getChairId() != null) {
                rName = chairRoomLookup.get(v.getChairId());
            }
            visitRoomNames.put(v.getVisitId(), rName != null ? rName : "Chưa xếp phòng");

            String cName = v.getChairId() != null ? chairLookup.get(v.getChairId()) : null;
            visitChairNames.put(v.getVisitId(), cName != null ? cName : "Chưa xếp ghế");

            if (!Board.isWaitingDispatchVisit(v)) {
                String docName = v.getPrimaryDoctor() != null ? v.getPrimaryDoctor().getFullName() : "Chưa phân BS";
                if (v.getStatus() == VisitStatus.IN_EXAM || v.getStatus() == VisitStatus.IN_TREATMENT) {
                    queueInfo.put(v.getVisitId(), new DoctorQueueInfo(999, "Đang khám", "badge bg-primary text-white", docName));
                } else {
                    queueInfo.put(v.getVisitId(), new DoctorQueueInfo(1000, "Hoàn thành", "badge bg-success text-white", docName));
                }
            } else if (v.getPrimaryDoctor() == null) {
                queueInfo.put(v.getVisitId(), new DoctorQueueInfo(-1, "Chưa xếp hàng", "badge bg-warning-subtle text-warning-emphasis border border-warning-subtle", "Chưa phân BS"));
            } else {
                String docName = v.getPrimaryDoctor().getFullName();
                int pos = doctorWaitingCounter.merge(v.getPrimaryDoctor().getStaffId(), 1, Integer::sum);
                boolean isEmergency = v.getVisitType() == VisitType.EMERGENCY;
                boolean isPriority = (issued.get(v.getVisitId()) != null && issued.get(v.getVisitId()).startsWith("P-"))
                        || (v.getNotes() != null && v.getNotes().contains("ƯU TIÊN"))
                        || v.getStatus() == VisitStatus.WAITING_RESULT;
                if (isEmergency) {
                    queueInfo.put(v.getVisitId(), new DoctorQueueInfo(pos, "Cấp cứu (#" + pos + ")", "badge bg-danger text-white fw-bold", docName));
                } else if (isPriority) {
                    queueInfo.put(v.getVisitId(), new DoctorQueueInfo(pos, "Ưu tiên (#" + pos + ")", "badge bg-warning text-dark fw-bold", docName));
                } else if (pos == 1) {
                    queueInfo.put(v.getVisitId(), new DoctorQueueInfo(pos, "Chờ #1 (Tiếp theo)", "badge bg-info-subtle text-info-emphasis border border-info-subtle fw-semibold", docName));
                } else {
                    queueInfo.put(v.getVisitId(), new DoctorQueueInfo(pos, "Chờ #" + pos, "badge bg-light text-secondary border", docName));
                }
            }
        }

        return new Board(branchId, options, sortedVisits, doctorRows,
                activeRooms, branchChairs, queue, day, requests, issued,
                sortedVisits.stream().filter(v -> v.getPrimaryDoctor() == null && Board.isWaitingDispatchVisit(v)).toList(),
                Board.buildDoctorVisits(sortedVisits, doctorRows),
                Board.buildHandedOverVisits(sortedVisits, doctorRows),
                queueInfo, ticketIds, visitRoomNames, visitChairNames);
    }

    @Transactional
    public QueueTicket completeDispatchAndIssueTicket(HttpSession session, Long branchId, Long visitId,
            Long doctorId, Long roomId, Long chairId, boolean priority, String reason, String note) {
        Visit existing = visits.findById(visitId).orElse(null);
        StaffProfile prevDoctor = existing != null ? existing.getPrimaryDoctor() : null;
        Long prevRoom = existing != null ? existing.getRoomId() : null;
        Long prevChair = existing != null ? existing.getChairId() : null;
        String prevNotes = existing != null ? existing.getNotes() : null;
        VisitStatus prevStatus = existing != null ? existing.getStatus() : null;

        try {
            assign(session, branchId, visitId, doctorId, roomId, chairId, reason, note);
            QueueTicket ticket = issue(session, branchId, visitId, priority, reason);
            Visit target = ticket != null && ticket.getVisit() != null ? ticket.getVisit() : visits.findById(visitId).orElse(existing);
            if (target != null && target.getStatus() != VisitStatus.WAITING && target.getStatus() != VisitStatus.WAITING_RESULT) {
                target.setStatus(VisitStatus.WAITING);
                visits.save(target);
            }
            return ticket;
        } catch (RuntimeException ex) {
            Visit target = visits.findById(visitId).orElse(existing);
            if (target != null) {
                target.setPrimaryDoctor(prevDoctor);
                target.setRoomId(prevRoom);
                target.setChairId(prevChair);
                target.setNotes(prevNotes);
                if (prevStatus != null) {
                    target.setStatus(prevStatus);
                }
            }
            throw ex;
        }
    }

    @Transactional
    public QueueTicket completeDispatchAndIssueTicket(HttpSession session, Long branchId, Long visitId,
            Long doctorId, Long roomId, Long chairId, boolean priority, String reason) {
        return completeDispatchAndIssueTicket(session, branchId, visitId, doctorId, roomId, chairId, priority, reason, null);
    }

    @Transactional(readOnly = true)
    public boolean canAssignDoctor(HttpSession session) {
        ReceptionAccess.Scope scope = access.require(session);
        return scope.admin() || access.canAssignDoctor(scope);
    }

    @Transactional
    public void assign(HttpSession session, Long branchId, Long visitId, Long doctorId, Long roomId, Long chairId,
            String reason) {
        ReceptionAccess.Scope scope = access.require(session);
        Branch branchObj = branch(scope, branchId);
        if (doctorId != null && !(scope.admin() || access.canAssignDoctor(scope))) {
            throw fail(HttpStatus.FORBIDDEN,
                    "Lễ tân không được tự ý chọn hoặc đổi bác sĩ thủ công. Hệ thống sẽ tự động phân bổ bác sĩ.");
        }
        Visit visit = visit(branchId, visitId);
        if (visit.getStatus() != VisitStatus.WAITING && visit.getStatus() != VisitStatus.WAITING_RESULT)
            throw fail(HttpStatus.CONFLICT, "Chỉ phân công lượt khám đang chờ hoặc chờ kết quả cận lâm sàng.");
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        boolean isEmergency = Boolean.TRUE.equals(visit.getIsEmergency()) || visit.getVisitType() == VisitType.EMERGENCY;
        if (!isEmergency && branchObj != null && branchObj.getClosingTime() != null && !now.isBefore(branchObj.getClosingTime())) {
            throw fail(HttpStatus.CONFLICT, "Chi nhánh đã đóng cửa, không thể điều phối tiếp nhận khám.");
        }
        List<StaffProfile> available = findAvailableDoctors(branchId, today, now, isEmergency);
        if (available.isEmpty()) {
            throw fail(HttpStatus.CONFLICT, isEmergency
                    ? "Chi nhánh hiện chưa có bác sĩ nào được phân công trực trong ngày để tiếp nhận cấp cứu."
                    : "Chi nhánh hiện không có bác sĩ nào đang trong ca trực (hoặc chưa chấm công vào ca).");
        }
        Long targetServiceId = resolveServiceIdForVisit(visit);
        List<StaffProfile> serviceEligible = filterDoctorsByServiceCapability(branchId, available, targetServiceId, today, now, isEmergency);
        Long requestedDoctor = requestedDoctor(visit);
        boolean preserveUnavailableRequestedDoctor = false;
        if (doctorId == null) {
            List<StaffProfile> pool = serviceEligible;
            Long existingDoctorId = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
            if (existingDoctorId != null && pool.stream().anyMatch(d -> d.getStaffId().equals(existingDoctorId))) {
                doctorId = existingDoctorId;
            } else if (isEmergency && !pool.isEmpty()) {
                doctorId = findEmergencyDoctor(pool, branchId, today, visitId);
            } else if (requestedDoctor != null) {
                doctorId = requestedDoctor;
                if (available.stream().noneMatch(d -> d.getStaffId().equals(requestedDoctor))) {
                    preserveUnavailableRequestedDoctor = true;
                }
            } else {
                boolean hasAnyInWindowShift = hasAnyDoctorInActiveShiftWindow(branchId, today, now);
                doctorId = pool.stream()
                        .min(Comparator.comparingLong((StaffProfile d) -> load(d.getStaffId(), branchId, today, visitId))
                                .thenComparing(StaffProfile::getStaffId))
                        .map(StaffProfile::getStaffId)
                        .orElseThrow(() -> fail(HttpStatus.CONFLICT,
                                !isEmergency && !hasAnyInWindowShift
                                        ? "Hiện đang ngoài khung giờ ca trực (giờ nghỉ trưa hoặc chưa đến ca kế tiếp). Vui lòng chờ đến ca trực tiếp theo hoặc chuyển sang Cấp cứu nếu khẩn cấp."
                                        : "Hiện không có bác sĩ trực phù hợp chuyên môn dịch vụ này tại chi nhánh."));
            }
        }
        final Long selectedDoctor = doctorId;
        if (!preserveUnavailableRequestedDoctor && available.stream().noneMatch(d -> d.getStaffId().equals(selectedDoctor)))
            throw fail(HttpStatus.CONFLICT, "Bác sĩ không có phân công hoặc ca làm việc hợp lệ tại chi nhánh.");
        if (!preserveUnavailableRequestedDoctor && selectedDoctor != null && capabilityService != null) {
            if (targetServiceId != null) {
                var cap = capabilityService.checkDoctorServicePermission(branchId, selectedDoctor, targetServiceId);
                if (!cap.allowed()) {
                    throw fail(HttpStatus.CONFLICT, cap.message());
                }
            } else if (!capabilityService.canDoctorServeGeneralExamVisit(branchId, selectedDoctor)) {
                throw fail(HttpStatus.CONFLICT,
                        "Bác sĩ được chọn chỉ phụ trách chuyên môn cận lâm sàng, không tiếp nhận lượt khám tổng quát này.");
            }
        }
        Long previousDoctor = visit.getPrimaryDoctor() == null ? null : visit.getPrimaryDoctor().getStaffId();
        boolean overridesRequest = requestedDoctor != null && !requestedDoctor.equals(doctorId);
        boolean transfersQueue = previousDoctor != null && !previousDoctor.equals(doctorId);
        if (transfersQueue) {
            throw fail(HttpStatus.CONFLICT,
                    "Không hỗ trợ đổi bác sĩ tại bàn điều phối. Việc chuyển bác sĩ phụ trách do bác sĩ điều trị thực hiện trong màn hình khám bệnh.");
        }

        // Ràng buộc chống quá tải khi phân công hoặc chuyển bác sĩ
        if (selectedDoctor != null && (previousDoctor == null || transfersQueue)) {
            long targetLoad = load(selectedDoctor, branchId, today, visitId);
            if (targetLoad >= MAX_DOCTOR_QUEUE_LIMIT) {
                StaffProfile targetDoc = doctors.findById(selectedDoctor).orElse(null);
                String docName = targetDoc != null ? targetDoc.getFullName() : "này";
                throw fail(HttpStatus.CONFLICT, "Bác sĩ " + docName
                        + " hiện đang có " + targetLoad + " bệnh nhân chờ, đã đạt giới hạn tiếp nhận tối đa trong ca ("
                        + MAX_DOCTOR_QUEUE_LIMIT + " lượt). Vui lòng chọn bác sĩ khác để tránh quá tải.");
            }
        }

        String normalizedReason = reason == null ? "" : reason.trim();
        if ((overridesRequest || transfersQueue) && (normalizedReason.length() < 10 || normalizedReason.length() > 255)) {
            throw fail(HttpStatus.BAD_REQUEST, "Đổi bác sĩ yêu cầu hoặc chuyển hàng chờ cần lý do từ 10 đến 255 ký tự.");
        }
        StaffProfile doctor = doctors.findById(doctorId).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Không tìm thấy bác sĩ."));
        Long effectiveRoom = roomId;
        if (chairId == null) {
            // Tự động tìm ghế khả dụng tuân thủ phân ca ghế/phòng của bác sĩ và yêu cầu phòng của dịch vụ
            ClinicResource pickedChair = pickChairForDoctorAtDispatch(branchId, visitId, doctorId, effectiveRoom, targetServiceId, today, now);
            if (pickedChair != null) {
                chairId = pickedChair.getChairId();
                effectiveRoom = pickedChair.getRoom().getRoomId();
            }
        }
        if (chairId != null) {
            ClinicResource chair = resources.findByResourceIdAndResourceType(chairId, ClinicResourceType.DENTAL_CHAIR)
                    .orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Không tìm thấy ghế."));
            if (!chair.getBranch().getBranchId().equals(branchId) || chair.getRoom() == null
                    || chair.getChairStatus() != ChairStatus.AVAILABLE)
                throw fail(HttpStatus.CONFLICT, "Ghế phải đang hoạt động và thuộc phòng tại chi nhánh.");
            if (effectiveRoom == null) effectiveRoom = chair.getRoom().getRoomId();
            if (!effectiveRoom.equals(chair.getRoom().getRoomId()))
                throw fail(HttpStatus.CONFLICT, "Ghế không thuộc phòng đã chọn.");
            if (visits.occupiedChair(chairId, visitId, Set.of(VisitStatus.IN_EXAM, VisitStatus.IN_TREATMENT)) > 0
                    || tickets.countHoldingChair(branchId, today, chairId, visitId) > 0)
                throw fail(HttpStatus.CONFLICT, "Ghế đang được sử dụng cho lượt khám khác.");
        }
        if (effectiveRoom != null) {
            ClinicResource room = resources.findByResourceIdAndResourceType(effectiveRoom, ClinicResourceType.ROOM)
                    .orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Không tìm thấy phòng."));
            if (!room.getBranch().getBranchId().equals(branchId) || room.getRoomStatus() != RoomStatus.ACTIVE)
                throw fail(HttpStatus.CONFLICT, "Phòng không hoạt động tại chi nhánh.");
        }
        String old = "doctor=" + (visit.getPrimaryDoctor() == null ? "" : visit.getPrimaryDoctor().getStaffId())
                + ",room=" + visit.getRoomId() + ",chair=" + visit.getChairId();
        visit.setPrimaryDoctor(doctor); visit.setRoomId(effectiveRoom); visit.setChairId(chairId);
        visits.save(visit);
        if (transfersQueue) {
            examinations.syncDoctorOnQueueTransfer(visit.getVisitId(), doctor);
        } else {
            examinations.ensureForAssignedVisit(visit.getVisitId());
        }
        audit(session, visit, transfersQueue ? "TRANSFER_DOCTOR_QUEUE" : "ASSIGN_VISIT", old,
                "doctor=" + doctorId + ",room=" + effectiveRoom + ",chair=" + chairId
                        + (normalizedReason.isEmpty() ? "" : ",reason=" + normalizedReason));
        if (queueCoordinator != null && visit.getPrimaryDoctor() != null) {
            Long actorId = access.require(session).user().getUserId();
            queueCoordinator.issueTicketForVisitIfEligible(visit.getVisitId(), actorId);
        }
    }

    @Transactional
    public void assign(HttpSession session, Long branchId, Long visitId, Long doctorId, Long roomId, Long chairId,
            String reason, String note) {
        assign(session, branchId, visitId, doctorId, roomId, chairId, reason);
        if (note != null && !note.trim().isEmpty()) {
            Visit v = visits.findById(visitId).orElse(null);
            if (v != null) {
                String existing = v.getNotes();
                String trimmed = note.trim();
                if (existing != null && !existing.isBlank()) {
                    if (!existing.contains(trimmed)) {
                        v.setNotes(existing + " | Dặn dò BS: " + trimmed);
                    }
                } else {
                    v.setNotes("Dặn dò BS: " + trimmed);
                }
                visits.save(v);
            }
        }
    }

    private Long requestedDoctor(Visit visit) {
        if (visit.getAppointmentId() == null) return null;
        Appointment appointment = appointments.findById(visit.getAppointmentId())
                .orElseThrow(() -> fail(HttpStatus.CONFLICT, "Lịch hẹn của lượt khám không còn tồn tại."));
        if (!appointment.getBranch().getBranchId().equals(visit.getBranch().getBranchId())
                || !appointment.getPatientProfile().getProfileId().equals(visit.getPatientProfile().getProfileId()))
            throw fail(HttpStatus.CONFLICT, "Lịch hẹn không khớp bệnh nhân hoặc chi nhánh của lượt khám.");
        return appointment.getDoctor() == null ? null : appointment.getDoctor().getStaffId();
    }

    private long load(Long doctorId, Long branchId, LocalDate day, Long excludeVisitId) {
        return visits.doctorLoad(doctorId, branchId, day.atStartOfDay(), day.plusDays(1).atStartOfDay(), excludeVisitId);
    }

    @Transactional
    public QueueTicket issue(HttpSession session, Long branchId, Long visitId, boolean priority, String reason) {
        Branch branch = branch(session, branchId); // Branch row serializes number generation at this branch.
        Visit visit = visit(branchId, visitId);
        if (visit.getStatus() != VisitStatus.WAITING && visit.getStatus() != VisitStatus.WAITING_RESULT)
            throw fail(HttpStatus.CONFLICT, "Chỉ cấp số cho lượt đang chờ khám hoặc chờ kết quả cận lâm sàng.");
        if (visit.getPrimaryDoctor() == null) throw fail(HttpStatus.CONFLICT, "Cần phân công bác sĩ trước khi cấp số.");
        LocalDate day = LocalDate.now(clock);
        if (!visit.getCheckInAt().toLocalDate().equals(day)) throw fail(HttpStatus.CONFLICT, "Chỉ cấp số trong ngày check-in.");

        boolean emergency = Boolean.TRUE.equals(visit.getIsEmergency()) || visit.getVisitType() == VisitType.EMERGENCY;
        boolean returningParaclinical = visit.getStatus() == VisitStatus.WAITING_RESULT;
        boolean bookedOnTime = Boolean.TRUE.equals(visit.getIsBookedAndOnTime())
                && (visit.getAppointmentId() != null || visit.getVisitType() == VisitType.APPOINTMENT);
        boolean isWalkIn = visit.getAppointmentId() == null && visit.getVisitType() != VisitType.APPOINTMENT;

        boolean autoPriority = emergency || returningParaclinical || bookedOnTime;
        if (autoPriority) {
            priority = true;
        }

        var existing = tickets.findByVisitVisitIdAndQueueType(visitId, QueueType.EXAM);
        if (existing.isPresent()) {
            QueueTicket old = existing.get();
            if (old.getStatus() != QueueStatus.DONE && old.getStatus() != QueueStatus.CANCELLED) {
                if (queueCoordinator != null && visit.getPrimaryDoctor() != null) {
                    queueCoordinator.autoCallNextForDoctorIfIdle(branchId, visit.getPrimaryDoctor().getStaffId(),
                            access.require(session).user().getUserId());
                }
                return old;
            }
        }
        String priorityReason = reason == null ? "" : reason.trim();
        if (returningParaclinical && priorityReason.isEmpty()) {
            priorityReason = "Bệnh nhân quay lại sau cận lâm sàng chờ đọc kết quả";
        }
        if (bookedOnTime && !emergency && priorityReason.isEmpty()) {
            priorityReason = "Bệnh nhân đặt lịch hẹn check-in đúng giờ";
        }
        String emergencyReason = visit.getInitialSymptoms() == null ? "" : visit.getInitialSymptoms().trim();
        if (emergency) {
            if (emergencyReason.length() < 10 || emergencyReason.length() > 255) {
                emergencyReason = !priorityReason.isEmpty() ? priorityReason : "Ca cấp cứu ưu tiên xử lý khẩn cấp";
            }
            if (priorityReason.isEmpty()) {
                priorityReason = emergencyReason;
            }
        } else if (priority && !bookedOnTime && (priorityReason.length() < 10 || priorityReason.length() > 255)) {
            throw fail(HttpStatus.BAD_REQUEST, "Cấp số ưu tiên cần ghi lý do từ 10 đến 255 ký tự.");
        }

        // Tự động tìm và gán ghế khả dụng tuân thủ phân ca ghế/phòng của bác sĩ nếu ca khám chưa có ghế hoặc phòng
        if (visit.getChairId() == null || visit.getRoomId() == null) {
            Long docIdForChair = visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null;
            Long svcIdForChair = resolveServiceIdForVisit(visit);
            ClinicResource picked = pickChairForDoctorAtDispatch(
                    branchId, visit.getVisitId(), docIdForChair, visit.getRoomId(), svcIdForChair, day, LocalTime.now(clock));
            if (picked != null) {
                visit.setChairId(picked.getChairId());
                visit.setRoomId(picked.getRoom().getRoomId());
                visits.save(visit);
            }
        }

        QueueTicket ticket = existing.filter(t -> t.getStatus() == QueueStatus.CANCELLED).orElseGet(QueueTicket::new);
        int next = tickets.maxNumber(branchId, day, QueueType.EXAM, priority) + 1;
        if (next > 999) throw fail(HttpStatus.CONFLICT, "Đã hết dải số trong ngày.");
        ticket.setVisit(visit);
        ticket.setBranch(branch);
        ticket.setQueueDate(day);
        ticket.setQueueType(QueueType.EXAM);
        ticket.setTicketNumber(next);
        ticket.setDisplayNumber((priority ? "P-" : "") + String.format("%02d", next));
        ticket.setStatus(QueueStatus.WAITING);
        ticket.setCalledAt(null);
        ticket.setIsPriority(priority);
        ticket.setIsEmergency(emergency);
        ticket.setPriorityScore(emergency ? 100 : (bookedOnTime ? 75 : (isWalkIn ? 50 : 25)));
        ticket.setPriorityReason(emergency ? emergencyReason : priority ? priorityReason : null);
        ticket.setIssuedAt(LocalDateTime.now(ZONE));
        ticket.setPausedAt(null);
        ticket.setResumedAt(null);
        ticket.setCompletedAt(null);
        tickets.saveAndFlush(ticket);
        audit(session, visit, "ISSUE_EXAM_TICKET", null, ticket.getDisplayNumber());
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new com.cvdcms.event.ClinicQueueDomainEvent(
                    "TICKET_ISSUED",
                    branchId,
                    visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null,
                    visit.getVisitId(),
                    visit.getAppointmentId(),
                    ticket.getStatus().name(),
                    "Cấp số khám " + ticket.getDisplayNumber(),
                    LocalDateTime.now(ZONE)));
        }
        if (queueCoordinator != null && visit.getPrimaryDoctor() != null) {
            queueCoordinator.autoCallNextForDoctorIfIdle(branchId, visit.getPrimaryDoctor().getStaffId(),
                    access.require(session).user().getUserId());
        }
        return ticket;
    }

    @Transactional(readOnly = true)
    public QueueTicket ticket(HttpSession session, Long id) {
        QueueTicket ticket = tickets.findById(id).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Không tìm thấy phiếu chờ."));
        checkBranch(session, ticket.getBranch().getBranchId());
        return ticket;
    }

    @Transactional(readOnly = true)
    public ExamTicketPrintView printView(HttpSession session, Long id) {
        QueueTicket ticket = ticket(session, id);
        Visit visit = ticket.getVisit();
        String roomName = visit.getRoomId() == null ? "Chờ phân phòng" : resources.findByResourceIdAndResourceType(visit.getRoomId(), ClinicResourceType.ROOM).map(ClinicResource::getRoomName).orElse("Chờ phân phòng");
        String chairName = visit.getChairId() == null ? "Chờ phân ghế" : resources.findByResourceIdAndResourceType(visit.getChairId(), ClinicResourceType.DENTAL_CHAIR).map(ClinicResource::getChairName).orElse("Chờ phân ghế");
        return new ExamTicketPrintView(ticket.getBranch().getPhone(), roomName, chairName);
    }

    public record ExamTicketPrintView(String branchPhone, String roomName, String chairName) {}

    private Branch branch(HttpSession session, Long id) {
        return branch(access.require(session), id);
    }

    private Branch branch(ReceptionAccess.Scope scope, Long id) {
        Branch b = branches.lock(id).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        if (!scope.permits(id) || !Boolean.TRUE.equals(b.getIsActive()))
            throw fail(HttpStatus.FORBIDDEN, "Không được điều phối tại chi nhánh này.");
        return b;
    }
    private Branch checkBranch(HttpSession session, Long id) {
        var scope = access.require(session);
        Branch b = branches.findById(id).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        if (!scope.permits(id) || !Boolean.TRUE.equals(b.getIsActive()))
            throw fail(HttpStatus.FORBIDDEN, "Không được điều phối tại chi nhánh này.");
        return b;
    }
    private Visit visit(Long branchId, Long id) {
        Visit v = visits.lock(id).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám."));
        if (!v.getBranch().getBranchId().equals(branchId)) throw fail(HttpStatus.CONFLICT, "Lượt khám không thuộc chi nhánh này.");
        return v;
    }
    private void audit(HttpSession session, Visit visit, String action, String oldValue, String newValue) {
        SystemAuditLog log = new SystemAuditLog();
        log.setUser(access.require(session).user());
        log.setBranch(visit.getBranch());
        log.setEntityTable("visits");
        log.setEntityId(visit.getVisitId());
        log.setAction(action);
        try {
            ObjectMapper m = this.mapper != null ? this.mapper : new ObjectMapper();
            if (oldValue != null) {
                log.setOldValuesJson(m.writeValueAsString(Map.of("value", oldValue)));
            }
            log.setNewValuesJson(m.writeValueAsString(Map.of("value", newValue)));
        } catch (JsonProcessingException e) {
            if (oldValue != null) log.setOldValuesJson("{\"value\":\"" + oldValue.replace("\"", "\\\"") + "\"}");
            log.setNewValuesJson("{\"value\":\"" + newValue.replace("\"", "\\\"") + "\"}");
        }
        audits.save(log);
    }
    private TicketRow ticketRow(QueueTicket t) {
        return new TicketRow(t.getTicketId(), t.getVisit().getVisitId(), t.getDisplayNumber(),
                t.getVisit().getPatientProfile().getFullName(), t.getVisit().getPatientProfile().getPatientCode(),
                t.getVisit().getPrimaryDoctor() == null ? null : t.getVisit().getPrimaryDoctor().getStaffId(),
                t.getVisit().getPrimaryDoctor() == null ? "Chưa gán" : t.getVisit().getPrimaryDoctor().getFullName(),
                t.getStatus(), t.getIsPriority(), t.getIsEmergency());
    }
    private Long resolveServiceIdForVisit(Visit visit) {
        if (visit == null || visit.getAppointmentId() == null) {
            return null;
        }
        return appointments.findById(visit.getAppointmentId())
                .map(Appointment::getService)
                .map(com.cvdcms.entity.Service::getServiceId)
                .orElse(null);
    }

    private List<StaffProfile> filterDoctorsByServiceCapability(Long branchId, List<StaffProfile> available,
                                                              Long targetServiceId, LocalDate day, LocalTime now,
                                                              boolean allowOutsideShiftWindowForEmergency) {
        if (available == null || available.isEmpty()) {
            return List.of();
        }
        List<StaffShift> branchShifts = staffShifts.findByBranchAndDateAndStatus(branchId, day, "ACTIVE").stream()
                .filter(s -> s.getRoomResourceId() != null)
                .toList();
        boolean hasShiftRoomAssigns = !branchShifts.isEmpty();
        Map<Long, ClinicResource> roomById = hasShiftRoomAssigns
                ? resources.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(branchId, ClinicResourceType.ROOM).stream()
                        .collect(Collectors.toMap(ClinicResource::getRoomId, r -> r, (a, b) -> a))
                : Map.of();
        return available.stream().filter(doc -> {
            Long docId = doc.getStaffId();
            if (capabilityService != null) {
                if (targetServiceId != null) {
                    if (!capabilityService.checkDoctorServicePermission(branchId, docId, targetServiceId).allowed()) {
                        return false;
                    }
                } else if (!capabilityService.canDoctorServeGeneralExamVisit(branchId, docId)) {
                    return false;
                }
            }
            if (hasShiftRoomAssigns) {
                StaffShift activeShift = findActiveShiftForDoctor(branchShifts, docId, now);
                if (activeShift == null && allowOutsideShiftWindowForEmergency) {
                    // Ca Cấp cứu ngoài giờ / giờ nghỉ trưa (khớp Kịch bản 15): fallback sang ca trực hôm nay (ưu tiên BS đã chấm công)
                    activeShift = branchShifts.stream()
                            .filter(s -> s.getStaff() != null && Objects.equals(docId, s.getStaff().getStaffId()))
                            .sorted(Comparator.comparing((StaffShift s) -> !isShiftCheckedIn(s))
                                    .thenComparing(s -> s.getStartTime() != null ? s.getStartTime() : LocalTime.MAX))
                            .findFirst()
                            .orElse(null);
                }
                if (activeShift == null) {
                    return false;
                }
                Long shiftRoomId = activeShift.getRoomResourceId();
                if (shiftRoomId != null) {
                    ClinicResource shiftRoom = roomById.get(shiftRoomId);
                    if (targetServiceId == null && shiftRoom != null
                            && (shiftRoom.getRoomType() == RoomType.XRAY
                            || shiftRoom.getRoomType() == RoomType.LAB)) {
                        return false;
                    }
                    if (targetServiceId != null && capabilityService != null) {
                        Set<Long> restricted = capabilityService.resolveRestrictedRoomIds(branchId, docId, targetServiceId);
                        if (restricted != null && !restricted.contains(shiftRoomId)) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }).toList();
    }

    private StaffShift findActiveShiftForDoctor(List<StaffShift> branchShifts, Long doctorId, LocalTime now) {
        if (branchShifts == null || doctorId == null) {
            return null;
        }
        for (StaffShift shift : branchShifts) {
            if (shift.getStaff() == null || !Objects.equals(doctorId, shift.getStaff().getStaffId())) {
                continue;
            }
            if (shift.getStartTime() != null && shift.getEndTime() != null
                    && shift.getStartTime().isBefore(shift.getEndTime())) {
                if (!now.isBefore(shift.getStartTime()) && !now.isAfter(shift.getEndTime())) {
                    return shift;
                }
            } else {
                return shift;
            }
        }
        return null;
    }

    private ClinicResource pickChairForDoctorAtDispatch(Long branchId, Long visitId, Long doctorId,
                                                        Long preferredRoomId, Long targetServiceId,
                                                        LocalDate day, LocalTime now) {
        List<ClinicResource> branchChairs = resources.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                branchId, ClinicResourceType.DENTAL_CHAIR);
        if (branchChairs.isEmpty()) {
            return null;
        }
        Set<Long> restrictedRoomIds = capabilityService != null
                ? capabilityService.resolveRestrictedRoomIds(branchId, doctorId, targetServiceId)
                : null;
        if (restrictedRoomIds != null && restrictedRoomIds.isEmpty()) {
            return null;
        }
        List<StaffShift> branchShifts = staffShifts.findByBranchAndDateAndStatus(branchId, day, "ACTIVE").stream()
                .filter(s -> s.getRoomResourceId() != null)
                .toList();
        boolean hasShiftRoomAssigns = !branchShifts.isEmpty();
        Set<Long> chairsPinnedToOtherDoctors = new HashSet<>();
        for (StaffShift shift : branchShifts) {
            if (shift.getChairResourceId() == null || shift.getStaff() == null) {
                continue;
            }
            if (Objects.equals(doctorId, shift.getStaff().getStaffId())) {
                continue;
            }
            if (shift.getStartTime() != null && shift.getEndTime() != null
                    && shift.getStartTime().isBefore(shift.getEndTime())
                    && (now.isBefore(shift.getStartTime()) || now.isAfter(shift.getEndTime()))) {
                continue;
            }
            chairsPinnedToOtherDoctors.add(shift.getChairResourceId());
        }
        if (hasShiftRoomAssigns) {
            StaffShift activeShift = findActiveShiftForDoctor(branchShifts, doctorId, now);
            if (activeShift == null) {
                return null;
            }
            if (activeShift.getChairResourceId() != null) {
                ClinicResource pinned = resources.findByResourceIdAndResourceType(
                        activeShift.getChairResourceId(), ClinicResourceType.DENTAL_CHAIR).orElse(null);
                if (pinned != null && pinned.getChairStatus() == ChairStatus.AVAILABLE && pinned.getRoom() != null
                        && pinned.getRoom().getRoomStatus() == RoomStatus.ACTIVE
                        && (restrictedRoomIds == null || restrictedRoomIds.contains(pinned.getRoom().getRoomId()))
                        && visits.occupiedChair(pinned.getChairId(), visitId, Set.of(VisitStatus.IN_EXAM, VisitStatus.IN_TREATMENT)) == 0
                        && tickets.countHoldingChair(branchId, day, pinned.getChairId(), visitId) == 0) {
                    return pinned;
                }
                return null;
            }
            Long shiftRoomId = activeShift.getRoomResourceId();
            if (shiftRoomId == null || (restrictedRoomIds != null && !restrictedRoomIds.contains(shiftRoomId))) {
                return null;
            }
            for (ClinicResource c : branchChairs) {
                if (c.getChairStatus() == ChairStatus.AVAILABLE && c.getRoom() != null
                        && c.getRoom().getRoomStatus() == RoomStatus.ACTIVE
                        && Objects.equals(shiftRoomId, c.getRoom().getRoomId())
                        && !chairsPinnedToOtherDoctors.contains(c.getChairId())
                        && visits.occupiedChair(c.getChairId(), visitId, Set.of(VisitStatus.IN_EXAM, VisitStatus.IN_TREATMENT)) == 0
                        && tickets.countHoldingChair(branchId, day, c.getChairId(), visitId) == 0) {
                    return c;
                }
            }
            return null;
        }
        for (ClinicResource c : branchChairs) {
            if (c.getChairStatus() == ChairStatus.AVAILABLE && c.getRoom() != null
                    && c.getRoom().getRoomStatus() == RoomStatus.ACTIVE
                    && !chairsPinnedToOtherDoctors.contains(c.getChairId())
                    && (restrictedRoomIds == null || restrictedRoomIds.contains(c.getRoom().getRoomId()))
                    && (preferredRoomId == null || preferredRoomId.equals(c.getRoom().getRoomId()))
                    && visits.occupiedChair(c.getChairId(), visitId, Set.of(VisitStatus.IN_EXAM, VisitStatus.IN_TREATMENT)) == 0
                    && tickets.countHoldingChair(branchId, day, c.getChairId(), visitId) == 0) {
                return c;
            }
        }
        return null;
    }

    private static boolean isShiftCheckedIn(StaffShift s) {
        if (s == null) return false;
        String att = s.getAttendanceStatus() == null ? "" : s.getAttendanceStatus().trim().toUpperCase(Locale.ROOT);
        if ("ABSENT".equals(att) || "ON_LEAVE".equals(att) || "EARLY_LEAVE".equals(att) || "CHECKED_OUT".equals(att)) {
            return false;
        }
        return s.getActualCheckIn() != null
                || "CHECKED_IN".equals(att)
                || "ON_TIME".equals(att)
                || "LATE".equals(att);
    }

    private boolean hasAnyDoctorInActiveShiftWindow(Long branchId, LocalDate day, LocalTime now) {
        return staffShifts.findByBranchAndDateAndStatus(branchId, day, "ACTIVE").stream()
                .anyMatch(s -> s.getStaff() != null
                        && (s.getStartTime() == null || s.getEndTime() == null
                        || (!now.isBefore(s.getStartTime()) && !now.isAfter(s.getEndTime()))));
    }

    private List<StaffProfile> findAvailableDoctors(Long branchId, LocalDate day, LocalTime now) {
        return findAvailableDoctors(branchId, day, now, false);
    }

    private List<StaffProfile> findAvailableDoctors(Long branchId, LocalDate day, LocalTime now, boolean isEmergency) {
        List<StaffProfile> eligible = doctors.eligible(branchId, day);
        if (eligible.isEmpty()) return List.of();
        List<StaffShift> todayActiveShifts = staffShifts.findByBranchAndDateAndStatus(branchId, day, "ACTIVE");
        Set<Long> workingCheckedInIds = new HashSet<>();
        Set<Long> checkedInTodayIds = new HashSet<>();
        Set<Long> scheduledTodayIds = new HashSet<>();
        for (StaffShift s : todayActiveShifts) {
            if (s.getStaff() == null || s.getStaff().getStaffId() == null) continue;
            Long sid = s.getStaff().getStaffId();
            scheduledTodayIds.add(sid);
            boolean checkedIn = isShiftCheckedIn(s);
            if (checkedIn) {
                checkedInTodayIds.add(sid);
            }
            if (checkedIn && (s.getStartTime() == null || s.getEndTime() == null
                    || (!now.isBefore(s.getStartTime()) && !now.isAfter(s.getEndTime())))) {
                workingCheckedInIds.add(sid);
            }
        }
        List<StaffProfile> workingCheckedIn = eligible.stream()
                .filter(d -> workingCheckedInIds.contains(d.getStaffId())).toList();
        if (!workingCheckedIn.isEmpty()) {
            return workingCheckedIn;
        }
        List<StaffProfile> checkedInToday = eligible.stream()
                .filter(d -> checkedInTodayIds.contains(d.getStaffId())).toList();
        if (!checkedInToday.isEmpty()) {
            return checkedInToday;
        }
        if (isEmergency) {
            return eligible.stream()
                    .filter(d -> scheduledTodayIds.contains(d.getStaffId())).toList();
        }
        return List.of();
    }

    private Long findEmergencyDoctor(List<StaffProfile> available, Long branchId, LocalDate day, Long visitId) {
        List<StaffShift> todayShifts = staffShifts.findByBranchAndDateAndStatus(branchId, day, "ACTIVE");
        Map<Long, LocalTime> startTimes = new HashMap<>();
        for (StaffShift s : todayShifts) {
            if (s.getStaff() != null && s.getStartTime() != null) {
                startTimes.putIfAbsent(s.getStaff().getStaffId(), s.getStartTime());
            }
        }
        return available.stream()
                .min(Comparator.comparing((StaffProfile d) -> startTimes.getOrDefault(d.getStaffId(), LocalTime.MAX))
                        .thenComparingLong(d -> load(d.getStaffId(), branchId, day, visitId))
                        .thenComparing(StaffProfile::getStaffId))
                .map(StaffProfile::getStaffId)
                .orElse(null);
    }

    public static boolean isWaitingDispatchVisit(Visit v) {
        return v != null && (v.getStatus() == VisitStatus.WAITING || v.getStatus() == VisitStatus.WAITING_RESULT);
    }

    public static int visitQueueTierRank(Visit v) {
        if (v == null) return 4;
        if (Boolean.TRUE.equals(v.getIsEmergency()) || v.getVisitType() == VisitType.EMERGENCY) {
            return 1;
        }
        if (Boolean.TRUE.equals(v.getIsBookedAndOnTime())
                && (v.getAppointmentId() != null || v.getVisitType() == VisitType.APPOINTMENT)) {
            return 2;
        }
        if (v.getAppointmentId() == null && v.getVisitType() != VisitType.APPOINTMENT) {
            return 3;
        }
        return 4;
    }

    private ResponseStatusException fail(HttpStatus s, String m) { return new ResponseStatusException(s, m); }
    public record DoctorOption(Long id, String name, long waiting, boolean isFull, String shiftStart, int maxLimit) {
        public DoctorOption(Long id, String name, long waiting, boolean isFull, String shiftStart) {
            this(id, name, waiting, isFull, shiftStart, MAX_DOCTOR_QUEUE_LIMIT);
        }
        public DoctorOption(Long id, String name, long waiting) {
            this(id, name, waiting, waiting >= MAX_DOCTOR_QUEUE_LIMIT, null, MAX_DOCTOR_QUEUE_LIMIT);
        }
    }
    public record DoctorQueueInfo(int position, String label, String badgeClass, String doctorName) {}
    public record DoctorRequest(Long id, String name, boolean available) {}
    public record TicketRow(Long ticketId, Long visitId, String number, String patient, String patientCode,
                            Long doctorId, String doctorName, QueueStatus status, Boolean priority, Boolean emergency) {
        public String getDoctor() { return doctorName(); }
        public String doctor() { return doctorName(); }
    }
    public record Board(Long branchId, List<Branch> branches, List<Visit> visits, List<DoctorOption> doctors,
                        List<ClinicResource> rooms, List<ClinicResource> chairs, List<TicketRow> queue, LocalDate day,
                        Map<Long, DoctorRequest> requests, Map<Long, String> issued,
                        List<Visit> unassignedVisits, Map<Long, List<Visit>> doctorVisits,
                        List<Visit> handedOverVisits, Map<Long, DoctorQueueInfo> queueInfo,
                        Map<Long, Long> ticketIds, Map<Long, String> roomNames, Map<Long, String> chairNames) {
        public List<TicketRow> getTickets() { return queue(); }
        public List<TicketRow> tickets() { return queue(); }
        public int maxDoctorQueueLimit() { return MAX_DOCTOR_QUEUE_LIMIT; }
        public int getMaxDoctorQueueLimit() { return MAX_DOCTOR_QUEUE_LIMIT; }
        public Map<Long, String> getRoomNames() { return roomNames(); }
        public Map<Long, String> getChairNames() { return chairNames(); }
        public Map<Long, Long> getTicketIds() { return ticketIds(); }
        public Map<Long, String> getIssued() { return issued(); }
        public Map<Long, DoctorRequest> getRequests() { return requests(); }
        public Map<Long, DoctorQueueInfo> getQueueInfo() { return queueInfo(); }
        public List<DoctorOption> getDoctors() { return doctors(); }
        public List<Visit> getVisits() { return visits(); }
        public List<Branch> getBranches() { return branches(); }
        public List<ClinicResource> getRooms() { return rooms(); }
        public List<ClinicResource> getChairs() { return chairs(); }
        public Long getBranchId() { return branchId(); }
        public LocalDate getDay() { return day(); }

        public Board(Long branchId, List<Branch> branches, List<Visit> visits, List<DoctorOption> doctors,
                     List<ClinicResource> rooms, List<ClinicResource> chairs, List<TicketRow> queue, LocalDate day,
                     Map<Long, DoctorRequest> requests, Map<Long, String> issued,
                     Map<Long, DoctorQueueInfo> queueInfo) {
            this(branchId, branches, visits, doctors, rooms, chairs, queue, day, requests, issued,
                    visits.stream().filter(v -> v.getPrimaryDoctor() == null && isWaitingDispatchVisit(v)).toList(),
                    buildDoctorVisits(visits, doctors),
                    buildHandedOverVisits(visits, doctors),
                    queueInfo, Map.of(), Map.of(), Map.of());
        }

        public Board(Long branchId, List<Branch> branches, List<Visit> visits, List<DoctorOption> doctors,
                     List<ClinicResource> rooms, List<ClinicResource> chairs, List<TicketRow> queue, LocalDate day,
                     Map<Long, DoctorRequest> requests, Map<Long, String> issued) {
            this(branchId, branches, visits, doctors, rooms, chairs, queue, day, requests, issued,
                    visits.stream().filter(v -> v.getPrimaryDoctor() == null && isWaitingDispatchVisit(v)).toList(),
                    buildDoctorVisits(visits, doctors),
                    buildHandedOverVisits(visits, doctors),
                    Map.of(), Map.of(), Map.of(), Map.of());
        }

        public static boolean isWaitingDispatchVisit(Visit v) {
            return DispatchService.isWaitingDispatchVisit(v);
        }

        private static List<Visit> buildHandedOverVisits(List<Visit> visits, List<DoctorOption> doctors) {
            Set<Long> onDuty = doctors.stream().map(DoctorOption::id).collect(Collectors.toSet());
            return visits.stream()
                    .filter(v -> v.getPrimaryDoctor() != null && !onDuty.contains(v.getPrimaryDoctor().getStaffId()))
                    .filter(Board::isWaitingDispatchVisit)
                    .toList();
        }

        private static Map<Long, List<Visit>> buildDoctorVisits(List<Visit> visits, List<DoctorOption> doctors) {
            Map<Long, List<Visit>> map = new LinkedHashMap<>();
            for (DoctorOption doc : doctors) {
                map.put(doc.id(), visits.stream()
                        .filter(v -> v.getPrimaryDoctor() != null && doc.id().equals(v.getPrimaryDoctor().getStaffId()))
                        .filter(Board::isWaitingDispatchVisit)
                        .toList());
            }
            return map;
        }
    }
}
