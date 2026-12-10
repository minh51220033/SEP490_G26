package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO;
import com.cvdcms.event.CustomerCareDomainEvents.*;
import com.cvdcms.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerCareAutomationService {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final AtomicLong AUTO_CODE_SEQ = new AtomicLong(System.currentTimeMillis() % 100000000L);
    private static final List<String> OPEN_STATUS_NAMES = List.of(
            CustomerCareTaskStatus.PENDING.name(),
            CustomerCareTaskStatus.IN_PROGRESS.name(),
            CustomerCareTaskStatus.ESCALATED_TO_DOCTOR.name()
    );

    private final CrmTaskRepository taskRepository;
    private final VisitRepository visitRepository;
    private final VisitPrescriptionStore visitPrescriptionStore;
    private final AppointmentRepository appointmentRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffRepository;
    private final CustomerCareNotificationService notificationService;
    private final LeaveRequestRepository leaveRequestRepository;
    private final TreatmentPlanStore treatmentPlanStore;

    @Autowired(required = false)
    private TreatmentPlanRepository treatmentPlanRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void onVisitCompleted(VisitCompletedCareEvent event) {
        if (event == null || event.visitId() == null) return;
        try {
            createPostTreatmentTaskIfMissing(event.visitId());
        } catch (Exception ex) {
            log.error("[CSKH-AUTO] Lỗi tạo công việc sau điều trị cho visitId={}: {}", event.visitId(), ex.getMessage(), ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void onPrescriptionCreated(PrescriptionCreatedCareEvent event) {
        if (event == null || event.prescriptionId() == null) return;
        try {
            createMedicationReminderIfMissing(event.prescriptionId());
        } catch (Exception ex) {
            log.error("[CSKH-AUTO] Lỗi tạo công việc nhắc dùng thuốc cho prescriptionId={}: {}", event.prescriptionId(), ex.getMessage(), ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void onAppointmentUpserted(AppointmentUpsertedCareEvent event) {
        if (event == null || event.appointmentId() == null) return;
        try {
            createAppointmentReminderIfMissing(event.appointmentId());
        } catch (Exception ex) {
            log.error("[CSKH-AUTO] Lỗi tạo công việc nhắc lịch hẹn cho appointmentId={}: {}", event.appointmentId(), ex.getMessage(), ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void onAppointmentNoShow(AppointmentNoShowCareEvent event) {
        if (event == null || event.appointmentId() == null) return;
        try {
            createNoShowRecallIfMissing(event.appointmentId());
        } catch (Exception ex) {
            log.error("[CSKH-AUTO] Lỗi tạo công việc gọi lại NO_SHOW cho appointmentId={}: {}", event.appointmentId(), ex.getMessage(), ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void onClinicQueueDomainEvent(com.cvdcms.event.ClinicQueueDomainEvent event) {
        if (event == null || !"LEAVE_APPROVED".equals(event.status())) return;
        try {
            processDoctorLeaveForBranch(event.branchId(), event.doctorId());
        } catch (Exception ex) {
            log.error("[CSKH-AUTO] Lỗi xử lý sự kiện LEAVE_APPROVED (branchId={}, doctorId={}): {}",
                    event.branchId(), event.doctorId(), ex.getMessage(), ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public void onInstallmentPaymentRecorded(InstallmentPaymentRecordedCareEvent event) {
        if (event == null || event.planId() == null) return;
        try {
            reconcileInstallmentsForPlan(event.planId());
        } catch (Exception ex) {
            log.error("[CSKH-AUTO] Lỗi đồng bộ CSKH sau thanh toán trả góp cho planId={}: {}",
                    event.planId(), ex.getMessage(), ex);
        }
    }

    @Scheduled(fixedDelay = 300000, initialDelay = 60000)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void catchUpMissedTasks() {
        List<Branch> activeBranches = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        if (activeBranches == null || activeBranches.isEmpty()) {
            return;
        }
        int totalCreated = 0;
        for (Branch branch : activeBranches) {
            Long branchId = branch.getBranchId();
            if (branchId == null) continue;
            try {
                for (Appointment a : appointmentRepository.findByBranchWithDetails(branchId)) {
                    if (a.getStatus() == AppointmentStatus.CONFIRMED || a.getStatus() == AppointmentStatus.PENDING) {
                        if (createAppointmentReminderIfMissing(a.getAppointmentId())) totalCreated++;
                    } else if (a.getStatus() == AppointmentStatus.NO_SHOW) {
                        if (createNoShowRecallIfMissing(a.getAppointmentId())) totalCreated++;
                    } else if (a.getStatus() == AppointmentStatus.CHECKED_IN || a.getStatus() == AppointmentStatus.COMPLETED) {
                        closeStaleAppointmentReminders(a.getAppointmentId(),
                                "Tự động đóng nhắc lịch do lịch hẹn đã chuyển sang trạng thái " + a.getStatus().name() + ".");
                    }
                }
            } catch (Exception ex) {
                log.warn("[CSKH-SCHEDULER] Lỗi rà soát bù tại cơ sở #{}: {}", branchId, ex.getMessage());
            }
        }
        try {
            totalCreated += reconcileAllDoctorLeaves();
        } catch (Exception ex) {
            log.warn("[CSKH-SCHEDULER] Lỗi rà soát bác sĩ nghỉ phép: {}", ex.getMessage());
        }
        try {
            totalCreated += reconcileDueInstallments();
        } catch (Exception ex) {
            log.warn("[CSKH-SCHEDULER] Lỗi rà soát nhắc thanh toán trả góp: {}", ex.getMessage());
        }
        if (totalCreated > 0) {
            log.info("[CSKH-SCHEDULER] Đã rà soát và tạo bù {} công việc CSKH mới.", totalCreated);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean createPostTreatmentTaskIfMissing(Long visitId) {
        if (visitId != null) {
            visitRepository.lockById(visitId);
        }
        Visit v = visitRepository.findWithDetailsById(visitId).orElse(null);
        if (v == null
                || (v.getStatus() != VisitStatus.COMPLETED && v.getStatus() != VisitStatus.WAITING_PAYMENT)
                || v.getPatientProfile() == null || v.getBranch() == null) {
            return false;
        }
        if (existsByVisitAndCareType(v.getPatientProfile().getProfileId(), visitId, CustomerCareTaskType.POST_TREATMENT_FOLLOWUP)) {
            return false;
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalDate visitDate = v.getCheckInAt() != null ? v.getCheckInAt().toLocalDate() : today;
        LocalDate dueDate = visitDate.plusDays(1).isBefore(today) ? today : visitDate.plusDays(1);

        CrmTask t = new CrmTask();
        t.setTaskCode(generateUniqueTaskCode());
        t.setBranch(v.getBranch());
        t.setPatientProfile(v.getPatientProfile());
        t.setCareTaskType(CustomerCareTaskType.POST_TREATMENT_FOLLOWUP);
        t.getOrCreatePayload().setVisitId(v.getVisitId());
        t.setAssignedStaff(resolveDefaultBranchCareStaff(v.getBranch().getBranchId()));
        t.setDueDate(dueDate);
        t.setCareStatus(CustomerCareTaskStatus.PENDING);

        StringBuilder noteBuilder = new StringBuilder("Hỏi thăm sức khỏe bệnh nhân sau ca khám ")
                .append(v.getVisitCode() != null ? v.getVisitCode() : ("#" + v.getVisitId()));
        if (v.getInitialSymptoms() != null && !v.getInitialSymptoms().isBlank()) {
            noteBuilder.append(" (").append(v.getInitialSymptoms().trim()).append(")");
        }
        if (v.getNotes() != null && !v.getNotes().isBlank()) {
            noteBuilder.append(" — Ghi chú điều trị: ").append(v.getNotes().trim());
        }
        t.setNotes(noteBuilder.toString());

        CrmTask saved = taskRepository.save(t);
        log.info("[CSKH-AUTO] Tạo công việc POST_TREATMENT_FOLLOWUP {} từ ca khám {}", saved.getTaskCode(), v.getVisitCode());
        notificationService.notifyTaskCreated(saved, null, "Hệ thống tự động", true);
        return true;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean createMedicationReminderIfMissing(Long prescriptionId) {
        PrescriptionEntryVO pr = visitPrescriptionStore.findById(prescriptionId).orElse(null);
        if (pr == null || pr.getPatientProfile() == null || pr.getBranch() == null) {
            return false;
        }
        if (pr.getVisit() != null && pr.getVisit().getVisitId() != null) {
            visitRepository.lockById(pr.getVisit().getVisitId());
        }
        if (pr.getStatus() == PrescriptionStatus.CANCELLED) {
            return false;
        }
        if (pr.getVisit() != null && pr.getVisit().getStatus() == VisitStatus.CANCELLED) {
            return false;
        }
        if (existsByPrescriptionAndCareType(pr.getPatientProfile().getProfileId(), prescriptionId, CustomerCareTaskType.MEDICATION_REMINDER)) {
            return false;
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        CrmTask t = new CrmTask();
        t.setTaskCode(generateUniqueTaskCode());
        t.setBranch(pr.getBranch());
        t.setPatientProfile(pr.getPatientProfile());
        t.setCareTaskType(CustomerCareTaskType.MEDICATION_REMINDER);
        t.getOrCreatePayload().setPrescriptionId(pr.getPrescriptionId());
        if (pr.getVisit() != null) {
            t.getOrCreatePayload().setVisitId(pr.getVisit().getVisitId());
        }
        t.setAssignedStaff(resolveDefaultBranchCareStaff(pr.getBranch().getBranchId()));
        t.setDueDate(pr.getFollowupDate() != null ? pr.getFollowupDate() : today);
        t.setCareStatus(CustomerCareTaskStatus.PENDING);

        String note = "Nhắc bệnh nhân dùng thuốc theo đơn " + pr.getPrescriptionCode()
                + " — Chẩn đoán: " + (pr.getDiagnosisText() != null ? pr.getDiagnosisText() : "Theo chỉ định");
        if (pr.getAdviceNotes() != null && !pr.getAdviceNotes().isBlank()) {
            note += " — Lời dặn: " + pr.getAdviceNotes().trim();
        }
        t.setNotes(note);

        CrmTask saved = taskRepository.save(t);
        log.info("[CSKH-AUTO] Tạo công việc MEDICATION_REMINDER {} từ đơn thuốc {}", saved.getTaskCode(), pr.getPrescriptionCode());
        notificationService.notifyTaskCreated(saved, null, "Hệ thống tự động", true);
        return true;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean createAppointmentReminderIfMissing(Long appointmentId) {
        if (appointmentId != null) {
            appointmentRepository.lockById(appointmentId);
        }
        Appointment a = appointmentRepository.findById(appointmentId).orElse(null);
        if (a == null || a.getPatientProfile() == null || a.getBranch() == null || a.getStatus() == null) {
            return false;
        }
        if (a.getStatus() != AppointmentStatus.PENDING && a.getStatus() != AppointmentStatus.CONFIRMED) {
            return false;
        }
        closeOpenNoShowRecallForRebookedPatient(a);
        if (existsByAppointmentAndCareType(appointmentId, CustomerCareTaskType.APPOINTMENT_REMINDER)) {
            return false;
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalDate due = a.getAppointmentDate() != null ? a.getAppointmentDate().minusDays(1) : today;

        CrmTask t = new CrmTask();
        t.setTaskCode(generateUniqueTaskCode());
        t.setBranch(a.getBranch());
        t.setPatientProfile(a.getPatientProfile());
        t.setCareTaskType(CustomerCareTaskType.APPOINTMENT_REMINDER);
        t.setAppointment(a);
        t.setAssignedStaff(resolveDefaultBranchCareStaff(a.getBranch().getBranchId()));
        t.setDueDate(due);
        t.setCareStatus(CustomerCareTaskStatus.PENDING);
        t.setNotes("Nhắc lịch hẹn khám mã " + a.getAppointmentCode()
                + " ngày " + a.getAppointmentDate()
                + (a.getService() != null ? " (" + a.getService().getServiceName() + ")" : ""));

        CrmTask saved = taskRepository.save(t);
        log.info("[CSKH-AUTO] Tạo công việc APPOINTMENT_REMINDER {} từ lịch hẹn {}", saved.getTaskCode(), a.getAppointmentCode());
        notificationService.notifyTaskCreated(saved, null, "Hệ thống tự động", true);
        return true;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean createNoShowRecallIfMissing(Long appointmentId) {
        if (appointmentId != null) {
            appointmentRepository.lockById(appointmentId);
        }
        Appointment a = appointmentRepository.findById(appointmentId).orElse(null);
        if (a == null || a.getPatientProfile() == null || a.getBranch() == null
                || a.getStatus() != AppointmentStatus.NO_SHOW) {
            return false;
        }
        if (existsByAppointmentAndCareType(appointmentId, CustomerCareTaskType.NO_SHOW_RECALL)) {
            return false;
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        CrmTask t = new CrmTask();
        t.setTaskCode(generateUniqueTaskCode());
        t.setBranch(a.getBranch());
        t.setPatientProfile(a.getPatientProfile());
        t.setCareTaskType(CustomerCareTaskType.NO_SHOW_RECALL);
        t.setAppointment(a);
        t.setAssignedStaff(resolveDefaultBranchCareStaff(a.getBranch().getBranchId()));
        t.setDueDate(today);
        t.setCareStatus(CustomerCareTaskStatus.PENDING);
        t.setNotes("Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã " + a.getAppointmentCode());

        CrmTask saved = taskRepository.save(t);
        log.info("[CSKH-AUTO] Tạo công việc NO_SHOW_RECALL {} từ lịch hẹn {}", saved.getTaskCode(), a.getAppointmentCode());
        notificationService.notifyTaskCreated(saved, null, "Hệ thống tự động", true);
        return true;
    }

    public int closeStaleAppointmentReminders(Long appointmentId, String systemNote) {
        if (appointmentId == null) {
            return 0;
        }
        List<CrmTask> linked = taskRepository.findByAppointment_AppointmentIdAndTaskTypeIn(
                appointmentId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        int closed = 0;
        for (CrmTask task : linked) {
            if (task.getCareTaskType() == CustomerCareTaskType.APPOINTMENT_REMINDER
                    && task.getCareStatus() != CustomerCareTaskStatus.COMPLETED
                    && task.getCareStatus() != CustomerCareTaskStatus.CANCELLED) {
                task.setCareStatus(CustomerCareTaskStatus.COMPLETED);
                if (systemNote != null && !systemNote.isBlank()) {
                    String existing = task.getNotes();
                    task.setNotes(existing == null || existing.isBlank() ? systemNote : existing + " | " + systemNote);
                }
                taskRepository.save(task);
                closed++;
            }
        }
        return closed;
    }

    public int closeOpenNoShowRecallForRebookedPatient(Appointment newAppointment) {
        if (newAppointment == null || newAppointment.getPatientProfile() == null || newAppointment.getBranch() == null) {
            return 0;
        }
        Long profileId = newAppointment.getPatientProfile().getProfileId();
        Long branchId = newAppointment.getBranch().getBranchId();
        Long newApptId = newAppointment.getAppointmentId();
        if (profileId == null || branchId == null) {
            return 0;
        }
        List<CrmTask> patientTasks = taskRepository.findByPatientProfileIdAndTypesWithDetails(
                profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        int closed = 0;
        String syncNote = "Tự động hoàn tất do bệnh nhân đã đặt lại lịch mới mã "
                + (newAppointment.getAppointmentCode() != null ? newAppointment.getAppointmentCode() : ("#" + newApptId))
                + (newAppointment.getAppointmentDate() != null ? " ngày " + newAppointment.getAppointmentDate() : "")
                + ".";
        for (CrmTask task : patientTasks) {
            if (task.getCareTaskType() == CustomerCareTaskType.NO_SHOW_RECALL
                    && task.getBranch() != null && branchId.equals(task.getBranch().getBranchId())
                    && (task.getAppointment() == null || !newApptId.equals(task.getAppointment().getAppointmentId()))
                    && task.getCareStatus() != CustomerCareTaskStatus.COMPLETED
                    && task.getCareStatus() != CustomerCareTaskStatus.CANCELLED) {
                task.setCareStatus(CustomerCareTaskStatus.COMPLETED);
                String existing = task.getNotes();
                task.setNotes(existing == null || existing.isBlank() ? syncNote : existing + " | " + syncNote);
                taskRepository.save(task);
                closed++;
            }
        }
        return closed;
    }

    // =========================================================================
    // FT01 — BÁC SĨ NGHỈ PHÉP (TẠO TASK & ĐỐI SOÁT THU HỒI)
    // =========================================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int processDoctorLeaveForBranch(Long branchId, Long doctorId) {
        if (leaveRequestRepository == null || branchId == null || doctorId == null) {
            return 0;
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        List<LeaveRequest> leaves = leaveRequestRepository.findByStaffStaffIdOrderBySubmittedAtDesc(doctorId);
        int created = 0;
        for (LeaveRequest leave : leaves) {
            if (leave.getStatus() != LeaveStatus.APPROVED) continue;
            if (leave.getBranch() == null || !branchId.equals(leave.getBranch().getBranchId())) continue;
            if (leave.getEndDate() == null || leave.getEndDate().isBefore(today)) continue;
            created += createDoctorLeaveTasksIfMissing(leave);
        }
        return created;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int reconcileAllDoctorLeaves() {
        if (leaveRequestRepository == null) return 0;
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        int created = 0;
        List<LeaveRequest> approvedLeaves = leaveRequestRepository.filterAdmin(
                null, LeaveStatus.APPROVED, null, null, null, null);
        if (approvedLeaves != null) {
            for (LeaveRequest leave : approvedLeaves) {
                if (leave.getEndDate() != null && !leave.getEndDate().isBefore(today)) {
                    created += createDoctorLeaveTasksIfMissing(leave);
                }
            }
        }
        reconcileStaleDoctorLeaveTasks();
        return created;
    }

    public int createDoctorLeaveTasksIfMissing(LeaveRequest leave) {
        if (leave == null || leave.getStatus() != LeaveStatus.APPROVED
                || leave.getStaff() == null || leave.getBranch() == null
                || leave.getStartDate() == null || leave.getEndDate() == null) {
            return 0;
        }
        Long branchId = leave.getBranch().getBranchId();
        List<Appointment> branchAppts = appointmentRepository.findByBranchWithDetails(branchId);
        if (branchAppts == null || branchAppts.isEmpty()) return 0;

        LocalDate today = LocalDate.now(CLINIC_ZONE);
        int created = 0;
        for (Appointment appt : branchAppts) {
            if (!isAppointmentAffectedByLeave(appt, leave)) continue;
            if (appt.getAppointmentId() != null) {
                appointmentRepository.lockById(appt.getAppointmentId());
            }
            if (existsByLeaveAndAppointment(leave.getLeaveId(), appt.getAppointmentId())) {
                continue;
            }
            CrmTask task = new CrmTask();
            task.setTaskCode(generateUniqueTaskCode());
            task.setBranch(leave.getBranch());
            task.setPatientProfile(appt.getPatientProfile());
            task.setCareTaskType(CustomerCareTaskType.DOCTOR_LEAVE_RESCHEDULE);
            task.setAppointment(appt);
            task.getOrCreatePayload().setLeaveRequestId(leave.getLeaveId());
            task.setAssignedStaff(resolveDefaultBranchCareStaff(branchId));
            task.setDueDate(today);
            task.setCareStatus(CustomerCareTaskStatus.PENDING);
            String doctorName = leave.getStaff().getFullName() != null ? leave.getStaff().getFullName() : "Bác sĩ";
            String shiftInfo = leave.getShiftCode() != null && leave.getShiftCode().getDefaultName() != null
                    ? " (ca " + leave.getShiftCode().getDefaultName() + ")" : " (cả ngày)";
            task.setNotes("Bác sĩ " + doctorName + " nghỉ phép từ " + leave.getStartDate()
                    + " đến " + leave.getEndDate() + shiftInfo
                    + " — Cần liên hệ đổi/hủy lịch khám mã " + appt.getAppointmentCode()
                    + " ngày " + appt.getAppointmentDate()
                    + (appt.getExpectedTime() != null ? " lúc " + appt.getExpectedTime() : "") + ".");

            CrmTask saved = taskRepository.save(task);
            taskRepository.flush();
            log.info("[CSKH-FT01] Tạo task DOCTOR_LEAVE_RESCHEDULE {} cho leaveId={}, appt={}",
                    saved.getTaskCode(), leave.getLeaveId(), appt.getAppointmentCode());
            notificationService.notifyTaskCreated(saved, null, "Hệ thống (BS nghỉ)", true);
            created++;
        }
        return created;
    }

    public boolean isAppointmentAffectedByLeave(Appointment appt, LeaveRequest leave) {
        if (appt == null || leave == null || appt.getPatientProfile() == null
                || appt.getBranch() == null || appt.getDoctor() == null) {
            return false;
        }
        if (appt.getStatus() != AppointmentStatus.PENDING && appt.getStatus() != AppointmentStatus.CONFIRMED) {
            return false;
        }
        if (!appt.getBranch().getBranchId().equals(leave.getBranch().getBranchId())) {
            return false;
        }
        if (!appt.getDoctor().getStaffId().equals(leave.getStaff().getStaffId())) {
            return false;
        }
        LocalDate apptDate = appt.getAppointmentDate();
        if (apptDate == null || apptDate.isBefore(leave.getStartDate()) || apptDate.isAfter(leave.getEndDate())) {
            return false;
        }
        com.cvdcms.entity.enums.ShiftCode shiftCode = leave.getShiftCode();
        if (shiftCode == null || shiftCode.getDefaultStartTime() == null || shiftCode.getDefaultEndTime() == null) {
            return true;
        }
        java.time.LocalTime shiftStart = shiftCode.getDefaultStartTime();
        java.time.LocalTime shiftEnd = shiftCode.getDefaultEndTime();
        if (appt.getExpectedTime() != null) {
            java.time.LocalTime apptStart = appt.getExpectedTime();
            java.time.LocalTime apptEnd = appt.getExpectedEndTime() != null
                    ? appt.getExpectedEndTime()
                    : apptStart.plusMinutes(appt.getDurationMinutes() != null ? appt.getDurationMinutes() : 30);
            return apptStart.isBefore(shiftEnd) && apptEnd.isAfter(shiftStart);
        }
        PreferredSession session = appt.getPreferredSession();
        if (session == null || session == PreferredSession.ANY) {
            return true;
        }
        java.time.LocalTime noon = java.time.LocalTime.of(12, 0);
        java.time.LocalTime evening = java.time.LocalTime.of(17, 30);
        return switch (session) {
            case MORNING -> shiftStart.isBefore(noon);
            case AFTERNOON -> shiftStart.isBefore(evening) && shiftEnd.isAfter(noon);
            case EVENING -> shiftEnd.isAfter(evening);
            case ANY -> true;
        };
    }

    private void reconcileStaleDoctorLeaveTasks() {
        List<CrmTask> openTasks = taskRepository.findByTaskTypeInAndStatusIn(
                CrmTaskRepository.CUSTOMER_CARE_TYPES, OPEN_STATUS_NAMES);
        if (openTasks == null) return;
        for (CrmTask task : openTasks) {
            if (task.getCareTaskType() != CustomerCareTaskType.DOCTOR_LEAVE_RESCHEDULE) continue;
            if (task.getLeaveRequestId() == null || task.getAppointment() == null) continue;
            LeaveRequest leave = leaveRequestRepository.findByIdWithDetails(task.getLeaveRequestId()).orElse(null);
            Appointment appt = appointmentRepository.findById(task.getAppointment().getAppointmentId()).orElse(null);
            boolean stillAffected = leave != null
                    && leave.getStatus() == LeaveStatus.APPROVED
                    && appt != null
                    && isAppointmentAffectedByLeave(appt, leave);
            if (!stillAffected) {
                task.setCareStatus(CustomerCareTaskStatus.CANCELLED);
                String reason = (leave == null || leave.getStatus() != LeaveStatus.APPROVED)
                        ? "[Hệ thống] Đơn nghỉ phép của bác sĩ không còn hiệu lực — giữ nguyên lịch sử tương tác."
                        : "[Hệ thống] Lịch hẹn đã được đổi/hủy hoặc không còn nằm trong phạm vi ca nghỉ.";
                task.setNotes(task.getNotes() != null && !task.getNotes().isBlank()
                        ? task.getNotes() + "\n" + reason : reason);
                taskRepository.save(task);
            }
        }
    }

    // =========================================================================
    // FT02 — NHẮC THANH TOÁN THEO TỪNG ĐỢT (T-3, T-0, OVERDUE)
    // =========================================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int reconcileDueInstallments() {
        if (treatmentPlanStore == null) return 0;
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalDate cutoff = today.plusDays(3);
        int affected = 0;

        List<com.cvdcms.entity.vo.TreatmentPlanInstallmentVO> dueInstallments = treatmentPlanStore.findDueInstallmentsForCareReminder(cutoff);
        if (dueInstallments != null) {
            for (com.cvdcms.entity.vo.TreatmentPlanInstallmentVO inst : dueInstallments) {
                if (syncSingleInstallmentTask(inst, today)) {
                    affected++;
                }
            }
        }
        closePaidOrCancelledInstallmentTasks(today);
        return affected;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reconcileInstallmentsForPlan(Long planId) {
        if (treatmentPlanStore == null || planId == null) return;
        if (treatmentPlanRepository != null) {
            treatmentPlanRepository.findByIdForUpdate(planId);
        }
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        List<com.cvdcms.entity.vo.TreatmentPlanInstallmentVO> list = treatmentPlanStore.findInstallmentsByPlanId(planId);
        if (list == null) return;
        for (com.cvdcms.entity.vo.TreatmentPlanInstallmentVO inst : list) {
            syncSingleInstallmentTask(inst, today);
        }
    }

    private boolean syncSingleInstallmentTask(com.cvdcms.entity.vo.TreatmentPlanInstallmentVO inst, LocalDate today) {
        if (inst == null || inst.getInstallmentId() == null || inst.getPlan() == null) return false;
        TreatmentPlan plan = inst.getPlan();
        if (plan.getPatientProfile() == null || plan.getBranch() == null) return false;
        if (treatmentPlanRepository != null && plan.getPlanId() != null) {
            treatmentPlanRepository.findByIdForUpdate(plan.getPlanId());
        }

        java.math.BigDecimal expected = inst.getExpectedAmount() != null ? inst.getExpectedAmount() : java.math.BigDecimal.ZERO;
        java.math.BigDecimal paid = inst.getPaidAmount() != null ? inst.getPaidAmount() : java.math.BigDecimal.ZERO;
        java.math.BigDecimal missing = expected.subtract(paid);
        boolean isPaidOrCancelled = plan.getStatus() == TreatmentPlanStatus.CANCELLED
                || inst.getStatus() == TreatmentPlanInstallmentStatus.PAID
                || missing.compareTo(java.math.BigDecimal.ZERO) <= 0;

        Optional<CrmTask> existingOpt = findFirstByInstallmentId(
                plan.getPatientProfile().getProfileId(), inst.getInstallmentId());

        if (isPaidOrCancelled) {
            if (existingOpt.isPresent()) {
                CrmTask existing = existingOpt.get();
                if (existing.getCareStatus() != CustomerCareTaskStatus.COMPLETED
                        && existing.getCareStatus() != CustomerCareTaskStatus.CANCELLED) {
                    existing.setCareStatus(plan.getStatus() == TreatmentPlanStatus.CANCELLED
                            ? CustomerCareTaskStatus.CANCELLED
                            : CustomerCareTaskStatus.COMPLETED);
                    String sysMsg = plan.getStatus() == TreatmentPlanStatus.CANCELLED
                            ? "[Hệ thống] Kế hoạch điều trị đã hủy."
                            : "[Hệ thống] Đợt thanh toán đã được Kế toán thu đủ.";
                    existing.setNotes(existing.getNotes() != null && !existing.getNotes().isBlank()
                            ? existing.getNotes() + "\n" + sysMsg : sysMsg);
                    taskRepository.save(existing);
                    taskRepository.flush();
                    notificationService.notifyTaskUpdated(existing, null, "Hệ thống (Thanh toán)");
                    return true;
                }
            }
            return false;
        }

        if (inst.getExpectedDate() == null || inst.getExpectedDate().isAfter(today.plusDays(3))) {
            return false;
        }

        String stage = resolveInstallmentReminderStage(inst.getExpectedDate(), today);
        String formattedMissing = String.format("%,.0f", missing);
        String summaryMsg = "Nhắc thanh toán đợt " + inst.getInstallmentOrder()
                + " (" + inst.getPhaseName() + ") - KHDT " + plan.getPlanCode()
                + " | Hạn: " + inst.getExpectedDate()
                + " | Còn thiếu đợt này: " + formattedMissing + " đ.";

        if (existingOpt.isPresent()) {
            CrmTask existing = existingOpt.get();
            if (existing.getCareStatus() == CustomerCareTaskStatus.COMPLETED
                    || existing.getCareStatus() == CustomerCareTaskStatus.CANCELLED) {
                return false;
            }
            if (stage.equals(existing.getReminderStage())) {
                if (!Objects.equals(summaryMsg, existing.getNotes())) {
                    existing.setNotes(summaryMsg);
                    taskRepository.save(existing);
                    taskRepository.flush();
                }
                return false;
            }
            existing.getOrCreatePayload().setReminderStage(stage);
            existing.getOrCreatePayload().setLastRemindedAt(LocalDateTime.now(CLINIC_ZONE));
            existing.setDueDate(inst.getExpectedDate());
            existing.setNotes(summaryMsg);
            CrmTask updated = taskRepository.save(existing);
            taskRepository.flush();
            notificationService.notifyInstallmentStageUpdated(updated, stage, summaryMsg);
            return true;
        }

        CrmTask t = new CrmTask();
        t.setTaskCode(generateUniqueTaskCode());
        t.setBranch(plan.getBranch());
        t.setPatientProfile(plan.getPatientProfile());
        t.setCareTaskType(CustomerCareTaskType.PAYMENT_REMINDER);
        t.getOrCreatePayload().setInstallmentId(inst.getInstallmentId());
        t.getOrCreatePayload().setReminderStage(stage);
        t.getOrCreatePayload().setLastRemindedAt(LocalDateTime.now(CLINIC_ZONE));
        t.setAssignedStaff(resolveDefaultBranchCareStaff(plan.getBranch().getBranchId()));
        t.setDueDate(inst.getExpectedDate());
        t.setCareStatus(CustomerCareTaskStatus.PENDING);
        t.setNotes(summaryMsg);

        CrmTask saved = taskRepository.save(t);
        taskRepository.flush();
        log.info("[CSKH-FT02] Tạo task PAYMENT_REMINDER {} ({}) cho installmentId={}",
                saved.getTaskCode(), stage, inst.getInstallmentId());
        notificationService.notifyTaskCreated(saved, null, "Hệ thống (Nhắc thanh toán)", true);
        return true;
    }

    private void closePaidOrCancelledInstallmentTasks(LocalDate today) {
        List<CrmTask> openTasks = taskRepository.findByTaskTypeInAndStatusIn(
                CrmTaskRepository.CUSTOMER_CARE_TYPES, OPEN_STATUS_NAMES);
        if (openTasks == null) return;
        for (CrmTask task : openTasks) {
            if (task.getCareTaskType() != CustomerCareTaskType.PAYMENT_REMINDER) continue;
            if (task.getInstallmentId() == null) continue;
            treatmentPlanStore.findInstallmentById(task.getInstallmentId())
                    .ifPresent(inst -> syncSingleInstallmentTask(inst, today));
        }
    }

    public static String resolveInstallmentReminderStage(LocalDate expectedDate, LocalDate today) {
        if (today.isAfter(expectedDate)) {
            return "OVERDUE";
        }
        if (today.isEqual(expectedDate)) {
            return "T_ZERO";
        }
        return "T_MINUS_3";
    }

    // ---- Payload-aware lookup helpers ----

    private boolean existsByVisitAndCareType(Long profileId, Long visitId, CustomerCareTaskType careType) {
        List<CrmTask> list = profileId != null
                ? taskRepository.findByPatientProfileIdAndTypesWithDetails(profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES)
                : taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES);
        return list != null && list.stream().anyMatch(t ->
                Objects.equals(t.getVisitId(), visitId) && t.getCareTaskType() == careType);
    }

    private boolean existsByPrescriptionAndCareType(Long profileId, Long prescriptionId, CustomerCareTaskType careType) {
        List<CrmTask> list = profileId != null
                ? taskRepository.findByPatientProfileIdAndTypesWithDetails(profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES)
                : taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES);
        return list != null && list.stream().anyMatch(t ->
                Objects.equals(t.getPrescriptionId(), prescriptionId) && t.getCareTaskType() == careType);
    }

    private boolean existsByAppointmentAndCareType(Long appointmentId, CustomerCareTaskType careType) {
        List<CrmTask> list = taskRepository.findByAppointment_AppointmentIdAndTaskTypeIn(
                appointmentId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        return list != null && list.stream().anyMatch(t -> t.getCareTaskType() == careType);
    }

    private boolean existsByLeaveAndAppointment(Long leaveRequestId, Long appointmentId) {
        List<CrmTask> list = taskRepository.findByAppointment_AppointmentIdAndTaskTypeIn(
                appointmentId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        return list != null && list.stream().anyMatch(t ->
                t.getCareTaskType() == CustomerCareTaskType.DOCTOR_LEAVE_RESCHEDULE
                        && Objects.equals(t.getLeaveRequestId(), leaveRequestId));
    }

    private Optional<CrmTask> findFirstByInstallmentId(Long profileId, Long installmentId) {
        List<CrmTask> list = profileId != null
                ? taskRepository.findByPatientProfileIdAndTypesWithDetails(profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES)
                : taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES);
        if (list == null) return Optional.empty();
        return list.stream()
                .filter(t -> t.getCareTaskType() == CustomerCareTaskType.PAYMENT_REMINDER
                        && Objects.equals(t.getInstallmentId(), installmentId))
                .findFirst();
    }

    private StaffProfile resolveDefaultBranchCareStaff(Long branchId) {
        if (branchId != null) {
            List<Long> staffIds = taskRepository.findActiveStaffIdsByBranch(branchId);
            if (staffIds != null && !staffIds.isEmpty()) {
                for (Long id : staffIds) {
                    Optional<StaffProfile> sp = staffRepository.findById(id);
                    if (sp.isPresent() && !isDoctorStaff(sp.get())) {
                        return sp.get();
                    }
                }
                Optional<StaffProfile> firstAtBranch = staffRepository.findById(staffIds.get(0));
                if (firstAtBranch.isPresent()) {
                    return firstAtBranch.get();
                }
            }
        }
        return staffRepository.findByStatus(StaffStatus.ACTIVE).stream().findFirst().orElse(null);
    }

    private boolean isDoctorStaff(StaffProfile s) {
        String pos = (s.getPositionTitle() != null ? s.getPositionTitle() : "").toLowerCase(Locale.ROOT);
        String dept = (s.getDepartment() != null ? s.getDepartment() : "").toLowerCase(Locale.ROOT);
        String code = (s.getStaffCode() != null ? s.getStaffCode() : "").toLowerCase(Locale.ROOT);
        return pos.contains("bác sĩ") || pos.contains("doctor") || pos.contains("bs")
                || dept.contains("lâm sàng") || dept.contains("bác sĩ") || dept.contains("điều trị")
                || code.startsWith("bs");
    }

    private String generateUniqueTaskCode() {
        String code;
        do {
            long seq = AUTO_CODE_SEQ.incrementAndGet();
            code = "TASK" + seq;
            if (code.length() > 20) {
                code = code.substring(0, 20);
            }
        } while (taskRepository.existsByTaskCode(code));
        return code;
    }
}
