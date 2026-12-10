package com.cvdcms.service;

import com.cvdcms.DTO.availability.AvailabilityCheckRequest;
import com.cvdcms.DTO.availability.AvailableResourceOption;
import com.cvdcms.DTO.availability.ResourceAvailabilityResult;
import com.cvdcms.DTO.availability.ServiceTimeWindow;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.AppointmentSchedulingSnapshotVO;
import com.cvdcms.entity.vo.ServiceSchedulingConfigVO;
import com.cvdcms.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Resource Availability Engine (Milestone 3 - READ-ONLY).
 * Chỉ đọc dữ liệu và kiểm tra xung đột đa nguồn lực (Bác sĩ, Phòng, Ghế, Thiết bị)
 * theo khoảng nửa mở [start, end) + travel buffer. Không ghi reservation hay thay đổi dữ liệu.
 */
@Service
public class ResourceAvailabilityService {

    private static final List<AppointmentStatus> ACTIVE_APPOINTMENT_STATUSES = List.of(
            AppointmentStatus.PENDING,
            AppointmentStatus.CONFIRMED,
            AppointmentStatus.CHECKED_IN
    );

    private record ApptReservation(Appointment appointment, AppointmentSchedulingSnapshotVO.ResourceReservationVO res) {}

    private final BranchRepository branchRepository;
    private final ServiceRepository serviceRepository;
    private final StaffShiftRepository staffShiftRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final ClinicResourceRepository clinicResourceRepository;
    private final AppointmentRepository appointmentRepository;
    private final BranchTransitionRuleService transitionRuleService;
    private Clock clock = Clock.system(AppointmentPolicyService.CLINIC_ZONE);

    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    public ResourceAvailabilityService(
            BranchRepository branchRepository,
            ServiceRepository serviceRepository,
            StaffShiftRepository staffShiftRepository,
            LeaveRequestRepository leaveRequestRepository,
            ClinicResourceRepository clinicResourceRepository,
            AppointmentRepository appointmentRepository,
            BranchTransitionRuleService transitionRuleService) {
        this.branchRepository = branchRepository;
        this.serviceRepository = serviceRepository;
        this.staffShiftRepository = staffShiftRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.clinicResourceRepository = clinicResourceRepository;
        this.appointmentRepository = appointmentRepository;
        this.transitionRuleService = transitionRuleService;
    }

