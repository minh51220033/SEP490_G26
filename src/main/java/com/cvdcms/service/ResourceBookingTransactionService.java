package com.cvdcms.service;

import com.cvdcms.DTO.availability.ResourceBookingRequest;
import com.cvdcms.DTO.availability.ResourceBookingResult;
import com.cvdcms.DTO.availability.ResourceRescheduleRequest;
import com.cvdcms.DTO.availability.ServiceTimeWindow;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.AppointmentSchedulingSnapshotVO;
import com.cvdcms.entity.vo.ServiceSchedulingConfigVO;
import com.cvdcms.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Resource Booking Transaction Service (Milestone 4).
 * Thực hiện đặt giữ tài nguyên đa nguồn lực an toàn trong transaction READ_COMMITTED
 * theo thứ tự khóa toàn cục 2 -> 10, tái kiểm tra dưới khóa, idempotency và retry tối đa 2 lần
 * cho PessimisticLockingFailureException ngoài ranh giới transaction đã rollback.
 */
@Service
public class ResourceBookingTransactionService {

    private static final int MAX_LOCK_RETRIES = 2;
    private static final int MAX_ATTEMPTS = 1 + MAX_LOCK_RETRIES;

    private static final List<AppointmentStatus> ACTIVE_APPOINTMENT_STATUSES = List.of(
            AppointmentStatus.PENDING,
            AppointmentStatus.CONFIRMED,
            AppointmentStatus.CHECKED_IN
    );

    private static final List<String> EXCLUDED_CHAIR_STATUSES = List.of(
            ChairStatus.MAINTENANCE.name(),
            ChairStatus.INACTIVE.name()
    );

    private record ApptReservation(Appointment appointment, AppointmentSchedulingSnapshotVO.ResourceReservationVO res) {}

    private final TransactionTemplate txTemplate;
    private final PatientProfileRepository patientProfileRepository;
    private final BranchRepository branchRepository;
    private final ServiceRepository serviceRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final StaffShiftRepository staffShiftRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final ClinicResourceRepository clinicResourceRepository;
    private final AppointmentRepository appointmentRepository;
    private final BranchTransitionRuleService transitionRuleService;

    @Autowired(required = false)
    private VisitRepository visitRepository;

    @Autowired(required = false)
    private AppointmentPolicyService appointmentPolicyService;

    @PersistenceContext
    private EntityManager entityManager;

    private Clock clock = Clock.system(AppointmentPolicyService.CLINIC_ZONE);

    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    public ResourceBookingTransactionService(
            PlatformTransactionManager transactionManager,
            PatientProfileRepository patientProfileRepository,
            BranchRepository branchRepository,
            ServiceRepository serviceRepository,
            StaffProfileRepository staffProfileRepository,
            StaffShiftRepository staffShiftRepository,
            LeaveRequestRepository leaveRequestRepository,
            ClinicResourceRepository clinicResourceRepository,
            AppointmentRepository appointmentRepository,
            BranchTransitionRuleService transitionRuleService) {
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.txTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.patientProfileRepository = patientProfileRepository;
        this.branchRepository = branchRepository;
        this.serviceRepository = serviceRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.staffShiftRepository = staffShiftRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.clinicResourceRepository = clinicResourceRepository;
        this.appointmentRepository = appointmentRepository;
        this.transitionRuleService = transitionRuleService;
    }

    /**
     * Đặt giữ tài nguyên với tối đa 2 lần retry (tổng 3 attempts) khi gặp PessimisticLockingFailureException.
     * Bắt buộc chạy ngoài @Transactional để mỗi attempt dùng một transaction READ_COMMITTED mới hoàn toàn.
     */
    public ResourceBookingResult bookWithRetry(ResourceBookingRequest request) {
        return bookWithRetry(request, AppointmentStatus.CONFIRMED);
    }

