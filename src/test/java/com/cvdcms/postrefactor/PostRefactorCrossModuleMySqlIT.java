package com.cvdcms.postrefactor;

import com.cvdcms.DTO.*;
import com.cvdcms.config.ChatStompChannelInterceptor;
import com.cvdcms.config.ChatStompPrincipal;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.TreatmentPlanInstallmentVO;
import com.cvdcms.entity.vo.TreatmentPlanStageVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cross-Module Integration & Concurrency Verification Suite (Flows A, B, C, D)
 * Executed against real MySQL 8.0 (cv_dcms_post_refactor_test, port 3307).
 */
@SpringBootTest
@ActiveProfiles("postrefactor-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PostRefactorCrossModuleMySqlIT {

    private static final Long BRANCH_1_ID = 1L;
    private static final Long BRANCH_2_ID = 2L;
    private static final Long USER_INV_B1_ID = 3L;
    private static final Long USER_ACC_B1_ID = 6L;
    private static final Long USER_RECEP_B1_A_ID = 9L;
    private static final Long USER_RECEP_B1_B_ID = 10L;
    private static final Long USER_PATIENT_A_ID = 13L;
    private static final Long STAFF_DOC_B1_ID = 6L;
    private static final Long PATIENT_A_ID = 1L;
    private static final Long SUPPLIER_1_ID = 1L;

    @Autowired private BranchRepository branchRepository;
    @Autowired private PatientProfileRepository patientProfileRepository;
    @Autowired private StaffProfileRepository staffProfileRepository;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private InventoryItemRepository inventoryItemRepository;
    @Autowired private InventoryBatchRepository inventoryBatchRepository;
    @Autowired private StockMovementRepository stockMovementRepository;
    @Autowired private VisitRepository visitRepository;
    @Autowired private TreatmentPlanRepository treatmentPlanRepository;
    @Autowired private CrmTaskRepository crmTaskRepository;

    @Autowired private StockReceiptService stockReceiptService;
    @Autowired private StockIssueService stockIssueService;
    @Autowired private PrescriptionService prescriptionService;
    @Autowired private InvoiceService invoiceService;
    @Autowired private TreatmentPlanService treatmentPlanService;
    @Autowired private CustomerCareAutomationService customerCareAutomationService;
    @Autowired private CustomerCareService customerCareService;
    @Autowired private ChatService chatService;
    @Autowired private ChatStompChannelInterceptor stompChannelInterceptor;

    private static String uid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private InventoryItem createMedication(String prefix, BigDecimal sellingPrice) {
        InventoryItem item = new InventoryItem();
        item.setItemCode(prefix + "_" + uid());
        item.setItemName("CrossMod Med " + prefix);
        item.setItemType(InventoryItemType.MEDICATION);
        item.setCategoryName("Thuốc");
        item.setBaseUnit("Viên");
        item.setCostPrice(new BigDecimal("1000.00"));
        item.setSellingPrice(sellingPrice);
        item.setMinStockThreshold(new BigDecimal("5.00"));
        item.setIsPrescriptionDrug(true);
        item.setIsActive(true);
        return inventoryItemRepository.saveAndFlush(item);
    }

    private InventoryBatch createBatch(Long branchId, InventoryItem item, String batchNo, LocalDate expiry, BigDecimal qty, BatchStatus status) {
        InventoryBatch b = new InventoryBatch();
        b.setBranch(branchRepository.findById(branchId).orElseThrow());
        b.setItem(item);
        b.setSupplier(supplierRepository.findById(SUPPLIER_1_ID).orElseThrow());
        b.setBatchNumber(batchNo);
        b.setExpiryDate(expiry);
        b.setImportUnitCost(new BigDecimal("1000.00"));
        b.setQtyImported(qty);
        b.setQtyOnHand(qty);
        b.setQtyReserved(BigDecimal.ZERO);
        b.setStatus(status);
        return inventoryBatchRepository.saveAndFlush(b);
    }

    private Visit createVisit(Long branchId, VisitStatus status) {
        Visit v = new Visit();
        v.setVisitCode("VIS-XM-" + uid());
        v.setBranch(branchRepository.findById(branchId).orElseThrow());
        v.setPatientProfile(patientProfileRepository.findById(PATIENT_A_ID).orElseThrow());
        v.setPrimaryDoctor(staffProfileRepository.findById(STAFF_DOC_B1_ID).orElseThrow());
        v.setVisitType(VisitType.WALK_IN);
        v.setStatus(status);
        v.setEmrStatus(EmrCompactStatus.DRAFT);
        v.setCheckInAt(LocalDateTime.now().minusMinutes(20));
        return visitRepository.saveAndFlush(v);
    }

    // ==================== FLOW A: INVENTORY <-> PRESCRIPTION <-> BILLING ====================

    @Test
    @DisplayName("Flow A: Inventory batches (expired + near + long) -> Doctor Rx -> Medicine Invoice FEFO -> Expired/Overbuy Guard")
    void flowA_inventoryAndPrescriptionEndToEnd() {
        InventoryItem validMed = createMedication("XMA_VAL", new BigDecimal("3000.00"));
        InventoryItem expiredOnlyMed = createMedication("XMA_EXP", new BigDecimal("4000.00"));

        InventoryBatch expBatch = createBatch(BRANCH_1_ID, validMed, "XMA-EXP-" + uid(), LocalDate.now().minusDays(3), new BigDecimal("20.00"), BatchStatus.EXPIRED);
        InventoryBatch nearBatch = createBatch(BRANCH_1_ID, validMed, "XMA-NEAR-" + uid(), LocalDate.now().plusDays(15), new BigDecimal("5.00"), BatchStatus.ACTIVE);
        InventoryBatch longBatch = createBatch(BRANCH_1_ID, validMed, "XMA-LONG-" + uid(), LocalDate.now().plusDays(120), new BigDecimal("10.00"), BatchStatus.ACTIVE);
        createBatch(BRANCH_1_ID, expiredOnlyMed, "XMA-EXPONLY-" + uid(), LocalDate.now().minusDays(2), new BigDecimal("30.00"), BatchStatus.EXPIRED);

        Visit visit = createVisit(BRANCH_1_ID, VisitStatus.IN_EXAM);

        // 1. Doctor creates prescription with opt-in post-prescription care
        PrescriptionRequestDTO rxReq = PrescriptionRequestDTO.builder()
                .visitId(visit.getVisitId())
                .patientId(PATIENT_A_ID)
                .doctorId(STAFF_DOC_B1_ID)
                .diagnosisText("Viêm nha chu")
                .requirePostPrescriptionCare(true)
                .items(List.of(
                        PrescriptionItemRequestDTO.builder().medicationId(validMed.getItemId()).quantity(new BigDecimal("8")).unit("Viên").build(),
                        PrescriptionItemRequestDTO.builder().medicationId(expiredOnlyMed.getItemId()).quantity(new BigDecimal("4")).unit("Viên").build()
                ))
                .build();
        PrescriptionResponseDTO rx = prescriptionService.createPrescription(rxReq);

        // Stock must NOT be deducted on prescribe
        assertEquals(0, new BigDecimal("5.00").compareTo(inventoryBatchRepository.findById(nearBatch.getBatchId()).orElseThrow().getQtyOnHand()));
        assertEquals(0, new BigDecimal("10.00").compareTo(inventoryBatchRepository.findById(longBatch.getBatchId()).orElseThrow().getQtyOnHand()));

        // Reload visit cleanly before transitioning to WAITING_PAYMENT
        Visit refreshed = visitRepository.findById(visit.getVisitId()).orElseThrow();
        refreshed.setStatus(VisitStatus.WAITING_PAYMENT);
        visitRepository.saveAndFlush(refreshed);

        Long validRxItemId = rx.getItems().stream().filter(i -> validMed.getItemId().equals(i.getMedicationId())).findFirst().orElseThrow().getItemId();
        Long expiredRxItemId = rx.getItems().stream().filter(i -> expiredOnlyMed.getItemId().equals(i.getMedicationId())).findFirst().orElseThrow().getItemId();

        // 2. Trying to bill expired-only medication MUST be rejected and NOT deduct valid stock
        MedicineInvoiceCreateRequestDTO badInvReq = new MedicineInvoiceCreateRequestDTO(
                rx.getPrescriptionId(), "Test expired med",
                List.of(new MedicineInvoiceCreateRequestDTO.Item(expiredRxItemId, new BigDecimal("2"))));
        assertThrows(Exception.class, () -> invoiceService.createMedicineInvoice(badInvReq, USER_ACC_B1_ID));

        // 3. Billing 8 units succeeds via FEFO: 5 from nearBatch (OUT_OF_STOCK) + 3 from longBatch (7 left); expiredBatch untouched (20)
        MedicineInvoiceCreateRequestDTO validInvReq = new MedicineInvoiceCreateRequestDTO(
                rx.getPrescriptionId(), "Flow A purchase",
                List.of(new MedicineInvoiceCreateRequestDTO.Item(validRxItemId, new BigDecimal("8"))));
        Invoice medInvoice = invoiceService.createMedicineInvoice(validInvReq, USER_ACC_B1_ID);
        assertEquals(InvoiceType.MEDICINE, medInvoice.getInvoiceType());
        assertEquals(0, new BigDecimal("24000.00").compareTo(medInvoice.getTotalAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(inventoryBatchRepository.findById(nearBatch.getBatchId()).orElseThrow().getQtyOnHand()));
        assertEquals(BatchStatus.OUT_OF_STOCK, inventoryBatchRepository.findById(nearBatch.getBatchId()).orElseThrow().getStatus());
        assertEquals(0, new BigDecimal("7.00").compareTo(inventoryBatchRepository.findById(longBatch.getBatchId()).orElseThrow().getQtyOnHand()));
        assertEquals(0, new BigDecimal("20.00").compareTo(inventoryBatchRepository.findById(expBatch.getBatchId()).orElseThrow().getQtyOnHand()));

        // Verify PRESCRIPTION_DISPENSE ledger entries reconcile exactly to -8.00
        List<StockMovement> movements = stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", rx.getPrescriptionId());
        BigDecimal net = movements.stream().map(StockMovement::getQtyChange).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("-8.00").compareTo(net));
    }

    // ==================== FLOW B: PAYMENT <-> CSKH AUTO-SYNC & RECONCILIATION ====================

    @Test
    @DisplayName("Flow B: TreatmentPlan Installment -> Reminder Task -> Partial Payment (stays open, notes updated) -> Full Payment (auto COMPLETED) -> Reconciliation (0 duplicates)")
    void flowB_paymentAndCskhEndToEnd() {
        Visit visit = createVisit(BRANCH_1_ID, VisitStatus.COMPLETED);

        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanCode("KHDT-XMB-" + uid());
        plan.setPatientProfile(patientProfileRepository.findById(PATIENT_A_ID).orElseThrow());
        plan.setBranch(branchRepository.findById(BRANCH_1_ID).orElseThrow());
        plan.setVisit(visit);
        plan.setDoctor(staffProfileRepository.findById(STAFF_DOC_B1_ID).orElseThrow());
        plan.setPlanName("Flow B Implant Plan");
        plan.setIsInstallment(true);
        plan.setSentToAccounting(true);
        plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);
        plan.setFinalEstimatedCost(new BigDecimal("6000000.00"));
        plan.setTotalPaidAmount(BigDecimal.ZERO);
        plan.setStartDate(LocalDate.now());

        long instId = 980000L + ThreadLocalRandom.current().nextInt(10000);
        TreatmentPlanStageVO st = new TreatmentPlanStageVO();
        st.setStageId(instId - 100);
        st.setStageOrder(1);
        st.setStageName("Giai đoạn 1");
        st.setExpectedEndDate(LocalDate.now());
        st.setStatus(TreatmentPlanStageStatus.IN_PROGRESS);
        plan.setStages(new ArrayList<>(List.of(st)));

        TreatmentPlanInstallmentVO inst = new TreatmentPlanInstallmentVO();
        inst.setInstallmentId(instId);
        inst.setStageId(st.getStageId());
        inst.setInstallmentOrder(1);
        inst.setPhaseName("Đợt 1 Flow B");
        inst.setExpectedDate(LocalDate.now());
        inst.setExpectedAmount(new BigDecimal("6000000.00"));
        inst.setPaidAmount(BigDecimal.ZERO);
        inst.setStatus(TreatmentPlanInstallmentStatus.PENDING);
        plan.setInstallments(new ArrayList<>(List.of(inst)));
        plan = treatmentPlanRepository.saveAndFlush(plan);

        // 1. Trigger installment reminder generation
        customerCareAutomationService.reconcileInstallmentsForPlan(plan.getPlanId());
        List<CrmTask> tasks = crmTaskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> instId == (t.getInstallmentId() != null ? t.getInstallmentId() : -1L))
                .toList();
        assertEquals(1, tasks.size());
        assertEquals(CustomerCareTaskStatus.PENDING, tasks.get(0).getCareStatus());

        // 2. Accountant records PARTIAL payment (2,500,000 / 6,000,000)
        InstallmentPaymentRequestDTO partialReq = new InstallmentPaymentRequestDTO();
        partialReq.setPlanId(plan.getPlanId());
        partialReq.setAmount(new BigDecimal("2500000.00"));
        partialReq.setPaymentMethod(PaymentMethod.CASH);
        partialReq.setIdempotencyKey("XM-B-PART-" + uid());
        partialReq.setNotes("Thu đợt 1 phần 1");
        treatmentPlanService.recordInstallmentPayment(plan.getPlanId(), partialReq, USER_ACC_B1_ID);

        CrmTask afterPartial = crmTaskRepository.findById(tasks.get(0).getTaskId()).orElseThrow();
        assertNotEquals(CustomerCareTaskStatus.COMPLETED, afterPartial.getCareStatus(), "Partial payment must NOT auto-complete task");
        assertTrue(afterPartial.getNotes() != null
                        && (afterPartial.getNotes().contains("3,500,000") || afterPartial.getNotes().contains("3.500.000")),
                "Task notes must reflect updated remaining debt 3,500,000, got: " + afterPartial.getNotes());

        // 3. Accountant records REMAINING payment (3,500,000) -> auto-completes via post-commit proxy
        InstallmentPaymentRequestDTO fullReq = new InstallmentPaymentRequestDTO();
        fullReq.setPlanId(plan.getPlanId());
        fullReq.setAmount(new BigDecimal("3500000.00"));
        fullReq.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
        fullReq.setIdempotencyKey("XM-B-FULL-" + uid());
        fullReq.setNotes("Thu đủ đợt 1");
        treatmentPlanService.recordInstallmentPayment(plan.getPlanId(), fullReq, USER_ACC_B1_ID);

        CrmTask afterFull = crmTaskRepository.findById(tasks.get(0).getTaskId()).orElseThrow();
        assertEquals(CustomerCareTaskStatus.COMPLETED, afterFull.getCareStatus(), "Full payment must auto-complete PAYMENT_REMINDER");
        assertNotNull(afterFull.getCompletedAt());

        // 4. Re-run reconciliation repeatedly -> MUST NOT create duplicates or reopen
        customerCareAutomationService.reconcileInstallmentsForPlan(plan.getPlanId());
        customerCareAutomationService.reconcileDueInstallments();
        long countAfterReconcile = crmTaskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> instId == (t.getInstallmentId() != null ? t.getInstallmentId() : -1L))
                .count();
        assertEquals(1L, countAfterReconcile);
    }

    // ==================== FLOW C: CSKH <-> CHATBOX & SHARED STOMP AUTH ====================

    @Test
    @DisplayName("Flow C: CSKH task handling + Patient/Staff Chatbox messaging + Shared STOMP branch/role authorization")
    @SuppressWarnings("unchecked")
    void flowC_cskhAndChatboxCoexistenceAndSharedStompAuth() {
        // 1. Create & handle CSKH task (FAILED -> IN_PROGRESS -> CONNECTED -> COMPLETED)
        CustomerCareCreateDTO taskDto = new CustomerCareCreateDTO();
        taskDto.setBranchId(BRANCH_1_ID);
        taskDto.setProfileId(PATIENT_A_ID);
        taskDto.setTaskType(CustomerCareTaskType.POST_TREATMENT_FOLLOWUP.name());
        taskDto.setDueDate(LocalDate.now().plusDays(11));
        taskDto.setNotes("Flow C follow-up " + uid());
        CustomerCareTaskDTO createdTask = customerCareService.createTask(taskDto, USER_RECEP_B1_A_ID);
        try {
            CustomerCareInteractionCreateDTO failCall = new CustomerCareInteractionCreateDTO();
            failCall.setChannel(InteractionChannel.PHONE_CALL.name());
            failCall.setContactResult(ContactResult.FAILED.name());
            failCall.setNotes("Không nghe máy lần 1");
            customerCareService.recordInteraction(createdTask.getTaskId(), failCall, USER_RECEP_B1_A_ID);
            assertEquals(CustomerCareTaskStatus.IN_PROGRESS,
                    crmTaskRepository.findById(createdTask.getTaskId()).orElseThrow().getCareStatus());

            // 2. Patient & Receptionist exchange messages in Chatbox
            Map<String, Object> widgetData = chatService.getOrInitMyWidgetConversation(USER_PATIENT_A_ID);
            Long convId = ((Number) widgetData.get("conversationId")).longValue();
            assertNotNull(convId);

            ChatSendRequestDTO pReq = new ChatSendRequestDTO();
            pReq.setConversationId(convId);
            pReq.setMessageText("Flow C patient msg " + uid());
            pReq.setClientMessageId("XM-C-P-" + uid());
            ChatMessageDTO patientMsg = chatService.sendMessage(USER_PATIENT_A_ID, pReq);

            ChatSendRequestDTO sReq = new ChatSendRequestDTO();
            sReq.setConversationId(convId);
            sReq.setMessageText("Flow C staff reply " + uid());
            sReq.setClientMessageId("XM-C-S-" + uid());
            ChatMessageDTO staffReply = chatService.sendMessage(USER_RECEP_B1_A_ID, sReq);

            Map<String, Object> msgPayload = chatService.getConversationMessages(USER_PATIENT_A_ID, convId);
            List<ChatMessageDTO> reloaded = (List<ChatMessageDTO>) msgPayload.get("messages");
            assertTrue(reloaded.stream().anyMatch(m -> m.getMessageId().equals(patientMsg.getMessageId())));
            assertTrue(reloaded.stream().anyMatch(m -> m.getMessageId().equals(staffReply.getMessageId())));

            // 3. Complete CSKH task
            CustomerCareInteractionCreateDTO okCall = new CustomerCareInteractionCreateDTO();
            okCall.setChannel(InteractionChannel.ZALO.name());
            okCall.setContactResult(ContactResult.CONNECTED.name());
            okCall.setNotes("Đã trao đổi qua chat");
            customerCareService.recordInteraction(createdTask.getTaskId(), okCall, USER_RECEP_B1_A_ID);
            assertEquals(CustomerCareTaskStatus.COMPLETED,
                    crmTaskRepository.findById(createdTask.getTaskId()).orElseThrow().getCareStatus());
        } finally {
            crmTaskRepository.deleteById(createdTask.getTaskId());
        }

        // 4. Verify shared STOMP authorization across BOTH CSKH and Chat topics
        MessageChannel dummyChannel = (msg, timeout) -> true;
        assertDoesNotThrow(() -> stompChannelInterceptor.preSend(stompSubscribe(USER_RECEP_B1_A_ID, "/topic/customer-care/branch/1"), dummyChannel));
        assertDoesNotThrow(() -> stompChannelInterceptor.preSend(stompSubscribe(USER_RECEP_B1_A_ID, "/topic/chat/branch/1"), dummyChannel));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.preSend(stompSubscribe(USER_RECEP_B1_A_ID, "/topic/customer-care/branch/2"), dummyChannel));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.preSend(stompSubscribe(USER_INV_B1_ID, "/topic/customer-care/branch/1"), dummyChannel));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.preSend(stompSubscribe(USER_INV_B1_ID, "/topic/chat/branch/1"), dummyChannel));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.preSend(stompSubscribe(USER_ACC_B1_ID, "/topic/customer-care/branch/1"), dummyChannel));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.preSend(stompSubscribe(2L, "/topic/customer-care/branch/2"), dummyChannel));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.preSend(stompSubscribe(2L, "/topic/customer-care/admin"), dummyChannel));
    }

    private Message<?> stompSubscribe(Long userId, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setUser(new ChatStompPrincipal(userId, "user_" + userId));
        accessor.setSessionId("xm-sess-" + userId);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    // ==================== FLOW D: CROSS-MODULE CONCURRENCY & SCHEDULER RACE ====================

    @Test
    @DisplayName("Flow D1: Concurrent stock receipt + issue + transfer on same item -> 0 deadlocks, exact ledger reconciliation")
    void flowD1_concurrentInventoryReceiptIssueTransfer() throws Exception {
        InventoryItem item = createMedication("XMD_INV", new BigDecimal("2000.00"));
        String batchNo = "XMD-B-" + uid();
        LocalDate exp = LocalDate.now().plusDays(120);
        InventoryBatch batch = createBatch(BRANCH_1_ID, item, batchNo, exp, new BigDecimal("50.00"), BatchStatus.ACTIVE);

        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger issuedQty = new AtomicInteger(0);
        AtomicInteger receivedQty = new AtomicInteger(0);
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    if (idx < 3) {
                        StockIssueCreateDTO dto = new StockIssueCreateDTO();
                        dto.setBranchId(BRANCH_1_ID);
                        dto.setIssueType("INTERNAL_USE");
                        dto.setIssueDate(LocalDate.now());
                        StockIssueCreateDTO.Item line = new StockIssueCreateDTO.Item();
                        line.setMaterialId(item.getItemId());
                        line.setQuantity(new BigDecimal("10"));
                        dto.setItems(List.of(line));
                        stockIssueService.create(dto, USER_INV_B1_ID);
                        issuedQty.addAndGet(10);
                    } else if (idx < 5) {
                        StockIssueCreateDTO dto = new StockIssueCreateDTO();
                        dto.setBranchId(BRANCH_1_ID);
                        dto.setDestinationBranchId(BRANCH_2_ID);
                        dto.setIssueType("TRANSFER");
                        dto.setIssueDate(LocalDate.now());
                        StockIssueCreateDTO.Item line = new StockIssueCreateDTO.Item();
                        line.setMaterialId(item.getItemId());
                        line.setQuantity(new BigDecimal("5"));
                        dto.setItems(List.of(line));
                        stockIssueService.create(dto, USER_INV_B1_ID);
                        issuedQty.addAndGet(5);
                    } else {
                        StockReceiptCreateDTO dto = new StockReceiptCreateDTO();
                        dto.setBranchId(BRANCH_1_ID);
                        dto.setSupplierId(SUPPLIER_1_ID);
                        dto.setReceiptDate(LocalDate.now());
                        dto.setAttachmentUrl("/uploads/invoices/xmd-conc.pdf");
                        StockReceiptCreateDTO.Item line = new StockReceiptCreateDTO.Item();
                        line.setMaterialId(item.getItemId());
                        line.setBatchNumber(batchNo);
                        line.setExpiryDate(exp);
                        line.setQuantity(new BigDecimal("20"));
                        line.setUnitPrice(new BigDecimal("1000.00"));
                        dto.setItems(List.of(line));
                        stockReceiptService.create(dto, USER_INV_B1_ID);
                        receivedQty.addAndGet(20);
                    }
                } catch (Throwable t) {
                    unexpected.add(t);
                }
            }));
        }
        assertTrue(ready.await(10, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertTrue(unexpected.isEmpty(), "Zero deadlocks/errors expected in concurrent stock ops, got: " + unexpected);
        BigDecimal expectedB1 = new BigDecimal("50.00").add(BigDecimal.valueOf(receivedQty.get())).subtract(BigDecimal.valueOf(issuedQty.get()));
        BigDecimal actualB1 = inventoryBatchRepository.findById(batch.getBatchId()).orElseThrow().getQtyOnHand();
        assertEquals(0, expectedB1.compareTo(actualB1), "Branch 1 batch qty must reconcile exactly");
        BigDecimal actualB2 = inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_2_ID, item.getItemId());
        assertEquals(0, new BigDecimal("10.00").compareTo(actualB2), "Branch 2 destination batch must receive exact 10 transferred units");
    }

    @Test
    @DisplayName("Flow D2: Scheduler catchUp/reconcile racing with Accountant full installment payment & Receptionist CSKH handling")
    void flowD2_schedulerRacingWithAccountantPaymentAndReceptionist() throws Exception {
        Visit visit = createVisit(BRANCH_1_ID, VisitStatus.COMPLETED);
        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanCode("KHDT-XMD2-" + uid());
        plan.setPatientProfile(patientProfileRepository.findById(PATIENT_A_ID).orElseThrow());
        plan.setBranch(branchRepository.findById(BRANCH_1_ID).orElseThrow());
        plan.setVisit(visit);
        plan.setDoctor(staffProfileRepository.findById(STAFF_DOC_B1_ID).orElseThrow());
        plan.setPlanName("Flow D2 Concurrency Plan");
        plan.setIsInstallment(true);
        plan.setSentToAccounting(true);
        plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);
        plan.setFinalEstimatedCost(new BigDecimal("2000000.00"));
        plan.setTotalPaidAmount(BigDecimal.ZERO);
        plan.setStartDate(LocalDate.now());

        long instId = 990000L + ThreadLocalRandom.current().nextInt(9000);
        TreatmentPlanInstallmentVO inst = new TreatmentPlanInstallmentVO();
        inst.setInstallmentId(instId);
        inst.setInstallmentOrder(1);
        inst.setPhaseName("Đợt 1 D2");
        inst.setExpectedDate(LocalDate.now());
        inst.setExpectedAmount(new BigDecimal("2000000.00"));
        inst.setPaidAmount(BigDecimal.ZERO);
        inst.setStatus(TreatmentPlanInstallmentStatus.PENDING);
        plan.setInstallments(new ArrayList<>(List.of(inst)));
        final Long planId = treatmentPlanRepository.saveAndFlush(plan).getPlanId();

        customerCareAutomationService.reconcileInstallmentsForPlan(planId);

        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    if (idx == 0) {
                        InstallmentPaymentRequestDTO payReq = new InstallmentPaymentRequestDTO();
                        payReq.setPlanId(planId);
                        payReq.setAmount(new BigDecimal("2000000.00"));
                        payReq.setPaymentMethod(PaymentMethod.CASH);
                        payReq.setIdempotencyKey("XM-D2-PAY-" + uid());
                        payReq.setNotes("D2 full pay");
                        treatmentPlanService.recordInstallmentPayment(planId, payReq, USER_ACC_B1_ID);
                    } else if (idx < 4) {
                        customerCareAutomationService.reconcileInstallmentsForPlan(planId);
                    } else {
                        customerCareAutomationService.reconcileDueInstallments();
                    }
                } catch (Throwable t) {
                    errors.add(t);
                }
            }));
        }
        assertTrue(ready.await(10, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertTrue(errors.isEmpty(), "Zero deadlocks/exceptions expected during scheduler + payment race, got: " + errors);
        customerCareAutomationService.reconcileInstallmentsForPlan(planId);

        List<CrmTask> finalTasks = crmTaskRepository.findByTaskTypeIn(CrmTaskRepository.CUSTOMER_CARE_TYPES).stream()
                .filter(t -> instId == (t.getInstallmentId() != null ? t.getInstallmentId() : -1L))
                .toList();
        assertEquals(1, finalTasks.size(), "Must have EXACTLY 1 PAYMENT_REMINDER task after concurrent race");
        assertEquals(CustomerCareTaskStatus.COMPLETED, finalTasks.get(0).getCareStatus(),
                "Task must end COMPLETED after full payment");
    }

    @Test
    @DisplayName("Flow D3: Two receptionists concurrently processing the same CSKH task -> 0 crashes, consistent final status")
    void flowD3_twoStaffConcurrentlyHandlingSameCskhTask() throws Exception {
        CustomerCareCreateDTO taskDto = new CustomerCareCreateDTO();
        taskDto.setBranchId(BRANCH_1_ID);
        taskDto.setProfileId(PATIENT_A_ID);
        taskDto.setTaskType(CustomerCareTaskType.POST_TREATMENT_FOLLOWUP.name());
        taskDto.setDueDate(LocalDate.now().plusDays(12));
        taskDto.setNotes("Flow D3 concurrent staff task " + uid());
        final Long taskId = customerCareService.createTask(taskDto, USER_RECEP_B1_A_ID).getTaskId();
        try {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger succeeded = new AtomicInteger(0);
            AtomicInteger conflict409 = new AtomicInteger(0);
            List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

            List<Future<?>> futures = new ArrayList<>();
            Long[] staffUsers = {USER_RECEP_B1_A_ID, USER_RECEP_B1_B_ID};
            for (int i = 0; i < 2; i++) {
                final Long staffUserId = staffUsers[i];
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        CustomerCareInteractionCreateDTO call = new CustomerCareInteractionCreateDTO();
                        call.setChannel(InteractionChannel.PHONE_CALL.name());
                        call.setContactResult(ContactResult.CONNECTED.name());
                        call.setNotes("Completed by user " + staffUserId);
                        customerCareService.recordInteraction(taskId, call, staffUserId);
                        succeeded.incrementAndGet();
                    } catch (org.springframework.web.server.ResponseStatusException ex) {
                        if (ex.getStatusCode().value() == 409) {
                            conflict409.incrementAndGet();
                        } else {
                            unexpected.add(ex);
                        }
                    } catch (Throwable t) {
                        unexpected.add(t);
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
            pool.shutdownNow();

            assertTrue(unexpected.isEmpty(), "Zero deadlocks/500 errors expected when 2 staff handle same task, got: " + unexpected);
            assertTrue(succeeded.get() >= 1, "At least 1 staff completion must succeed");
            CrmTask finalTask = crmTaskRepository.findById(taskId).orElseThrow();
            assertEquals(CustomerCareTaskStatus.COMPLETED, finalTask.getCareStatus());
            assertFalse(finalTask.getInteractionsLog().isEmpty());
        } finally {
            crmTaskRepository.deleteById(taskId);
        }
    }
}