    @Transactional(readOnly = true)
    public ResourceAvailabilityResult checkAvailability(AvailabilityCheckRequest request) {
        if (request == null || request.branchId() == null || request.serviceId() == null
                || request.appointmentDate() == null || request.startTime() == null) {
            return ResourceAvailabilityResult.unavailable(
                    "INVALID_TIME_REQUEST",
                    "Thiếu thông tin chi nhánh, dịch vụ, ngày hoặc giờ khám.",
                    null,
                    List.of());
        }

        Optional<Branch> branchOpt = branchRepository.findById(request.branchId());
        if (branchOpt.isEmpty() || !Boolean.TRUE.equals(branchOpt.get().getIsActive())) {
            return ResourceAvailabilityResult.unavailable(
                    "BRANCH_NOT_FOUND",
                    "Chi nhánh không tồn tại hoặc đang ngưng hoạt động.",
                    null,
                    List.of());
        }

        Optional<com.cvdcms.entity.Service> serviceOpt = serviceRepository.findById(request.serviceId());
        if (serviceOpt.isEmpty() || serviceOpt.get().getStatus() != ServiceStatus.ACTIVE) {
            return ResourceAvailabilityResult.unavailable(
                    "SERVICE_UNAVAILABLE",
                    "Dịch vụ không tồn tại hoặc đang ngưng cung cấp.",
                    null,
                    List.of());
        }

        com.cvdcms.entity.Service service = serviceOpt.get();
        Branch branch = branchOpt.get();
        LocalDate date = request.appointmentDate();
        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today)) {
            return ResourceAvailabilityResult.unavailable(
                    "PAST_DATE",
                    "Không thể đặt lịch hoặc kiểm tra khả dụng cho ngày trong quá khứ.",
                    null,
                    List.of());
        }
        String dayToken = date.getDayOfWeek() == DayOfWeek.SUNDAY
                ? "CN"
                : String.valueOf(date.getDayOfWeek().getValue() + 1);
        if (branch.getWorkingDays() == null || Arrays.stream(branch.getWorkingDays().split(","))
                .map(String::trim)
                .noneMatch(dayToken::equalsIgnoreCase)) {
            return ResourceAvailabilityResult.unavailable(
                    "BRANCH_CLOSED_DAY",
                    "Chi nhánh không làm việc vào ngày đã chọn.",
                    null,
                    List.of());
        }

        ServiceTimeWindow window = ResourceTimeIntervalHelper.buildWindow(service, date, request.startTime());
        if (!window.t0().toLocalDate().equals(window.t3().toLocalDate())
                || (branch.getOpeningTime() != null && window.t0().toLocalTime().isBefore(branch.getOpeningTime()))
                || (branch.getClosingTime() != null && window.t3().toLocalTime().isAfter(branch.getClosingTime()))) {
            return ResourceAvailabilityResult.unavailable(
                    "OUTSIDE_BRANCH_HOURS",
                    "Khung giờ khám nằm ngoài giờ mở cửa của chi nhánh.",
                    window,
                    List.of());
        }
        var configuredWindows = branch.getSessionPoliciesSafe().getWindowsSafe();
        if (!configuredWindows.isEmpty()) {
            LocalTime wStart = window.t0().toLocalTime();
            LocalTime wEnd = window.t3().toLocalTime();
            boolean insideActiveWindow = configuredWindows.stream()
                    .filter(w -> w != null && Boolean.TRUE.equals(w.getIsActive())
                            && w.getStartTime() != null && w.getEndTime() != null)
                    .anyMatch(w -> !wStart.isBefore(w.getStartTime()) && !wEnd.isAfter(w.getEndTime()));
            if (!insideActiveWindow) {
                return ResourceAvailabilityResult.unavailable(
                        "SESSION_INACTIVE",
                        "Khung giờ khám không nằm trong ca khám đang hoạt động của chi nhánh.",
                        window,
                        List.of());
            }
        }

        List<StaffShift> allShiftAssignments = staffShiftRepository
                .findByBranchAndDateAndStatus(request.branchId(), date, "ACTIVE").stream()
                .filter(s -> s.getRoomResourceId() != null)
                .toList();
        List<StaffShift> candidateShifts = filterByShiftWindowAndPreferredDoctor(
                allShiftAssignments, window, request.preferredDoctorId());

        if (candidateShifts.isEmpty()) {
            return ResourceAvailabilityResult.unavailable(
                    "NO_SHIFT_FOR_TIME",
                    "Không có bác sĩ nào được phân công phòng trực trong khung giờ này.",
                    window,
                    List.of("Không tìm thấy StaffShift ACTIVE bao phủ ["
                            + window.doctorStart().toLocalTime() + ", " + window.doctorEnd().toLocalTime() + ")."));
        }

        List<ServiceSchedulingConfigVO.ResourceRequirementVO> serviceReqs = service.getResourceRequirements();

        int maxBranchBuffer = transitionRuleService.getActiveRules(request.branchId()).stream()
                .mapToInt(r -> r.getTravelBufferMinutes() != null ? r.getTravelBufferMinutes() : 0)
                .max()
                .orElse(0);

        Set<Long> candidateDoctorIds = new LinkedHashSet<>();
        for (StaffShift ss : candidateShifts) {
            candidateDoctorIds.add(ss.getStaff().getStaffId());
        }

        LocalDateTime docQueryStart = window.doctorStart().minusMinutes(maxBranchBuffer);
        LocalDateTime docQueryEnd = window.doctorEnd().plusMinutes(maxBranchBuffer);
        List<Appointment> doctorAppointments = appointmentRepository
                .findActiveByDoctorIdsAndDateWithDetails(candidateDoctorIds, date, ACTIVE_APPOINTMENT_STATUSES);
        List<ApptReservation> doctorReservations = extractReservations(
                doctorAppointments,
                EnumSet.of(ReservationResourceType.DOCTOR),
                docQueryStart,
                docQueryEnd);

        List<Appointment> branchAppointments = appointmentRepository
                .findActiveByBranchIdAndDateWithDetails(request.branchId(), date, ACTIVE_APPOINTMENT_STATUSES);
        List<ApptReservation> branchOverlapReservations = extractReservations(
                branchAppointments,
                EnumSet.of(ReservationResourceType.ROOM, ReservationResourceType.CHAIR, ReservationResourceType.EQUIPMENT),
                window.t0(),
                window.t3());

        List<ClinicResource> activeBranchEquipments = hasEquipmentRequirement(serviceReqs)
                ? clinicResourceRepository.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                        request.branchId(), ClinicResourceType.EQUIPMENT, EquipmentStatus.ACTIVE.name())
                : List.of();

        List<AvailableResourceOption> options = new ArrayList<>();
        List<String> diagnostics = new ArrayList<>();
        String primaryFailureCode = null;

        for (StaffShift ss : candidateShifts) {
            StaffProfile doctor = ss.getStaff();
            ClinicResource room = ss.getRoomResourceId() != null
                    ? clinicResourceRepository.findByResourceIdAndResourceType(
                            ss.getRoomResourceId(), ClinicResourceType.ROOM).orElse(null)
                    : null;
            ShiftCode shiftCode = ss.getShiftCode() != null ? ss.getShiftCode() : ShiftCode.MORNING;

            if (doctor.getStatus() != StaffStatus.ACTIVE || !"ACTIVE".equalsIgnoreCase(ss.getStatus())) {
                primaryFailureCode = firstNonNull(primaryFailureCode, "NO_SHIFT_FOR_TIME");
                diagnostics.add(doctor.getStaffCode() + ": StaffProfile hoặc StaffShift không ở trạng thái hoạt động.");
                continue;
            }

            if (isDoctorOnApprovedLeave(doctor.getStaffId(), request.branchId(), date, shiftCode)) {
                primaryFailureCode = firstNonNull(primaryFailureCode, "DOCTOR_ON_LEAVE");
                diagnostics.add(doctor.getStaffCode() + ": Bác sĩ có đơn nghỉ phép APPROVED.");
                continue;
            }

            if (!hasActiveServicePermission(doctor, service.getServiceId(), request.branchId(), date)) {
                primaryFailureCode = firstNonNull(primaryFailureCode, "DOCTOR_INELIGIBLE_SERVICE");
                diagnostics.add(doctor.getStaffCode() + ": Không có quyền thực hiện dịch vụ " + service.getServiceCode() + ".");
                continue;
            }

            if (room == null || room.getRoomStatus() != RoomStatus.ACTIVE
                    || !Objects.equals(room.getBranch().getBranchId(), request.branchId())) {
                primaryFailureCode = firstNonNull(primaryFailureCode, "NO_ACTIVE_ROOM");
                diagnostics.add((room != null ? room.getRoomCode() : "UNKNOWN") + ": Phòng không ở trạng thái ACTIVE.");
                continue;
            }

            if (!roomMatchesRequirements(room, serviceReqs)) {
                primaryFailureCode = firstNonNull(primaryFailureCode, "NO_ACTIVE_ROOM");
                diagnostics.add(room.getRoomCode() + ": Loại phòng (" + room.getRoomType() + ") không đáp ứng yêu cầu dịch vụ.");
                continue;
            }

            String docConflictCode = checkDoctorTimeAndBufferConflict(
                    doctor.getStaffId(),
                    request.branchId(),
                    room,
                    window,
                    request.excludeAppointmentId(),
                    doctorReservations,
                    doctorAppointments,
                    diagnostics,
                    doctor.getStaffCode());
            if (docConflictCode != null) {
                primaryFailureCode = firstNonNull(primaryFailureCode, docConflictCode);
                continue;
            }

            Long preferredChairId = ss.getChairResourceId();
            ChairSelectionResult chairSelection = selectAvailableChair(
                    room,
                    preferredChairId,
                    window,
                    request.excludeAppointmentId(),
                    isImmediateStart(request, window),
                    branchOverlapReservations);
            if (!chairSelection.eligible()) {
                primaryFailureCode = firstNonNull(primaryFailureCode, chairSelection.failureCode());
                diagnostics.add(room.getRoomCode() + ": " + chairSelection.reason());
                continue;
            }

            EquipmentSelectionResult equipmentSelection = selectAvailableEquipments(
                    request.branchId(),
                    room,
                    window,
                    serviceReqs,
                    activeBranchEquipments,
                    branchOverlapReservations,
                    request.excludeAppointmentId());
            if (!equipmentSelection.eligible()) {
                primaryFailureCode = firstNonNull(primaryFailureCode, "MISSING_REQUIRED_EQUIPMENT");
                diagnostics.add(room.getRoomCode() + ": " + equipmentSelection.reason());
                continue;
            }

            options.add(new AvailableResourceOption(
                    doctor.getStaffId(),
                    doctor.getStaffCode(),
                    doctor.getFullName(),
                    doctor.getSpecialty(),
                    shiftCode.getCanonicalId(),
                    shiftCode.getDefaultName(),
                    room.getRoomId(),
                    room.getRoomCode(),
                    room.getRoomName(),
                    room.getFloorLabel(),
                    chairSelection.chair() != null ? chairSelection.chair().getChairId() : null,
                    chairSelection.chair() != null ? chairSelection.chair().getChairCode() : null,
                    chairSelection.chair() != null ? chairSelection.chair().getChairName() : null,
                    equipmentSelection.equipmentIds(),
                    equipmentSelection.equipmentCodes(),
                    window));
        }

        if (options.isEmpty()) {
            String finalCode = primaryFailureCode != null ? primaryFailureCode : "NO_SHIFT_FOR_TIME";
            String msg = diagnostics.isEmpty()
                    ? "Không tìm thấy tổ hợp tài nguyên khả dụng cho khung giờ đã chọn."
                    : diagnostics.get(0);
            return ResourceAvailabilityResult.unavailable(finalCode, msg, window, diagnostics);
        }

        options.sort(Comparator
                .comparing(AvailableResourceOption::roomCode)
                .thenComparing(o -> o.chairId() != null ? o.chairId() : 0L)
                .thenComparing(AvailableResourceOption::doctorId));
        return ResourceAvailabilityResult.available(window, options, diagnostics);
    }

    private List<StaffShift> filterByShiftWindowAndPreferredDoctor(
            List<StaffShift> allShiftAssignments,
            ServiceTimeWindow window,
            Long preferredDoctorId) {
        LocalTime docStart = window.doctorStart().toLocalTime();
        LocalTime docEnd = window.doctorEnd().toLocalTime();
        boolean crossesMidnight = !window.doctorEnd().toLocalDate().equals(window.doctorStart().toLocalDate());
        if (crossesMidnight) {
            return List.of();
        }
        List<StaffShift> matched = new ArrayList<>();
        for (StaffShift ss : allShiftAssignments) {
            if (preferredDoctorId != null && !Objects.equals(preferredDoctorId, ss.getStaff().getStaffId())) {
                continue;
            }
            if (ss.getStartTime() == null || ss.getEndTime() == null) {
                continue;
            }
            if (!docStart.isBefore(ss.getStartTime()) && !docEnd.isAfter(ss.getEndTime())) {
                matched.add(ss);
            }
        }
        matched.sort(Comparator.comparing(s -> s.getChairResourceId() == null));
        return matched;
    }

    private boolean isDoctorOnApprovedLeave(Long staffId, Long branchId, LocalDate date, ShiftCode shiftCode) {
        List<LeaveRequest> leaves = leaveRequestRepository.findApprovedForStaffOnDate(staffId, date, LeaveStatus.APPROVED);
        for (LeaveRequest lr : leaves) {
            boolean branchOk = lr.getBranch() == null || Objects.equals(branchId, lr.getBranch().getBranchId());
            boolean shiftOk = lr.getShiftCode() == null || lr.getShiftCode() == shiftCode;
            if (branchOk && shiftOk) {
                return true;
            }
        }
        return false;
    }

    private boolean hasActiveServicePermission(
            StaffProfile doctor,
            Long serviceId,
            Long branchId,
            LocalDate date) {
        if (doctor == null || serviceId == null) return false;
        for (com.cvdcms.entity.vo.StaffEmploymentProfileVO.ServicePermissionVO p : doctor.getActiveServicePermissions()) {
            if (!Objects.equals(serviceId, p.getServiceId())) {
                continue;
            }
            if (p.getBranchId() != null && !Objects.equals(branchId, p.getBranchId())) {
                continue;
            }
            if (p.getEffectiveFrom() != null && p.getEffectiveFrom().isAfter(date)) {
                continue;
            }
            if (p.getEffectiveTo() != null && p.getEffectiveTo().isBefore(date)) {
                continue;
            }
            return true;
        }
        return false;
    }

    private boolean roomMatchesRequirements(ClinicResource room, List<ServiceSchedulingConfigVO.ResourceRequirementVO> reqs) {
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> roomTypeReqs = reqs.stream()
                .filter(r -> r.getResourceKind() == ResourceRequirementKind.ROOM_TYPE && Boolean.TRUE.equals(r.getIsRequired()))
                .toList();
        if (!roomTypeReqs.isEmpty()) {
            boolean anyMatch = roomTypeReqs.stream().anyMatch(r -> r.getRoomType() == room.getRoomType());
            if (!anyMatch) {
                return false;
            }
        }
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> specificRoomReqs = reqs.stream()
                .filter(r -> r.getResourceKind() == ResourceRequirementKind.SPECIFIC_ROOM && Boolean.TRUE.equals(r.getIsRequired()))
                .toList();
        if (!specificRoomReqs.isEmpty()) {
            return specificRoomReqs.stream()
                    .anyMatch(r -> r.getRoomId() != null && Objects.equals(room.getRoomId(), r.getRoomId()));
        }
        return true;
    }

    private String checkDoctorTimeAndBufferConflict(
            Long doctorId,
            Long branchId,
            ClinicResource candidateRoom,
            ServiceTimeWindow window,
            Long excludeAppointmentId,
            List<ApptReservation> doctorReservations,
            List<Appointment> doctorAppointments,
            List<String> diagnostics,
            String doctorCode) {
        Set<Long> reservationCoveredApptIds = new HashSet<>();

        for (ApptReservation item : doctorReservations) {
            var res = item.res();
            if (!Objects.equals(doctorId, res.getResourceId())) {
                continue;
            }
            Appointment appt = item.appointment();
            if (excludeAppointmentId != null && Objects.equals(excludeAppointmentId, appt.getAppointmentId())) {
                continue;
            }
            reservationCoveredApptIds.add(appt.getAppointmentId());

            ClinicResource existingRoom = appt.getAssignedRoom();
            boolean sameBranch = appt.getBranch() != null && Objects.equals(branchId, appt.getBranch().getBranchId());
            int bufAfterExisting = (sameBranch && existingRoom != null)
                    ? transitionRuleService.resolveBufferMinutes(branchId, existingRoom, candidateRoom) : 0;
            int bufAfterCand = (sameBranch && existingRoom != null)
                    ? transitionRuleService.resolveBufferMinutes(branchId, candidateRoom, existingRoom) : 0;

            if (ResourceTimeIntervalHelper.conflictsWithBuffer(
                    window.doctorStart(), window.doctorEnd(),
                    res.getStartAt(), res.getEndAt(),
                    bufAfterExisting, bufAfterCand)) {
                boolean directOverlap = ResourceTimeIntervalHelper.overlapsHalfOpen(
                        window.doctorStart(), window.doctorEnd(), res.getStartAt(), res.getEndAt());
                String code = directOverlap ? "DOCTOR_TIME_CONFLICT" : "DOCTOR_TRAVEL_BUFFER_CONFLICT";
                diagnostics.add(doctorCode + ": Trùng/vi phạm buffer với reservation lịch #" + appt.getAppointmentCode()
                        + " [" + res.getStartAt().toLocalTime() + ", " + res.getEndAt().toLocalTime() + ").");
                return code;
            }
        }

        // Fallback an toàn cho các lịch hẹn cũ chưa có DOCTOR reservation
        for (Appointment appt : doctorAppointments) {
            if (appt.getDoctor() == null || !Objects.equals(doctorId, appt.getDoctor().getStaffId())) {
                continue;
            }
            if (excludeAppointmentId != null && Objects.equals(excludeAppointmentId, appt.getAppointmentId())) {
                continue;
            }
            if (reservationCoveredApptIds.contains(appt.getAppointmentId())) {
                continue;
            }
            ServiceTimeWindow exWin = ResourceTimeIntervalHelper.buildWindowFromAppointment(appt);
            if (exWin == null) {
                continue;
            }
            ClinicResource existingRoom = appt.getAssignedRoom();
            boolean sameBranch = appt.getBranch() != null && Objects.equals(branchId, appt.getBranch().getBranchId());
            int bufAfterExisting = (sameBranch && existingRoom != null)
                    ? transitionRuleService.resolveBufferMinutes(branchId, existingRoom, candidateRoom) : 0;
            int bufAfterCand = (sameBranch && existingRoom != null)
                    ? transitionRuleService.resolveBufferMinutes(branchId, candidateRoom, existingRoom) : 0;

            if (ResourceTimeIntervalHelper.conflictsWithBuffer(
                    window.doctorStart(), window.doctorEnd(),
                    exWin.doctorStart(), exWin.doctorEnd(),
                    bufAfterExisting, bufAfterCand)) {
                boolean directOverlap = ResourceTimeIntervalHelper.overlapsHalfOpen(
                        window.doctorStart(), window.doctorEnd(), exWin.doctorStart(), exWin.doctorEnd());
                String code = directOverlap ? "DOCTOR_TIME_CONFLICT" : "DOCTOR_TRAVEL_BUFFER_CONFLICT";
                diagnostics.add(doctorCode + ": Trùng/vi phạm buffer với lịch hẹn #" + appt.getAppointmentCode()
                        + " [" + exWin.doctorStart().toLocalTime() + ", " + exWin.doctorEnd().toLocalTime() + ").");
                return code;
            }
        }
        return null;
    }

    private boolean isImmediateStart(AvailabilityCheckRequest request, ServiceTimeWindow window) {
        if (request.immediateDispatch()) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return request.appointmentDate().equals(now.toLocalDate())
                && !window.t0().isAfter(now.plusMinutes(5));
    }

    private record ChairSelectionResult(boolean eligible, ClinicResource chair, String failureCode, String reason) {}

    private ChairSelectionResult selectAvailableChair(
            ClinicResource room,
            Long preferredChairId,
            ServiceTimeWindow window,
            Long excludeAppointmentId,
            boolean immediateStart,
            List<ApptReservation> branchOverlapReservations) {
        List<ApptReservation> roomReservations = branchOverlapReservations.stream()
                .filter(r -> r.res().getResourceType() == ReservationResourceType.ROOM
                        && Objects.equals(room.getRoomId(), r.res().getResourceId())
                        && (excludeAppointmentId == null || !Objects.equals(excludeAppointmentId, r.appointment().getAppointmentId())))
                .toList();

        List<ClinicResource> allRoomChairs = clinicResourceRepository
                .findByParentResourceResourceIdAndResourceTypeOrderByResourceCodeAsc(
                        room.getRoomId(), ClinicResourceType.DENTAL_CHAIR);
        List<ClinicResource> operableChairs = allRoomChairs.stream()
                .filter(c -> c.getChairStatus() != ChairStatus.MAINTENANCE && c.getChairStatus() != ChairStatus.INACTIVE)
                .sorted(Comparator.comparing(ClinicResource::getChairId))
                .toList();
        Set<Long> roomChairIds = new HashSet<>();
        for (ClinicResource c : allRoomChairs) {
            roomChairIds.add(c.getChairId());
        }

        List<ApptReservation> chairReservationsInRoom = branchOverlapReservations.stream()
                .filter(r -> r.res().getResourceType() == ReservationResourceType.CHAIR
                        && roomChairIds.contains(r.res().getResourceId())
                        && (excludeAppointmentId == null || !Objects.equals(excludeAppointmentId, r.appointment().getAppointmentId())))
                .toList();

        if (window.roomExclusive()) {
            if (!roomReservations.isEmpty() || !chairReservationsInRoom.isEmpty()) {
                return new ChairSelectionResult(false, null, "ROOM_EXCLUSIVE_CONFLICT",
                        "Phòng yêu cầu độc quyền nhưng đang có lịch giao cắt trong khoảng ["
                                + window.t0().toLocalTime() + ", " + window.t3().toLocalTime() + ").");
            }
        } else {
            boolean hasExclusiveBooking = roomReservations.stream()
                    .anyMatch(r -> Boolean.TRUE.equals(r.res().getIsRoomExclusive()));
            if (hasExclusiveBooking) {
                return new ChairSelectionResult(false, null, "ROOM_EXCLUSIVE_CONFLICT",
                        "Phòng đang bị giữ độc quyền bởi một thủ thuật khác.");
            }
        }

        if (!window.requiresChair()) {
            if (!roomReservations.isEmpty()) {
                return new ChairSelectionResult(false, null, "ROOM_EXCLUSIVE_CONFLICT",
                        "Phòng không dùng ghế đã có lịch giữ chỗ giao cắt.");
            }
            return new ChairSelectionResult(true, null, null, null);
        }

        if (operableChairs.isEmpty()) {
            return new ChairSelectionResult(false, null, "NO_AVAILABLE_CHAIR",
                    "Phòng không có ghế nha khoa khả dụng (đều MAINTENANCE/INACTIVE hoặc chưa có ghế).");
        }

        List<ClinicResource> candidateChairs = preferredChairId != null
                ? operableChairs.stream().filter(c -> Objects.equals(preferredChairId, c.getChairId())).toList()
                : operableChairs;
        if (candidateChairs.isEmpty()) {
            return new ChairSelectionResult(false, null, "NO_AVAILABLE_CHAIR",
                    "Ghế cố định được phân công cho bác sĩ trong ca này hiện không khả dụng (bảo trì hoặc ngưng hoạt động).");
        }

        Set<Long> busyChairIds = new HashSet<>();
        for (ApptReservation cr : chairReservationsInRoom) {
            busyChairIds.add(cr.res().getResourceId());
        }

        boolean sawOperationalBusyChair = false;
        for (ClinicResource chair : candidateChairs) {
            if (busyChairIds.contains(chair.getChairId())) {
                continue;
            }
            if (immediateStart && (chair.getChairStatus() == ChairStatus.IN_USE || chair.getChairStatus() == ChairStatus.TURNOVER)) {
                sawOperationalBusyChair = true;
                continue;
            }
            return new ChairSelectionResult(true, chair, null, null);
        }

        if (sawOperationalBusyChair) {
            return new ChairSelectionResult(false, null, "CHAIR_BUSY_IN_USE_OR_TURNOVER",
                    "Ghế trong phòng đang ở trạng thái IN_USE hoặc TURNOVER, chưa sẵn sàng đón ca tức thời.");
        }
        return new ChairSelectionResult(false, null, "NO_AVAILABLE_CHAIR",
                "Tất cả ghế khả dụng trong phòng đã có lịch giữ chỗ trong khoảng ["
                        + window.t0().toLocalTime() + ", " + window.t3().toLocalTime() + ").");
    }

    private boolean hasEquipmentRequirement(List<ServiceSchedulingConfigVO.ResourceRequirementVO> reqs) {
        return reqs.stream().anyMatch(r -> r.getResourceKind() == ResourceRequirementKind.EQUIPMENT_TYPE
                || r.getResourceKind() == ResourceRequirementKind.SPECIFIC_EQUIPMENT);
    }

    private record EquipmentSelectionResult(
            boolean eligible,
            List<Long> equipmentIds,
            List<String> equipmentCodes,
            String reason) {}

    private EquipmentSelectionResult selectAvailableEquipments(
            Long branchId,
            ClinicResource room,
            ServiceTimeWindow window,
            List<ServiceSchedulingConfigVO.ResourceRequirementVO> serviceReqs,
            List<ClinicResource> activeBranchEquipments,
            List<ApptReservation> branchOverlapReservations,
            Long excludeAppointmentId) {
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> eqReqs = serviceReqs.stream()
                .filter(r -> r.getResourceKind() == ResourceRequirementKind.EQUIPMENT_TYPE
                        || r.getResourceKind() == ResourceRequirementKind.SPECIFIC_EQUIPMENT)
                .toList();
        if (eqReqs.isEmpty()) {
            return new EquipmentSelectionResult(true, List.of(), List.of(), null);
        }

        List<ClinicResource> sortedActiveEquipments = activeBranchEquipments.stream()
                .sorted(Comparator.comparing(ClinicResource::getEquipmentId))
                .toList();

        List<Long> pickedIds = new ArrayList<>();
        List<String> pickedCodes = new ArrayList<>();

        for (ServiceSchedulingConfigVO.ResourceRequirementVO req : eqReqs) {
            LocalDateTime[] phaseRange = ResourceTimeIntervalHelper.phaseInterval(window, req.getUsagePhase());
            LocalDateTime eqStart = phaseRange[0];
            LocalDateTime eqEnd = phaseRange[1];

            ClinicResource matched = null;
            for (ClinicResource eq : sortedActiveEquipments) {
                if (pickedIds.contains(eq.getEquipmentId())) {
                    continue;
                }
                if (eq.getEquipmentStatus() != EquipmentStatus.ACTIVE) {
                    continue;
                }
                if (req.getResourceKind() == ResourceRequirementKind.SPECIFIC_EQUIPMENT) {
                    if (req.getEquipmentId() == null || !Objects.equals(eq.getEquipmentId(), req.getEquipmentId())) {
                        continue;
                    }
                } else if (req.getEquipmentType() != null && eq.getEquipmentType() != req.getEquipmentType()) {
                    continue;
                }

                if (eq.getAllocationMode() == EquipmentAllocationMode.FIXED_ROOM) {
                    if (eq.getFixedRoom() == null || !Objects.equals(room.getRoomId(), eq.getFixedRoom().getRoomId())) {
                        continue;
                    }
                } else if (eq.getBranch() == null || !Objects.equals(branchId, eq.getBranch().getBranchId())) {
                    continue;
                }

                boolean overlaps = branchOverlapReservations.stream()
                        .filter(r -> r.res().getResourceType() == ReservationResourceType.EQUIPMENT
                                && Objects.equals(eq.getEquipmentId(), r.res().getResourceId())
                                && (excludeAppointmentId == null || !Objects.equals(excludeAppointmentId, r.appointment().getAppointmentId())))
                        .anyMatch(r -> ResourceTimeIntervalHelper.overlapsHalfOpen(eqStart, eqEnd, r.res().getStartAt(), r.res().getEndAt()));
                if (!overlaps) {
                    matched = eq;
                    break;
                }
            }

            if (matched != null) {
                pickedIds.add(matched.getEquipmentId());
                pickedCodes.add(matched.getEquipmentCode());
            } else if (Boolean.TRUE.equals(req.getIsRequired())) {
                String label = req.getResourceKind() == ResourceRequirementKind.SPECIFIC_EQUIPMENT && req.getEquipmentId() != null
                        ? "#" + req.getEquipmentId()
                        : String.valueOf(req.getEquipmentType());
                return new EquipmentSelectionResult(false, List.of(), List.of(),
                        "Thiếu thiết bị ACTIVE bắt buộc (" + label + ") trong pha " + req.getUsagePhase() + ".");
            }
        }

        return new EquipmentSelectionResult(true, pickedIds, pickedCodes, null);
    }

    private static List<ApptReservation> extractReservations(
            List<Appointment> appointments,
            Set<ReservationResourceType> types,
            LocalDateTime startAt,
            LocalDateTime endAt) {
        List<ApptReservation> result = new ArrayList<>();
        for (Appointment appt : appointments) {
            if (appt.getSchedulingSnapshot() == null) {
                continue;
            }
            for (AppointmentSchedulingSnapshotVO.ResourceReservationVO res : appt.getReservations()) {
                if (res.getStatus() != ReservationStatus.RESERVED
                        || res.getResourceType() == null
                        || !types.contains(res.getResourceType())
                        || res.getStartAt() == null
                        || res.getEndAt() == null) {
                    continue;
                }
                if (res.getStartAt().isBefore(endAt) && res.getEndAt().isAfter(startAt)) {
                    result.add(new ApptReservation(appt, res));
                }
            }
        }
        return result;
    }

    private static String firstNonNull(String current, String candidate) {
        return current != null ? current : candidate;
    }
}