    public ResourceBookingResult bookWithRetry(ResourceBookingRequest request, AppointmentStatus initialStatus) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                    "bookWithRetry phải được gọi ngoài transaction đang mở để đảm bảo retry sau rollback sạch.");
        }
        validateBasicRequest(request);

        PessimisticLockingFailureException lastLockException = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return txTemplate.execute(status -> executeSingleAttempt(request, initialStatus));
            } catch (PessimisticLockingFailureException ex) {
                lastLockException = ex;
                if (attempt >= MAX_ATTEMPTS) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Hệ thống đang bận tranh chấp khóa tài nguyên sau " + MAX_ATTEMPTS + " lần thử.",
                            lastLockException);
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Không thể khóa tài nguyên đặt lịch.", lastLockException);
    }

    /**
     * Dùng cho caller đã mở transaction READ_COMMITTED (ví dụ ReceptionConsultationService.convert / tạo hồ sơ mới đồng thời).
     */
    public ResourceBookingResult bookInExistingTransaction(ResourceBookingRequest request, AppointmentStatus initialStatus) {
        validateBasicRequest(request);
        return executeSingleAttempt(request, initialStatus);
    }

    public ResourceBookingResult rescheduleWithRetry(ResourceRescheduleRequest request) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                    "rescheduleWithRetry phải được gọi ngoài transaction đang mở để đảm bảo retry sau rollback sạch.");
        }
        validateRescheduleRequest(request);

        PessimisticLockingFailureException lastLockException = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return txTemplate.execute(status -> executeRescheduleAttempt(request));
            } catch (PessimisticLockingFailureException ex) {
                lastLockException = ex;
                if (attempt >= MAX_ATTEMPTS) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Hệ thống đang bận tranh chấp khóa tài nguyên khi dời lịch sau " + MAX_ATTEMPTS + " lần thử.",
                            lastLockException);
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Không thể khóa tài nguyên dời lịch.", lastLockException);
    }

    public ResourceBookingResult rescheduleInExistingTransaction(ResourceRescheduleRequest request) {
        validateRescheduleRequest(request);
        return executeRescheduleAttempt(request);
    }

    private ResourceBookingResult executeSingleAttempt(ResourceBookingRequest request, AppointmentStatus initialStatus) {
        LocalDate workDate = request.appointmentDate();
        LocalTime startTime = request.startTime();
        String idempotentCode = deriveIdempotentAppointmentCode(request.idempotencyKey());

        // 0. Snapshot READ không lock để khám phá tập ID ứng viên cần sắp xếp ASC trước khi lấy khóa
        AppointmentLockSnapshot existingSnap = request.existingAppointmentId() != null
                ? appointmentRepository.findLockSnapshotById(request.existingAppointmentId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."))
                : null;
        Long effectiveProfileId = request.profileId() != null
                ? request.profileId()
                : (existingSnap != null ? existingSnap.patientProfileId() : null);
        if (effectiveProfileId == null) {
            throw new IllegalArgumentException("Thiếu thông tin hồ sơ bệnh nhân (profileId).");
        }

        com.cvdcms.entity.Service preService = serviceRepository.findById(request.serviceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dịch vụ."));
        if (preService.getStatus() != ServiceStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dịch vụ không ở trạng thái ACTIVE.");
        }
        ServiceTimeWindow preWindow = ResourceTimeIntervalHelper.buildWindow(preService, workDate, startTime);

        List<StaffShift> preShifts = staffShiftRepository
                .findByBranchAndDateAndStatus(request.branchId(), workDate, "ACTIVE");
        Set<Long> candidateDoctorIds = new TreeSet<>();
        Set<Long> candidateRoomIds = new TreeSet<>();
        for (StaffShift ss : preShifts) {
            if (ss.getRoomResourceId() == null) continue;
            if (request.preferredDoctorId() != null && !Objects.equals(request.preferredDoctorId(), ss.getStaff().getStaffId())) {
                continue;
            }
            if (ss.getStartTime() != null && ss.getEndTime() != null
                    && !preWindow.doctorStart().toLocalTime().isBefore(ss.getStartTime())
                    && !preWindow.doctorEnd().toLocalTime().isAfter(ss.getEndTime())) {
                candidateDoctorIds.add(ss.getStaff().getStaffId());
                candidateRoomIds.add(ss.getRoomResourceId());
            }
        }
        if (request.preferredDoctorId() != null) {
            candidateDoctorIds.add(request.preferredDoctorId());
        }

        List<ServiceSchedulingConfigVO.ResourceRequirementVO> preReqs = preService.getResourceRequirements();
        boolean needsEquipmentLock = preReqs.stream().anyMatch(r ->
                r.getResourceKind() == ResourceRequirementKind.EQUIPMENT_TYPE
                        || r.getResourceKind() == ResourceRequirementKind.SPECIFIC_EQUIPMENT);
        List<Long> candidateEquipmentIds = needsEquipmentLock
                ? clinicResourceRepository.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                        request.branchId(), ClinicResourceType.EQUIPMENT, EquipmentStatus.ACTIVE.name())
                        .stream().map(ClinicResource::getEquipmentId).sorted().toList()
                : List.of();

        // ==================== GLOBAL LOCK ORDERING: Cấp 2 -> Cấp 10 ====================

        // Cấp 2: PatientProfile (profileId ASC)
        PatientProfile patientProfile = patientProfileRepository.findByIdForUpdate(effectiveProfileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân."));

        // Cấp 3: Branch (branchId ASC)
        Branch branch = branchRepository.findByIdForUpdate(request.branchId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        if (!Boolean.TRUE.equals(branch.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chi nhánh đang ngưng hoạt động.");
        }

        // Kiểm tra Idempotency dưới khóa Cấp 2 & 3 nếu có idempotencyKey
        if (idempotentCode != null) {
            Optional<Appointment> existingByCode = appointmentRepository.findByAppointmentCode(idempotentCode);
            if (existingByCode.isPresent()) {
                Appointment existing = existingByCode.get();
                assertIdempotentPayloadMatches(existing, effectiveProfileId, request);
                return buildIdempotentReplayResult(existing, preWindow);
            }
        }

        // Kiểm tra quy tắc tối đa 1 lịch chưa hoàn thành/ngày xuyên chi nhánh DƯỚI KHÓA PatientProfile
        if (appointmentPolicyService != null) {
            AppointmentPolicyService.PatientSessionConflict dup = appointmentPolicyService.findSameSessionConflict(
                    effectiveProfileId, request.appointmentDate(),
                    request.preferredSession() != null ? request.preferredSession() : PreferredSession.ANY,
                    request.existingAppointmentId());
            if (dup != null && dup.hasConflict()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, dup.message());
            }
        }

        validateBranchOperatingWindow(branch, workDate, preWindow);

        if (candidateDoctorIds.isEmpty() || candidateRoomIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Không có bác sĩ nào được phân công phòng trực khả dụng trong khung giờ này.");
        }

        // Cấp 4: StaffProfile (staffId ASC)
        Map<Long, StaffProfile> lockedDoctors = new LinkedHashMap<>();
        for (StaffProfile sp : staffProfileRepository.findByIdInForUpdateOrderByStaffIdAsc(candidateDoctorIds)) {
            lockedDoctors.put(sp.getStaffId(), sp);
        }

        // Cấp 5: StaffShift (id ASC)
        List<StaffShift> lockedShiftAssignments = new ArrayList<>();
        for (Long doctorId : candidateDoctorIds) {
            lockedShiftAssignments.addAll(staffShiftRepository.lockByStaffAndDateAndStatusOrderByIdAsc(doctorId, workDate, "ACTIVE"));
        }

        // Cấp 6: Room (resourceId ASC)
        Map<Long, ClinicResource> lockedRooms = new LinkedHashMap<>();
        for (ClinicResource r : clinicResourceRepository.findByIdInAndTypeForUpdateOrderByResourceIdAsc(
                candidateRoomIds, ClinicResourceType.ROOM)) {
            lockedRooms.put(r.getRoomId(), r);
        }

        // Cấp 7: DentalChair (resourceId ASC)
        List<ClinicResource> lockedChairs = clinicResourceRepository.findChildrenByParentIdsForUpdateOrderByResourceIdAsc(
                candidateRoomIds, ClinicResourceType.DENTAL_CHAIR, EXCLUDED_CHAIR_STATUSES);

        // Cấp 8: ClinicEquipment (resourceId ASC)
        List<ClinicResource> lockedEquipments = candidateEquipmentIds.isEmpty()
                ? List.of()
                : clinicResourceRepository.findByIdInAndTypeForUpdateOrderByResourceIdAsc(
                        candidateEquipmentIds, ClinicResourceType.EQUIPMENT);

        // Cấp 9: Appointment (nếu giữ chỗ cho Appointment đã tồn tại)
        Appointment targetAppointment = null;
        if (request.existingAppointmentId() != null) {
            targetAppointment = appointmentRepository.lockById(request.existingAppointmentId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
            // Cấp 10: Kiểm tra Reservation hiện có trong schedulingSnapshot của Appointment (idempotency cho existingAppointmentId)
            List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> existingRes = activeReservationsOf(targetAppointment);
            if (!existingRes.isEmpty()) {
                return buildIdempotentReplayResult(targetAppointment, preWindow, existingRes);
            }
        }

        // ==================== RE-VERIFY TOÀN BỘ DƯỚI KHÓA ====================
        com.cvdcms.entity.Service service = serviceRepository.findById(request.serviceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dịch vụ."));
        if (service.getStatus() != ServiceStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dịch vụ không ở trạng thái ACTIVE.");
        }
        ServiceTimeWindow window = ResourceTimeIntervalHelper.buildWindow(service, workDate, startTime);
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> serviceReqs = service.getResourceRequirements();

        int maxBranchBuffer = transitionRuleService.getActiveRules(branch.getBranchId()).stream()
                .mapToInt(r -> r.getTravelBufferMinutes() != null ? r.getTravelBufferMinutes() : 0)
                .max()
                .orElse(0);

        List<Appointment> doctorAppointments = loadLockedActiveDoctorAppointments(candidateDoctorIds, workDate);
        List<ApptReservation> doctorReservations = extractReservations(
                doctorAppointments,
                EnumSet.of(ReservationResourceType.DOCTOR),
                window.doctorStart().minusMinutes(maxBranchBuffer),
                window.doctorEnd().plusMinutes(maxBranchBuffer));
        List<Appointment> branchAppointments = loadLockedActiveBranchAppointments(branch.getBranchId(), workDate);
        List<ApptReservation> branchOverlapReservations = extractReservations(
                branchAppointments,
                EnumSet.of(ReservationResourceType.ROOM, ReservationResourceType.CHAIR, ReservationResourceType.EQUIPMENT),
                window.t0(),
                window.t3());

        PreferredSession effectiveSession = request.preferredSession() != null && request.preferredSession() != PreferredSession.ANY
                ? request.preferredSession()
                : resolveSession(startTime);
        enforceBranchSessionCapacityUnderLock(branch, workDate, effectiveSession, branchAppointments, request.existingAppointmentId());

        SelectedAllocation allocation = selectValidAllocationUnderLocks(
                request,
                branch,
                service,
                window,
                lockedShiftAssignments,
                lockedDoctors,
                lockedRooms,
                lockedChairs,
                lockedEquipments,
                serviceReqs,
                doctorReservations,
                doctorAppointments,
                branchOverlapReservations);

        enforceDoctorSessionCapacityUnderLock(branch, workDate, effectiveSession, allocation.doctor().getStaffId(),
                branchAppointments, request.existingAppointmentId());

        // ==================== PERSIST APPOINTMENT + RESERVATIONS ATOMICALLY ====================
        if (targetAppointment == null) {
            targetAppointment = new Appointment();
            targetAppointment.setAppointmentCode(idempotentCode != null ? idempotentCode : generateUniqueCode());
            targetAppointment.setPatientProfile(patientProfile);
            targetAppointment.setBranch(branch);
            targetAppointment.setPreferredSession(request.preferredSession() != null
                    ? request.preferredSession() : resolveSession(startTime));
            targetAppointment.setSource(request.source() != null ? request.source() : AppointmentSource.ONLINE);
            targetAppointment.setInitialSymptoms(request.initialSymptoms());
            targetAppointment.setStatus(initialStatus != null ? initialStatus : AppointmentStatus.CONFIRMED);
        }

        targetAppointment.setDoctor(allocation.doctor());
        targetAppointment.setIsDoctorRequested(!request.allowDoctorAutoAssign());
        targetAppointment.setService(service);
        targetAppointment.setAppointmentDate(workDate);
        targetAppointment.setExpectedTime(startTime);
        targetAppointment.setDurationMinutes(window.totalMinutes());
        targetAppointment.setExpectedEndTime(window.t3().toLocalTime());
        targetAppointment.setPreparationDurationMinutes(window.prepMinutes());
        targetAppointment.setProcedureDurationMinutes(window.procedureMinutes());
        targetAppointment.setTurnoverDurationMinutes(window.turnoverMinutes());
        targetAppointment.setIsRoomExclusiveSnapshot(window.roomExclusive());
        targetAppointment.setDoctorRequiredInPrepSnapshot(window.doctorRequiredInPrep());
        targetAppointment.setDoctorRequiredInTurnoverSnapshot(window.doctorRequiredInTurnover());
        targetAppointment.setAssignedRoom(allocation.room());
        targetAppointment.setAssignedChair(allocation.chair());
        targetAppointment.setResourceStatus(AppointmentResourceStatus.OK);
        targetAppointment.setResourceConflictNote(null);

        List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> createdReservations = persistReservations(
                targetAppointment, window, allocation);
        targetAppointment = appointmentRepository.saveAndFlush(targetAppointment);

        return new ResourceBookingResult(
                targetAppointment.getAppointmentId(),
                targetAppointment.getAppointmentCode(),
                branch.getBranchId(),
                allocation.doctor().getStaffId(),
                allocation.room().getRoomId(),
                allocation.chair() != null ? allocation.chair().getChairId() : null,
                allocation.equipments().stream().map(ClinicResource::getEquipmentId).toList(),
                createdReservations.stream().map(AppointmentSchedulingSnapshotVO.ResourceReservationVO::getReservationId).toList(),
                window,
                false);
    }

    private record SelectedAllocation(
            StaffProfile doctor,
            ClinicResource room,
            ClinicResource chair,
            List<ClinicResource> equipments,
            List<ResourceUsagePhase> equipmentPhases) {}

    private SelectedAllocation selectValidAllocationUnderLocks(
            ResourceBookingRequest request,
            Branch branch,
            com.cvdcms.entity.Service service,
            ServiceTimeWindow window,
            List<StaffShift> lockedShiftAssignments,
            Map<Long, StaffProfile> lockedDoctors,
            Map<Long, ClinicResource> lockedRooms,
            List<ClinicResource> lockedChairs,
            List<ClinicResource> lockedEquipments,
            List<ServiceSchedulingConfigVO.ResourceRequirementVO> serviceReqs,
            List<ApptReservation> doctorReservations,
            List<Appointment> doctorAppointments,
            List<ApptReservation> branchOverlapReservations) {

        LocalDate workDate = request.appointmentDate();
        LocalTime docStart = window.doctorStart().toLocalTime();
        LocalTime docEnd = window.doctorEnd().toLocalTime();

        List<StaffShift> eligibleShiftCandidates = lockedShiftAssignments.stream()
                .filter(ss -> "ACTIVE".equalsIgnoreCase(ss.getStatus()))
                .filter(ss -> ss.getRoomResourceId() != null)
                .filter(ss -> ss.getBranch() != null && Objects.equals(branch.getBranchId(), ss.getBranch().getBranchId()))
                .filter(ss -> Objects.equals(workDate, ss.getShiftDate()))
                .filter(ss -> request.preferredDoctorId() == null
                        || Objects.equals(request.preferredDoctorId(), ss.getStaff().getStaffId()))
                .filter(ss -> ss.getStartTime() != null && ss.getEndTime() != null
                        && !docStart.isBefore(ss.getStartTime())
                        && !docEnd.isAfter(ss.getEndTime()))
                .sorted(Comparator
                        .comparing((StaffShift s) -> {
                            ClinicResource r = lockedRooms.get(s.getRoomResourceId());
                            return r != null && r.getRoomCode() != null ? r.getRoomCode() : "";
                        })
                        .thenComparing(s -> s.getStaff().getStaffId()))
                .toList();

        String lastRejectReason = "Không có tổ hợp bác sĩ, phòng, ghế và thiết bị khả dụng sau khi khóa.";
        LocalDateTime nowClinic = LocalDateTime.now(clock);
        boolean immediateStart = request.immediateDispatch()
                || (workDate.equals(nowClinic.toLocalDate()) && !window.t0().isAfter(nowClinic.plusMinutes(5)));

        for (StaffShift ss : eligibleShiftCandidates) {
            StaffProfile doctor = lockedDoctors.get(ss.getStaff().getStaffId());
            ClinicResource room = lockedRooms.get(ss.getRoomResourceId());
            if (doctor == null || doctor.getStatus() != StaffStatus.ACTIVE || !"ACTIVE".equalsIgnoreCase(ss.getStatus())) {
                lastRejectReason = "Bác sĩ hoặc lịch trực không còn ở trạng thái hoạt động.";
                continue;
            }
            if (isDoctorOnApprovedLeave(doctor.getStaffId(), branch.getBranchId(), workDate, ss.getShiftCode())) {
                lastRejectReason = "Bác sĩ đã có đơn nghỉ phép APPROVED.";
                continue;
            }
            if (!hasActiveServicePermission(doctor, service.getServiceId(), branch.getBranchId(), workDate)) {
                lastRejectReason = "Bác sĩ không có quyền thực hiện dịch vụ " + service.getServiceCode() + ".";
                continue;
            }
            if (room == null || room.getRoomStatus() != RoomStatus.ACTIVE
                    || !Objects.equals(branch.getBranchId(), room.getBranch().getBranchId())
                    || !roomMatchesRequirements(room, serviceReqs)) {
                lastRejectReason = "Phòng không ở trạng thái ACTIVE hoặc không đáp ứng loại phòng của dịch vụ.";
                continue;
            }

            if (hasDoctorTimeOrBufferConflict(
                    doctor.getStaffId(), branch.getBranchId(), room, window,
                    request.existingAppointmentId(), doctorReservations, doctorAppointments)) {
                lastRejectReason = "Bác sĩ bị trùng lịch hoặc vi phạm travel buffer.";
                continue;
            }

            // Kiểm tra phòng độc quyền & chọn ghế theo chairId ASC từ tập ghế đã khóa
            List<ClinicResource> chairsInRoom = lockedChairs.stream()
                    .filter(c -> c.getRoom() != null && Objects.equals(room.getRoomId(), c.getRoom().getRoomId()))
                    .sorted(Comparator.comparing(ClinicResource::getChairId))
                    .toList();
            Set<Long> roomChairIds = new HashSet<>();
            chairsInRoom.forEach(c -> roomChairIds.add(c.getChairId()));

            List<ApptReservation> roomReservations = branchOverlapReservations.stream()
                    .filter(r -> r.res().getResourceType() == ReservationResourceType.ROOM
                            && Objects.equals(room.getRoomId(), r.res().getResourceId())
                            && notSameAppointment(r, request.existingAppointmentId()))
                    .toList();
            List<ApptReservation> chairReservations = branchOverlapReservations.stream()
                    .filter(r -> r.res().getResourceType() == ReservationResourceType.CHAIR
                            && roomChairIds.contains(r.res().getResourceId())
                            && notSameAppointment(r, request.existingAppointmentId()))
                    .toList();

            if (window.roomExclusive()) {
                if (!roomReservations.isEmpty() || !chairReservations.isEmpty()) {
                    lastRejectReason = "Phòng độc quyền đã có lịch giao cắt.";
                    continue;
                }
            } else if (roomReservations.stream().anyMatch(r -> Boolean.TRUE.equals(r.res().getIsRoomExclusive()))) {
                lastRejectReason = "Phòng đang bị giữ độc quyền bởi thủ thuật khác.";
                continue;
            }

            ClinicResource selectedChair = null;
            if (window.requiresChair()) {
                Long fixedChairId = ss.getChairResourceId();
                List<ClinicResource> candidateChairs = fixedChairId != null
                        ? chairsInRoom.stream().filter(c -> Objects.equals(fixedChairId, c.getChairId())).toList()
                        : chairsInRoom;
                Set<Long> busyChairIds = new HashSet<>();
                chairReservations.forEach(cr -> busyChairIds.add(cr.res().getResourceId()));
                for (ClinicResource chair : candidateChairs) {
                    if (busyChairIds.contains(chair.getChairId())) {
                        continue;
                    }
                    if (immediateStart && (chair.getChairStatus() == ChairStatus.IN_USE || chair.getChairStatus() == ChairStatus.TURNOVER)) {
                        continue;
                    }
                    selectedChair = chair;
                    break;
                }
                if (selectedChair == null) {
                    lastRejectReason = fixedChairId != null
                            ? "Ghế cố định của bác sĩ trong phòng " + room.getRoomCode() + " đã bận hoặc không khả dụng."
                            : "Không còn ghế khả dụng trong phòng " + room.getRoomCode() + ".";
                    continue;
                }
            } else if (!roomReservations.isEmpty()) {
                lastRejectReason = "Phòng không dùng ghế đã có lịch giao cắt.";
                continue;
            }

            // Kiểm tra và chọn thiết bị từ tập đã khóa theo equipmentId ASC
            List<ClinicResource> pickedEquipments = new ArrayList<>();
            List<ResourceUsagePhase> pickedPhases = new ArrayList<>();
            boolean eqOk = selectEquipmentsUnderLock(
                    branch.getBranchId(), room, window, serviceReqs, lockedEquipments,
                    branchOverlapReservations, request.existingAppointmentId(), pickedEquipments, pickedPhases);
            if (!eqOk) {
                lastRejectReason = "Thiếu thiết bị ACTIVE khả dụng theo yêu cầu dịch vụ.";
                continue;
            }

            return new SelectedAllocation(doctor, room, selectedChair, pickedEquipments, pickedPhases);
        }

        throw new ResponseStatusException(HttpStatus.CONFLICT, lastRejectReason);
    }

    private boolean selectEquipmentsUnderLock(
            Long branchId,
            ClinicResource room,
            ServiceTimeWindow window,
            List<ServiceSchedulingConfigVO.ResourceRequirementVO> serviceReqs,
            List<ClinicResource> lockedEquipments,
            List<ApptReservation> branchOverlapReservations,
            Long excludeAppointmentId,
            List<ClinicResource> pickedOut,
            List<ResourceUsagePhase> phasesOut) {

        List<ServiceSchedulingConfigVO.ResourceRequirementVO> eqReqs = serviceReqs.stream()
                .filter(r -> r.getResourceKind() == ResourceRequirementKind.EQUIPMENT_TYPE
                        || r.getResourceKind() == ResourceRequirementKind.SPECIFIC_EQUIPMENT)
                .toList();
        if (eqReqs.isEmpty()) {
            return true;
        }

        Set<Long> alreadyPicked = new HashSet<>();
        for (ServiceSchedulingConfigVO.ResourceRequirementVO req : eqReqs) {
            LocalDateTime[] range = ResourceTimeIntervalHelper.phaseInterval(window, req.getUsagePhase());
            ClinicResource chosen = null;
            for (ClinicResource eq : lockedEquipments) {
                if (alreadyPicked.contains(eq.getEquipmentId()) || eq.getEquipmentStatus() != EquipmentStatus.ACTIVE) {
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
                                && notSameAppointment(r, excludeAppointmentId))
                        .anyMatch(r -> ResourceTimeIntervalHelper.overlapsHalfOpen(range[0], range[1], r.res().getStartAt(), r.res().getEndAt()));
                if (!overlaps) {
                    chosen = eq;
                    break;
                }
            }
            if (chosen != null) {
                alreadyPicked.add(chosen.getEquipmentId());
                pickedOut.add(chosen);
                phasesOut.add(req.getUsagePhase() != null ? req.getUsagePhase() : ResourceUsagePhase.PROCEDURE);
            } else if (Boolean.TRUE.equals(req.getIsRequired())) {
                return false;
            }
        }
        return true;
    }

    private List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> persistReservations(
            Appointment appointment,
            ServiceTimeWindow window,
            SelectedAllocation allocation) {
        List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> existingAll =
                new ArrayList<>(appointment.getReservations());
        long nextId = existingAll.stream()
                .map(AppointmentSchedulingSnapshotVO.ResourceReservationVO::getReservationId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;

        List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> created = new ArrayList<>();

        // 1. Đúng 1 DOCTOR reservation
        ReservationUsageScope docScope = (window.doctorRequiredInPrep() && window.doctorRequiredInTurnover())
                ? ReservationUsageScope.FULL_STAY : ReservationUsageScope.PROCEDURE;
        created.add(buildReservation(
                nextId++, ReservationResourceType.DOCTOR, allocation.doctor().getStaffId(),
                docScope, false, window.doctorStart(), window.doctorEnd()));

        // 2. ROOM reservation
        created.add(buildReservation(
                nextId++, ReservationResourceType.ROOM, allocation.room().getRoomId(),
                ReservationUsageScope.FULL_STAY, window.roomExclusive(), window.t0(), window.t3()));

        // 3. CHAIR reservation (nếu dịch vụ dùng ghế)
        if (allocation.chair() != null) {
            created.add(buildReservation(
                    nextId++, ReservationResourceType.CHAIR, allocation.chair().getChairId(),
                    ReservationUsageScope.FULL_STAY, false, window.t0(), window.t3()));
        }

        // 4. EQUIPMENT reservations theo đúng ResourceUsagePhase
        for (int i = 0; i < allocation.equipments().size(); i++) {
            ClinicResource eq = allocation.equipments().get(i);
            ResourceUsagePhase phase = allocation.equipmentPhases().get(i);
            LocalDateTime[] range = ResourceTimeIntervalHelper.phaseInterval(window, phase);
            created.add(buildReservation(
                    nextId++, ReservationResourceType.EQUIPMENT, eq.getEquipmentId(),
                    toUsageScope(phase), false, range[0], range[1]));
        }

        existingAll.addAll(created);
        appointment.setReservations(existingAll);
        return created;
    }

    private AppointmentSchedulingSnapshotVO.ResourceReservationVO buildReservation(
            long reservationId,
            ReservationResourceType type,
            Long resourceId,
            ReservationUsageScope scope,
            boolean roomExclusive,
            LocalDateTime startAt,
            LocalDateTime endAt) {
        return AppointmentSchedulingSnapshotVO.ResourceReservationVO.builder()
                .reservationId(reservationId)
                .resourceType(type)
                .resourceId(resourceId)
                .usageScope(scope)
                .isRoomExclusive(roomExclusive)
                .startAt(startAt)
                .endAt(endAt)
                .status(ReservationStatus.RESERVED)
                .build();
    }

    private ResourceBookingResult buildIdempotentReplayResult(Appointment appt, ServiceTimeWindow fallbackWindow) {
        return buildIdempotentReplayResult(appt, fallbackWindow, activeReservationsOf(appt));
    }

    private ResourceBookingResult buildIdempotentReplayResult(
            Appointment appt,
            ServiceTimeWindow fallbackWindow,
            List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> reserved) {
        ServiceTimeWindow win = ResourceTimeIntervalHelper.buildWindowFromAppointment(appt);
        List<Long> eqIds = reserved.stream()
                .filter(r -> r.getResourceType() == ReservationResourceType.EQUIPMENT)
                .map(AppointmentSchedulingSnapshotVO.ResourceReservationVO::getResourceId)
                .toList();
        return new ResourceBookingResult(
                appt.getAppointmentId(),
                appt.getAppointmentCode(),
                appt.getBranch().getBranchId(),
                appt.getDoctor() != null ? appt.getDoctor().getStaffId() : null,
                appt.getAssignedRoom() != null ? appt.getAssignedRoom().getRoomId() : null,
                appt.getAssignedChair() != null ? appt.getAssignedChair().getChairId() : null,
                eqIds,
                reserved.stream().map(AppointmentSchedulingSnapshotVO.ResourceReservationVO::getReservationId).toList(),
                win != null ? win : fallbackWindow,
                true);
    }

    private boolean hasDoctorTimeOrBufferConflict(
            Long doctorId,
            Long branchId,
            ClinicResource candidateRoom,
            ServiceTimeWindow window,
            Long excludeAppointmentId,
            List<ApptReservation> doctorReservations,
            List<Appointment> doctorAppointments) {
        Set<Long> coveredAppts = new HashSet<>();
        for (ApptReservation item : doctorReservations) {
            var res = item.res();
            if (!Objects.equals(doctorId, res.getResourceId())) {
                continue;
            }
            Appointment appt = item.appointment();
            if (excludeAppointmentId != null && Objects.equals(excludeAppointmentId, appt.getAppointmentId())) {
                continue;
            }
            coveredAppts.add(appt.getAppointmentId());
            ClinicResource exRoom = appt.getAssignedRoom();
            boolean sameBranch = appt.getBranch() != null && Objects.equals(branchId, appt.getBranch().getBranchId());
            int b1 = (sameBranch && exRoom != null) ? transitionRuleService.resolveBufferMinutes(branchId, exRoom, candidateRoom) : 0;
            int b2 = (sameBranch && exRoom != null) ? transitionRuleService.resolveBufferMinutes(branchId, candidateRoom, exRoom) : 0;
            if (ResourceTimeIntervalHelper.conflictsWithBuffer(
                    window.doctorStart(), window.doctorEnd(), res.getStartAt(), res.getEndAt(), b1, b2)) {
                return true;
            }
        }
        for (Appointment appt : doctorAppointments) {
            if (appt.getDoctor() == null || !Objects.equals(doctorId, appt.getDoctor().getStaffId())) {
                continue;
            }
            if ((excludeAppointmentId != null && Objects.equals(excludeAppointmentId, appt.getAppointmentId()))
                    || coveredAppts.contains(appt.getAppointmentId())) {
                continue;
            }
            ServiceTimeWindow exWin = ResourceTimeIntervalHelper.buildWindowFromAppointment(appt);
            if (exWin == null) {
                continue;
            }
            ClinicResource exRoom = appt.getAssignedRoom();
            boolean sameBranch = appt.getBranch() != null && Objects.equals(branchId, appt.getBranch().getBranchId());
            int b1 = (sameBranch && exRoom != null) ? transitionRuleService.resolveBufferMinutes(branchId, exRoom, candidateRoom) : 0;
            int b2 = (sameBranch && exRoom != null) ? transitionRuleService.resolveBufferMinutes(branchId, candidateRoom, exRoom) : 0;
            if (ResourceTimeIntervalHelper.conflictsWithBuffer(
                    window.doctorStart(), window.doctorEnd(), exWin.doctorStart(), exWin.doctorEnd(), b1, b2)) {
                return true;
            }
        }
        return false;
    }

    private boolean isDoctorOnApprovedLeave(Long staffId, Long branchId, LocalDate date, ShiftCode shiftCode) {
        for (LeaveRequest lr : leaveRequestRepository.findApprovedForStaffOnDate(staffId, date, LeaveStatus.APPROVED)) {
            boolean branchOk = lr.getBranch() == null || Objects.equals(branchId, lr.getBranch().getBranchId());
            boolean shiftOk = lr.getShiftCode() == null || lr.getShiftCode() == shiftCode;
            if (branchOk && shiftOk) {
                return true;
            }
        }
        return false;
    }

    private boolean hasActiveServicePermission(
            StaffProfile doctor, Long serviceId, Long branchId, LocalDate date) {
        if (doctor == null || serviceId == null) return false;
        for (com.cvdcms.entity.vo.StaffEmploymentProfileVO.ServicePermissionVO p : doctor.getActiveServicePermissions()) {
            if (!Objects.equals(serviceId, p.getServiceId())) continue;
            if (p.getBranchId() != null && !Objects.equals(branchId, p.getBranchId())) continue;
            if (p.getEffectiveFrom() != null && p.getEffectiveFrom().isAfter(date)) continue;
            if (p.getEffectiveTo() != null && p.getEffectiveTo().isBefore(date)) continue;
            return true;
        }
        return false;
    }

    private boolean roomMatchesRequirements(ClinicResource room, List<ServiceSchedulingConfigVO.ResourceRequirementVO> reqs) {
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> typeReqs = reqs.stream()
                .filter(r -> r.getResourceKind() == ResourceRequirementKind.ROOM_TYPE && Boolean.TRUE.equals(r.getIsRequired()))
                .toList();
        if (!typeReqs.isEmpty() && typeReqs.stream().noneMatch(r -> r.getRoomType() == room.getRoomType())) {
            return false;
        }
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> specReqs = reqs.stream()
                .filter(r -> r.getResourceKind() == ResourceRequirementKind.SPECIFIC_ROOM && Boolean.TRUE.equals(r.getIsRequired()))
                .toList();
        return specReqs.isEmpty() || specReqs.stream()
                .anyMatch(r -> r.getRoomId() != null && Objects.equals(room.getRoomId(), r.getRoomId()));
    }

    private static boolean notSameAppointment(ApptReservation r, Long excludeAppointmentId) {
        return excludeAppointmentId == null || !Objects.equals(excludeAppointmentId, r.appointment().getAppointmentId());
    }

    private static ReservationUsageScope toUsageScope(ResourceUsagePhase phase) {
        if (phase == null) return ReservationUsageScope.PROCEDURE;
        return switch (phase) {
            case PREP -> ReservationUsageScope.PREP;
            case PROCEDURE -> ReservationUsageScope.PROCEDURE;
            case TURNOVER -> ReservationUsageScope.TURNOVER;
            case ALL -> ReservationUsageScope.FULL_STAY;
        };
    }

    private static PreferredSession resolveSession(LocalTime startTime) {
        if (startTime.isBefore(LocalTime.NOON)) return PreferredSession.MORNING;
        if (startTime.isBefore(LocalTime.of(17, 30))) return PreferredSession.AFTERNOON;
        return PreferredSession.EVENING;
    }

    private static void assertIdempotentPayloadMatches(
            Appointment existing,
            Long effectiveProfileId,
            ResourceBookingRequest request) {
        Long existingProfileId = existing.getPatientProfile() != null ? existing.getPatientProfile().getProfileId() : null;
        Long existingBranchId = existing.getBranch() != null ? existing.getBranch().getBranchId() : null;
        Long existingServiceId = existing.getService() != null ? existing.getService().getServiceId() : null;
        Long existingDoctorId = existing.getDoctor() != null ? existing.getDoctor().getStaffId() : null;
        boolean matches = Objects.equals(existingProfileId, effectiveProfileId)
                && Objects.equals(existingBranchId, request.branchId())
                && Objects.equals(existingServiceId, request.serviceId())
                && Objects.equals(existing.getAppointmentDate(), request.appointmentDate())
                && Objects.equals(existing.getExpectedTime(), request.startTime())
                && (request.preferredDoctorId() == null || Objects.equals(existingDoctorId, request.preferredDoctorId()));
        if (!matches) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Mã yêu cầu (idempotency key) đã được sử dụng cho thông tin lịch hẹn khác.");
        }
    }

    private ResourceBookingResult executeRescheduleAttempt(ResourceRescheduleRequest request) {
        Appointment preAppt = appointmentRepository.findById(request.appointmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
        Long profileId = preAppt.getPatientProfile() != null ? preAppt.getPatientProfile().getProfileId() : null;
        Long branchId = preAppt.getBranch() != null ? preAppt.getBranch().getBranchId() : null;
        if (profileId == null || branchId == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lịch hẹn thiếu thông tin hồ sơ hoặc chi nhánh.");
        }
        if (request.expectedBranchId() != null && !Objects.equals(branchId, request.expectedBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không được đổi chi nhánh khi dời lịch.");
        }

        Long oldServiceId = preAppt.getService() != null ? preAppt.getService().getServiceId() : null;
        Long effectiveServiceId = request.newServiceId() != null ? request.newServiceId() : oldServiceId;
        if (effectiveServiceId == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Lịch hẹn chưa có dịch vụ hợp lệ để đặt giữ tài nguyên trên Resource Engine.");
        }
        boolean serviceChanged = request.newServiceId() != null && !Objects.equals(request.newServiceId(), oldServiceId);

        com.cvdcms.entity.Service preService = serviceRepository.findById(effectiveServiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dịch vụ."));
        if (preService.getStatus() != ServiceStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dịch vụ không ở trạng thái ACTIVE.");
        }

        LocalDate newDate = request.newDate() != null ? request.newDate() : preAppt.getAppointmentDate();
        LocalTime newStart = request.newStartTime() != null ? request.newStartTime() : preAppt.getExpectedTime();
        if (newDate == null || newStart == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lịch hẹn cần ngày và giờ cụ thể để giữ tài nguyên.");
        }

        ServiceTimeWindow preWindow = (!serviceChanged && preAppt.getProcedureDurationMinutes() != null && preAppt.getProcedureDurationMinutes() > 0)
                ? ResourceTimeIntervalHelper.buildWindowFromAppointmentAt(preAppt, newDate, newStart)
                : ResourceTimeIntervalHelper.buildWindow(preService, newDate, newStart);

        Long effectiveDoctorId = request.targetDoctorId() != null
                ? request.targetDoctorId()
                : (!request.allowDoctorAutoAssign() && preAppt.getDoctor() != null ? preAppt.getDoctor().getStaffId() : null);

        List<StaffShift> preShifts = staffShiftRepository
                .findByBranchAndDateAndStatus(branchId, newDate, "ACTIVE");
        Set<Long> candidateDoctorIds = new TreeSet<>();
        Set<Long> candidateRoomIds = new TreeSet<>();
        for (StaffShift ss : preShifts) {
            if (ss.getRoomResourceId() == null) continue;
            if (effectiveDoctorId != null && !Objects.equals(effectiveDoctorId, ss.getStaff().getStaffId())) {
                continue;
            }
            if (ss.getStartTime() != null && ss.getEndTime() != null
                    && !preWindow.doctorStart().toLocalTime().isBefore(ss.getStartTime())
                    && !preWindow.doctorEnd().toLocalTime().isAfter(ss.getEndTime())) {
                candidateDoctorIds.add(ss.getStaff().getStaffId());
                candidateRoomIds.add(ss.getRoomResourceId());
            }
        }
        if (effectiveDoctorId != null) {
            candidateDoctorIds.add(effectiveDoctorId);
        }

        List<ServiceSchedulingConfigVO.ResourceRequirementVO> preReqs = serviceRepository.findById(effectiveServiceId)
                .map(com.cvdcms.entity.Service::getResourceRequirements)
                .orElse(List.of());
        boolean needsEquipmentLock = preReqs.stream().anyMatch(r ->
                r.getResourceKind() == ResourceRequirementKind.EQUIPMENT_TYPE
                        || r.getResourceKind() == ResourceRequirementKind.SPECIFIC_EQUIPMENT);
        List<Long> candidateEquipmentIds = needsEquipmentLock
                ? clinicResourceRepository.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                        branchId, ClinicResourceType.EQUIPMENT, EquipmentStatus.ACTIVE.name())
                        .stream().map(ClinicResource::getEquipmentId).sorted().toList()
                : List.of();

        // ==================== GLOBAL LOCK ORDERING: Cấp 2 -> Cấp 10 ====================
        patientProfileRepository.findByIdForUpdate(profileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân."));
        Branch branch = branchRepository.findByIdForUpdate(branchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        if (!Boolean.TRUE.equals(branch.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chi nhánh đang ngưng hoạt động.");
        }
        if (appointmentPolicyService != null) {
            PreferredSession targetSession = request.newSession() != null
                    ? request.newSession()
                    : (preAppt.getPreferredSession() != null ? preAppt.getPreferredSession() : PreferredSession.ANY);
            AppointmentPolicyService.PatientSessionConflict dup = appointmentPolicyService.findSameSessionConflict(
                    profileId, newDate, targetSession, request.appointmentId());
            if (dup != null && dup.hasConflict()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, dup.message());
            }
        }
        if (candidateDoctorIds.isEmpty() || candidateRoomIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Không có bác sĩ nào được phân công phòng trực khả dụng trong khung giờ mới.");
        }
        validateBranchOperatingWindow(branch, newDate, preWindow);

        Map<Long, StaffProfile> lockedDoctors = new LinkedHashMap<>();
        for (StaffProfile sp : staffProfileRepository.findByIdInForUpdateOrderByStaffIdAsc(candidateDoctorIds)) {
            lockedDoctors.put(sp.getStaffId(), sp);
        }
        List<StaffShift> lockedShiftAssignments = new ArrayList<>();
        for (Long doctorId : candidateDoctorIds) {
            lockedShiftAssignments.addAll(staffShiftRepository.lockByStaffAndDateAndStatusOrderByIdAsc(doctorId, newDate, "ACTIVE"));
        }
        Map<Long, ClinicResource> lockedRooms = new LinkedHashMap<>();
        for (ClinicResource r : clinicResourceRepository.findByIdInAndTypeForUpdateOrderByResourceIdAsc(
                candidateRoomIds, ClinicResourceType.ROOM)) {
            lockedRooms.put(r.getRoomId(), r);
        }
        List<ClinicResource> lockedChairs = clinicResourceRepository.findChildrenByParentIdsForUpdateOrderByResourceIdAsc(
                candidateRoomIds, ClinicResourceType.DENTAL_CHAIR, EXCLUDED_CHAIR_STATUSES);
        List<ClinicResource> lockedEquipments = candidateEquipmentIds.isEmpty()
                ? List.of()
                : clinicResourceRepository.findByIdInAndTypeForUpdateOrderByResourceIdAsc(
                        candidateEquipmentIds, ClinicResourceType.EQUIPMENT);

        // Cấp 9: Appointment
        Appointment appt = appointmentRepository.lockById(request.appointmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lịch hẹn."));
        if (appt.getStatus() != AppointmentStatus.PENDING && appt.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ có thể dời lịch hoặc đổi tài nguyên khi lịch hẹn đang ở trạng thái PENDING hoặc CONFIRMED.");
        }
        assertNoActiveVisitForAppointment(appt.getAppointmentId());

        // Cấp 10: Snapshot các reservation RESERVED hiện có trong schedulingSnapshot (không xóa trước khi xác nhận đủ tài nguyên mới)
        List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> oldReservations = activeReservationsOf(appt);

        com.cvdcms.entity.Service service = serviceRepository.findById(effectiveServiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dịch vụ."));
        if (service.getStatus() != ServiceStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dịch vụ không ở trạng thái ACTIVE.");
        }
        ServiceTimeWindow window = (!serviceChanged && appt.getProcedureDurationMinutes() != null && appt.getProcedureDurationMinutes() > 0)
                ? ResourceTimeIntervalHelper.buildWindowFromAppointmentAt(appt, newDate, newStart)
                : ResourceTimeIntervalHelper.buildWindow(service, newDate, newStart);
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> serviceReqs = service.getResourceRequirements();

        int maxBranchBuffer = transitionRuleService.getActiveRules(branch.getBranchId()).stream()
                .mapToInt(r -> r.getTravelBufferMinutes() != null ? r.getTravelBufferMinutes() : 0)
                .max()
                .orElse(0);

        List<Appointment> doctorAppointments = loadLockedActiveDoctorAppointments(candidateDoctorIds, newDate);
        List<ApptReservation> doctorReservations = extractReservations(
                doctorAppointments,
                EnumSet.of(ReservationResourceType.DOCTOR),
                window.doctorStart().minusMinutes(maxBranchBuffer),
                window.doctorEnd().plusMinutes(maxBranchBuffer));
        List<Appointment> branchAppointments = loadLockedActiveBranchAppointments(branch.getBranchId(), newDate);
        List<ApptReservation> branchOverlapReservations = extractReservations(
                branchAppointments,
                EnumSet.of(ReservationResourceType.ROOM, ReservationResourceType.CHAIR, ReservationResourceType.EQUIPMENT),
                window.t0(),
                window.t3());

        PreferredSession effectiveRescheduleSession = request.newSession() != null && request.newSession() != PreferredSession.ANY
                ? request.newSession()
                : resolveSession(newStart);
        enforceBranchSessionCapacityUnderLock(branch, newDate, effectiveRescheduleSession, branchAppointments, appt.getAppointmentId());

        ResourceBookingRequest probeReq = new ResourceBookingRequest(
                branchId, profileId, effectiveServiceId, newDate, newStart,
                effectiveDoctorId, request.allowDoctorAutoAssign(), appt.getAppointmentId(),
                request.newSession(), appt.getSource(), appt.getInitialSymptoms(), null, request.immediateDispatch());

        SelectedAllocation allocation = selectValidAllocationUnderLocks(
                probeReq, branch, service, window,
                lockedShiftAssignments, lockedDoctors, lockedRooms, lockedChairs, lockedEquipments,
                serviceReqs, doctorReservations, doctorAppointments, branchOverlapReservations);

        enforceDoctorSessionCapacityUnderLock(branch, newDate, effectiveRescheduleSession, allocation.doctor().getStaffId(),
                branchAppointments, appt.getAppointmentId());

        // Chỉ chuyển reservation cũ sang CANCELLED sau khi đã xác nhận đủ tài nguyên mới
        LocalDateTime now = LocalDateTime.now();
        String releaseReason = (request.releaseReason() != null && !request.releaseReason().isBlank())
                ? request.releaseReason() : "RESCHEDULED";
        for (AppointmentSchedulingSnapshotVO.ResourceReservationVO oldRes : oldReservations) {
            oldRes.setStatus(ReservationStatus.CANCELLED);
            oldRes.setReleasedReason(releaseReason);
            oldRes.setReleasedAt(now);
        }

        appt.setDoctor(allocation.doctor());
        appt.setIsDoctorRequested(!request.allowDoctorAutoAssign());
        appt.setService(service);
        appt.setAppointmentDate(newDate);
        appt.setExpectedTime(newStart);
        appt.setPreferredSession(request.newSession() != null ? request.newSession() : resolveSession(newStart));
        appt.setDurationMinutes(window.totalMinutes());
        appt.setExpectedEndTime(window.t3().toLocalTime());
        appt.setPreparationDurationMinutes(window.prepMinutes());
        appt.setProcedureDurationMinutes(window.procedureMinutes());
        appt.setTurnoverDurationMinutes(window.turnoverMinutes());
        appt.setIsRoomExclusiveSnapshot(window.roomExclusive());
        appt.setDoctorRequiredInPrepSnapshot(window.doctorRequiredInPrep());
        appt.setDoctorRequiredInTurnoverSnapshot(window.doctorRequiredInTurnover());
        appt.setAssignedRoom(allocation.room());
        appt.setAssignedChair(allocation.chair());
        appt.setResourceStatus(AppointmentResourceStatus.OK);
        appt.setResourceConflictNote(null);
        if (request.targetStatus() != null) {
            appt.setStatus(request.targetStatus());
        }
        if (request.incrementRescheduleCount()) {
            appt.setRescheduleCount(appt.getRescheduleCount() + 1);
        }

        List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> createdReservations = persistReservations(appt, window, allocation);
        appt = appointmentRepository.saveAndFlush(appt);
        return new ResourceBookingResult(
                appt.getAppointmentId(),
                appt.getAppointmentCode(),
                branch.getBranchId(),
                allocation.doctor().getStaffId(),
                allocation.room().getRoomId(),
                allocation.chair() != null ? allocation.chair().getChairId() : null,
                allocation.equipments().stream().map(ClinicResource::getEquipmentId).toList(),
                createdReservations.stream().map(AppointmentSchedulingSnapshotVO.ResourceReservationVO::getReservationId).toList(),
                window,
                false);
    }

    /**
     * Giải phóng reservation khi hủy hoặc đánh dấu NO_SHOW, có kiểm tra Visit thực tế và trạng thái ghế.
     */
    public int releaseReservationsOnCancelOrNoShow(
            Long appointmentId,
            ReservationStatus targetStatus,
            String reason,
            LocalDateTime now) {
        if (appointmentId == null) {
            return 0;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            return doReleaseReservationsOnCancelOrNoShow(appointmentId, targetStatus, reason, now);
        }
        Integer count = txTemplate.execute(status ->
                doReleaseReservationsOnCancelOrNoShow(appointmentId, targetStatus, reason, now));
        return count != null ? count : 0;
    }

    private int doReleaseReservationsOnCancelOrNoShow(
            Long appointmentId,
            ReservationStatus targetStatus,
            String reason,
            LocalDateTime now) {
        Appointment appt = appointmentRepository.lockById(appointmentId).orElse(null);
        if (appt == null) {
            return 0;
        }
        List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> active = activeReservationsOf(appt);
        if (active.isEmpty()) {
            return 0;
        }
        assertNoActiveVisitForAppointment(appointmentId);
        List<Long> chairIds = active.stream()
                .filter(r -> r.getResourceType() == ReservationResourceType.CHAIR)
                .map(AppointmentSchedulingSnapshotVO.ResourceReservationVO::getResourceId)
                .distinct()
                .toList();
        for (Long chairId : chairIds) {
            clinicResourceRepository.findByResourceIdAndResourceType(chairId, ClinicResourceType.DENTAL_CHAIR)
                    .ifPresent(ch -> {
                        if (ch.getChairStatus() == ChairStatus.IN_USE || ch.getChairStatus() == ChairStatus.TURNOVER) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT,
                                    "Không thể giải phóng tài nguyên vì ghế đang ở trạng thái " + ch.getChairStatus() + ".");
                        }
                    });
        }
        LocalDateTime releaseTime = now != null ? now : LocalDateTime.now();
        for (AppointmentSchedulingSnapshotVO.ResourceReservationVO res : active) {
            res.setStatus(targetStatus != null ? targetStatus : ReservationStatus.CANCELLED);
            res.setReleasedReason(reason);
            res.setReleasedAt(releaseTime);
        }
        appointmentRepository.saveAndFlush(appt);
        return active.size();
    }

    /**
     * Xử lý lifecycle khi Visit hoàn thành (DONE):
     * - Giải phóng DOCTOR reservation nếu xong sớm (trừ khi doctorRequiredInTurnover=true)
     * - Giải phóng EQUIPMENT chỉ dùng pha PROCEDURE
     * - Giữ nguyên ROOM, CHAIR và EQUIPMENT(TURNOVER/ALL) ở trạng thái RESERVED cho tới khi xác nhận Turnover.
     */
    public void onVisitDone(Long appointmentId, LocalDateTime now) {
        if (appointmentId == null) {
            return;
        }
        Appointment appt = appointmentRepository.lockById(appointmentId).orElse(null);
        if (appt == null) {
            return;
        }
        List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> active = activeReservationsOf(appt);
        if (active.isEmpty()) {
            return;
        }
        boolean doctorInTurnover = Boolean.TRUE.equals(appt.getDoctorRequiredInTurnoverSnapshot());
        LocalDateTime ts = now != null ? now : LocalDateTime.now();
        boolean changed = false;
        for (AppointmentSchedulingSnapshotVO.ResourceReservationVO res : active) {
            if (res.getResourceType() == ReservationResourceType.DOCTOR && !doctorInTurnover) {
                res.setStatus(ReservationStatus.RELEASED);
                res.setReleasedReason("COMPLETED_EARLY");
                res.setReleasedAt(ts);
                changed = true;
            } else if (res.getResourceType() == ReservationResourceType.EQUIPMENT
                    && res.getUsageScope() == ReservationUsageScope.PROCEDURE) {
                res.setStatus(ReservationStatus.RELEASED);
                res.setReleasedReason("PROCEDURE_COMPLETED");
                res.setReleasedAt(ts);
                changed = true;
            }
        }
        if (changed) {
            appointmentRepository.saveAndFlush(appt);
        }
    }

    /**
     * Xác nhận hoàn tất vệ sinh ghế (Turnover completed):
     * chuyển ghế TURNOVER -> AVAILABLE đồng thời giải phóng ROOM/CHAIR/EQUIPMENT(TURNOVER, FULL_STAY).
     */
    public void completeChairTurnover(Long chairId, Long appointmentId, LocalDateTime now) {
        LocalDateTime ts = now != null ? now : LocalDateTime.now();
        if (chairId != null) {
            ClinicResource chair = clinicResourceRepository
                    .findByResourceIdAndResourceType(chairId, ClinicResourceType.DENTAL_CHAIR)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy ghế."));
            if (chair.getChairStatus() == ChairStatus.TURNOVER) {
                chair.setChairStatus(ChairStatus.AVAILABLE);
                clinicResourceRepository.saveAndFlush(chair);
            }
        }
        if (appointmentId != null) {
            Appointment appt = appointmentRepository.lockById(appointmentId).orElse(null);
            if (appt != null) {
                List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> active = activeReservationsOf(appt);
                for (AppointmentSchedulingSnapshotVO.ResourceReservationVO res : active) {
                    res.setStatus(ReservationStatus.RELEASED);
                    res.setReleasedReason("TURNOVER_COMPLETED");
                    res.setReleasedAt(ts);
                }
                if (!active.isEmpty()) {
                    appointmentRepository.saveAndFlush(appt);
                }
            }
        }
    }

    private void assertNoActiveVisitForAppointment(Long appointmentId) {
        if (visitRepository == null || appointmentId == null) {
            return;
        }
        visitRepository.findByAppointmentId(appointmentId).ifPresent(v -> {
            if (v.getStatus() != VisitStatus.CANCELLED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Lịch hẹn đã có ca khám ở trạng thái " + v.getStatus() + ", không thể hủy hoặc giải phóng tài nguyên.");
            }
        });
    }

    private static void validateRescheduleRequest(ResourceRescheduleRequest request) {
        if (request == null || request.appointmentId() == null) {
            throw new IllegalArgumentException("Thiếu appointmentId khi dời lịch.");
        }
    }

    private static void validateBasicRequest(ResourceBookingRequest request) {
        if (request == null || request.branchId() == null || request.serviceId() == null
                || request.appointmentDate() == null || request.startTime() == null) {
            throw new IllegalArgumentException("Thiếu thông tin chi nhánh, dịch vụ, ngày hoặc giờ đặt lịch.");
        }
        if (request.existingAppointmentId() == null && request.profileId() == null) {
            throw new IllegalArgumentException("Cần profileId khi tạo lịch hẹn mới.");
        }
        if (request.preferredDoctorId() == null && !request.allowDoctorAutoAssign()) {
            throw new IllegalArgumentException("Phải chọn bác sĩ hoặc bật allowDoctorAutoAssign.");
        }
    }

    public static String deriveIdempotentAppointmentCode(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return null;
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(idempotencyKey.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(17);
            for (int i = 0; i < 9 && hex.length() < 17; i++) {
                String b = Integer.toHexString(0xff & hash[i]);
                if (b.length() == 1) hex.append('0');
                hex.append(b);
            }
            return "BK-" + hex.substring(0, 17).toUpperCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> activeReservationsOf(Appointment appt) {
        if (appt == null || appt.getSchedulingSnapshot() == null) {
            return List.of();
        }
        return appt.getReservations().stream()
                .filter(r -> r.getStatus() == ReservationStatus.RESERVED)
                .toList();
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

    private List<Appointment> loadLockedActiveDoctorAppointments(Collection<Long> doctorIds, LocalDate workDate) {
        if (doctorIds == null || doctorIds.isEmpty()) {
            return List.of();
        }
        if (entityManager != null) {
            return entityManager.createQuery(
                            "SELECT a FROM Appointment a "
                                    + "WHERE a.doctor.staffId IN :doctorIds "
                                    + "AND a.appointmentDate = :workDate "
                                    + "AND a.status IN :statuses "
                                    + "ORDER BY a.appointmentId ASC",
                            Appointment.class)
                    .setParameter("doctorIds", doctorIds)
                    .setParameter("workDate", workDate)
                    .setParameter("statuses", ACTIVE_APPOINTMENT_STATUSES)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .setHint("jakarta.persistence.lock.timeout", 5000)
                    .getResultList();
        }
        return appointmentRepository.findActiveByDoctorIdsAndDateWithDetails(doctorIds, workDate, ACTIVE_APPOINTMENT_STATUSES);
    }

    private List<Appointment> loadLockedActiveBranchAppointments(Long branchId, LocalDate workDate) {
        if (branchId == null) {
            return List.of();
        }
        if (entityManager != null) {
            return entityManager.createQuery(
                            "SELECT a FROM Appointment a "
                                    + "WHERE a.branch.branchId = :branchId "
                                    + "AND a.appointmentDate = :workDate "
                                    + "AND a.status IN :statuses "
                                    + "ORDER BY a.appointmentId ASC",
                            Appointment.class)
                    .setParameter("branchId", branchId)
                    .setParameter("workDate", workDate)
                    .setParameter("statuses", ACTIVE_APPOINTMENT_STATUSES)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .setHint("jakarta.persistence.lock.timeout", 5000)
                    .getResultList();
        }
        return appointmentRepository.findActiveByBranchIdAndDateWithDetails(branchId, workDate, ACTIVE_APPOINTMENT_STATUSES);
    }

    private void validateBranchOperatingWindow(Branch branch, LocalDate workDate, ServiceTimeWindow window) {
        if (branch == null || workDate == null || window == null) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        if (workDate.isBefore(today)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Không thể đặt lịch cho ngày trong quá khứ.");
        }
        String dayToken = workDate.getDayOfWeek() == DayOfWeek.SUNDAY
                ? "CN"
                : String.valueOf(workDate.getDayOfWeek().getValue() + 1);
        if (branch.getWorkingDays() == null || Arrays.stream(branch.getWorkingDays().split(","))
                .map(String::trim)
                .noneMatch(dayToken::equalsIgnoreCase)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chi nhánh không làm việc vào ngày đã chọn.");
        }
        if (!window.t0().toLocalDate().equals(window.t3().toLocalDate())
                || (branch.getOpeningTime() != null && window.t0().toLocalTime().isBefore(branch.getOpeningTime()))
                || (branch.getClosingTime() != null && window.t3().toLocalTime().isAfter(branch.getClosingTime()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Khung giờ khám nằm ngoài giờ mở cửa của chi nhánh.");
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
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Khung giờ khám không nằm trong ca khám đang hoạt động của chi nhánh.");
            }
        }
    }

    private void enforceBranchSessionCapacityUnderLock(
            Branch branch,
            LocalDate workDate,
            PreferredSession session,
            List<Appointment> branchAppointments,
            Long excludeAppointmentId) {
        if (branch == null || workDate == null || session == null || session == PreferredSession.ANY) {
            return;
        }
        var datePolicy = branch.getSessionPoliciesSafe().getDatePoliciesSafe().stream()
                .filter(p -> p != null && workDate.equals(p.getAppointmentDate()) && p.getPreferredSession() == session)
                .findFirst()
                .orElse(null);
        if (datePolicy == null || datePolicy.getBranchCapacity() == null) {
            return;
        }
        long bookedCount = branchAppointments.stream()
                .filter(a -> excludeAppointmentId == null || !Objects.equals(excludeAppointmentId, a.getAppointmentId()))
                .filter(a -> a.getPreferredSession() == session
                        || (a.getPreferredSession() == PreferredSession.ANY
                        && a.getExpectedTime() != null && resolveSession(a.getExpectedTime()) == session))
                .count();
        if (bookedCount >= datePolicy.getBranchCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Buổi khám đã đủ định mức tiếp nhận chi nhánh (" + bookedCount + "/" + datePolicy.getBranchCapacity() + " ca).");
        }
    }

    private void enforceDoctorSessionCapacityUnderLock(
            Branch branch,
            LocalDate workDate,
            PreferredSession session,
            Long doctorId,
            List<Appointment> branchAppointments,
            Long excludeAppointmentId) {
        if (branch == null || workDate == null || session == null || session == PreferredSession.ANY || doctorId == null) {
            return;
        }
        var datePolicy = branch.getSessionPoliciesSafe().getDatePoliciesSafe().stream()
                .filter(p -> p != null && workDate.equals(p.getAppointmentDate()) && p.getPreferredSession() == session)
                .findFirst()
                .orElse(null);
        if (datePolicy == null || datePolicy.getDoctorCapacity() == null) {
            return;
        }
        long doctorBooked = branchAppointments.stream()
                .filter(a -> excludeAppointmentId == null || !Objects.equals(excludeAppointmentId, a.getAppointmentId()))
                .filter(a -> a.getDoctor() != null && Objects.equals(doctorId, a.getDoctor().getStaffId()))
                .filter(a -> a.getPreferredSession() == session
                        || (a.getPreferredSession() == PreferredSession.ANY
                        && a.getExpectedTime() != null && resolveSession(a.getExpectedTime()) == session))
                .count();
        if (doctorBooked >= datePolicy.getDoctorCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Bác sĩ đã hết khả năng nhận lịch trong buổi (" + doctorBooked + "/" + datePolicy.getDoctorCapacity() + " ca).");
        }
    }

    private static String generateUniqueCode() {
        return "BK" + Long.toString(System.nanoTime(), 36).toUpperCase(Locale.ROOT);
    }
}
