package com.cvdcms.service;

import com.cvdcms.DTO.DoctorShiftReplacementLogView;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.StaffScheduleService.StaffScheduleView;
import com.cvdcms.service.WorkShiftService.WorkShiftView;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class DoctorShiftAssignmentService {

    public static final class DoctorShiftAssignmentView {
        private Long shiftAssignmentId;
        private Branch branch;
        private LocalDate workDate;
        private WorkShiftView shift;
        private StaffScheduleView StaffScheduleView;
        private ClinicResource room;
        private ClinicResource chair;
        private StaffProfile staff;
        private DoctorShiftAssignmentRole assignmentRole;
        private DoctorShiftAssignmentStatus status = DoctorShiftAssignmentStatus.ACTIVE;
        private StaffProfile replacedForStaff;
        private Boolean roomPermissionOverridden = false;
        private String note;
        private LocalDateTime createdAt;

        public Long getShiftAssignmentId() { return shiftAssignmentId; }
        public void setShiftAssignmentId(Long shiftAssignmentId) { this.shiftAssignmentId = shiftAssignmentId; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public LocalDate getWorkDate() { return workDate; }
        public void setWorkDate(LocalDate workDate) { this.workDate = workDate; }
        public WorkShiftView getShift() { return shift; }
        public void setShift(WorkShiftView shift) { this.shift = shift; }
        public StaffScheduleView getStaffSchedule() { return StaffScheduleView; }
        public void setStaffSchedule(StaffScheduleView StaffScheduleView) { this.StaffScheduleView = StaffScheduleView; }
        public ClinicResource getRoom() { return room; }
        public void setRoom(ClinicResource room) { this.room = room; }
        public ClinicResource getChair() { return chair; }
        public void setChair(ClinicResource chair) { this.chair = chair; }
        public StaffProfile getStaff() { return staff; }
        public void setStaff(StaffProfile staff) { this.staff = staff; }
        public DoctorShiftAssignmentRole getAssignmentRole() { return assignmentRole; }
        public void setAssignmentRole(DoctorShiftAssignmentRole assignmentRole) { this.assignmentRole = assignmentRole; }
        public DoctorShiftAssignmentStatus getStatus() { return status; }
        public void setStatus(DoctorShiftAssignmentStatus status) { this.status = status; }
        public StaffProfile getReplacedForStaff() { return replacedForStaff; }
        public void setReplacedForStaff(StaffProfile replacedForStaff) { this.replacedForStaff = replacedForStaff; }
        public Boolean getRoomPermissionOverridden() { return roomPermissionOverridden; }
        public void setRoomPermissionOverridden(Boolean roomPermissionOverridden) { this.roomPermissionOverridden = roomPermissionOverridden; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    private final StaffShiftRepository staffShiftRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final BranchRepository branchRepository;
    private final ClinicResourceRepository clinicResourceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final SystemAuditLogRepository systemAuditLogRepository;

    @Autowired(required = false)
    private WorkShiftService workShiftService;

    @Autowired(required = false)
    private WorkShiftRepository workShiftRepository;

    @Autowired
    public DoctorShiftAssignmentService(
            StaffShiftRepository staffShiftRepository,
            StaffProfileRepository staffProfileRepository,
            BranchRepository branchRepository,
            ClinicResourceRepository clinicResourceRepository,
            LeaveRequestRepository leaveRequestRepository,
            AppointmentRepository appointmentRepository,
            UserRepository userRepository,
            SystemAuditLogRepository systemAuditLogRepository) {
        this.staffShiftRepository = staffShiftRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.branchRepository = branchRepository;
        this.clinicResourceRepository = clinicResourceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.systemAuditLogRepository = systemAuditLogRepository;
    }

    public record AffectedAppointmentSummary(
            Long appointmentId,
            String appointmentCode,
            String patientName,
            LocalTime expectedTime,
            Long serviceId,
            String serviceName,
            String status) {}

    public record ReplacementCandidateSummary(
            Long staffId,
            String staffCode,
            String fullName,
            String specialty,
            boolean hasRoomPermission,
            boolean hasTimeConflict,
            String conflictMessage,
            List<String> missingServices,
            boolean eligibleWithoutOverride) {}

    public record ReplacementPreview(
            Long originalAssignmentId,
            Long branchId,
            LocalDate workDate,
            Long shiftId,
            String shiftLabel,
            Long roomId,
            String roomLabel,
            Long originalStaffId,
            String originalStaffName,
            List<AffectedAppointmentSummary> affectedAppointments,
            List<ReplacementCandidateSummary> candidates) {}

    public record ReplacementResult(
            Long replacementLogId,
            Long newShiftAssignmentId,
            int transferredAppointments,
            int needsReassignmentAppointments) {}

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public List<DoctorShiftAssignmentView> assignDoctorsToRoomIsolated(
            Long branchId, LocalDate workDate, Long shiftId, Long roomId,
            List<Long> rawStaffIds, DoctorShiftAssignmentRole role, String note, Long actorUserId) {
        return assignDoctorsToRoom(branchId, workDate, shiftId, roomId, null, rawStaffIds, role, note, actorUserId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public List<DoctorShiftAssignmentView> assignDoctorsToRoomIsolated(
            Long branchId, LocalDate workDate, Long shiftId, Long roomId, Long chairId,
            List<Long> rawStaffIds, DoctorShiftAssignmentRole role, String note, Long actorUserId) {
        return assignDoctorsToRoom(branchId, workDate, shiftId, roomId, chairId, rawStaffIds, role, note, actorUserId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<DoctorShiftAssignmentView> assignDoctorsToRoom(
            Long branchId, LocalDate workDate, Long shiftId, Long roomId,
            List<Long> rawStaffIds, DoctorShiftAssignmentRole role, String note, Long actorUserId) {
        return assignDoctorsToRoom(branchId, workDate, shiftId, roomId, null, rawStaffIds, role, note, actorUserId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<DoctorShiftAssignmentView> assignDoctorsToRoom(
            Long branchId, LocalDate workDate, Long shiftId, Long roomId, Long chairId,
            List<Long> rawStaffIds, DoctorShiftAssignmentRole role, String note, Long actorUserId) {
        if (branchId == null || workDate == null || shiftId == null || roomId == null
                || rawStaffIds == null || rawStaffIds.isEmpty()) {
            throw new IllegalArgumentException("Thiếu thông tin chi nhánh, ngày, ca, phòng hoặc bác sĩ.");
        }
        if (workDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể phân công ca trực cho ngày đã qua.");
        }

        List<Long> sortedStaffIds = rawStaffIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (sortedStaffIds.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất một bác sĩ.");
        }
        if (chairId != null && sortedStaffIds.size() > 1) {
            throw new IllegalArgumentException("Mỗi ghế khám cố định trong ca chỉ gán cho một bác sĩ. Vui lòng chọn 1 bác sĩ hoặc để 'Linh hoạt mọi ghế trong phòng'.");
        }

        Branch branch = branchRepository.findByIdForUpdate(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        WorkShiftView matchedShiftView = null;
        if (workShiftService != null && shiftId != null) {
            for (WorkShiftView ws : workShiftService.getShiftsByBranch(branchId)) {
                if (Objects.equals(ws.getShiftId(), shiftId)) {
                    matchedShiftView = ws;
                    break;
                }
            }
        }
        ShiftCode shiftCode = matchedShiftView != null
                ? ShiftCode.fromCodeOrName(matchedShiftView.getShiftCode(), matchedShiftView.getShiftName(),
                        matchedShiftView.getStartTime(), matchedShiftView.getEndTime())
                : ShiftCode.fromLegacyShiftId(shiftId);
        WorkShiftView shiftView = matchedShiftView != null ? matchedShiftView : resolveShiftView(branch, shiftCode);

        Map<Long, StaffProfile> lockedDoctors = lockDoctorsInOrder(sortedStaffIds);
        for (Long sid : sortedStaffIds) {
            staffShiftRepository.lockByStaffAndDateOrderByIdAsc(sid, workDate);
        }

        ClinicResource room = clinicResourceRepository
                .findByIdInAndTypeForUpdateOrderByResourceIdAsc(List.of(roomId), ClinicResourceType.ROOM)
                .stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng khám."));
        if (room.getBranch() == null || !Objects.equals(branchId, room.getBranch().getBranchId())) {
            throw new IllegalArgumentException("Phòng khám không thuộc chi nhánh đã chọn.");
        }
        if (room.getRoomStatus() != RoomStatus.ACTIVE) {
            throw new IllegalArgumentException("Chỉ được phân công vào phòng đang ở trạng thái ACTIVE.");
        }

        ClinicResource assignedChair = null;
        if (chairId != null) {
            assignedChair = clinicResourceRepository.findByResourceIdAndResourceType(chairId, ClinicResourceType.DENTAL_CHAIR)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ghế khám đã chọn."));
            if (assignedChair.getBranch() == null || !Objects.equals(branchId, assignedChair.getBranch().getBranchId())
                    || assignedChair.getParentResource() == null || !Objects.equals(roomId, assignedChair.getParentResource().getResourceId())) {
                throw new IllegalArgumentException("Ghế khám đã chọn không thuộc phòng " + room.getRoomCode() + ".");
            }
            if (assignedChair.getChairStatus() == ChairStatus.MAINTENANCE || assignedChair.getChairStatus() == ChairStatus.INACTIVE) {
                throw new IllegalArgumentException("Ghế " + assignedChair.getChairCode() + " đang bảo trì hoặc không hoạt động, không thể gán trực.");
            }
        }

        List<DoctorShiftAssignmentView> created = new ArrayList<>();
        for (Long sid : sortedStaffIds) {
            StaffProfile doctor = lockedDoctors.get(sid);
            validateDoctorEligibleForShift(doctor, branchId, workDate, shiftView);

            if (!hasActiveRoomPermission(doctor, branchId, roomId, workDate)) {
                throw new IllegalArgumentException("Bác sĩ " + doctor.getFullName()
                        + " chưa được cấp quyền phòng " + room.getRoomCode()
                        + ". Vui lòng tích chọn phòng trong Hồ sơ nhân sự → Phòng & Dịch vụ chuyên môn.");
            }

            List<StaffShift> existingAtSameRoom = staffShiftRepository
                    .findByBranchAndDateAndShiftCodeAndRoomAndStatus(branchId, workDate, shiftCode, roomId, "ACTIVE");
            boolean alreadyInRoom = existingAtSameRoom.stream()
                    .anyMatch(d -> d.getStaff() != null && Objects.equals(sid, d.getStaff().getStaffId()));
            if (alreadyInRoom) {
                throw new IllegalArgumentException("Bác sĩ " + doctor.getFullName() + " đã được phân công vào phòng " + room.getRoomCode() + " trong ca này.");
            }
            if (assignedChair != null) {
                Long targetChairId = assignedChair.getChairId();
                Optional<StaffShift> chairConflict = existingAtSameRoom.stream()
                        .filter(d -> Objects.equals(targetChairId, d.getChairResourceId()))
                        .findFirst();
                if (chairConflict.isPresent()) {
                    String otherDoc = chairConflict.get().getStaff() != null ? chairConflict.get().getStaff().getFullName() : "bác sĩ khác";
                    throw new IllegalArgumentException("Ghế " + assignedChair.getChairCode() + " đã được gán cho " + otherDoc + " trong ca này.");
                }
            }

            StaffShift saved = upsertDoctorStaffShift(doctor, branch, shiftCode, shiftView, workDate, roomId,
                    assignedChair != null ? assignedChair.getChairId() : null, cleanNote(note));
            created.add(toAssignmentView(saved, room, assignedChair,
                    role != null ? role : (assignedChair != null ? DoctorShiftAssignmentRole.PRIMARY : DoctorShiftAssignmentRole.CO_ATTENDING)));
        }
        return created;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void removeDoctorFromRoom(Long shiftAssignmentId, Long actorUserId) {
        StaffShift snapshot = staffShiftRepository.findById(shiftAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công bác sĩ theo ca."));
        if (snapshot.getShiftDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể gỡ phân công của ngày đã qua.");
        }

        Long branchId = snapshot.getBranch().getBranchId();
        Long staffId = snapshot.getStaff().getStaffId();
        Long roomId = snapshot.getRoomResourceId();
        LocalDate workDate = snapshot.getShiftDate();

        List<Long> candidateApptIds = appointmentRepository.findAffectedAppointments(
                        staffId, workDate, workDate,
                        List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN))
                .stream()
                .map(Appointment::getAppointmentId)
                .filter(Objects::nonNull)
                .sorted()
                .toList();

        branchRepository.findByIdForUpdate(branchId);
        staffProfileRepository.findByIdInForUpdateOrderByStaffIdAsc(List.of(staffId));
        staffShiftRepository.lockByStaffAndDateOrderByIdAsc(staffId, workDate);
        if (roomId != null) {
            clinicResourceRepository.findByIdInAndTypeForUpdateOrderByResourceIdAsc(List.of(roomId), ClinicResourceType.ROOM);
        }
        if (!candidateApptIds.isEmpty()) {
            appointmentRepository.findByIdInForUpdateOrderByAppointmentIdAsc(candidateApptIds);
        }

        StaffShift locked = staffShiftRepository.lockById(shiftAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công bác sĩ theo ca."));
        if ("CANCELLED".equalsIgnoreCase(locked.getStatus()) || "REPLACED".equalsIgnoreCase(locked.getStatus())) {
            throw new IllegalArgumentException("Phân công này đã được đóng hoặc thay thế trước đó.");
        }

        List<Appointment> activeAppts = findAppointmentsInShift(staffId, branchId, workDate, locked.getStartTime(), locked.getEndTime(),
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN));
        if (!activeAppts.isEmpty()) {
            boolean hasCheckedIn = activeAppts.stream().anyMatch(a -> a.getStatus() == AppointmentStatus.CHECKED_IN);
            if (hasCheckedIn) {
                throw new IllegalStateException("Không thể gỡ bác sĩ vì đang có bệnh nhân CHECKED_IN trong ca trực.");
            }
            throw new IllegalStateException("Bác sĩ vẫn còn " + activeAppts.size()
                    + " lịch hẹn trong ca. Vui lòng sử dụng chức năng 'Thay thế bác sĩ' để xử lý an toàn.");
        }

        locked.setStatus("CANCELLED");
        staffShiftRepository.saveAndFlush(locked);

        writeAuditLog(actorUserId, locked.getBranch(), "REMOVE_DOCTOR_SHIFT_ROOM", "staff_shifts",
                locked.getShiftId(),
                Map.of("staffId", staffId, "roomResourceId", roomId != null ? roomId : 0L, "status", "ACTIVE"),
                Map.of("status", "CANCELLED"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DoctorShiftAssignmentView moveDoctorToRoom(Long shiftAssignmentId, Long targetRoomId, Long actorUserId) {
        StaffShift snapshot = staffShiftRepository.findById(shiftAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công bác sĩ theo ca."));
        if (snapshot.getShiftDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể chuyển phòng cho ca đã qua.");
        }
        Long branchId = snapshot.getBranch().getBranchId();
        Long staffId = snapshot.getStaff().getStaffId();
        Long oldRoomId = snapshot.getRoomResourceId();
        LocalDate workDate = snapshot.getShiftDate();
        if (Objects.equals(oldRoomId, targetRoomId)) {
            throw new IllegalArgumentException("Bác sĩ đang được phân công tại chính phòng này.");
        }

        List<Long> candidateApptIds = appointmentRepository.findAffectedAppointments(
                        staffId, workDate, workDate,
                        List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN))
                .stream().map(Appointment::getAppointmentId).filter(Objects::nonNull).sorted().toList();

        List<Long> sortedRoomIds = Arrays.stream(new Long[]{oldRoomId, targetRoomId})
                .filter(Objects::nonNull).distinct().sorted().toList();

        branchRepository.findByIdForUpdate(branchId);
        staffProfileRepository.findByIdInForUpdateOrderByStaffIdAsc(List.of(staffId));
        staffShiftRepository.lockByStaffAndDateOrderByIdAsc(staffId, workDate);
        List<ClinicResource> lockedRooms = clinicResourceRepository.findByIdInAndTypeForUpdateOrderByResourceIdAsc(sortedRoomIds, ClinicResourceType.ROOM);
        if (!candidateApptIds.isEmpty()) {
            appointmentRepository.findByIdInForUpdateOrderByAppointmentIdAsc(candidateApptIds);
        }

        StaffShift locked = staffShiftRepository.lockById(shiftAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công bác sĩ theo ca."));
        if (!"ACTIVE".equalsIgnoreCase(locked.getStatus())) {
            throw new IllegalArgumentException("Chỉ có thể chuyển phòng cho phân công đang ở trạng thái ACTIVE.");
        }

        ClinicResource targetRoom = lockedRooms.stream()
                .filter(r -> Objects.equals(r.getRoomId(), targetRoomId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng đích."));
        if (targetRoom.getBranch() == null || !Objects.equals(branchId, targetRoom.getBranch().getBranchId())) {
            throw new IllegalArgumentException("Phòng đích không thuộc chi nhánh này.");
        }
        if (targetRoom.getRoomStatus() != RoomStatus.ACTIVE) {
            throw new IllegalArgumentException("Phòng đích không ở trạng thái ACTIVE.");
        }
        if (!hasActiveRoomPermission(locked.getStaff(), branchId, targetRoomId, workDate)) {
            throw new IllegalArgumentException("Bác sĩ " + locked.getStaff().getFullName()
                    + " chưa được cấp quyền phân công phòng " + targetRoom.getRoomCode() + ".");
        }

        ClinicResource oldRoom = oldRoomId != null ? lockedRooms.stream()
                .filter(r -> Objects.equals(r.getRoomId(), oldRoomId))
                .findFirst().orElse(null) : null;

        List<Appointment> activeAppts = findAppointmentsInShift(staffId, branchId, workDate, locked.getStartTime(), locked.getEndTime(),
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN));
        if (activeAppts.stream().anyMatch(a -> a.getStatus() == AppointmentStatus.CHECKED_IN)) {
            throw new IllegalStateException("Bác sĩ đang có bệnh nhân CHECKED_IN trong ca trực, không thể chuyển phòng.");
        }

        boolean alreadyInTargetRoom = staffShiftRepository
                .findByBranchAndDateAndShiftCodeAndRoomAndStatus(branchId, workDate, locked.getShiftCode(), targetRoomId, "ACTIVE")
                .stream()
                .anyMatch(d -> d.getStaff() != null && Objects.equals(staffId, d.getStaff().getStaffId()));
        if (alreadyInTargetRoom) {
            throw new IllegalArgumentException("Bác sĩ " + locked.getStaff().getFullName() + " đã được phân công tại phòng " + targetRoom.getRoomCode() + " trong ca này.");
        }

        locked.setRoomResourceId(targetRoomId);
        locked.setChairResourceId(null);
        locked = staffShiftRepository.saveAndFlush(locked);

        String oldCode = oldRoom != null ? oldRoom.getRoomCode() : String.valueOf(oldRoomId);
        for (Appointment app : activeAppts) {
            if (oldRoomId != null && app.getAssignedRoom() != null && Objects.equals(oldRoomId, app.getAssignedRoom().getRoomId())) {
                app.setResourceStatus(AppointmentResourceStatus.NEEDS_REASSIGNMENT);
                app.setResourceConflictNote("Bác sĩ chuyển từ phòng " + oldCode + " sang " + targetRoom.getRoomCode() + "; cần xác nhận lại phòng/ghế.");
                appointmentRepository.save(app);
            }
        }

        writeAuditLog(actorUserId, locked.getBranch(), "MOVE_DOCTOR_SHIFT_ROOM", "staff_shifts",
                locked.getShiftId(),
                Map.of("oldRoomId", oldRoomId != null ? oldRoomId : 0L, "staffId", staffId),
                Map.of("newRoomId", targetRoomId, "shiftId", locked.getShiftId()));

        return toAssignmentView(locked, targetRoom, null, DoctorShiftAssignmentRole.CO_ATTENDING);
    }

    @Transactional(readOnly = true)
    public ReplacementPreview previewReplacement(Long originalShiftAssignmentId) {
        StaffShift orig = staffShiftRepository.findById(originalShiftAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công bác sĩ theo ca."));
        Long branchId = orig.getBranch().getBranchId();
        LocalDate workDate = orig.getShiftDate();
        ShiftCode shiftCode = orig.getShiftCode() != null ? orig.getShiftCode() : ShiftCode.MORNING;
        WorkShiftView shiftView = buildShiftView(orig.getBranch(), shiftCode, orig.getStartTime(), orig.getEndTime());
        ClinicResource room = orig.getRoomResourceId() != null
                ? clinicResourceRepository.findByResourceIdAndResourceType(orig.getRoomResourceId(), ClinicResourceType.ROOM).orElse(null)
                : null;
        StaffProfile origStaff = orig.getStaff();

        List<Appointment> affected = findAppointmentsInShift(
                origStaff.getStaffId(), branchId, workDate, orig.getStartTime(), orig.getEndTime(),
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED));

        List<AffectedAppointmentSummary> apptSummaries = affected.stream()
                .map(a -> new AffectedAppointmentSummary(
                        a.getAppointmentId(),
                        a.getAppointmentCode(),
                        a.getPatientProfile() != null ? a.getPatientProfile().getFullName() : "-",
                        a.getExpectedTime(),
                        a.getService() != null ? a.getService().getServiceId() : null,
                        a.getService() != null ? a.getService().getServiceName() : "(Chưa chọn dịch vụ)",
                        a.getStatus() != null ? a.getStatus().name() : ""))
                .toList();

        Set<Long> doctorIds = new LinkedHashSet<>();
        Map<Long, StaffProfile> doctorMap = new LinkedHashMap<>();
        for (StaffProfile sp : staffProfileRepository.findByStatus(StaffStatus.ACTIVE)) {
            if (sp == null || sp.getStaffId() == null) continue;
            if (Objects.equals(sp.getStaffId(), origStaff.getStaffId())) continue;
            if (!sp.getActiveBranchIds(workDate).contains(branchId)) continue;
            if (isDoctorProfile(sp)) {
                doctorIds.add(sp.getStaffId());
                doctorMap.put(sp.getStaffId(), sp);
            }
        }

        List<ReplacementCandidateSummary> candidates = new ArrayList<>();
        for (Long candId : doctorIds) {
            StaffProfile cand = doctorMap.get(candId);
            boolean hasRoomPerm = orig.getRoomResourceId() == null
                    || hasActiveRoomPermission(cand, branchId, orig.getRoomResourceId(), workDate);
            String conflictMsg = findOverlapConflictMessage(candId, branchId, workDate, shiftView);
            boolean hasConflict = conflictMsg != null;

            List<String> missingServices = new ArrayList<>();
            for (Appointment a : affected) {
                if (a.getService() == null || !hasActiveServicePermission(candId, a.getService().getServiceId(), branchId, workDate)) {
                    String svcLabel = a.getService() != null ? a.getService().getServiceName() : "(Thiếu dịch vụ)";
                    if (!missingServices.contains(svcLabel)) {
                        missingServices.add(svcLabel);
                    }
                }
            }

            boolean eligible = hasRoomPerm && !hasConflict && missingServices.isEmpty();
            candidates.add(new ReplacementCandidateSummary(
                    cand.getStaffId(),
                    cand.getStaffCode(),
                    cand.getFullName(),
                    cand.getSpecialty(),
                    hasRoomPerm,
                    hasConflict,
                    conflictMsg,
                    missingServices,
                    eligible));
        }

        candidates.sort(Comparator
                .comparing(ReplacementCandidateSummary::eligibleWithoutOverride).reversed()
                .thenComparing(ReplacementCandidateSummary::hasTimeConflict)
                .thenComparing(ReplacementCandidateSummary::fullName));

        String shiftLabel = shiftView.getShiftName() + " (" + orig.getStartTime() + " - " + orig.getEndTime() + ")";
        String roomLabel = room != null ? room.getRoomCode() + " - " + room.getRoomName() : "Phòng #" + orig.getRoomResourceId();
        return new ReplacementPreview(
                orig.getShiftId(),
                branchId,
                workDate,
                shiftCode.getCanonicalId(),
                shiftLabel,
                orig.getRoomResourceId(),
                roomLabel,
                origStaff.getStaffId(),
                origStaff.getFullName(),
                apptSummaries,
                candidates);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReplacementResult replaceDoctorInShift(
            Long originalShiftAssignmentId,
            Long replacementStaffId,
            boolean overrideRoomPermission,
            String replacementReason,
            Long actorUserId) {
        if (originalShiftAssignmentId == null || replacementStaffId == null) {
            throw new IllegalArgumentException("Vui lòng chọn phân công gốc và bác sĩ thay thế.");
        }
        String cleanReason = replacementReason != null ? replacementReason.trim() : "";
        if (cleanReason.length() < 5) {
            throw new IllegalArgumentException("Vui lòng nhập lý do thay thế (tối thiểu 5 ký tự).");
        }
        if (overrideRoomPermission && cleanReason.length() < 10) {
            throw new IllegalArgumentException("Ngoại lệ thay thế ngoài phân công phòng yêu cầu lý do chi tiết tối thiểu 10 ký tự.");
        }

        User actor = actorUserId != null
                ? userRepository.findById(actorUserId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Người dùng không hợp lệ."))
                : null;
        if (overrideRoomPermission) {
            if (actor == null || !userRepository.hasActiveAdminRole(actor.getUserId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Chỉ tài khoản ADMIN mới được phép bật ngoại lệ thay thế bác sĩ ngoài phòng.");
            }
        }

        StaffShift snapshot = staffShiftRepository.findById(originalShiftAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công bác sĩ gốc."));
        if (snapshot.getShiftDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể thay thế bác sĩ cho ngày đã qua.");
        }

        Long branchId = snapshot.getBranch().getBranchId();
        Long oldStaffId = snapshot.getStaff().getStaffId();
        Long roomId = snapshot.getRoomResourceId();
        LocalDate workDate = snapshot.getShiftDate();

        if (Objects.equals(oldStaffId, replacementStaffId)) {
            throw new IllegalArgumentException("Bác sĩ thay thế không được trùng với bác sĩ gốc.");
        }

        List<Long> oldApptIds = appointmentRepository.findAffectedAppointments(
                        oldStaffId, workDate, workDate,
                        List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN))
                .stream().map(Appointment::getAppointmentId).filter(Objects::nonNull).toList();
        List<Long> newApptIds = appointmentRepository.findAffectedAppointments(
                        replacementStaffId, workDate, workDate,
                        List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN))
                .stream().map(Appointment::getAppointmentId).filter(Objects::nonNull).toList();

        List<Long> sortedApptIds = new ArrayList<>();
        sortedApptIds.addAll(oldApptIds);
        sortedApptIds.addAll(newApptIds);
        sortedApptIds = sortedApptIds.stream().distinct().sorted().toList();

        List<Long> sortedStaffIds = Arrays.stream(new Long[]{oldStaffId, replacementStaffId}).sorted().toList();

        Branch branch = branchRepository.findByIdForUpdate(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        Map<Long, StaffProfile> lockedDoctors = lockDoctorsInOrder(sortedStaffIds);
        for (Long sid : sortedStaffIds) {
            staffShiftRepository.lockByStaffAndDateOrderByIdAsc(sid, workDate);
        }
        ClinicResource room = roomId != null
                ? clinicResourceRepository.findByIdInAndTypeForUpdateOrderByResourceIdAsc(List.of(roomId), ClinicResourceType.ROOM).stream().findFirst().orElse(null)
                : null;

        Map<Long, Appointment> lockedApptMap = new LinkedHashMap<>();
        if (!sortedApptIds.isEmpty()) {
            for (Appointment a : appointmentRepository.findByIdInForUpdateOrderByAppointmentIdAsc(sortedApptIds)) {
                lockedApptMap.put(a.getAppointmentId(), a);
            }
        }

        StaffShift original = staffShiftRepository.lockById(originalShiftAssignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công bác sĩ gốc."));
        if (!"ACTIVE".equalsIgnoreCase(original.getStatus()) && !"ON_LEAVE".equalsIgnoreCase(original.getStatus())) {
            throw new IllegalStateException("Phân công gốc đã được thay thế hoặc hủy trước đó.");
        }

        StaffProfile oldDoctor = lockedDoctors.get(oldStaffId);
        StaffProfile newDoctor = lockedDoctors.get(replacementStaffId);
        ShiftCode shiftCode = original.getShiftCode() != null ? original.getShiftCode() : ShiftCode.MORNING;
        WorkShiftView shiftView = buildShiftView(branch, shiftCode, original.getStartTime(), original.getEndTime());

        validateDoctorEligibleForShift(newDoctor, branchId, workDate, shiftView);
        if (!overrideRoomPermission && roomId != null && !hasActiveRoomPermission(newDoctor, branchId, roomId, workDate)) {
            String roomCode = room != null ? room.getRoomCode() : ("#" + roomId);
            throw new IllegalArgumentException("Bác sĩ " + newDoctor.getFullName()
                    + " chưa được cấp quyền phòng " + roomCode
                    + ". Vui lòng chọn bác sĩ đã được phân công phòng này hoặc bật Ngoại lệ ADMIN.");
        }

        List<Appointment> checkedInOld = findAppointmentsInShift(oldStaffId, branchId, workDate, original.getStartTime(), original.getEndTime(),
                List.of(AppointmentStatus.CHECKED_IN));
        if (!checkedInOld.isEmpty()) {
            throw new IllegalStateException("Không thể thay thế bác sĩ vì đang có bệnh nhân đã tiếp nhận (CHECKED_IN) trong ca trực.");
        }

        List<Appointment> currentAffectedOld = findAppointmentsInShift(oldStaffId, branchId, workDate, original.getStartTime(), original.getEndTime(),
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED));
        for (Appointment cur : currentAffectedOld) {
            if (!lockedApptMap.containsKey(cur.getAppointmentId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Phát sinh lịch hẹn mới #" + cur.getAppointmentCode() + " trong lúc xử lý thay thế. Vui lòng thử lại.");
            }
        }

        original.setStatus("REPLACED");
        staffShiftRepository.saveAndFlush(original);

        StaffShift replacement = new StaffShift();
        replacement.setBranch(branch);
        replacement.setStaff(newDoctor);
        replacement.setWorkShift(original.getWorkShift());
        replacement.setRoomResourceId(original.getRoomResourceId());
        replacement.setChairResourceId(original.getChairResourceId());
        replacement.setShiftDate(workDate);
        replacement.setShiftCode(shiftCode);
        replacement.setStartTime(original.getStartTime());
        replacement.setEndTime(original.getEndTime());
        replacement.setReplacedFromStaff(oldDoctor);
        replacement.setStatus("ACTIVE");
        replacement.setAttendanceStatus("SCHEDULED");
        replacement.setNotes(cleanNote("Thay thế " + oldDoctor.getFullName() + ": " + cleanReason));
        replacement = staffShiftRepository.saveAndFlush(replacement);

        List<Appointment> newDocExistingAppts = findAppointmentsInShift(
                replacementStaffId, branchId, workDate, original.getStartTime(), original.getEndTime(),
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN));

        int transferredCount = 0;
        int needsReassignmentCount = 0;
        String roomCode = room != null ? room.getRoomCode() : String.valueOf(roomId);

        for (Appointment app : currentAffectedOld) {
            boolean hasSvcPerm = app.getService() != null
                    && hasActiveServicePermission(replacementStaffId, app.getService().getServiceId(), branchId, workDate);
            boolean hasApptConflict = hasDoctorAppointmentTimeOverlap(app, newDocExistingAppts);

            if (hasSvcPerm && !hasApptConflict) {
                String oldSnap = "doctor=" + oldStaffId + "|status=" + app.getStatus();
                app.setDoctor(newDoctor);
                app.setResourceStatus(AppointmentResourceStatus.OK);
                app.setResourceConflictNote(null);
                appointmentRepository.save(app);

                List<com.cvdcms.entity.vo.AppointmentSchedulingSnapshotVO.ResourceReservationVO> appResList = app.getReservations();
                List<com.cvdcms.entity.vo.AppointmentSchedulingSnapshotVO.ResourceReservationVO> newReservations = new ArrayList<>();
                boolean updatedRes = false;
                for (var res : appResList) {
                    if (res.getStatus() == ReservationStatus.RESERVED
                            && res.getResourceType() == ReservationResourceType.DOCTOR
                            && Objects.equals(oldStaffId, res.getResourceId())) {
                        res.setStatus(ReservationStatus.RELEASED);
                        res.setReleasedReason("DOCTOR_REPLACED_BY_SHIFT");
                        res.setReleasedAt(LocalDateTime.now());

                        var newDocRes = com.cvdcms.entity.vo.AppointmentSchedulingSnapshotVO.ResourceReservationVO.builder()
                                .resourceType(ReservationResourceType.DOCTOR)
                                .resourceId(replacementStaffId)
                                .usageScope(res.getUsageScope())
                                .isRoomExclusive(false)
                                .startAt(res.getStartAt())
                                .endAt(res.getEndAt())
                                .status(ReservationStatus.RESERVED)
                                .build();
                        newReservations.add(newDocRes);
                        updatedRes = true;
                    }
                }
                if (updatedRes) {
                    appResList.addAll(newReservations);
                    appointmentRepository.save(app);
                }

                if (systemAuditLogRepository != null) {
                    systemAuditLogRepository.save(AuditService.buildAppointmentHistory(
                            app,
                            actor != null ? actor.getUserId() : null,
                            "DOCTOR_REPLACED",
                            oldSnap,
                            "doctor=" + replacementStaffId + "|room=" + roomCode,
                            "Thay thế bác sĩ trực (" + oldDoctor.getFullName() + " -> " + newDoctor.getFullName() + "): " + cleanReason));
                }

                newDocExistingAppts.add(app);
                transferredCount++;
            } else {
                app.setResourceStatus(AppointmentResourceStatus.NEEDS_REASSIGNMENT);
                String noteMsg = !hasSvcPerm
                        ? "BS thay thế " + newDoctor.getFullName() + " thiếu quyền thực hiện dịch vụ"
                        : "BS thay thế " + newDoctor.getFullName() + " bị trùng khung giờ khám";
                app.setResourceConflictNote(noteMsg);
                appointmentRepository.save(app);

                if (systemAuditLogRepository != null) {
                    systemAuditLogRepository.save(AuditService.buildAppointmentHistory(
                            app,
                            actor != null ? actor.getUserId() : null,
                            "NEEDS_REASSIGNMENT",
                            "doctor=" + oldStaffId,
                            "doctor=" + oldStaffId + "|NEEDS_REASSIGNMENT",
                            noteMsg));
                }
                needsReassignmentCount++;
            }
        }

        LocalDateTime replacedAt = LocalDateTime.now();
        DoctorShiftReplacementLogView logView = DoctorShiftReplacementLogView.builder()
                .branchId(branch.getBranchId())
                .workDate(workDate)
                .shift(new DoctorShiftReplacementLogView.ShiftRef(shiftCode.getCanonicalId(), shiftView.getShiftName()))
                .room(new DoctorShiftReplacementLogView.RoomRef(roomId, roomCode))
                .replacedForStaff(new DoctorShiftReplacementLogView.StaffRef(oldDoctor.getStaffId(), oldDoctor.getFullName()))
                .replacementStaff(new DoctorShiftReplacementLogView.StaffRef(newDoctor.getStaffId(), newDoctor.getFullName()))
                .originalShiftAssignmentId(original.getShiftId())
                .replacementShiftAssignmentId(replacement.getShiftId())
                .roomPermissionOverridden(overrideRoomPermission)
                .isEmergency(false)
                .transferredAppointmentCount(transferredCount)
                .needsReassignmentCount(needsReassignmentCount)
                .replacementReason(cleanReason)
                .replacedByUser(actor != null ? new DoctorShiftReplacementLogView.UserRef(actor.getUserId(), actor.getUsername()) : null)
                .replacedAt(replacedAt)
                .build();

        SystemAuditLog auditEntry = new SystemAuditLog();
        auditEntry.setEntityTable("DOCTOR_SHIFT_REPLACEMENT");
        auditEntry.setEntityId(original.getShiftId() != null ? original.getShiftId() : 0L);
        auditEntry.setAction(overrideRoomPermission ? "REPLACE_DOCTOR_SHIFT_ROOM_OVERRIDE" : "REPLACE_DOCTOR_SHIFT");
        auditEntry.setUser(actor);
        auditEntry.setBranch(branch);
        auditEntry.setMetadataJson(AuditService.serialize(logView));
        auditEntry = systemAuditLogRepository.save(auditEntry);

        return new ReplacementResult(
                auditEntry.getLogId(),
                replacement.getShiftId(),
                transferredCount,
                needsReassignmentCount);
    }

    @Transactional(readOnly = true)
    public List<DoctorShiftAssignmentView> findWeekAssignments(Long branchId, LocalDate fromDate, LocalDate toDate) {
        if (branchId == null || fromDate == null || toDate == null) {
            return List.of();
        }
        List<StaffShift> shifts = staffShiftRepository.findByBranchAndDateRangeWithDetails(branchId, fromDate, toDate);
        Map<Long, ClinicResource> roomCache = new HashMap<>();
        Map<Long, ClinicResource> chairCache = new HashMap<>();
        List<DoctorShiftAssignmentView> result = new ArrayList<>();
        for (StaffShift ss : shifts) {
            if (ss.getRoomResourceId() == null) {
                continue;
            }
            ClinicResource room = roomCache.computeIfAbsent(ss.getRoomResourceId(),
                    rid -> clinicResourceRepository.findByResourceIdAndResourceType(rid, ClinicResourceType.ROOM).orElse(null));
            if (room == null) {
                continue;
            }
            ClinicResource chair = ss.getChairResourceId() != null
                    ? chairCache.computeIfAbsent(ss.getChairResourceId(),
                    cid -> clinicResourceRepository.findByResourceIdAndResourceType(cid, ClinicResourceType.DENTAL_CHAIR).orElse(null))
                    : null;
            DoctorShiftAssignmentRole role = ss.getReplacedFromStaff() != null
                    ? DoctorShiftAssignmentRole.REPLACEMENT
                    : (chair != null ? DoctorShiftAssignmentRole.PRIMARY : DoctorShiftAssignmentRole.CO_ATTENDING);
            result.add(toAssignmentView(ss, room, chair, role));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<DoctorShiftReplacementLogView> findReplacementLogs(Long branchId, LocalDate fromDate, LocalDate toDate) {
        if (branchId == null || fromDate == null || toDate == null) {
            return List.of();
        }
        return systemAuditLogRepository.findByEntityTableOrderByCreatedAtDescLogIdDesc("DOCTOR_SHIFT_REPLACEMENT")
                .stream()
                .map(entry -> {
                    DoctorShiftReplacementLogView view = AuditService.deserialize(
                            entry.getMetadataJson(), DoctorShiftReplacementLogView.class);
                    if (view != null) {
                        view.setReplacementLogId(entry.getLogId());
                    }
                    return view;
                })
                .filter(v -> v != null
                        && Objects.equals(v.getBranchId(), branchId)
                        && v.getWorkDate() != null
                        && !v.getWorkDate().isBefore(fromDate)
                        && !v.getWorkDate().isAfter(toDate))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StaffProfile> findBranchDoctors(Long branchId) {
        if (branchId == null) return List.of();
        List<StaffProfile> result = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        LocalDate today = LocalDate.now();
        for (StaffProfile sp : staffProfileRepository.findByStatus(StaffStatus.ACTIVE)) {
            if (sp == null || sp.getStaffId() == null) continue;
            if (sp.getActiveBranchIds(today).contains(branchId) && isDoctorProfile(sp) && seen.add(sp.getStaffId())) {
                result.add(sp);
            }
        }
        result.sort(Comparator.comparing(StaffProfile::getFullName));
        return result;
    }

    // ===================== HELPERS =====================

    private StaffShift upsertDoctorStaffShift(
            StaffProfile doctor, Branch branch, ShiftCode shiftCode, WorkShiftView shiftView,
            LocalDate workDate, Long roomId, Long chairId, String note) {
        List<StaffShift> existing = staffShiftRepository.findByStaff_StaffIdAndShiftDateBetween(
                doctor.getStaffId(), workDate, workDate);
        StaffShift reusable = null;
        long totalMinutes = 0;
        for (StaffShift ss : existing) {
            if (ss.getBranch() != null && Objects.equals(branch.getBranchId(), ss.getBranch().getBranchId())
                    && ss.getShiftCode() == shiftCode) {
                reusable = ss;
                continue;
            }
            if (!"CANCELLED".equalsIgnoreCase(ss.getStatus()) && !"REPLACED".equalsIgnoreCase(ss.getStatus())
                    && ss.getStartTime() != null && ss.getEndTime() != null) {
                totalMinutes += Duration.between(ss.getStartTime(), ss.getEndTime()).toMinutes();
            }
        }
        long newShiftMinutes = Duration.between(shiftView.getStartTime(), shiftView.getEndTime()).toMinutes();
        if (reusable != null) {
            if ("ON_LEAVE".equalsIgnoreCase(reusable.getStatus())) {
                throw new IllegalArgumentException("Bác sĩ " + doctor.getFullName() + " đang ở trạng thái nghỉ phép ở ca này.");
            }
            if ("CANCELLED".equalsIgnoreCase(reusable.getStatus()) || "REPLACED".equalsIgnoreCase(reusable.getStatus())) {
                if (totalMinutes + newShiftMinutes > WorkShiftService.MAX_SHIFT_MINUTES) {
                    throw new IllegalArgumentException("Tổng thời giờ làm việc trong ngày vượt quá 12 giờ.");
                }
                reusable.setStatus("ACTIVE");
            }
            reusable.setRoomResourceId(roomId);
            reusable.setChairResourceId(chairId);
            reusable.setStartTime(shiftView.getStartTime());
            reusable.setEndTime(shiftView.getEndTime());
            if (workShiftRepository != null && shiftView.getShiftId() != null) {
                workShiftRepository.findById(shiftView.getShiftId()).ifPresent(reusable::setWorkShift);
            }
            if (note != null) reusable.setNotes(note);
            return staffShiftRepository.saveAndFlush(reusable);
        }

        if (totalMinutes + newShiftMinutes > WorkShiftService.MAX_SHIFT_MINUTES) {
            throw new IllegalArgumentException("Tổng thời giờ làm việc trong ngày của bác sĩ " + doctor.getFullName() + " vượt quá 12 giờ.");
        }

        StaffShift created = new StaffShift();
        created.setStaff(doctor);
        created.setBranch(branch);
        if (workShiftRepository != null && shiftView.getShiftId() != null) {
            workShiftRepository.findById(shiftView.getShiftId()).ifPresent(created::setWorkShift);
        }
        created.setRoomResourceId(roomId);
        created.setChairResourceId(chairId);
        created.setShiftDate(workDate);
        created.setShiftCode(shiftCode);
        created.setStartTime(shiftView.getStartTime());
        created.setEndTime(shiftView.getEndTime());
        created.setStatus("ACTIVE");
        created.setAttendanceStatus("SCHEDULED");
        created.setNotes(note);
        return staffShiftRepository.saveAndFlush(created);
    }

    private DoctorShiftAssignmentView toAssignmentView(StaffShift ss, ClinicResource room, ClinicResource chair, DoctorShiftAssignmentRole role) {
        DoctorShiftAssignmentView dsa = new DoctorShiftAssignmentView();
        dsa.setShiftAssignmentId(ss.getShiftId());
        dsa.setBranch(ss.getBranch());
        dsa.setWorkDate(ss.getShiftDate());
        ShiftCode code = ss.getShiftCode() != null ? ss.getShiftCode() : ShiftCode.MORNING;
        WorkShiftView ws;
        if (ss.getWorkShift() != null && ss.getWorkShift().getWorkShiftId() != null) {
            WorkShift dbWs = ss.getWorkShift();
            ws = new WorkShiftView();
            ws.setShiftId(dbWs.getWorkShiftId());
            ws.setBranch(ss.getBranch());
            ws.setShiftCode(dbWs.getShiftCode() != null ? dbWs.getShiftCode() : code.name());
            ws.setShiftName(dbWs.getShiftName() != null ? dbWs.getShiftName() : code.getDefaultName());
            ws.setStartTime(ss.getStartTime() != null ? ss.getStartTime() : dbWs.getStartTime());
            ws.setEndTime(ss.getEndTime() != null ? ss.getEndTime() : dbWs.getEndTime());
            ws.setIsActive(dbWs.getIsActive());
        } else {
            WorkShiftView resolvedWs = resolveShiftViewForRecord(ss.getBranch(), code, ss.getStartTime(), ss.getEndTime());
            ws = new WorkShiftView();
            ws.setShiftId(resolvedWs.getShiftId());
            ws.setBranch(ss.getBranch());
            ws.setShiftCode(resolvedWs.getShiftCode());
            ws.setShiftName(resolvedWs.getShiftName());
            ws.setStartTime(ss.getStartTime() != null ? ss.getStartTime() : resolvedWs.getStartTime());
            ws.setEndTime(ss.getEndTime() != null ? ss.getEndTime() : resolvedWs.getEndTime());
            ws.setIsActive(resolvedWs.getIsActive());
        }
        dsa.setShift(ws);
        StaffScheduleView sched = new StaffScheduleView();
        sched.setScheduleId(ss.getShiftId());
        sched.setStaff(ss.getStaff());
        sched.setBranch(ss.getBranch());
        sched.setShift(ws);
        sched.setWorkDate(ss.getShiftDate());
        dsa.setStaffSchedule(sched);
        dsa.setRoom(room);
        dsa.setChair(chair);
        dsa.setStaff(ss.getStaff());
        dsa.setAssignmentRole(role);
        dsa.setStatus(parseAssignmentStatus(ss.getStatus()));
        dsa.setReplacedForStaff(ss.getReplacedFromStaff());
        dsa.setNote(ss.getNotes());
        dsa.setCreatedAt(ss.getCreatedAt());
        return dsa;
    }

    private static boolean isDoctorProfile(StaffProfile sp) {
        if (sp == null) return false;
        if (com.cvdcms.security.RbacCatalog.hasRole(sp.getUser(), "DOCTOR", "BAC_SI")) {
            return true;
        }
        return sp.getStaffCode() != null && sp.getStaffCode().toUpperCase(Locale.ROOT).startsWith("BS");
    }

    private static DoctorShiftAssignmentStatus parseAssignmentStatus(String status) {
        if (status == null) return DoctorShiftAssignmentStatus.ACTIVE;
        return switch (status.trim().toUpperCase(Locale.ROOT)) {
            case "ON_LEAVE" -> DoctorShiftAssignmentStatus.ON_LEAVE;
            case "REPLACED" -> DoctorShiftAssignmentStatus.REPLACED;
            case "CANCELLED" -> DoctorShiftAssignmentStatus.CANCELLED;
            default -> DoctorShiftAssignmentStatus.ACTIVE;
        };
    }

    private WorkShiftView resolveShiftViewForRecord(Branch branch, ShiftCode code, LocalTime start, LocalTime end) {
        if (workShiftService != null && branch != null && branch.getBranchId() != null) {
            List<WorkShiftView> branchShifts = workShiftService.getShiftsByBranch(branch.getBranchId());
            if (start != null && end != null) {
                for (WorkShiftView ws : branchShifts) {
                    if (start.equals(ws.getStartTime()) && end.equals(ws.getEndTime())) {
                        return ws;
                    }
                }
            }
            for (WorkShiftView ws : branchShifts) {
                ShiftCode wsCode = ShiftCode.fromCodeOrName(ws.getShiftCode(), ws.getShiftName(), ws.getStartTime(), ws.getEndTime());
                if (wsCode == code) {
                    return ws;
                }
            }
        }
        return buildShiftView(branch, code, start, end);
    }

    private WorkShiftView resolveShiftView(Branch branch, ShiftCode code) {
        if (workShiftService != null && branch != null && branch.getBranchId() != null) {
            List<WorkShiftView> branchShifts = workShiftService.getShiftsByBranch(branch.getBranchId());
            for (WorkShiftView ws : branchShifts) {
                if (Objects.equals(ws.getShiftId(), code.getCanonicalId())) {
                    return ws;
                }
            }
            for (WorkShiftView ws : branchShifts) {
                ShiftCode wsCode = ShiftCode.fromCodeOrName(ws.getShiftCode(), ws.getShiftName(), ws.getStartTime(), ws.getEndTime());
                if (wsCode == code) {
                    return ws;
                }
            }
        }
        return buildShiftView(branch, code, code.getDefaultStartTime(), code.getDefaultEndTime());
    }

    private static WorkShiftView buildShiftView(Branch branch, ShiftCode code, LocalTime start, LocalTime end) {
        WorkShiftView ws = new WorkShiftView();
        ws.setShiftId(code.getCanonicalId());
        ws.setBranch(branch);
        ws.setShiftCode(code.name());
        ws.setShiftName(code.getDefaultName());
        ws.setStartTime(start != null ? start : code.getDefaultStartTime());
        ws.setEndTime(end != null ? end : code.getDefaultEndTime());
        ws.setIsActive(true);
        return ws;
    }

    private Map<Long, StaffProfile> lockDoctorsInOrder(List<Long> sortedStaffIds) {
        List<StaffProfile> locked = staffProfileRepository.findByIdInForUpdateOrderByStaffIdAsc(sortedStaffIds);
        Map<Long, StaffProfile> map = new LinkedHashMap<>();
        for (StaffProfile sp : locked) {
            map.put(sp.getStaffId(), sp);
        }
        for (Long sid : sortedStaffIds) {
            if (!map.containsKey(sid)) {
                throw new IllegalArgumentException("Không tìm thấy hồ sơ bác sĩ ID #" + sid);
            }
        }
        return map;
    }

    private static boolean hasActiveRoomPermission(StaffProfile doctor, Long branchId, Long roomId, LocalDate workDate) {
        if (doctor == null || branchId == null || roomId == null
                || doctor.getEmploymentProfile() == null
                || doctor.getEmploymentProfile().getRoomAssignments() == null) {
            return false;
        }
        return doctor.getEmploymentProfile().getRoomAssignments().stream()
                .anyMatch(ra -> ra != null
                        && ra.getStatus() == DoctorAssignmentStatus.ACTIVE
                        && Objects.equals(branchId, ra.getBranchId())
                        && Objects.equals(roomId, ra.getRoomId())
                        && (workDate == null || ra.getEffectiveFrom() == null || !workDate.isBefore(ra.getEffectiveFrom()))
                        && (workDate == null || ra.getEffectiveTo() == null || !workDate.isAfter(ra.getEffectiveTo())));
    }

    private static ShiftCode resolveShiftCode(WorkShiftView shift) {
        if (shift == null) return ShiftCode.MORNING;
        if ((shift.getShiftCode() != null && !shift.getShiftCode().isBlank())
                || (shift.getShiftName() != null && !shift.getShiftName().isBlank())
                || shift.getStartTime() != null) {
            return ShiftCode.fromCodeOrName(shift.getShiftCode(), shift.getShiftName(), shift.getStartTime(), shift.getEndTime());
        }
        return ShiftCode.fromLegacyShiftId(shift.getShiftId());
    }

    private void validateDoctorEligibleForShift(StaffProfile doctor, Long branchId, LocalDate workDate, WorkShiftView shift) {
        if (doctor.getStatus() != StaffStatus.ACTIVE) {
            throw new IllegalArgumentException("Bác sĩ " + doctor.getFullName() + " không ở trạng thái ACTIVE.");
        }
        if (!doctor.getActiveBranchIds(workDate).contains(branchId) || !isDoctorProfile(doctor)) {
            throw new IllegalArgumentException("Bác sĩ " + doctor.getFullName() + " không được phân công làm bác sĩ ACTIVE tại chi nhánh này.");
        }
        ShiftCode targetCode = resolveShiftCode(shift);
        boolean onLeave = leaveRequestRepository.findByStaffStaffIdOrderBySubmittedAtDesc(doctor.getStaffId()).stream()
                .anyMatch(l -> l.getStatus() == LeaveStatus.APPROVED
                        && l.getStartDate() != null && l.getEndDate() != null
                        && !workDate.isBefore(l.getStartDate()) && !workDate.isAfter(l.getEndDate())
                        && (l.getShiftCode() == null || l.getShiftCode() == targetCode));
        if (onLeave) {
            throw new IllegalArgumentException("Bác sĩ " + doctor.getFullName() + " đã được duyệt nghỉ phép vào ca/ngày này.");
        }
        String conflict = findOverlapConflictMessage(doctor.getStaffId(), branchId, workDate, shift);
        if (conflict != null) {
            throw new IllegalArgumentException(conflict);
        }
    }

    private boolean hasActiveServicePermission(Long staffId, Long serviceId, Long branchId, LocalDate workDate) {
        if (staffId == null || serviceId == null) return false;
        StaffProfile staff = staffProfileRepository.findById(staffId).orElse(null);
        if (staff == null) return false;
        for (com.cvdcms.entity.vo.StaffEmploymentProfileVO.ServicePermissionVO perm : staff.getActiveServicePermissions()) {
            if (!Objects.equals(serviceId, perm.getServiceId())) continue;
            if (perm.getBranchId() != null && branchId != null && !Objects.equals(branchId, perm.getBranchId())) continue;
            boolean validFrom = perm.getEffectiveFrom() == null || !perm.getEffectiveFrom().isAfter(workDate);
            boolean validTo = perm.getEffectiveTo() == null || !perm.getEffectiveTo().isBefore(workDate);
            if (validFrom && validTo) return true;
        }
        return false;
    }

    private String findOverlapConflictMessage(Long staffId, Long targetBranchId, LocalDate workDate, WorkShiftView targetShift) {
        LocalTime targetStart = targetShift.getStartTime();
        LocalTime targetEnd = targetShift.getEndTime();
        if (targetStart == null || targetEnd == null || !targetEnd.isAfter(targetStart)) {
            return "Khung giờ ca làm việc không hợp lệ.";
        }
        ShiftCode targetCode = resolveShiftCode(targetShift);

        for (StaffShift ex : staffShiftRepository.findByStaffAndDateAndStatusNot(staffId, workDate, "CANCELLED")) {
            if ("REPLACED".equalsIgnoreCase(ex.getStatus())) continue;
            if (ex.getStartTime() == null || ex.getEndTime() == null) continue;
            if (Objects.equals(ex.getBranch().getBranchId(), targetBranchId)
                    && ex.getShiftCode() == targetCode
                    && ex.getRoomResourceId() == null
                    && "ACTIVE".equalsIgnoreCase(ex.getStatus())) {
                continue;
            }
            if (intervalsOverlap(targetStart, targetEnd, ex.getStartTime(), ex.getEndTime())) {
                String exName = ex.getShiftCode() != null ? ex.getShiftCode().getDefaultName() : "Ca trực";
                if (Objects.equals(ex.getBranch().getBranchId(), targetBranchId)) {
                    return "Bác sĩ đã có lịch trực trong ca " + exName + " (" + ex.getStartTime() + "-" + ex.getEndTime() + ").";
                }
                return "Bác sĩ bị trùng thời gian trực tại chi nhánh \"" + ex.getBranch().getBranchName()
                        + "\" (" + ex.getStartTime() + "-" + ex.getEndTime() + ").";
            }
        }
        return null;
    }

    private List<Appointment> findAppointmentsInShift(
            Long staffId, Long branchId, LocalDate workDate, LocalTime start, LocalTime end, List<AppointmentStatus> statuses) {
        List<Appointment> candidates = appointmentRepository.findAffectedAppointments(staffId, workDate, workDate, statuses);
        if (candidates == null || candidates.isEmpty()) return new ArrayList<>();
        List<Appointment> matched = new ArrayList<>();
        for (Appointment app : candidates) {
            if (app.getBranch() == null || !Objects.equals(branchId, app.getBranch().getBranchId())) continue;
            LocalTime t = app.getExpectedTime();
            if (t == null || start == null || end == null || (!t.isBefore(start) && t.isBefore(end))) {
                matched.add(app);
            }
        }
        return matched;
    }

    private boolean hasDoctorAppointmentTimeOverlap(Appointment candidate, List<Appointment> existingList) {
        if (candidate.getExpectedTime() == null) return false;
        LocalTime aStart = candidate.getExpectedTime();
        LocalTime aEnd = candidate.getExpectedEndTime() != null
                ? candidate.getExpectedEndTime()
                : aStart.plusMinutes(candidate.getDurationMinutes() != null ? candidate.getDurationMinutes() : 30);
        for (Appointment ex : existingList) {
            if (ex.getExpectedTime() == null || Objects.equals(ex.getAppointmentId(), candidate.getAppointmentId())) continue;
            LocalTime bStart = ex.getExpectedTime();
            LocalTime bEnd = ex.getExpectedEndTime() != null
                    ? ex.getExpectedEndTime()
                    : bStart.plusMinutes(ex.getDurationMinutes() != null ? ex.getDurationMinutes() : 30);
            if (intervalsOverlap(aStart, aEnd, bStart, bEnd)) return true;
        }
        return false;
    }

    public static boolean intervalsOverlap(LocalTime aStart, LocalTime aEnd, LocalTime bStart, LocalTime bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    private static boolean isDoctorRole(String roleName) {
        if (roleName == null) return false;
        String r = roleName.trim().toUpperCase(Locale.ROOT);
        return r.contains("BAC_SI") || r.contains("DOCTOR") || r.contains("BÁC SĨ");
    }

    private static String cleanNote(String note) {
        if (note == null || note.isBlank()) return null;
        String t = note.trim();
        return t.length() > 250 ? t.substring(0, 250) : t;
    }

    private void writeAuditLog(Long actorUserId, Branch branch, String action, String entityTable, Long entityId,
                               Map<String, Object> oldValues, Map<String, Object> newValues) {
        if (systemAuditLogRepository == null) return;
        try {
            User actor = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;
            ObjectMapper mapper = new ObjectMapper();
            SystemAuditLog audit = new SystemAuditLog();
            audit.setUser(actor);
            audit.setBranch(branch);
            audit.setAction(action);
            audit.setEntityTable(entityTable);
            audit.setEntityId(entityId);
            audit.setOldValuesJson(mapper.writeValueAsString(oldValues));
            audit.setNewValuesJson(mapper.writeValueAsString(newValues));
            audit.setIpAddress("127.0.0.1");
            systemAuditLogRepository.save(audit);
        } catch (Exception ignored) {
        }
    }
}
