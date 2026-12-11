package com.cvdcms.service.impl;

import com.cvdcms.DTO.CareTaskUpdateDTO;
import com.cvdcms.DTO.ReExaminationRequestDTO;
import com.cvdcms.DTO.ReExaminationResponseDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.ReExaminationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReExaminationServiceImpl implements ReExaminationService {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AppointmentRepository appointmentRepository;
    private final CustomerCareTaskRepository customerCareTaskRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ServiceRepository serviceRepository;
    private final VisitRepository visitRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private LeaveRequestRepository leaveRequestRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.security.DoctorVisitAccess doctorVisitAccess;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.AppointmentSlotService appointmentSlotService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.AppointmentPolicyService appointmentPolicyService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.AppointmentBookingLockRepository appointmentBookingLockRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private StaffScheduleRepository staffScheduleRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.ResourceBookingTransactionService resourceBookingTransactionService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.AppointmentLifecycleService appointmentLifecycleService;
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public ReExaminationResponseDTO createReExamination(ReExaminationRequestDTO dto) {
        log.info("Creating re-examination appointment: {}", dto);

        if (dto == null || dto.getPatientProfileId() == null) {
            throw new IllegalArgumentException("Vui lòng chỉ định hồ sơ bệnh nhân!");
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalTime nowTime = LocalTime.now(CLINIC_ZONE);
        LocalDate targetDate = dto.getAppointmentDate() != null ? dto.getAppointmentDate() : today.plusDays(7);
        if (targetDate.isBefore(today)) {
            throw new IllegalArgumentException("Ngày hẹn tái khám không được nằm trong quá khứ!");
        }

        PatientProfile patient = patientProfileRepository.findByIdForUpdate(dto.getPatientProfileId())
                .or(() -> patientProfileRepository.findById(dto.getPatientProfileId()))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân."));

        Branch branch;
        if (dto.getBranchId() != null) {
            branch = branchRepository.findById(dto.getBranchId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh thực hiện tái khám!"));
        } else if (patient.getPreferredBranch() != null) {
            branch = patient.getPreferredBranch();
        } else {
            throw new IllegalArgumentException("Vui lòng chọn chi nhánh thực hiện tái khám!");
        }
        if (appointmentBookingLockRepository != null && branch.getBranchId() != null) {
            branch = appointmentBookingLockRepository.findByIdForBooking(branch.getBranchId()).orElse(branch);
        }
        if (!Boolean.TRUE.equals(branch.getIsActive())) {
            throw new IllegalArgumentException("Chi nhánh thực hiện tái khám hiện không hoạt động!");
        }
        enforceHttpAccessForCreate(dto, branch.getBranchId());

        StaffProfile doctor = null;
        if (dto.getDoctorId() != null) {
            doctor = staffProfileRepository.findById(dto.getDoctorId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bác sĩ phụ trách tái khám!"));
            if (doctor.getStatus() != StaffStatus.ACTIVE) {
                throw new IllegalArgumentException("Bác sĩ phụ trách tái khám hiện không ở trạng thái hoạt động!");
            }
        }

        com.cvdcms.entity.Service service = null;
        if (dto.getServiceId() != null) {
            service = serviceRepository.findById(dto.getServiceId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dịch vụ tái khám!"));
            if (service.getStatus() != ServiceStatus.ACTIVE
                    || service.getServiceType() == com.cvdcms.entity.enums.ServiceType.PRODUCT
                    || (service.getCategory() != null && !Boolean.TRUE.equals(service.getCategory().getIsActive()))) {
                throw new IllegalArgumentException("Dịch vụ tái khám không còn hoạt động hoặc không hỗ trợ đặt lịch!");
            }
        }

        Visit currentVisit = null;
        if (dto.getVisitId() != null) {
            currentVisit = visitRepository.findById(dto.getVisitId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca khám để đặt lịch hẹn tái khám!"));
            if (currentVisit.getPatientProfile() != null
                    && !currentVisit.getPatientProfile().getProfileId().equals(patient.getProfileId())) {
                throw new IllegalArgumentException("Ca khám không thuộc về hồ sơ bệnh nhân được chọn!");
            }
        } else {
            currentVisit = visitRepository.findFirstByPatientProfile_ProfileIdOrderByCheckInAtDesc(patient.getProfileId())
                    .orElse(null);
        }
        if (currentVisit != null && currentVisit.getStatus() == VisitStatus.CANCELLED) {
            throw new IllegalStateException("Không thể đặt lịch hẹn tái khám cho ca khám đã bị hủy.");
        }

        PreferredSession resolvedSession = dto.getPreferredSession() != null ? dto.getPreferredSession() : PreferredSession.MORNING;
        if (appointmentPolicyService != null) {
            try {
                appointmentPolicyService.ensureBookable(
                        branch, patient, targetDate, resolvedSession,
                        doctor != null ? doctor.getStaffId() : null, null,
                        AppointmentActorType.DOCTOR_REEXAM);
            } catch (ResponseStatusException ex) {
                throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Không thể đặt lịch tái khám vào khung giờ này.");
            }
        }
        LocalTime resolvedTime = parseExpectedTimeStrictOrDefault(dto.getExpectedTime(), defaultTimeForSession(resolvedSession));
        if (targetDate.isEqual(today) && resolvedTime != null && resolvedTime.isBefore(nowTime)) {
            throw new IllegalArgumentException("Giờ hẹn tái khám hôm nay không được nằm trong quá khứ!");
        }
        if (Boolean.TRUE.equals(branch.getResourceEngineEnabled())) {
            if (service == null || service.getStatus() != ServiceStatus.ACTIVE) {
                throw new IllegalArgumentException("Chi nhánh đã bật Resource Engine: tái khám bắt buộc phải chọn dịch vụ đang hoạt động.");
            }
            if (resolvedTime == null) {
                throw new IllegalArgumentException("Vui lòng chọn giờ hẹn tái khám cụ thể.");
            }
            if (resourceBookingTransactionService == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Resource Booking Engine chưa sẵn sàng.");
            }
            var resResult = resourceBookingTransactionService.bookInExistingTransaction(
                    new com.cvdcms.DTO.availability.ResourceBookingRequest(
                            branch.getBranchId(),
                            patient.getProfileId(),
                            service.getServiceId(),
                            targetDate,
                            resolvedTime,
                            doctor != null ? doctor.getStaffId() : null,
                            doctor == null,
                            null,
                            resolvedSession,
                            AppointmentSource.RECEPTIONIST,
                            dto.getFollowupReason() != null ? dto.getFollowupReason() : "Tái khám kiểm tra sau điều trị",
                            null,
                            false),
                    AppointmentStatus.CONFIRMED);
            Appointment savedAppt = appointmentRepository.findById(resResult.appointmentId())
                    .orElseThrow(() -> new IllegalStateException("Không thể tải lịch hẹn tái khám sau khi lưu."));
            CustomerCareTask careTask = null;
            if (dto.isCreateCareTask()
                    && !customerCareTaskRepository.existsByAppointment_AppointmentIdAndTaskType(
                            savedAppt.getAppointmentId(), CustomerCareTaskType.APPOINTMENT_REMINDER)) {
                careTask = new CustomerCareTask();
                careTask.setTaskCode("CSKH" + System.currentTimeMillis() % 10000000);
                careTask.setPatientProfile(patient);
                careTask.setBranch(branch);
                careTask.setTaskType(CustomerCareTaskType.APPOINTMENT_REMINDER);
                careTask.setAppointment(savedAppt);
                careTask.setVisit(currentVisit);
                LocalDate careDueDate = savedAppt.getAppointmentDate().minusDays(1);
                if (careDueDate.isBefore(today)) careDueDate = today;
                careTask.setDueDate(careDueDate);
                careTask.setStatus(CustomerCareTaskStatus.PENDING);
                careTask.setNotes("Nhắc lịch hẹn tái khám ngày " + savedAppt.getAppointmentDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                        + ": " + savedAppt.getInitialSymptoms()
                        + (dto.getCareTaskNotes() != null && !dto.getCareTaskNotes().isBlank() ? " | Ghi chú thêm: " + dto.getCareTaskNotes() : ""));
                careTask = customerCareTaskRepository.save(careTask);
            }
            return mapToDTO(savedAppt, careTask);
        }
        int durationMinutes = com.cvdcms.service.AppointmentSlotService.duration(service);
        if (doctor != null) {
            if (appointmentSlotService != null && resolvedTime != null) {
                try {
                    appointmentSlotService.lockAndValidateDoctorSlot(
                            branch.getBranchId(), doctor.getStaffId(), targetDate, resolvedTime, durationMinutes, null);
                } catch (com.cvdcms.service.SlotAlreadyTakenException ex) {
                    throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Khung giờ tái khám đã bị trùng.");
                }
            } else if (appointmentSlotService != null) {
                try {
                    appointmentSlotService.lockAndValidateDoctorSession(
                            branch.getBranchId(), doctor.getStaffId(), targetDate, resolvedSession, null);
                } catch (com.cvdcms.service.SlotAlreadyTakenException ex) {
                    throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Bác sĩ không khả dụng trong buổi tái khám.");
                }
            } else {
                validateDoctorAvailabilityForReExam(doctor, branch, targetDate, resolvedTime, null);
            }
        }
        if (appointmentSlotService != null && resolvedTime != null) {
            try {
                appointmentSlotService.validateBranchResourceCapacity(
                        branch, service, targetDate, resolvedTime, resolvedTime.plusMinutes(durationMinutes), null);
            } catch (com.cvdcms.service.SlotAlreadyTakenException ex) {
                throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Tài nguyên phòng khám đã kín lịch trong khung giờ này.");
            }
        }

        Appointment appt = new Appointment();
        String dateStr = targetDate.format(DateTimeFormatter.ofPattern("yyMMdd"));
        long randomSuffix = 1000 + (long)(Math.random() * 9000);
        appt.setAppointmentCode("TK" + dateStr + "-" + randomSuffix);

        appt.setPatientProfile(patient);
        appt.setBranch(branch);
        appt.setDoctor(doctor);
        appt.setService(service);
        appt.setAppointmentDate(targetDate);
        appt.setPreferredSession(resolvedSession);
        appt.setExpectedTime(resolvedTime);
        appt.setDurationMinutes(durationMinutes);
        appt.syncExpectedEndTime();

        appt.setInitialSymptoms(dto.getFollowupReason() != null ? dto.getFollowupReason() : "Tái khám kiểm tra sau điều trị");
        appt.setSource(AppointmentSource.RECEPTIONIST);
        appt.setStatus(AppointmentStatus.CONFIRMED);

        Appointment savedAppt = appointmentRepository.save(appt);

        // Tạo nhiệm vụ chăm sóc khách hàng nếu có yêu cầu (chống trùng theo appointmentId + taskType)
        CustomerCareTask careTask = null;
        if (dto.isCreateCareTask()
                && !customerCareTaskRepository.existsByAppointment_AppointmentIdAndTaskType(
                        savedAppt.getAppointmentId(), CustomerCareTaskType.APPOINTMENT_REMINDER)) {
            careTask = new CustomerCareTask();
            careTask.setTaskCode("CSKH" + System.currentTimeMillis() % 10000000);
            careTask.setPatientProfile(patient);
            careTask.setBranch(branch);
            careTask.setTaskType(CustomerCareTaskType.APPOINTMENT_REMINDER);
            careTask.setAppointment(savedAppt);
            careTask.setVisit(currentVisit);

            LocalDate careDueDate = savedAppt.getAppointmentDate().minusDays(1);
            if (careDueDate.isBefore(today)) {
                careDueDate = today;
            }
            careTask.setDueDate(careDueDate);
            careTask.setStatus(CustomerCareTaskStatus.PENDING);
            careTask.setNotes("Nhắc lịch hẹn tái khám ngày " + savedAppt.getAppointmentDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + ": " + savedAppt.getInitialSymptoms()
                    + (dto.getCareTaskNotes() != null && !dto.getCareTaskNotes().isBlank() ? " | Ghi chú thêm: " + dto.getCareTaskNotes() : ""));

            careTask = customerCareTaskRepository.save(careTask);
        }

        return mapToDTO(savedAppt, careTask);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReExaminationResponseDTO> getReExaminationsByPatient(Long patientProfileId) {
        if (patientProfileId == null) return Collections.emptyList();
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requirePatientRead(currentHttpSession(), patientProfileId);
        }

        List<Appointment> list = appointmentRepository.findByPatientProfile_ProfileIdOrderByAppointmentDateDesc(patientProfileId);
        return list.stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReExaminationResponseDTO> getRecallsList(String dateFilter, Long doctorId, String statusStr, String keyword) {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalDate startDate = null;
        LocalDate endDate = null;

        if ("TODAY".equalsIgnoreCase(dateFilter)) {
            startDate = today;
            endDate = today;
        } else if ("THIS_WEEK".equalsIgnoreCase(dateFilter)) {
            startDate = today.minusDays(today.getDayOfWeek().getValue() - 1);
            endDate = startDate.plusDays(6);
        } else if ("THIS_MONTH".equalsIgnoreCase(dateFilter)) {
            startDate = today.withDayOfMonth(1);
            endDate = today.withDayOfMonth(today.lengthOfMonth());
        } else if ("NEXT_7_DAYS".equalsIgnoreCase(dateFilter)) {
            startDate = today;
            endDate = today.plusDays(7);
        } else if ("OVERDUE".equalsIgnoreCase(dateFilter)) {
            endDate = today.minusDays(1);
        }

        AppointmentStatus status = null;
        if (statusStr != null && !statusStr.isBlank() && !"ALL".equalsIgnoreCase(statusStr)) {
            try {
                status = AppointmentStatus.valueOf(statusStr.toUpperCase());
            } catch (Exception ignored) {}
        }

        String search = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;

        List<Appointment> list = appointmentRepository.filterAppointments(startDate, endDate, doctorId, status, search);

        // Xử lý riêng cho bộ lọc OVERDUE: chỉ lấy những ca chưa hoàn thành / chưa hủy
        if ("OVERDUE".equalsIgnoreCase(dateFilter)) {
            list = list.stream()
                    .filter(a -> a.getStatus() == AppointmentStatus.PENDING || a.getStatus() == AppointmentStatus.CONFIRMED)
                    .collect(Collectors.toList());
        }

        if (doctorVisitAccess != null && isHttpRequestActive()) {
            User user = doctorVisitAccess.requireAuthenticatedUser(currentHttpSession());
            list = list.stream()
                    .filter(a -> a.getBranch() != null && doctorVisitAccess.isBranchAllowed(user, a.getBranch().getBranchId()))
                    .collect(Collectors.toList());
        }

        return list.stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getRecallsStatistics() {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        Set<Long> allowedBranchIds = resolveCurrentUserBranchScope();

        long total;
        long todayCount;
        long weekCount;
        long overdueCount;

        if (allowedBranchIds != null) {
            Map<Long, Appointment> branchAppointments = new LinkedHashMap<>();
            for (Long branchId : allowedBranchIds) {
                if (branchId == null) continue;
                List<Appointment> items = appointmentRepository.findByBranchWithDetails(branchId);
                if (items != null) {
                    for (Appointment a : items) {
                        if (a != null && a.getAppointmentId() != null) {
                            branchAppointments.put(a.getAppointmentId(), a);
                        }
                    }
                }
            }
            LocalDate weekEnd = today.plusDays(7);
            total = branchAppointments.size();
            todayCount = branchAppointments.values().stream()
                    .filter(a -> today.equals(a.getAppointmentDate()))
                    .count();
            weekCount = branchAppointments.values().stream()
                    .filter(a -> a.getAppointmentDate() != null
                            && !a.getAppointmentDate().isBefore(today)
                            && !a.getAppointmentDate().isAfter(weekEnd))
                    .count();
            overdueCount = branchAppointments.values().stream()
                    .filter(a -> a.getAppointmentDate() != null
                            && a.getAppointmentDate().isBefore(today)
                            && (a.getStatus() == AppointmentStatus.PENDING || a.getStatus() == AppointmentStatus.CONFIRMED))
                    .count();
        } else {
            total = appointmentRepository.count();
            todayCount = appointmentRepository.countByAppointmentDate(today);
            weekCount = appointmentRepository.countByAppointmentDateBetween(today, today.plusDays(7));
            overdueCount = appointmentRepository.countByAppointmentDateBeforeAndStatusIn(
                    today,
                    List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED)
            );
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("total", total);
        stats.put("todayCount", todayCount);
        stats.put("upcomingCount", weekCount);
        stats.put("overdueCount", overdueCount);
        return stats;
    }

    private boolean isHttpRequestActive() {
        return org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                instanceof org.springframework.web.context.request.ServletRequestAttributes;
    }

    private jakarta.servlet.http.HttpSession currentHttpSession() {
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        return attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra
                ? sra.getRequest().getSession(false) : null;
    }

    private void enforceHttpAccessForCreate(ReExaminationRequestDTO dto, Long branchId) {
        if (doctorVisitAccess == null || !isHttpRequestActive()) {
            return;
        }
        jakarta.servlet.http.HttpSession session = currentHttpSession();
        if (dto.getVisitId() != null) {
            doctorVisitAccess.require(session, dto.getVisitId());
        } else {
            doctorVisitAccess.requirePatient(session, dto.getPatientProfileId());
        }
        if (branchId != null) {
            doctorVisitAccess.requireBranch(session, branchId);
        }
    }

    private Set<Long> resolveCurrentUserBranchScope() {
        if (doctorVisitAccess == null) {
            return null;
        }
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (!(attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra)) {
            return null;
        }
        jakarta.servlet.http.HttpSession session = sra.getRequest().getSession(false);
        if (session == null) {
            return null;
        }
        Object principal = session.getAttribute("loggedInUser");
        if (!(principal instanceof User user) || user.getUserId() == null) {
            return null;
        }
        return doctorVisitAccess.resolveAccessibleBranchIds(user);
    }

    @Override
    @Transactional
    public ReExaminationResponseDTO updateAppointmentStatus(Long appointmentId, String statusStr, String cancelReason) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireReExamination(currentHttpSession(), appointmentId);
        }
        Appointment appt = appointmentRepository.lockById(appointmentId)
                .or(() -> appointmentRepository.findById(appointmentId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lịch hẹn tái khám."));

        assertAppointmentMutable(appt, "Không thể cập nhật trạng thái lịch hẹn đã hoàn thành, đã check-in hoặc đã hủy.");

        if (statusStr == null || statusStr.isBlank()) {
            throw new IllegalArgumentException("Trạng thái lịch hẹn không hợp lệ.");
        }
        AppointmentStatus newStatus;
        try {
            newStatus = AppointmentStatus.valueOf(statusStr.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Trạng thái lịch hẹn không hợp lệ: " + statusStr);
        }

        if (newStatus == AppointmentStatus.CHECKED_IN) {
            throw new IllegalStateException("Không thể chuyển trực tiếp sang Đã đến từ màn hình tái khám. Vui lòng thực hiện check-in tại quầy tiếp đón.");
        }
        if (newStatus == AppointmentStatus.COMPLETED) {
            throw new IllegalStateException("Lịch hẹn chỉ được hoàn tất tự động sau khi hoàn thành lượt khám tại ghế.");
        }
        AppointmentLifecycleAction lifecycleAction = switch (newStatus) {
            case CONFIRMED -> AppointmentLifecycleAction.CONFIRM;
            case CANCELLED -> AppointmentLifecycleAction.CANCEL;
            case NO_SHOW -> AppointmentLifecycleAction.MARK_NO_SHOW;
            default -> throw new IllegalArgumentException("Không hỗ trợ chuyển trạng thái tái khám sang: " + newStatus);
        };

        if (newStatus == AppointmentStatus.CANCELLED) {
            if (resourceBookingTransactionService != null) {
                resourceBookingTransactionService.releaseReservationsOnCancelOrNoShow(
                        appointmentId, ReservationStatus.CANCELLED, "APPOINTMENT_CANCELLED", LocalDateTime.now(CLINIC_ZONE));
            }
            appt.setCancelReason(cancelReason != null && !cancelReason.isBlank() ? cancelReason : "Bệnh nhân báo bận");
            appt.setCancelledAt(LocalDateTime.now(CLINIC_ZONE));
        }
        if (appointmentLifecycleService != null) {
            try {
                appointmentLifecycleService.transition(appt, newStatus, lifecycleAction);
            } catch (ResponseStatusException ex) {
                throw new IllegalStateException(ex.getReason() != null ? ex.getReason() : "Chuyển trạng thái lịch hẹn không hợp lệ.");
            }
        } else {
            appt.setStatus(newStatus);
        }
        Appointment saved = appointmentRepository.save(appt);
        if (newStatus == AppointmentStatus.CANCELLED) {
            cancelLinkedCareTasks(appointmentId, saved.getCancelReason());
        }
        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public ReExaminationResponseDTO updateAppointmentDate(Long appointmentId, LocalDate newDate, String newTime, PreferredSession session) {
        if (doctorVisitAccess != null && isHttpRequestActive()) {
            doctorVisitAccess.requireReExamination(currentHttpSession(), appointmentId);
        }
        AppointmentLockSnapshot snap = readLockSnapshot(appointmentId);
        if (snap == null) {
            throw new IllegalArgumentException("Không tìm thấy lịch hẹn tái khám.");
        }
        assertStatusMutable(snap.status(), "Không thể dời lịch hẹn đã hoàn thành, đã check-in hoặc đã hủy.");

        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalTime nowTime = LocalTime.now(CLINIC_ZONE);
        LocalDate targetDate = newDate != null ? newDate : snap.appointmentDate();
        if (targetDate == null) {
            throw new IllegalArgumentException("Vui lòng chọn ngày hẹn tái khám!");
        }
        if (targetDate.isBefore(today)) {
            throw new IllegalArgumentException("Ngày hẹn tái khám không được nằm trong quá khứ!");
        }

        // Global lock hierarchy: PatientProfile -> Branch -> StaffProfile -> StaffSchedule -> Appointment
        if (snap.patientProfileId() != null) {
            PatientProfile lockedPatient = patientProfileRepository.findByIdForUpdate(snap.patientProfileId()).orElse(null);
            refreshIfManaged(lockedPatient);
        }
        if (appointmentBookingLockRepository != null && snap.branchId() != null) {
            Branch lockedBranch = appointmentBookingLockRepository.findByIdForBooking(snap.branchId()).orElse(null);
            refreshIfManaged(lockedBranch);
            if (lockedBranch == null || !Boolean.TRUE.equals(lockedBranch.getIsActive())) {
                throw new IllegalStateException("Chi nhánh thực hiện tái khám hiện không còn hoạt động.");
            }
        }
        if (snap.doctorId() != null) {
            staffProfileRepository.lockById(snap.doctorId()).ifPresent(this::refreshIfManaged);
            if (staffScheduleRepository != null) {
                TreeSet<LocalDate> lockDates = new TreeSet<>();
                if (snap.appointmentDate() != null) lockDates.add(snap.appointmentDate());
                lockDates.add(targetDate);
                for (LocalDate d : lockDates) {
                    staffScheduleRepository.lockDoctorSchedulesForDate(snap.doctorId(), d, ScheduleStatus.SCHEDULED);
                }
            }
        }

        Appointment appt = appointmentRepository.lockById(appointmentId)
                .or(() -> entityManager == null ? appointmentRepository.findById(appointmentId) : Optional.empty())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lịch hẹn tái khám."));
        refreshIfManaged(appt);
        if (!snap.matchesLockedState(appt)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Lịch hẹn tái khám vừa được cập nhật bởi thao tác khác. Vui lòng tải lại trang và thử lại.");
        }
        assertAppointmentMutable(appt, "Không thể dời lịch hẹn đã hoàn thành, đã check-in hoặc đã hủy.");

        PreferredSession targetSession = session != null ? session : (appt.getPreferredSession() != null ? appt.getPreferredSession() : PreferredSession.MORNING);
        if (appointmentPolicyService != null && appt.getBranch() != null) {
            try {
                appointmentPolicyService.ensureBookable(
                        appt.getBranch(), appt.getPatientProfile(), targetDate, targetSession,
                        appt.getDoctor() != null ? appt.getDoctor().getStaffId() : null,
                        appt.getAppointmentId(), AppointmentActorType.DOCTOR_REEXAM);
            } catch (ResponseStatusException ex) {
                throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Không thể dời lịch tái khám sang khung giờ này.");
            }
        }
        LocalTime fallbackTime = appt.getExpectedTime() != null ? appt.getExpectedTime() : defaultTimeForSession(targetSession);
        LocalTime targetTime = (newTime != null && !newTime.isBlank())
                ? parseExpectedTimeStrictOrDefault(newTime, fallbackTime)
                : fallbackTime;

        if (targetDate.isEqual(today) && targetTime != null && targetTime.isBefore(nowTime)) {
            throw new IllegalArgumentException("Giờ hẹn tái khám hôm nay không được nằm trong quá khứ!");
        }
        if (appt.getBranch() != null && Boolean.TRUE.equals(appt.getBranch().getResourceEngineEnabled())) {
            if (appt.getService() == null || targetTime == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Lịch hẹn tái khám thiếu dịch vụ hoặc giờ hẹn cụ thể để đặt giữ tài nguyên trên Resource Engine.");
            }
            if (resourceBookingTransactionService == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Resource Booking Engine chưa sẵn sàng.");
            }
            Long doctorId = appt.getDoctor() != null ? appt.getDoctor().getStaffId() : null;
            resourceBookingTransactionService.rescheduleInExistingTransaction(
                    com.cvdcms.DTO.availability.ResourceRescheduleRequest.reschedule(
                            appointmentId, appt.getBranch().getBranchId(), null,
                            targetDate, targetTime, targetSession,
                            doctorId, doctorId == null,
                            "RESCHEDULED", appt.getStatus(), true));
            Appointment saved = appointmentRepository.findById(appointmentId)
                    .orElseThrow(() -> new IllegalStateException("Không thể tải lịch hẹn sau khi dời lịch."));
            List<CustomerCareTask> linkedTasks = findLinkedCareTasks(appointmentId);
            for (CustomerCareTask task : linkedTasks) {
                LocalDate newDueDate = targetDate.minusDays(1);
                if (newDueDate.isBefore(today)) newDueDate = today;
                task.setDueDate(newDueDate);
                if (task.getStatus() != CustomerCareTaskStatus.COMPLETED && task.getStatus() != CustomerCareTaskStatus.CANCELLED) {
                    task.setStatus(CustomerCareTaskStatus.PENDING);
                }
                String changeNote = "[Đổi ngày sang: " + targetDate
                        + " " + targetTime.format(DateTimeFormatter.ofPattern("HH:mm")) + "]";
                String existingNotes = task.getNotes();
                task.setNotes((existingNotes != null && !existingNotes.isBlank())
                        ? existingNotes + " | " + changeNote
                        : changeNote);
                customerCareTaskRepository.save(task);
            }
            return mapToDTO(saved);
        }
        int durationMinutes = appt.getDurationMinutes() != null && appt.getDurationMinutes() > 0
                ? appt.getDurationMinutes()
                : com.cvdcms.service.AppointmentSlotService.duration(appt.getService());
        if (appt.getDoctor() != null) {
            if (appt.getDoctor().getStatus() != null && appt.getDoctor().getStatus() != StaffStatus.ACTIVE) {
                throw new IllegalStateException("Bác sĩ phụ trách tái khám hiện không ở trạng thái hoạt động!");
            }
            if (appointmentSlotService != null && appt.getBranch() != null && targetTime != null) {
                try {
                    appointmentSlotService.lockAndValidateDoctorSlot(
                            appt.getBranch().getBranchId(), appt.getDoctor().getStaffId(), targetDate, targetTime, durationMinutes, appt.getAppointmentId());
                } catch (com.cvdcms.service.SlotAlreadyTakenException ex) {
                    throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Khung giờ tái khám đã bị trùng.");
                }
            } else if (appointmentSlotService != null && appt.getBranch() != null && targetTime == null) {
                try {
                    appointmentSlotService.lockAndValidateDoctorSession(
                            appt.getBranch().getBranchId(), appt.getDoctor().getStaffId(), targetDate, targetSession, appt.getAppointmentId());
                } catch (com.cvdcms.service.SlotAlreadyTakenException ex) {
                    throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Bác sĩ đã hết khả năng nhận lịch trong buổi.");
                }
            } else {
                validateDoctorAvailabilityForReExam(appt.getDoctor(), appt.getBranch(), targetDate, targetTime, appt.getAppointmentId());
            }
        }
        if (appointmentSlotService != null && appt.getBranch() != null && targetTime != null) {
            try {
                appointmentSlotService.validateBranchResourceCapacity(
                        appt.getBranch(), appt.getService(), targetDate, targetTime, targetTime.plusMinutes(durationMinutes), appt.getAppointmentId());
            } catch (com.cvdcms.service.SlotAlreadyTakenException ex) {
                throw new IllegalArgumentException(ex.getReason() != null ? ex.getReason() : "Tài nguyên phòng khám đã kín lịch trong khung giờ này.");
            }
        }

        appt.setAppointmentDate(targetDate);
        appt.setPreferredSession(targetSession);
        if (targetTime != null) {
            appt.setExpectedTime(targetTime);
        }
        appt.syncExpectedEndTime();
        appt.setRescheduleCount(appt.getRescheduleCount() + 1);
        Appointment saved = appointmentRepository.save(appt);

        // Cập nhật ngày cho CustomerCareTask nếu có
        List<CustomerCareTask> linkedTasks = findLinkedCareTasks(appointmentId);
        for (CustomerCareTask task : linkedTasks) {
            LocalDate newDueDate = targetDate.minusDays(1);
            if (newDueDate.isBefore(today)) newDueDate = today;
            task.setDueDate(newDueDate);
            if (task.getStatus() != CustomerCareTaskStatus.COMPLETED && task.getStatus() != CustomerCareTaskStatus.CANCELLED) {
                task.setStatus(CustomerCareTaskStatus.PENDING);
            }
            String changeNote = "[Đổi ngày sang: " + targetDate
                    + (targetTime != null ? " " + targetTime.format(DateTimeFormatter.ofPattern("HH:mm")) : "") + "]";
            String existingNotes = task.getNotes();
            task.setNotes((existingNotes != null && !existingNotes.isBlank())
                    ? existingNotes + " | " + changeNote
                    : changeNote);
            customerCareTaskRepository.save(task);
        }

        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public void updateCareTaskStatus(CareTaskUpdateDTO dto) {
        if (dto.getTaskId() == null) return;
        CustomerCareTask task = customerCareTaskRepository.findById(dto.getTaskId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhiệm vụ CSKH."));

        if (dto.getStatus() != null) {
            task.setStatus(dto.getStatus());
        }
        if (dto.getNotes() != null && !dto.getNotes().isBlank()) {
            String prefix = dto.getContactResult() != null ? "[" + dto.getContactResult() + "] " : "";
            task.setNotes((task.getNotes() != null ? task.getNotes() + "\n" : "") + prefix + dto.getNotes());
        }
        customerCareTaskRepository.save(task);
    }

    @Override
    @Transactional
    public void cancelAppointment(Long appointmentId, String reason) {
        updateAppointmentStatus(appointmentId, "CANCELLED", reason);
    }

    private void assertAppointmentMutable(Appointment appt, String errorMessage) {
        assertStatusMutable(appt.getStatus(), errorMessage);
    }

    private void assertStatusMutable(AppointmentStatus status, String errorMessage) {
        if (status == AppointmentStatus.COMPLETED
                || status == AppointmentStatus.CHECKED_IN
                || status == AppointmentStatus.CANCELLED) {
            throw new IllegalStateException(errorMessage);
        }
    }

    private AppointmentLockSnapshot readLockSnapshot(Long appointmentId) {
        return appointmentRepository.findLockSnapshotById(appointmentId)
                .orElseGet(() -> appointmentRepository.findById(appointmentId).map(AppointmentLockSnapshot::from).orElse(null));
    }

    private void refreshIfManaged(Object entity) {
        if (entityManager != null && entity != null && entityManager.contains(entity)) {
            entityManager.refresh(entity);
        }
    }

    private List<CustomerCareTask> findLinkedCareTasks(Long appointmentId) {
        List<CustomerCareTask> list = customerCareTaskRepository.findByAppointment_AppointmentId(appointmentId);
        if (list != null && !list.isEmpty()) {
            return list;
        }
        return customerCareTaskRepository.findFirstByAppointment_AppointmentId(appointmentId)
                .map(List::of)
                .orElse(Collections.emptyList());
    }

    private void cancelLinkedCareTasks(Long appointmentId, String cancelReason) {
        List<CustomerCareTask> linkedTasks = findLinkedCareTasks(appointmentId);
        String cancelNote = "[Hủy lịch hẹn" + (cancelReason != null && !cancelReason.isBlank() ? ": " + cancelReason : "") + "]";
        for (CustomerCareTask task : linkedTasks) {
            if (task.getStatus() != CustomerCareTaskStatus.COMPLETED && task.getStatus() != CustomerCareTaskStatus.CANCELLED) {
                task.setStatus(CustomerCareTaskStatus.CANCELLED);
            }
            String existingNotes = task.getNotes();
            task.setNotes((existingNotes != null && !existingNotes.isBlank())
                    ? existingNotes + " | " + cancelNote
                    : cancelNote);
            customerCareTaskRepository.save(task);
        }
    }

    private LocalTime defaultTimeForSession(PreferredSession session) {
        if (session == PreferredSession.AFTERNOON) {
            return LocalTime.of(14, 0);
        }
        if (session == PreferredSession.EVENING) {
            return LocalTime.of(18, 0);
        }
        return LocalTime.of(9, 0);
    }

    private LocalTime parseExpectedTimeStrictOrDefault(String expectedTimeStr, LocalTime fallback) {
        if (expectedTimeStr == null || expectedTimeStr.isBlank()) {
            return fallback;
        }
        try {
            return LocalTime.parse(expectedTimeStr.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Giờ hẹn tái khám không hợp lệ (định dạng HH:mm).");
        }
    }

    private void validateDoctorAvailabilityForReExam(
            StaffProfile doctor,
            Branch branch,
            LocalDate date,
            LocalTime expectedTime,
            Long excludeAppointmentId) {
        if (doctor == null || date == null) {
            return;
        }
        String doctorName = doctor.getFullName() != null ? doctor.getFullName() : "Bác sĩ";
        String dateDisplay = date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        if (leaveRequestRepository != null) {
            List<LeaveRequest> leaves = leaveRequestRepository.findByStaffStaffIdOrderBySubmittedAtDesc(doctor.getStaffId());
            if (leaves != null) {
                for (LeaveRequest leave : leaves) {
                    if (leave.getStatus() != LeaveStatus.APPROVED) continue;
                    if (leave.getStartDate() == null || leave.getEndDate() == null) continue;
                    if (date.isBefore(leave.getStartDate()) || date.isAfter(leave.getEndDate())) continue;
                    WorkShift shift = leave.getShift();
                    if (shift == null) {
                        throw new IllegalArgumentException(doctorName + " đã đăng ký nghỉ phép ngày " + dateDisplay + ". Vui lòng chọn ngày hoặc bác sĩ khác!");
                    }
                    if (expectedTime != null && shift.getStartTime() != null && shift.getEndTime() != null
                            && !expectedTime.isBefore(shift.getStartTime()) && !expectedTime.isAfter(shift.getEndTime())) {
                        throw new IllegalArgumentException(doctorName + " nghỉ phép ca " + shift.getShiftName() + " ngày " + dateDisplay + ". Vui lòng chọn khung giờ khác!");
                    }
                }
            }
        }

        List<Appointment> sameDayAppointments = appointmentRepository.findByDoctor_StaffIdAndAppointmentDate(doctor.getStaffId(), date);
        if (sameDayAppointments != null && expectedTime != null) {
            for (Appointment existing : sameDayAppointments) {
                if (excludeAppointmentId != null && excludeAppointmentId.equals(existing.getAppointmentId())) continue;
                if (existing.getStatus() == AppointmentStatus.CANCELLED || existing.getStatus() == AppointmentStatus.NO_SHOW) continue;
                if (existing.getExpectedTime() != null) {
                    long diffMinutes = Math.abs(ChronoUnit.MINUTES.between(expectedTime, existing.getExpectedTime()));
                    if (diffMinutes < 30) {
                        throw new IllegalArgumentException(
                                doctorName + " đã có lịch hẹn lúc " + existing.getExpectedTime() + " ngày " + dateDisplay + ". Vui lòng chọn khung giờ cách ít nhất 30 phút!");
                    }
                }
            }
        }
    }

    private ReExaminationResponseDTO mapToDTO(Appointment appt) {
        Optional<CustomerCareTask> careTaskOpt = customerCareTaskRepository.findFirstByAppointment_AppointmentId(appt.getAppointmentId());
        return mapToDTO(appt, careTaskOpt.orElse(null));
    }

    private ReExaminationResponseDTO mapToDTO(Appointment appt, CustomerCareTask careTask) {
        PatientProfile p = appt.getPatientProfile();
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        long daysUntil = ChronoUnit.DAYS.between(today, appt.getAppointmentDate());

        String badgeText;
        String badgeClass;
        if (appt.getStatus() == AppointmentStatus.COMPLETED) {
            badgeText = "Đã hoàn thành";
            badgeClass = "bg-success text-white";
        } else if (appt.getStatus() == AppointmentStatus.CANCELLED) {
            badgeText = "Đã hủy";
            badgeClass = "bg-secondary text-white";
        } else if (daysUntil < 0) {
            badgeText = "Quá hạn " + Math.abs(daysUntil) + " ngày";
            badgeClass = "bg-danger text-white";
        } else if (daysUntil == 0) {
            badgeText = "Hôm nay";
            badgeClass = "bg-warning text-dark fw-bold";
        } else if (daysUntil == 1) {
            badgeText = "Ngày mai";
            badgeClass = "bg-primary text-white";
        } else {
            badgeText = "Còn " + daysUntil + " ngày";
            badgeClass = "bg-info text-white";
        }

        Integer age = null;
        if (p != null && p.getDob() != null) {
            age = Period.between(p.getDob(), today).getYears();
        }

        return ReExaminationResponseDTO.builder()
                .appointmentId(appt.getAppointmentId())
                .appointmentCode(appt.getAppointmentCode())
                .patientId(p != null ? p.getProfileId() : null)
                .patientToken(p != null ? new com.cvdcms.security.UrlIdCodec().encodePatient(p.getProfileId()) : null)
                .patientCode(p != null ? p.getPatientCode() : "---")
                .patientName(p != null ? p.getFullName() : "Chưa xác định")
                .phoneNumber(p != null ? p.getPhoneNumber() : "---")
                .gender(p != null ? p.getGender() : "---")
                .dob(p != null ? p.getDob() : null)
                .age(age)
                .branchId(appt.getBranch() != null ? appt.getBranch().getBranchId() : null)
                .branchName(appt.getBranch() != null ? appt.getBranch().getBranchName() : "---")
                .doctorId(appt.getDoctor() != null ? appt.getDoctor().getStaffId() : null)
                .doctorName(appt.getDoctor() != null ? appt.getDoctor().getFullName() : "BS. Chưa chỉ định")
                .serviceId(appt.getService() != null ? appt.getService().getServiceId() : null)
                .serviceName(appt.getService() != null ? appt.getService().getServiceName() : "Tái khám theo dõi chuyên khoa")
                .appointmentDate(appt.getAppointmentDate())
                .preferredSession(appt.getPreferredSession())
                .expectedTime(appt.getExpectedTime())
                .initialSymptoms(appt.getInitialSymptoms())
                .status(appt.getStatus())
                .createdAt(appt.getCreatedAt())
                .hasCareTask(careTask != null)
                .careTaskId(careTask != null ? careTask.getTaskId() : null)
                .careTaskStatus(careTask != null ? careTask.getStatus() : null)
                .careTaskNotes(careTask != null ? careTask.getNotes() : null)
                .daysUntil(daysUntil)
                .timelineBadgeText(badgeText)
                .timelineBadgeClass(badgeClass)
                .build();
    }
}
