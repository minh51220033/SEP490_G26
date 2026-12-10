package com.cvdcms.postrefactor;

import com.cvdcms.DTO.*;
import com.cvdcms.config.ChatStompChannelInterceptor;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.TreatmentPlanInstallmentVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Agent 2 (CSKH) Post-Refactor Real-MySQL 8.0 Integration Test Suite (CSKH-01 .. CSKH-11).
 *
 * Targets ONLY isolated container `127.0.0.1:3307/cv_dcms_post_refactor_test` via profile `postrefactor-mysql`.
 * Preserves base seeded records (IDs 1..16) and cleans up all test-created entities after each test.
 */
@SpringBootTest
@ActiveProfiles("postrefactor-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PostRefactorCustomerCareMySqlIT {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    // Seeded fixture IDs from src/test/resources/sql/post_refactor_test_seed.sql
    private static final Long BRANCH_1_ID = 1L;
    private static final Long BRANCH_2_ID = 2L;
    private static final Long SYS_ADMIN_USER_ID = 1L;
    private static final Long BRANCH1_ADMIN_USER_ID = 2L;
    private static final Long ACCOUNTANT_B1_USER_ID = 6L;
    private static final Long DOCTOR_B1_USER_ID = 7L;
    private static final Long RECEP_B1_A_USER_ID = 9L;
    private static final Long RECEP_B2_USER_ID = 11L;
    private static final Long UNASSIGNED_STAFF_USER_ID = 12L;

    private static final Long DOCTOR_B1_STAFF_ID = 6L;
    private static final Long RECEP_B1_A_STAFF_ID = 8L;
    private static final Long PATIENT_1_ID = 1L;
    private static final Long SERVICE_KHAM_ID = 1L;
    private static final Long MED_PARA_ID = 1L;
    private static final Long SEEDED_FAILED_TASK_ID = 2L;
    private static final Long SEEDED_B2_TASK_ID = 4L;

    @Autowired private WebApplicationContext wac;
    @Autowired private CustomerCareService customerCareService;
    @MockitoSpyBean private CustomerCareAutomationService automationService;
    @Autowired private DiagnosisService diagnosisService;
    @Autowired private PrescriptionService prescriptionService;
    @Autowired private TreatmentPlanService treatmentPlanService;
    @Autowired private TreatmentPlanStore treatmentPlanStore;
    @Autowired private LeaveRequestService leaveRequestService;
    @Autowired private ChatStompChannelInterceptor stompChannelInterceptor;

    @Autowired private BranchRepository branchRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private StaffProfileRepository staffRepository;
    @Autowired private PatientProfileRepository patientRepository;
    @Autowired private ServiceRepository serviceRepository;
    @Autowired private VisitRepository visitRepository;
    @Autowired private ExaminationDiagnosisRepository diagnosisRepository;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private LeaveRequestRepository leaveRequestRepository;
    @Autowired private StaffShiftRepository staffShiftRepository;
    @Autowired private TreatmentPlanRepository treatmentPlanRepository;
    @Autowired private CrmTaskRepository taskRepository;
    @Autowired private FinancialTransactionRepository financialTransactionRepository;
    @Autowired private SystemAuditLogRepository auditLogRepository;
    @Autowired private SystemNotificationRepository notificationRepository;

    private MockMvc mockMvc;

    // Per-test cleanup trackers (never touch base seeded IDs)
    private final List<Long> createdTaskIds = new ArrayList<>();
    private final List<Long> createdVisitIds = new ArrayList<>();
    private final List<Long> createdDiagnosisIds = new ArrayList<>();
    private final List<Long> createdAppointmentIds = new ArrayList<>();
    private final List<Long> createdLeaveIds = new ArrayList<>();
    private final List<Long> createdShiftIds = new ArrayList<>();
    private final List<Long> createdPlanIds = new ArrayList<>();
    private final List<Long> createdFinTxIds = new ArrayList<>();
    private final List<Long> createdAuditLogIds = new ArrayList<>();
    private long maxTaskIdBefore;
    private long maxFinTxIdBefore;
    private long maxAuditIdBefore;
    private long maxNotifIdBefore;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(springSecurity())
                .build();
        createdTaskIds.clear();
        createdVisitIds.clear();
        createdDiagnosisIds.clear();
        createdAppointmentIds.clear();
        createdLeaveIds.clear();
        createdShiftIds.clear();
        createdPlanIds.clear();
        createdFinTxIds.clear();
        createdAuditLogIds.clear();

        maxTaskIdBefore = taskRepository.findAll().stream()
                .mapToLong(t -> t.getTaskId() != null ? t.getTaskId() : 0L).max().orElse(0L);
        maxFinTxIdBefore = financialTransactionRepository.findAll().stream()
                .mapToLong(t -> t.getTxId() != null ? t.getTxId() : 0L).max().orElse(0L);
        maxAuditIdBefore = auditLogRepository.findAll().stream()
                .mapToLong(a -> a.getLogId() != null ? a.getLogId() : 0L).max().orElse(0L);
        maxNotifIdBefore = notificationRepository.findAll().stream()
                .mapToLong(n -> n.getNotificationId() != null ? n.getNotificationId() : 0L).max().orElse(0L);
    }

    @AfterEach
    void tearDown() {
        Mockito.reset(automationService);

        // Delete any tasks created during the test (both explicit and auto-generated)
        Set<Long> taskIdsToDelete = new LinkedHashSet<>(createdTaskIds);
        for (CrmTask t : taskRepository.findAll()) {
            if (t.getTaskId() != null && t.getTaskId() > maxTaskIdBefore) {
                taskIdsToDelete.add(t.getTaskId());
            }
        }
        for (Long id : taskIdsToDelete) {
            safeDelete(() -> taskRepository.deleteById(id));
        }

        // Delete any notifications generated during the test
        for (SystemNotification n : notificationRepository.findAll()) {
            if (n.getNotificationId() != null && n.getNotificationId() > maxNotifIdBefore) {
                safeDelete(() -> notificationRepository.deleteById(n.getNotificationId()));
            }
        }

        // Delete any audit logs generated during the test
        Set<Long> auditIdsToDelete = new LinkedHashSet<>(createdAuditLogIds);
        for (SystemAuditLog a : auditLogRepository.findAll()) {
            if (a.getLogId() != null && a.getLogId() > maxAuditIdBefore) {
                auditIdsToDelete.add(a.getLogId());
            }
        }
        for (Long id : auditIdsToDelete) {
            safeDelete(() -> auditLogRepository.deleteById(id));
        }

        // Delete financial transactions created during the test
        Set<Long> finTxIdsToDelete = new LinkedHashSet<>(createdFinTxIds);
        for (FinancialTransaction tx : financialTransactionRepository.findAll()) {
            if (tx.getTxId() != null && tx.getTxId() > maxFinTxIdBefore) {
                finTxIdsToDelete.add(tx.getTxId());
            }
        }
        for (Long id : finTxIdsToDelete) {
            safeDelete(() -> financialTransactionRepository.deleteById(id));
        }

        for (Long id : createdDiagnosisIds) {
            safeDelete(() -> diagnosisRepository.deleteById(id));
        }
        for (Long id : createdPlanIds) {
            safeDelete(() -> treatmentPlanRepository.deleteById(id));
        }
        for (Long id : createdVisitIds) {
            safeDelete(() -> visitRepository.deleteById(id));
        }
        for (Long id : createdAppointmentIds) {
            safeDelete(() -> appointmentRepository.deleteById(id));
        }
        for (Long id : createdLeaveIds) {
            safeDelete(() -> leaveRequestRepository.deleteById(id));
        }
        for (Long id : createdShiftIds) {
            safeDelete(() -> staffShiftRepository.deleteById(id));
        }
    }

    // =========================================================================
    // CSKH-01: Post-Visit Care Opt-Out vs Opt-In & Idempotency on Real MySQL
    // =========================================================================

    @Test
    void cskh01_postVisitCare_optOutCreatesZero_optInCreatesSingleNonDuplicateOnMySql() {
        Visit visitOptOut = createExamReadyVisit("VIS-CSKH01-OUT-" + shortUid());
        Visit completedOut = diagnosisService.completeClinicalExamination(
                visitOptOut.getVisitId(), "Khám ổn định không cần CSKH", false);
        assertEquals(VisitStatus.COMPLETED, completedOut.getStatus());

        // Scheduler & manual auto-generate must NOT create POST_TREATMENT_FOLLOWUP for opt-out visit
        automationService.catchUpMissedTasks();
        customerCareService.autoGenerateTasks(BRANCH_1_ID, SYS_ADMIN_USER_ID);
        assertEquals(0, countTasksByVisit(visitOptOut.getVisitId(), CustomerCareTaskType.POST_TREATMENT_FOLLOWUP),
                "Opt-out visit must never generate POST_TREATMENT_FOLLOWUP task");

        // Opt-in visit -> AFTER_COMMIT creates exactly 1 POST_TREATMENT_FOLLOWUP persisted in MySQL
        Visit visitOptIn = createExamReadyVisit("VIS-CSKH01-IN-" + shortUid());
        Visit completedIn = diagnosisService.completeClinicalExamination(
                visitOptIn.getVisitId(), "Cần gọi hỏi thăm sau điều trị", true);
        assertEquals(VisitStatus.COMPLETED, completedIn.getStatus());

        List<CrmTask> optInTasks = findTasksByVisit(visitOptIn.getVisitId(), CustomerCareTaskType.POST_TREATMENT_FOLLOWUP);
        assertEquals(1, optInTasks.size(), "Opt-in visit must create exactly 1 POST_TREATMENT_FOLLOWUP task");
        CrmTask created = optInTasks.get(0);
        assertEquals(CrmTaskType.POST_VISIT_CARE, created.getTaskType());
        assertEquals(CustomerCareTaskStatus.PENDING, created.getCareStatus());
        assertEquals(visitOptIn.getVisitId(), created.getVisitId());
        assertNotNull(created.getDueDate());
        assertFalse(created.getDueDate().isBefore(LocalDate.now(CLINIC_ZONE)));

        // Re-running automation is strictly idempotent
        assertFalse(automationService.createPostTreatmentTaskIfMissing(visitOptIn.getVisitId()));
        assertEquals(1, countTasksByVisit(visitOptIn.getVisitId(), CustomerCareTaskType.POST_TREATMENT_FOLLOWUP));
    }

    // =========================================================================
    // CSKH-02: Post-Prescription Care Opt-In / Opt-Out + Delete + Cancel Bug Probe
    // =========================================================================

    @Test
    void cskh02_postPrescriptionCare_optInOptOut_andDeleteRemovesLinkedTask() {
        Visit visit = createExamReadyVisit("VIS-CSKH02-" + shortUid());

        // 1. Opt-out prescription -> 0 MEDICATION_REMINDER tasks
        PrescriptionRequestDTO reqOut = buildPrescriptionRequest(visit.getVisitId(), false, "PR-OUT-" + shortUid());
        PrescriptionResponseDTO prOut = prescriptionService.createPrescription(reqOut);
        assertNotNull(prOut.getPrescriptionId());
        automationService.catchUpMissedTasks();
        customerCareService.autoGenerateTasks(BRANCH_1_ID, SYS_ADMIN_USER_ID);
        assertEquals(0, countTasksByPrescription(prOut.getPrescriptionId(), CustomerCareTaskType.MEDICATION_REMINDER),
                "Opt-out prescription must not create MEDICATION_REMINDER task");

        // 2. Opt-in prescription -> exactly 1 MEDICATION_REMINDER task persisted in MySQL
        PrescriptionRequestDTO reqIn = buildPrescriptionRequest(visit.getVisitId(), true, "PR-IN-" + shortUid());
        PrescriptionResponseDTO prIn = prescriptionService.createPrescription(reqIn);
        assertNotNull(prIn.getPrescriptionId());

        List<CrmTask> medTasks = findTasksByPrescription(prIn.getPrescriptionId(), CustomerCareTaskType.MEDICATION_REMINDER);
        assertEquals(1, medTasks.size(), "Opt-in prescription must create exactly 1 MEDICATION_REMINDER task");
        assertEquals(CrmTaskType.RECALL_REMINDER, medTasks.get(0).getTaskType());
        assertEquals(CustomerCareTaskStatus.PENDING, medTasks.get(0).getCareStatus());

        // Updating prescription with requirePostPrescriptionCare=true must remain idempotent
        prescriptionService.updatePrescription(prIn.getPrescriptionId(), reqIn);
        assertEquals(1, countTasksByPrescription(prIn.getPrescriptionId(), CustomerCareTaskType.MEDICATION_REMINDER),
                "Updating opt-in prescription must not duplicate MEDICATION_REMINDER task");

        // 3. Deleting prescription removes its linked CSKH task
        prescriptionService.deletePrescription(prIn.getPrescriptionId());
        assertEquals(0, countTasksByPrescription(prIn.getPrescriptionId(), CustomerCareTaskType.MEDICATION_REMINDER),
                "Deleting prescription must clean up linked MEDICATION_REMINDER task");
    }

    @Test
    void cskh02b_bug06_cancelPrescription_shouldCloseOpenMedicationReminderTask() {
        Visit visit = createExamReadyVisit("VIS-CSKH02B-" + shortUid());
        PrescriptionRequestDTO req = buildPrescriptionRequest(visit.getVisitId(), true, "PR-CANCEL-" + shortUid());
        PrescriptionResponseDTO pr = prescriptionService.createPrescription(req);
        List<CrmTask> beforeCancel = findTasksByPrescription(pr.getPrescriptionId(), CustomerCareTaskType.MEDICATION_REMINDER);
        assertEquals(1, beforeCancel.size());
        Long taskId = beforeCancel.get(0).getTaskId();

        // Cancel prescription -> expected business behavior: open MEDICATION_REMINDER task must be auto-cancelled/closed
        prescriptionService.cancelPrescription(pr.getPrescriptionId(), "Đổi phác đồ thuốc khác");

        CrmTask afterCancel = taskRepository.findById(taskId).orElseThrow();
        assertTrue(afterCancel.getCareStatus() == CustomerCareTaskStatus.CANCELLED
                        || afterCancel.getCareStatus() == CustomerCareTaskStatus.COMPLETED,
                "CSKH-BUG-06: Cancelling a prescription must close/cancel its open MEDICATION_REMINDER task, but status remained "
                        + afterCancel.getCareStatus());
    }

    // =========================================================================
    // CSKH-03: Installment Reminders (T-3, T-0, OVERDUE), Stage Upgrade & Idempotency
    // =========================================================================

    @Test
    void cskh03_installmentReminders_stagesTMinus3_TZero_Overdue_upgradeAndIdempotency() {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-CSKH03-" + shortUid(), new BigDecimal("16000000"), List.of(
                buildInstallment(1, "Đợt 1 Quá hạn", today.minusDays(2), new BigDecimal("4000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.OVERDUE),
                buildInstallment(2, "Đợt 2 Hôm nay", today, new BigDecimal("4000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING),
                buildInstallment(3, "Đợt 3 T-3", today.plusDays(3), new BigDecimal("4000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING),
                buildInstallment(4, "Đợt 4 Chưa tới hạn", today.plusDays(6), new BigDecimal("4000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));

        List<TreatmentPlanInstallmentVO> savedInsts = treatmentPlanStore.findInstallmentsByPlanId(plan.getPlanId());
        assertEquals(4, savedInsts.size());
        Long idOverdue = savedInsts.get(0).getInstallmentId();
        Long idT0 = savedInsts.get(1).getInstallmentId();
        Long idT3 = savedInsts.get(2).getInstallmentId();
        Long idFuture = savedInsts.get(3).getInstallmentId();

        automationService.reconcileDueInstallments();

        CrmTask tOverdue = findSinglePaymentReminder(idOverdue);
        CrmTask tZero = findSinglePaymentReminder(idT0);
        CrmTask tMinus3 = findSinglePaymentReminder(idT3);
        assertEquals("OVERDUE", tOverdue.getReminderStage());
        assertEquals("T_ZERO", tZero.getReminderStage());
        assertEquals("T_MINUS_3", tMinus3.getReminderStage());
        assertTrue(findPaymentReminders(idFuture).isEmpty(), "Installment due in T+6 must not create PAYMENT_REMINDER");

        // Idempotency: re-running reconciliation and full catchUpMissedTasks creates ZERO duplicates
        automationService.reconcileDueInstallments();
        automationService.reconcileInstallmentsForPlan(plan.getPlanId());
        automationService.catchUpMissedTasks();
        assertEquals(1, findPaymentReminders(idOverdue).size());
        assertEquals(1, findPaymentReminders(idT0).size());
        assertEquals(1, findPaymentReminders(idT3).size());
        assertEquals(0, findPaymentReminders(idFuture).size());

        // Stage upgrade: shift Đợt 3 due date from T+3 to today -> updates existing task in-place to T_ZERO
        TreatmentPlan reloaded = treatmentPlanRepository.findByIdWithDetails(plan.getPlanId()).orElseThrow();
        reloaded.getInstallments().stream()
                .filter(i -> idT3.equals(i.getInstallmentId()))
                .findFirst().orElseThrow()
                .setExpectedDate(today);
        treatmentPlanStore.savePlan(reloaded);

        automationService.reconcileInstallmentsForPlan(plan.getPlanId());
        CrmTask upgraded = findSinglePaymentReminder(idT3);
        assertEquals(tMinus3.getTaskId(), upgraded.getTaskId(), "Stage upgrade must update existing task, not insert duplicate");
        assertEquals("T_ZERO", upgraded.getReminderStage());
    }

    // =========================================================================
    // CSKH-04: Partial vs Full Payment Auto-Completion via Post-Commit Proxy
    // =========================================================================

    @Test
    void cskh04_installmentPayment_partialStaysOpen_fullAutoCompletesViaPostCommitProxy() {
        assertTrue(AopUtils.isAopProxy(treatmentPlanService), "TreatmentPlanService must be wrapped by AOP proxy");
        assertInstanceOf(InstallmentPaymentSyncPostProcessor.CskhWrappedTreatmentPlanService.class, treatmentPlanService);

        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-CSKH04-" + shortUid(), new BigDecimal("10000000"), List.of(
                buildInstallment(1, "Đợt 1", today, new BigDecimal("10000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));
        Long instId = treatmentPlanStore.findInstallmentsByPlanId(plan.getPlanId()).get(0).getInstallmentId();

        automationService.reconcileInstallmentsForPlan(plan.getPlanId());
        CrmTask reminder = findSinglePaymentReminder(instId);
        assertEquals(CustomerCareTaskStatus.PENDING, reminder.getCareStatus());
        assertEquals("T_ZERO", reminder.getReminderStage());

        // 1. Partial payment (4,000,000 / 10,000,000) by Accountant (user 6)
        InstallmentPaymentRequestDTO partialReq = new InstallmentPaymentRequestDTO();
        partialReq.setPlanId(plan.getPlanId());
        partialReq.setAmount(new BigDecimal("4000000"));
        partialReq.setPaymentMethod(PaymentMethod.CASH);
        partialReq.setIdempotencyKey("IDEM-PART-" + shortUid());
        partialReq.setNotes("Thu một phần đợt 1");

        treatmentPlanService.recordInstallmentPayment(plan.getPlanId(), partialReq, ACCOUNTANT_B1_USER_ID);

        TreatmentPlan afterPartialPlan = treatmentPlanRepository.findById(plan.getPlanId()).orElseThrow();
        assertEquals(0, new BigDecimal("4000000").compareTo(afterPartialPlan.getTotalPaidAmount()));
        TreatmentPlanInstallmentVO afterPartialInst = treatmentPlanStore.findInstallmentById(instId).orElseThrow();
        assertEquals(TreatmentPlanInstallmentStatus.PARTIAL, afterPartialInst.getStatus());

        CrmTask afterPartialTask = taskRepository.findById(reminder.getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.PENDING, afterPartialTask.getCareStatus(),
                "Partial payment must keep PAYMENT_REMINDER task OPEN");
        assertNull(afterPartialTask.getCompletedAt());

        // 2. Remaining payment (6,000,000 -> total 10,000,000) -> auto-completes CSKH task post-commit!
        InstallmentPaymentRequestDTO fullReq = new InstallmentPaymentRequestDTO();
        fullReq.setPlanId(plan.getPlanId());
        fullReq.setAmount(new BigDecimal("6000000"));
        fullReq.setPaymentMethod(PaymentMethod.CASH);
        fullReq.setIdempotencyKey("IDEM-FULL-" + shortUid());
        fullReq.setNotes("Thu đủ phần còn lại đợt 1");

        treatmentPlanService.recordInstallmentPayment(plan.getPlanId(), fullReq, ACCOUNTANT_B1_USER_ID);

        TreatmentPlanInstallmentVO afterFullInst = treatmentPlanStore.findInstallmentById(instId).orElseThrow();
        assertEquals(TreatmentPlanInstallmentStatus.PAID, afterFullInst.getStatus());

        CrmTask afterFullTask = taskRepository.findById(reminder.getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.COMPLETED, afterFullTask.getCareStatus(),
                "Full installment payment must auto-close PAYMENT_REMINDER task to COMPLETED");
        assertNotNull(afterFullTask.getCompletedAt());
    }

    @Test
    void cskh04b_bug05_partialInstallmentPayment_shouldRefreshRemainingDebtInTaskNotes() {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-CSKH04B-" + shortUid(), new BigDecimal("10000000"), List.of(
                buildInstallment(1, "Đợt 1", today, new BigDecimal("10000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));
        Long instId = treatmentPlanStore.findInstallmentsByPlanId(plan.getPlanId()).get(0).getInstallmentId();
        automationService.reconcileInstallmentsForPlan(plan.getPlanId());
        CrmTask reminder = findSinglePaymentReminder(instId);
        assertTrue(reminder.getNotes().contains("10,000,000") || reminder.getNotes().contains("10.000.000"));

        // Partial payment 4,000,000 -> remaining is now 6,000,000 in same stage (T_ZERO)
        InstallmentPaymentRequestDTO partialReq = new InstallmentPaymentRequestDTO();
        partialReq.setPlanId(plan.getPlanId());
        partialReq.setAmount(new BigDecimal("4000000"));
        partialReq.setPaymentMethod(PaymentMethod.CASH);
        partialReq.setIdempotencyKey("IDEM-BUG05-" + shortUid());
        treatmentPlanService.recordInstallmentPayment(plan.getPlanId(), partialReq, ACCOUNTANT_B1_USER_ID);

        CrmTask afterPartial = taskRepository.findById(reminder.getTaskId()).orElseThrow();
        assertTrue(afterPartial.getNotes() != null
                        && (afterPartial.getNotes().contains("6,000,000") || afterPartial.getNotes().contains("6.000.000")),
                "CSKH-BUG-05: After partial payment in same stage, task notes must reflect updated remaining debt (6,000,000), but got: "
                        + afterPartial.getNotes());
    }

    @Test
    void cskh04c_bug07_cancelTreatmentPlan_shouldImmediatelyCancelOpenPaymentReminderTask() {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-CSKH04C-" + shortUid(), new BigDecimal("8000000"), List.of(
                buildInstallment(1, "Đợt 1", today, new BigDecimal("8000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));
        Long instId = treatmentPlanStore.findInstallmentsByPlanId(plan.getPlanId()).get(0).getInstallmentId();
        automationService.reconcileInstallmentsForPlan(plan.getPlanId());
        CrmTask reminder = findSinglePaymentReminder(instId);
        assertEquals(CustomerCareTaskStatus.PENDING, reminder.getCareStatus());

        // Cancel treatment plan -> expected behavior: open PAYMENT_REMINDER immediately switches to CANCELLED without waiting 5-min cron
        treatmentPlanService.updatePlanStatus(plan.getPlanId(), "CANCELLED");

        CrmTask afterCancel = taskRepository.findById(reminder.getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.CANCELLED, afterCancel.getCareStatus(),
                "CSKH-BUG-07: Cancelling a TreatmentPlan must immediately cancel its open PAYMENT_REMINDER task without waiting for 5-min scheduler");
    }

    // =========================================================================
    // CSKH-05: Post-Commit Payment Sync Resilience & Overpay Rollback Isolation
    // =========================================================================

    @Test
    void cskh05_postCommitPaymentSync_resilienceOnCskhFailure_andRollbackIsolation() {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-CSKH05-" + shortUid(), new BigDecimal("5000000"), List.of(
                buildInstallment(1, "Đợt 1", today, new BigDecimal("5000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));
        Long instId = treatmentPlanStore.findInstallmentsByPlanId(plan.getPlanId()).get(0).getInstallmentId();
        automationService.reconcileInstallmentsForPlan(plan.getPlanId());
        CrmTask reminder = findSinglePaymentReminder(instId);

        // 1. Overpayment fails & rolls back -> task must stay PENDING and totalPaidAmount stays 0
        InstallmentPaymentRequestDTO overpayReq = new InstallmentPaymentRequestDTO();
        overpayReq.setPlanId(plan.getPlanId());
        overpayReq.setAmount(new BigDecimal("9000000"));
        overpayReq.setPaymentMethod(PaymentMethod.CASH);
        assertThrows(IllegalArgumentException.class,
                () -> treatmentPlanService.recordInstallmentPayment(plan.getPlanId(), overpayReq, ACCOUNTANT_B1_USER_ID));
        assertEquals(0, BigDecimal.ZERO.compareTo(treatmentPlanRepository.findById(plan.getPlanId()).orElseThrow().getTotalPaidAmount()));
        assertEquals(CustomerCareTaskStatus.PENDING, taskRepository.findById(reminder.getTaskId()).orElseThrow().getCareStatus());

        // 2. Simulate CSKH listener failure during valid full payment -> payment MUST STILL COMMIT to MySQL!
        doThrow(new RuntimeException("Simulated CSKH listener crash"))
                .when(automationService).reconcileInstallmentsForPlan(plan.getPlanId());

        InstallmentPaymentRequestDTO fullReq = new InstallmentPaymentRequestDTO();
        fullReq.setPlanId(plan.getPlanId());
        fullReq.setAmount(new BigDecimal("5000000"));
        fullReq.setPaymentMethod(PaymentMethod.CASH);
        fullReq.setIdempotencyKey("IDEM-RESIL-" + shortUid());

        treatmentPlanService.recordInstallmentPayment(plan.getPlanId(), fullReq, ACCOUNTANT_B1_USER_ID);

        TreatmentPlan committedPlan = treatmentPlanRepository.findById(plan.getPlanId()).orElseThrow();
        assertEquals(0, new BigDecimal("5000000").compareTo(committedPlan.getTotalPaidAmount()),
                "Payment must remain committed even when post-commit CSKH sync throws");
        assertEquals(TreatmentPlanInstallmentStatus.PAID,
                treatmentPlanStore.findInstallmentById(instId).orElseThrow().getStatus());
        // Task is still PENDING right after listener failure
        assertEquals(CustomerCareTaskStatus.PENDING, taskRepository.findById(reminder.getTaskId()).orElseThrow().getCareStatus());

        // 3. Scheduler reconciliation recovers and closes the task
        Mockito.reset(automationService);
        automationService.reconcileDueInstallments();
        CrmTask recovered = taskRepository.findById(reminder.getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.COMPLETED, recovered.getCareStatus());
    }

    // =========================================================================
    // CSKH-06: ContactResult.FAILED Real MySQL JSON Persistence & Closed Lock
    // =========================================================================

    @Test
    void cskh06_contactResultFailed_realMySqlJsonPersistence_validationAndClosedTaskLock() {
        // Verify seeded FAILED task (ID=2) loads cleanly from MySQL
        CustomerCareTaskDTO seededDetail = customerCareService.getTaskDetail(SEEDED_FAILED_TASK_ID, RECEP_B1_A_USER_ID);
        assertEquals("FAILED", seededDetail.getLastContactResult());

        // Create fresh PENDING task
        CustomerCareCreateDTO createDto = new CustomerCareCreateDTO();
        createDto.setBranchId(BRANCH_1_ID);
        createDto.setProfileId(PATIENT_1_ID);
        createDto.setCareGroup("POST_TREATMENT_FOLLOWUP");
        createDto.setDueDate(LocalDate.now(CLINIC_ZONE));
        createDto.setAssignedStaffId(RECEP_B1_A_STAFF_ID);
        createDto.setNotes("Test ContactResult.FAILED persistence on MySQL");
        CustomerCareTaskDTO created = customerCareService.createTask(createDto, RECEP_B1_A_USER_ID);
        Long taskId = created.getTaskId();
        createdTaskIds.add(taskId);

        // 1. NO_ANSWER without nextRetryAt -> 400 BAD_REQUEST
        CustomerCareInteractionCreateDTO noAnswerNoRetry = new CustomerCareInteractionCreateDTO();
        noAnswerNoRetry.setChannel("PHONE_CALL");
        noAnswerNoRetry.setContactResult("NO_ANSWER");
        noAnswerNoRetry.setNotes("Gọi không bắt máy");
        ResponseStatusException badReq = assertThrows(ResponseStatusException.class,
                () -> customerCareService.recordInteraction(taskId, noAnswerNoRetry, RECEP_B1_A_USER_ID));
        assertEquals(HttpStatus.BAD_REQUEST, badReq.getStatusCode());

        // 2. FAILED without nextRetryAt -> succeeds, persists "FAILED" into MySQL JSON, status = IN_PROGRESS
        CustomerCareInteractionCreateDTO failedNoRetry = new CustomerCareInteractionCreateDTO();
        failedNoRetry.setChannel("PHONE_CALL");
        failedNoRetry.setContactResult("FAILED");
        failedNoRetry.setNotes("Thuê bao quý khách vừa gọi tạm khóa");
        CustomerCareTaskDTO afterFailed1 = customerCareService.recordInteraction(taskId, failedNoRetry, RECEP_B1_A_USER_ID);
        assertEquals("IN_PROGRESS", afterFailed1.getStatus());
        assertEquals("FAILED", afterFailed1.getLastContactResult());

        // Reload fresh from MySQL DB to prove real JSON persistence
        CrmTask reloaded1 = taskRepository.findById(taskId).orElseThrow();
        assertEquals(CustomerCareTaskStatus.IN_PROGRESS, reloaded1.getCareStatus());
        assertEquals(1, reloaded1.getInteractionsLog().size());
        assertEquals("FAILED", reloaded1.getInteractionsLog().get(0).getContactResult());

        // 3. FAILED with nextRetryAt -> updates dueDate in MySQL
        LocalDateTime retryAt = LocalDateTime.now(CLINIC_ZONE).plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        CustomerCareInteractionCreateDTO failedWithRetry = new CustomerCareInteractionCreateDTO();
        failedWithRetry.setChannel("ZALO");
        failedWithRetry.setContactResult("FAILED");
        failedWithRetry.setNotes("Chặn tin nhắn từ người lạ, hẹn thử lại");
        failedWithRetry.setNextRetryAt(retryAt);
        customerCareService.recordInteraction(taskId, failedWithRetry, RECEP_B1_A_USER_ID);

        CrmTask reloaded2 = taskRepository.findById(taskId).orElseThrow();
        assertEquals(retryAt.toLocalDate(), reloaded2.getDueDate());
        assertEquals(2, reloaded2.getInteractionsLog().size());
        assertTrue(reloaded2.getInteractionsLog().stream().allMatch(i -> "FAILED".equals(i.getContactResult())));

        // 4. CONNECTED -> auto-completes task; further interactions blocked with 409 CONFLICT
        CustomerCareInteractionCreateDTO connected = new CustomerCareInteractionCreateDTO();
        connected.setChannel("PHONE_CALL");
        connected.setContactResult("CONNECTED");
        connected.setNotes("Đã liên lạc thành công, bệnh nhân ổn định");
        CustomerCareTaskDTO completed = customerCareService.recordInteraction(taskId, connected, RECEP_B1_A_USER_ID);
        assertEquals("COMPLETED", completed.getStatus());

        CrmTask reloaded3 = taskRepository.findById(taskId).orElseThrow();
        assertEquals(CustomerCareTaskStatus.COMPLETED, reloaded3.getCareStatus());
        assertNotNull(reloaded3.getCompletedAt());
        assertEquals(3, reloaded3.getInteractionsLog().size());

        ResponseStatusException lockedEx = assertThrows(ResponseStatusException.class,
                () -> customerCareService.recordInteraction(taskId, connected, RECEP_B1_A_USER_ID));
        assertEquals(HttpStatus.CONFLICT, lockedEx.getStatusCode());
    }

    // =========================================================================
    // CSKH-07: Escalation Guards, Doctor Response & Admin-Only Reopen + AuditLog
    // =========================================================================

    @Test
    void cskh07_escalationGuards_doctorResponse_andAdminOnlyReopenWithAuditLog() {
        // 1. Disallowed escalation on PAYMENT_REMINDER -> 400 BAD_REQUEST
        CrmTask payTask = createDirectTask("T-ESC-PAY-" + shortUid(), CustomerCareTaskType.PAYMENT_REMINDER, "Nhắc thanh toán");
        CustomerCareEscalateDTO escReq = new CustomerCareEscalateDTO();
        escReq.setEscalatedToDoctorId(DOCTOR_B1_STAFF_ID);
        escReq.setEscalationReason("Bệnh nhân hỏi về sưng đau sau cấy trụ");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class,
                        () -> customerCareService.escalateToDoctor(payTask.getTaskId(), escReq, RECEP_B1_A_USER_ID))
                        .getStatusCode());

        // 2. Clinical POST_TREATMENT_FOLLOWUP allows escalation -> persisted in MySQL JSON
        CrmTask clinicalTask = createDirectTask("T-ESC-CLIN-" + shortUid(), CustomerCareTaskType.POST_TREATMENT_FOLLOWUP, "Hỏi thăm sau cấy trụ");
        CustomerCareTaskDTO escalated = customerCareService.escalateToDoctor(clinicalTask.getTaskId(), escReq, RECEP_B1_A_USER_ID);
        assertEquals("ESCALATED_TO_DOCTOR", escalated.getStatus());
        assertEquals(DOCTOR_B1_STAFF_ID, escalated.getEscalatedToDoctorId());

        CrmTask reloadedEsc = taskRepository.findById(clinicalTask.getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.ESCALATED_TO_DOCTOR, reloadedEsc.getCareStatus());
        assertEquals(DOCTOR_B1_STAFF_ID, reloadedEsc.getEscalatedToDoctorId());
        assertEquals(escReq.getEscalationReason(), reloadedEsc.getEscalationReason());

        // 3. Receptionist CANNOT submit doctor response (403 FORBIDDEN)
        CustomerCareEscalateDTO docResp = new CustomerCareEscalateDTO();
        docResp.setDoctorResponse("Hướng dẫn bệnh nhân chườm lạnh và uống Paracetamol 500mg sau ăn");
        docResp.setNextStatus("COMPLETED");
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class,
                        () -> customerCareService.submitDoctorResponse(clinicalTask.getTaskId(), docResp, RECEP_B1_A_USER_ID))
                        .getStatusCode());

        // 4. Doctor submits clinical response -> COMPLETED in MySQL
        CustomerCareTaskDTO afterDoc = customerCareService.submitDoctorResponse(clinicalTask.getTaskId(), docResp, DOCTOR_B1_USER_ID);
        assertEquals("COMPLETED", afterDoc.getStatus());
        CrmTask reloadedDoc = taskRepository.findById(clinicalTask.getTaskId()).orElseThrow();
        assertEquals(docResp.getDoctorResponse(), reloadedDoc.getDoctorResponse());
        assertEquals(CustomerCareTaskStatus.COMPLETED, reloadedDoc.getCareStatus());

        // 5. Only ADMIN can reopen completed task -> Receptionist & Doctor blocked (403), SysAdmin succeeds + writes AuditLog
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class,
                        () -> customerCareService.reopenTask(clinicalTask.getTaskId(), "Cần gọi lại kiểm tra thêm", RECEP_B1_A_USER_ID, "127.0.0.1"))
                        .getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ResponseStatusException.class,
                        () -> customerCareService.reopenTask(clinicalTask.getTaskId(), "Cần gọi lại kiểm tra thêm", DOCTOR_B1_USER_ID, "127.0.0.1"))
                        .getStatusCode());

        CustomerCareTaskDTO reopened = customerCareService.reopenTask(
                clinicalTask.getTaskId(), "Bệnh nhân báo đau lại cần theo dõi", SYS_ADMIN_USER_ID, "10.0.0.9");
        assertEquals("IN_PROGRESS", reopened.getStatus());
        CrmTask reloadedReopened = taskRepository.findById(clinicalTask.getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.IN_PROGRESS, reloadedReopened.getCareStatus());
        assertNull(reloadedReopened.getCompletedAt());

        boolean hasAudit = auditLogRepository.findAll().stream()
                .anyMatch(a -> "CUSTOMER_CARE_TASK_REOPEN".equals(a.getAction())
                        && clinicalTask.getTaskId().equals(a.getEntityId()));
        assertTrue(hasAudit, "Admin reopenTask must write CUSTOMER_CARE_TASK_REOPEN row to audit_logs");
    }

    // =========================================================================
    // CSKH-08: Doctor LeaveRequest Impact, Stale Reconciliation & Shift-Overlap Bug Probe
    // =========================================================================

    @Test
    void cskh08_doctorLeaveApproval_createsTasksAndReconcilesStaleTasksOnMySql() {
        LocalDate targetDate = LocalDate.now(CLINIC_ZONE).plusDays(40);
        Branch b1 = branchRepository.findById(BRANCH_1_ID).orElseThrow();
        StaffProfile doc1 = staffRepository.findById(DOCTOR_B1_STAFF_ID).orElseThrow();
        PatientProfile pat1 = patientRepository.findById(PATIENT_1_ID).orElseThrow();

        // Create active MORNING shift & 2 appointments (09:00 MORNING affected; 14:30 AFTERNOON unaffected)
        StaffShift morningShift = new StaffShift();
        morningShift.setBranch(b1);
        morningShift.setStaff(doc1);
        morningShift.setShiftDate(targetDate);
        morningShift.setShiftCode(ShiftCode.MORNING);
        morningShift.setStartTime(LocalTime.of(8, 0));
        morningShift.setEndTime(LocalTime.of(12, 0));
        morningShift.setStatus("ACTIVE");
        morningShift.setAttendanceStatus("SCHEDULED");
        morningShift = staffShiftRepository.save(morningShift);
        createdShiftIds.add(morningShift.getShiftId());

        Appointment morningAppt = createAppointment("LH-LV-AM-" + shortUid(), b1, doc1, pat1,
                targetDate, LocalTime.of(9, 0), LocalTime.of(9, 30), PreferredSession.MORNING, AppointmentStatus.CONFIRMED);
        Appointment afternoonAppt = createAppointment("LH-LV-PM-" + shortUid(), b1, doc1, pat1,
                targetDate, LocalTime.of(14, 30), LocalTime.of(15, 0), PreferredSession.AFTERNOON, AppointmentStatus.CONFIRMED);

        LeaveRequest leave = new LeaveRequest();
        leave.setStaff(doc1);
        leave.setBranch(b1);
        leave.setLeaveType(LeaveType.ANNUAL);
        leave.setStartDate(targetDate);
        leave.setEndDate(targetDate);
        leave.setShiftCode(ShiftCode.MORNING);
        leave.setReason("Nghỉ ca sáng kiểm thử CSKH-08");
        leave.setStatus(LeaveStatus.PENDING);
        leave = leaveRequestRepository.save(leave);
        createdLeaveIds.add(leave.getLeaveId());

        // PENDING leave must create 0 tasks
        assertEquals(0, automationService.createDoctorLeaveTasksIfMissing(leave));

        // Approve leave -> AFTER_COMMIT creates DOCTOR_LEAVE_RESCHEDULE only for morningAppt
        int affectedCount = leaveRequestService.approveLeaveRequest(leave.getLeaveId(), SYS_ADMIN_USER_ID, "Duyệt test CSKH-08");
        assertEquals(1, affectedCount);

        assertEquals("ON_LEAVE", staffShiftRepository.findById(morningShift.getShiftId()).orElseThrow().getStatus());
        Appointment reloadedAm = appointmentRepository.findById(morningAppt.getAppointmentId()).orElseThrow();
        assertEquals(AppointmentStatus.CONFIRMED, reloadedAm.getStatus(), "Leave approval must not cancel appointment");
        assertEquals(AppointmentResourceStatus.NEEDS_REASSIGNMENT, reloadedAm.getResourceStatus());

        Long leaveId = leave.getLeaveId();
        List<CrmTask> amTasks = findLeaveTasks(morningAppt.getAppointmentId(), leaveId);
        assertEquals(1, amTasks.size(), "Affected morning appointment must have exactly 1 DOCTOR_LEAVE_RESCHEDULE task");
        assertTrue(findLeaveTasks(afternoonAppt.getAppointmentId(), leaveId).isEmpty(),
                "Unaffected afternoon appointment must have 0 DOCTOR_LEAVE_RESCHEDULE tasks");

        // Idempotency on scheduler re-run
        automationService.reconcileAllDoctorLeaves();
        assertEquals(1, findLeaveTasks(morningAppt.getAppointmentId(), leaveId).size());

        // Reschedule appointment outside leave date -> reconcileAllDoctorLeaves cancels stale CSKH task
        reloadedAm.setAppointmentDate(targetDate.plusDays(3));
        appointmentRepository.save(reloadedAm);
        automationService.reconcileAllDoctorLeaves();

        CrmTask staleTask = taskRepository.findById(amTasks.get(0).getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.CANCELLED, staleTask.getCareStatus(),
                "Rescheduled appointment outside leave range must cancel stale DOCTOR_LEAVE_RESCHEDULE task");
    }

    @Test
    void cskh08b_bug02_doctorLeaveShiftOverlap_shouldBeConsistentBetweenLeaveServiceAndCskh() {
        LocalDate targetDate = LocalDate.now(CLINIC_ZONE).plusDays(45);
        Branch b1 = branchRepository.findById(BRANCH_1_ID).orElseThrow();
        StaffProfile doc1 = staffRepository.findById(DOCTOR_B1_STAFF_ID).orElseThrow();
        PatientProfile pat1 = patientRepository.findById(PATIENT_1_ID).orElseThrow();

        // Case A: 07:45 - 08:15 overlaps MORNING (08:00 - 12:00)
        Appointment overlapAppt = createAppointment("LH-BUG02-OV-" + shortUid(), b1, doc1, pat1,
                targetDate, LocalTime.of(7, 45), LocalTime.of(8, 15), PreferredSession.MORNING, AppointmentStatus.CONFIRMED);
        // Case B: expectedTime == null, preferredSession == AFTERNOON on MORNING leave (NOT affected!)
        Appointment pmNullTimeAppt = createAppointment("LH-BUG02-PM-" + shortUid(), b1, doc1, pat1,
                targetDate, null, null, PreferredSession.AFTERNOON, AppointmentStatus.PENDING);

        LeaveRequest leave = new LeaveRequest();
        leave.setStaff(doc1);
        leave.setBranch(b1);
        leave.setLeaveType(LeaveType.ANNUAL);
        leave.setStartDate(targetDate);
        leave.setEndDate(targetDate);
        leave.setShiftCode(ShiftCode.MORNING);
        leave.setReason("Kiểm tra nhất quán ca nghỉ sáng CSKH-BUG-02");
        leave.setStatus(LeaveStatus.PENDING);
        leave = leaveRequestRepository.save(leave);
        createdLeaveIds.add(leave.getLeaveId());

        leaveRequestService.approveLeaveRequest(leave.getLeaveId(), SYS_ADMIN_USER_ID, "Duyệt test CSKH-BUG-02");

        Appointment reloadedOverlap = appointmentRepository.findById(overlapAppt.getAppointmentId()).orElseThrow();
        Appointment reloadedPm = appointmentRepository.findById(pmNullTimeAppt.getAppointmentId()).orElseThrow();
        boolean overlapHasTask = !findLeaveTasks(overlapAppt.getAppointmentId(), leave.getLeaveId()).isEmpty();
        boolean pmHasTask = !findLeaveTasks(pmNullTimeAppt.getAppointmentId(), leave.getLeaveId()).isEmpty();

        assertAll("CSKH-BUG-02: LeaveRequestService and CustomerCareAutomationService must agree on shift overlap",
                () -> assertTrue(overlapHasTask, "07:45-08:15 overlaps MORNING (08:00-12:00) -> must have CSKH task"),
                () -> assertEquals(AppointmentResourceStatus.NEEDS_REASSIGNMENT, reloadedOverlap.getResourceStatus(),
                        "07:45-08:15 overlaps MORNING -> LeaveRequestService must also mark NEEDS_REASSIGNMENT"),
                () -> assertFalse(pmHasTask, "AFTERNOON session with null time on MORNING leave -> must NOT create CSKH task"),
                () -> assertNotEquals(AppointmentResourceStatus.NEEDS_REASSIGNMENT, reloadedPm.getResourceStatus(),
                        "AFTERNOON session with null time on MORNING leave -> LeaveRequestService must NOT mark NEEDS_REASSIGNMENT")
        );
    }

    // =========================================================================
    // CSKH-09: Full MockMvc RBAC & Branch Isolation (Receptionist vs Accountant vs Doctor vs Branch-Admin)
    // =========================================================================

    @Test
    void cskh09_httpRbacAndBranchIsolation_receptionistVsAccountantVsDoctorVsUnassigned() throws Exception {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-CSKH09-" + shortUid(), new BigDecimal("2000000"), List.of(
                buildInstallment(1, "Đợt 1 RBAC", today, new BigDecimal("2000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));
        Long instId = treatmentPlanStore.findInstallmentsByPlanId(plan.getPlanId()).get(0).getInstallmentId();
        automationService.reconcileInstallmentsForPlan(plan.getPlanId());
        CrmTask payReminder = findSinglePaymentReminder(instId);

        MockHttpSession recepB1 = sessionFor(RECEP_B1_A_USER_ID);
        MockHttpSession recepB2 = sessionFor(RECEP_B2_USER_ID);
        MockHttpSession accountantB1 = sessionFor(ACCOUNTANT_B1_USER_ID);
        MockHttpSession doctorB1 = sessionFor(DOCTOR_B1_USER_ID);
        MockHttpSession unassigned = sessionFor(UNASSIGNED_STAFF_USER_ID);

        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/customer-care/tasks"))
                .andExpect(status().isUnauthorized());

        // 2. Receptionist B1: CAN read B1 tasks & record interaction; CANNOT read B2 tasks; CANNOT record payment (403)
        mockMvc.perform(get("/api/customer-care/tasks").param("branchId", "1").session(recepB1))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/customer-care/tasks").param("branchId", "2").session(recepB1))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/customer-care/tasks/" + SEEDED_B2_TASK_ID).session(recepB1))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/customer-care/tasks/" + payReminder.getTaskId() + "/interactions")
                        .session(recepB1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"PHONE_CALL\",\"contactResult\":\"FAILED\",\"notes\":\"RBAC test gọi không được\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        String payBody = "{\"amount\":2000000,\"paymentMethod\":\"CASH\",\"idempotencyKey\":\"IDEM-RBAC-" + shortUid() + "\"}";
        mockMvc.perform(post("/api/doctor/treatment-plans/" + plan.getPlanId() + "/installments/pay")
                        .session(recepB1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payBody))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/payments/deposit")
                        .session(recepB1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"profileId\":1,\"branchId\":1,\"amount\":100000,\"paymentMethod\":\"CASH\"}"))
                .andExpect(status().isForbidden());

        // 3. Accountant B1: BLOCKED from CSKH (/api/customer-care/** -> 403); ALLOWED to pay installment -> 200 & auto-completes task!
        mockMvc.perform(get("/api/customer-care/tasks").param("branchId", "1").session(accountantB1))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/doctor/treatment-plans/" + plan.getPlanId() + "/installments/pay")
                        .session(accountantB1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertEquals(CustomerCareTaskStatus.COMPLETED,
                taskRepository.findById(payReminder.getTaskId()).orElseThrow().getCareStatus(),
                "HTTP installment payment by Accountant must auto-complete CSKH PAYMENT_REMINDER task");

        // 4. Doctor B1: CAN read B1 CSKH, BLOCKED from installment payment (403) & cancel-appointment (403)
        mockMvc.perform(get("/api/customer-care/tasks").param("branchId", "1").session(doctorB1))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/doctor/treatment-plans/" + plan.getPlanId() + "/installments/pay")
                        .session(doctorB1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payBody))
                .andExpect(status().isForbidden());

        // 5. Cross-branch Receptionist B2 & Unassigned staff -> 403
        mockMvc.perform(get("/api/customer-care/tasks/" + payReminder.getTaskId()).session(recepB2))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/customer-care/tasks").session(unassigned))
                .andExpect(status().isForbidden());
    }

    @Test
    void cskh09b_bug01_branchScopedAdmin_mustNotAccessOtherBranchCskhTasks() throws Exception {
        // user 2 = branch1_admin (ADMIN scoped to primary_branch_id=1, managedBranchIds=[1])
        MockHttpSession branch1Admin = sessionFor(BRANCH1_ADMIN_USER_ID);

        // Accessible branches correctly shows only Branch 1
        mockMvc.perform(get("/api/customer-care/branches").session(branch1Admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branches.length()").value(1));

        // Expected security behavior: Branch-1 Admin MUST be blocked (403) from reading Branch-2 CSKH tasks!
        mockMvc.perform(get("/api/customer-care/tasks").param("branchId", "2").session(branch1Admin))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/customer-care/tasks/" + SEEDED_B2_TASK_ID).session(branch1Admin))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // CSKH-10: TreatmentPlanInstallmentVO Dirty-Tracking & Concurrent Duplicate-Task Race
    // =========================================================================

    @Test
    void cskh10_treatmentPlanInstallmentVo_markReminderSentPersistsOnRealMySql() {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-CSKH10-" + shortUid(), new BigDecimal("3000000"), List.of(
                buildInstallment(1, "Đợt 1 DirtyCheck", today.plusDays(2), new BigDecimal("3000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));
        Long instId = treatmentPlanStore.findInstallmentsByPlanId(plan.getPlanId()).get(0).getInstallmentId();

        treatmentPlanService.markReminderSent(instId, "Đã gọi nhắc bệnh nhân thanh toán đợt 1");

        // Reload fresh from MySQL (NOT_SUPPORTED propagation -> new persistence context per call)
        TreatmentPlanInstallmentVO reloaded = treatmentPlanStore.findInstallmentById(instId).orElseThrow();
        assertTrue(Boolean.TRUE.equals(reloaded.getReminded()),
                "markReminderSent must persist reminded=true into treatment_plans.installments_schedule_json");
        assertNotNull(reloaded.getRemindedAt());
        assertNotNull(reloaded.getNotes());
        assertTrue(reloaded.getNotes().contains("Đã gọi nhắc bệnh nhân thanh toán đợt 1"));
    }

    @Test
    void cskh10b_bug03_concurrentInstallmentReconciliation_mustNotCreateDuplicateCskhTasks() throws Exception {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        TreatmentPlan plan = createInstallmentPlan("KHDT-RACE-" + shortUid(), new BigDecimal("6000000"), List.of(
                buildInstallment(1, "Đợt 1 Race", today, new BigDecimal("6000000"), BigDecimal.ZERO, TreatmentPlanInstallmentStatus.PENDING)
        ));
        Long planId = plan.getPlanId();
        Long instId = treatmentPlanStore.findInstallmentsByPlanId(planId).get(0).getInstallmentId();

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger unexpectedErrors = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                    automationService.reconcileInstallmentsForPlan(planId);
                } catch (Exception ex) {
                    unexpectedErrors.incrementAndGet();
                }
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        List<CrmTask> createdTasks = findPaymentReminders(instId);
        assertEquals(1, createdTasks.size(),
                "CSKH-BUG-03: Concurrent installment reconciliation must create EXACTLY 1 PAYMENT_REMINDER task (no duplicates), but created "
                        + createdTasks.size() + " (errors=" + unexpectedErrors.get() + ")");
    }

    // =========================================================================
    // CSKH-11: Shared WebSocket/STOMP Authorization (ChatStompChannelInterceptor)
    // =========================================================================

    @Test
    void cskh11_stompChannelInterceptor_customerCareTopicsAndQueuesAuth() {
        // Receptionist B1: allowed on B1 topic & personal queue, blocked on B2 topic & admin topic
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(RECEP_B1_A_USER_ID, "/topic/customer-care/branch/1"));
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(RECEP_B1_A_USER_ID, "/user/queue/customer-care/notifications"));
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.validateSubscription(RECEP_B1_A_USER_ID, "/topic/customer-care/branch/2"));
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.validateSubscription(RECEP_B1_A_USER_ID, "/topic/customer-care/admin"));

        // Accountant B1: blocked on CSKH branch & admin topics
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.validateSubscription(ACCOUNTANT_B1_USER_ID, "/topic/customer-care/branch/1"));
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.validateSubscription(ACCOUNTANT_B1_USER_ID, "/topic/customer-care/admin"));

        // System Admin: allowed on admin topic & both branches
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(SYS_ADMIN_USER_ID, "/topic/customer-care/admin"));
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(SYS_ADMIN_USER_ID, "/topic/customer-care/branch/1"));
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(SYS_ADMIN_USER_ID, "/topic/customer-care/branch/2"));
    }

    // =========================================================================
    // Test Fixture Helpers
    // =========================================================================

    private MockHttpSession sessionFor(Long userId) {
        User u = userRepository.findById(userId).orElseThrow();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", u);
        return session;
    }

    private Visit createExamReadyVisit(String visitCode) {
        Branch b1 = branchRepository.findById(BRANCH_1_ID).orElseThrow();
        PatientProfile p1 = patientRepository.findById(PATIENT_1_ID).orElseThrow();
        StaffProfile doc1 = staffRepository.findById(DOCTOR_B1_STAFF_ID).orElseThrow();

        Visit v = new Visit();
        v.setVisitCode(visitCode);
        v.setBranch(b1);
        v.setPatientProfile(p1);
        v.setPrimaryDoctor(doc1);
        v.setVisitType(VisitType.WALK_IN);
        v.setStatus(VisitStatus.IN_EXAM);
        v.setCheckInAt(LocalDateTime.now(CLINIC_ZONE));
        v.clinicalExamOrCreate().setExamInitialized(true);
        v.clinicalExamOrCreate().setExamDoctorId(doc1.getStaffId());
        v.clinicalExamOrCreate().setChiefComplaint("Khám kiểm thử CSKH");
        v = visitRepository.save(v);
        createdVisitIds.add(v.getVisitId());

        ExaminationDiagnosis diag = new ExaminationDiagnosis();
        diag.setVisit(v);
        diag.setDoctor(doc1);
        diag.setIcd10Code("K02.1");
        diag.setDiagnosisType(DiagnosisType.MAIN);
        diag.setDiagnosisText("Sâu ngà răng");
        diag = diagnosisRepository.save(diag);
        createdDiagnosisIds.add(diag.getDiagnosisId());
        return v;
    }

    private PrescriptionRequestDTO buildPrescriptionRequest(Long visitId, boolean requireCare, String clientReqId) {
        PrescriptionItemRequestDTO item = PrescriptionItemRequestDTO.builder()
                .medicationId(MED_PARA_ID)
                .drugName("Paracetamol 500mg")
                .dosage("1 viên x 2 lần/ngày")
                .durationDays(5)
                .quantity(new BigDecimal("10"))
                .unit("Viên")
                .usageInstruction("Uống sau ăn")
                .unitPrice(new BigDecimal("2500"))
                .build();

        return PrescriptionRequestDTO.builder()
                .visitId(visitId)
                .patientId(PATIENT_1_ID)
                .doctorId(DOCTOR_B1_STAFF_ID)
                .diagnosisText("Viêm lợi kiểm thử")
                .adviceNotes("Súc miệng nước muối sinh lý")
                .followupDays(3)
                .confirmAllergyWarning(true)
                .clientRequestId(clientReqId)
                .requirePostPrescriptionCare(requireCare)
                .items(List.of(item))
                .build();
    }

    private TreatmentPlan createInstallmentPlan(String planCode, BigDecimal totalCost, List<TreatmentPlanInstallmentVO> installments) {
        Branch b1 = branchRepository.findById(BRANCH_1_ID).orElseThrow();
        PatientProfile p1 = patientRepository.findById(PATIENT_1_ID).orElseThrow();
        StaffProfile doc1 = staffRepository.findById(DOCTOR_B1_STAFF_ID).orElseThrow();

        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanCode(planCode);
        plan.setPlanName("Kế hoạch kiểm thử " + planCode);
        plan.setBranch(b1);
        plan.setPatientProfile(p1);
        plan.setDoctor(doc1);
        plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);
        plan.setIsInstallment(true);
        plan.setSentToAccounting(true);
        plan.setFinalEstimatedCost(totalCost);
        plan.setTotalEstimatedCost(totalCost);
        plan.setTotalPaidAmount(BigDecimal.ZERO);
        plan.setStartDate(LocalDate.now(CLINIC_ZONE).minusDays(3));
        plan.setExpectedEndDate(LocalDate.now(CLINIC_ZONE).plusDays(30));
        plan.setInstallmentsSchedule(new ArrayList<>(installments));

        TreatmentPlan saved = treatmentPlanStore.savePlan(plan);
        createdPlanIds.add(saved.getPlanId());
        return saved;
    }

    private TreatmentPlanInstallmentVO buildInstallment(
            int order, String phaseName, LocalDate expectedDate,
            BigDecimal expectedAmount, BigDecimal paidAmount, TreatmentPlanInstallmentStatus status) {
        TreatmentPlanInstallmentVO inst = new TreatmentPlanInstallmentVO();
        inst.setInstallmentOrder(order);
        inst.setPhaseName(phaseName);
        inst.setExpectedDate(expectedDate);
        inst.setExpectedAmount(expectedAmount);
        inst.setPaidAmount(paidAmount);
        inst.setStatus(status);
        return inst;
    }

    private CrmTask createDirectTask(String code, CustomerCareTaskType careType, String notes) {
        Branch b1 = branchRepository.findById(BRANCH_1_ID).orElseThrow();
        PatientProfile p1 = patientRepository.findById(PATIENT_1_ID).orElseThrow();
        StaffProfile rec1 = staffRepository.findById(RECEP_B1_A_STAFF_ID).orElseThrow();

        CrmTask t = new CrmTask();
        t.setTaskCode(code);
        t.setBranch(b1);
        t.setPatientProfile(p1);
        t.setAssignedStaff(rec1);
        t.setNotes(notes);
        t.setCareTaskType(careType);
        t.setDueDate(LocalDate.now(CLINIC_ZONE));
        t.setCareStatus(CustomerCareTaskStatus.PENDING);
        CrmTask saved = taskRepository.save(t);
        createdTaskIds.add(saved.getTaskId());
        return saved;
    }

    private Appointment createAppointment(
            String code, Branch branch, StaffProfile doctor, PatientProfile patient,
            LocalDate date, LocalTime start, LocalTime end, PreferredSession session, AppointmentStatus status) {
        com.cvdcms.entity.Service srv = serviceRepository.findById(SERVICE_KHAM_ID).orElseThrow();
        Appointment a = new Appointment();
        a.setAppointmentCode(code);
        a.setBranch(branch);
        a.setDoctor(doctor);
        a.setPatientProfile(patient);
        a.setService(srv);
        a.setAppointmentDate(date);
        a.setExpectedTime(start);
        a.setExpectedEndTime(end);
        a.setPreferredSession(session);
        a.setDurationMinutes(30);
        a.setStatus(status);
        a.setSource(AppointmentSource.RECEPTIONIST);
        a.setResourceStatus(AppointmentResourceStatus.OK);
        a.setInitialSymptoms("Kiểm thử CSKH");
        Appointment saved = appointmentRepository.save(a);
        createdAppointmentIds.add(saved.getAppointmentId());
        return saved;
    }

    private List<CrmTask> findTasksByVisit(Long visitId, CustomerCareTaskType type) {
        return taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> visitId.equals(t.getVisitId()) && t.getCareTaskType() == type)
                .toList();
    }

    private long countTasksByVisit(Long visitId, CustomerCareTaskType type) {
        return findTasksByVisit(visitId, type).size();
    }

    private List<CrmTask> findTasksByPrescription(Long prescriptionId, CustomerCareTaskType type) {
        return taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> prescriptionId.equals(t.getPrescriptionId()) && t.getCareTaskType() == type)
                .toList();
    }

    private long countTasksByPrescription(Long prescriptionId, CustomerCareTaskType type) {
        return findTasksByPrescription(prescriptionId, type).size();
    }

    private List<CrmTask> findPaymentReminders(Long installmentId) {
        return taskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> t.getCareTaskType() == CustomerCareTaskType.PAYMENT_REMINDER
                        && installmentId.equals(t.getInstallmentId()))
                .toList();
    }

    private CrmTask findSinglePaymentReminder(Long installmentId) {
        List<CrmTask> list = findPaymentReminders(installmentId);
        assertEquals(1, list.size(), "Expected exactly 1 PAYMENT_REMINDER for installmentId=" + installmentId + ", found " + list.size());
        return list.get(0);
    }

    private List<CrmTask> findLeaveTasks(Long appointmentId, Long leaveId) {
        return taskRepository.findByAppointment_AppointmentIdAndTaskTypeIn(appointmentId, CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> t.getCareTaskType() == CustomerCareTaskType.DOCTOR_LEAVE_RESCHEDULE
                        && leaveId.equals(t.getLeaveRequestId()))
                .toList();
    }

    private static String shortUid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private static void safeDelete(Runnable action) {
        try {
            action.run();
        } catch (Exception ignored) {
        }
    }
}
