package com.cvdcms.service;

import com.cvdcms.DTO.TreatmentPlanItemRequestDTO;
import com.cvdcms.DTO.TreatmentPlanRequestDTO;
import com.cvdcms.DTO.TreatmentPlanResponseDTO;
import com.cvdcms.DTO.TreatmentPlanStageRequestDTO;
import com.cvdcms.controller.DiagnosisController;
import com.cvdcms.entity.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.*;
import com.cvdcms.service.impl.TreatmentPlanServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.ui.Model;

import java.math.BigDecimal;
import com.cvdcms.entity.enums.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TreatmentPlanLogicUnitTest {

    @Mock private TreatmentPlanRepository planRepository;
    @Mock private TreatmentPlanItemRepository itemRepository;
    @Mock private PatientProfileRepository patientProfileRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private StaffProfileRepository staffProfileRepository;
    @Mock private ServiceRepository serviceRepository;
    @Mock private GeminiAiService geminiAiService;
    @Mock private PerformedServiceRepository performedServiceRepository;
    @Mock private InvoiceItemRepository invoiceItemRepository;
    private TreatmentPlanStore treatmentPlanStore;

    @Mock private DiagnosisService diagnosisService;
    @Mock private ClinicalExaminationBootstrapService examinations;
    @Mock private Icd10DiseaseService icd10DiseaseService;
    @Mock private PerformedServiceService performedServiceService;
    @Mock private PrescriptionService prescriptionService;
    @Mock private TreatmentPlanService treatmentPlanService;
    @Mock private ClinicalPhotoService clinicalPhotoService;
    @Mock private ReExaminationService reExaminationService;
    @Mock private ParaclinicalOrderService paraclinicalOrderService;
    @Mock private LaboOrderService laboOrderService;
    @Mock private SupplierRepository supplierRepository;
    @Mock private VisitRepository visitRepository;
    @Mock private UserRepository userRepository;
    @Mock private CrmTaskRepository crmTaskRepository;
    @Mock private ClinicalWorkflowService clinicalWorkflowService;

    private TreatmentPlanServiceImpl treatmentPlanServiceImpl;
    private DiagnosisController diagnosisController;

    private PatientProfile mockPatient;
    private Branch mockBranch;
    private StaffProfile mockDoctor;
    private Visit mockVisit;
    private com.cvdcms.entity.Service mockService;

    @BeforeEach
    void setUp() {
        treatmentPlanStore = new TreatmentPlanStore(planRepository, itemRepository);
        treatmentPlanServiceImpl = new TreatmentPlanServiceImpl(
                planRepository,
                itemRepository,
                patientProfileRepository,
                branchRepository,
                staffProfileRepository,
                serviceRepository,
                geminiAiService,
                performedServiceRepository,
                invoiceItemRepository,
                treatmentPlanStore
        );

        com.cvdcms.security.DoctorVisitAccess doctorVisitAccess = org.mockito.Mockito.mock(com.cvdcms.security.DoctorVisitAccess.class);
        lenient().when(doctorVisitAccess.isBranchAllowed(any(), any())).thenReturn(true);

        diagnosisController = new DiagnosisController(
                diagnosisService,
                examinations,
                icd10DiseaseService,
                performedServiceService,
                prescriptionService,
                treatmentPlanService,
                clinicalPhotoService,
                reExaminationService,
                paraclinicalOrderService,
                laboOrderService,
                supplierRepository,
                visitRepository,
                patientProfileRepository,
                branchRepository,
                staffProfileRepository,
                userRepository,
                crmTaskRepository,
                doctorVisitAccess,
                clinicalWorkflowService
        );

        mockPatient = new PatientProfile();
        mockPatient.setProfileId(8L);
        mockPatient.setFullName("Nguyễn Văn An");

        mockBranch = new Branch();
        mockBranch.setBranchId(1L);
        mockBranch.setBranchName("Cơ sở Cường Việt");

        mockDoctor = new StaffProfile();
        mockDoctor.setStaffId(2L);
        mockDoctor.setFullName("BS. CK1 Lê Hoàng Nam");

        mockVisit = new Visit();
        mockVisit.setVisitId(8L);
        mockVisit.setPatientProfile(mockPatient);
        mockVisit.setBranch(mockBranch);
        mockVisit.setPrimaryDoctor(mockDoctor);

        mockService = new com.cvdcms.entity.Service();
        mockService.setServiceId(10L);
        mockService.setServiceName("Trám răng thẩm mỹ Composite");
        mockService.setBasePrice(new BigDecimal("300000"));
    }

    @Test
    @DisplayName("Kiểm tra Controller showCreateTreatmentPlanPage trả về đúng view và nạp model đầy đủ")
    void testShowCreateTreatmentPlanPage() {
        when(diagnosisService.getVisitOrThrow(8L)).thenReturn(mockVisit);
        when(diagnosisService.getDiagnosesByVisitId(8L)).thenReturn(Collections.emptyList());
        when(performedServiceService.getAllActiveServices()).thenReturn(Collections.emptyList());
        lenient().when(performedServiceService.getAvailableDoctors()).thenReturn(List.of(mockDoctor));
        when(visitRepository.findAll()).thenReturn(List.of(mockVisit));

        Model model = new ConcurrentModel();
        String view = diagnosisController.showCreateTreatmentPlanPage(8L, null, model);

        assertEquals("doctor/treatment-plan-create", view);
        assertTrue(model.containsAttribute("visit"));
        assertTrue(model.containsAttribute("patient"));
        assertTrue(model.containsAttribute("diagnoses"));
        assertTrue(model.containsAttribute("activeServices"));
        assertTrue(model.containsAttribute("activeServicesJson"));
        assertTrue(model.containsAttribute("doctors"));
    }

    @Test
    @DisplayName("Kiểm tra Lưu Phác đồ đa chẩn đoán: Tính đúng tổng tiền theo công thức Đơn giá x Số răng")
    void testCreateTreatmentPlanWithMultipleDiagnosesAndServices() {
        when(patientProfileRepository.findById(8L)).thenReturn(Optional.of(mockPatient));
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findById(2L)).thenReturn(Optional.of(mockDoctor));
        when(serviceRepository.findAll()).thenReturn(List.of(mockService));

        when(planRepository.save(any(TreatmentPlan.class))).thenAnswer(invocation -> {
            TreatmentPlan p = invocation.getArgument(0);
            p.setPlanId(101L);
            return p;
        });

        TreatmentPlanItemRequestDTO item1 = TreatmentPlanItemRequestDTO.builder()
                .serviceId(10L)
                .customServiceName("Trám răng Composite Xoang I Mặt O")
                .toothNumbers("41, 42")
                .quantity(new BigDecimal("2"))
                .estimatedPrice(new BigDecimal("300000"))
                .status("PLANNED")
                .notes("Mặt O")
                .build();

        TreatmentPlanItemRequestDTO item2 = TreatmentPlanItemRequestDTO.builder()
                .serviceId(10L)
                .customServiceName("Phẫu thuật nhổ răng khôn Piezotome")
                .toothNumbers("38")
                .quantity(new BigDecimal("1"))
                .estimatedPrice(new BigDecimal("2500000"))
                .status("PLANNED")
                .notes("Răng khôn mọc kẹt")
                .build();

        TreatmentPlanStageRequestDTO stage1 = TreatmentPlanStageRequestDTO.builder()
                .stageOrder(1)
                .stageName("Giai đoạn 1: Sửa soạn & Trám phục hồi + Nhổ răng")
                .estimatedDaysFromStart(0)
                .description("2 thủ thuật")
                .status("PENDING")
                .items(List.of(item1, item2))
                .build();

        TreatmentPlanRequestDTO request = TreatmentPlanRequestDTO.builder()
                .patientId(8L)
                .branchId(1L)
                .doctorId(2L)
                .planName("Phác đồ điều trị: Sâu men răng (R-41, 42) & Răng khôn (R-38)")
                .diagnosisText("[K02.0] Sâu men răng (R-41, 42) | [K01.1] Răng khôn mọc lệch (R-38)")
                .totalEstimatedCost(new BigDecimal("3100000"))
                .finalEstimatedCost(new BigDecimal("3100000"))
                .status("ACCEPTED")
                .startDate("2026-10-30")
                .expectedEndDate("2027-01-30")
                .notes("Lộ trình chuẩn hóa theo chẩn đoán")
                .stages(List.of(stage1))
                .build();

        TreatmentPlanResponseDTO response = treatmentPlanServiceImpl.createPlan(request);

        assertNotNull(response);
        assertEquals(101L, response.getPlanId());
        assertEquals("Phác đồ điều trị: Sâu men răng (R-41, 42) & Răng khôn (R-38)", response.getPlanName());
        assertEquals("ACCEPTED", response.getStatus());

        // Tổng tiền được tính từ 600,000 + 2,500,000 = 3,100,000 đ
        assertEquals(0, new BigDecimal("3100000").compareTo(response.getTotalEstimatedCost()));

        // Kiểm tra lưu cascade
        verify(planRepository, times(1)).save(any(TreatmentPlan.class));
    }

    @Test
    @DisplayName("FT15->FT16: HoÃ n thÃ nh 1/2 giai Ä‘oáº¡n (50%) thÃ¬ tráº¡ng thÃ¡i káº¿ hoáº¡ch pháº£i lÃ  IN_PROGRESS, khÃ´ng Ä‘Æ°á»£c COMPLETED")
    void testSyncPlanProgressAndStatus_HalfCompleted_ShouldBeInProgress() {
        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanId(2L);
        plan.setStatus(TreatmentPlanStatus.COMPLETED);
        plan.setStages(new ArrayList<>());

        com.cvdcms.entity.vo.TreatmentPlanStageVO stage1 = new com.cvdcms.entity.vo.TreatmentPlanStageVO();
        stage1.setStageId(5L);
        stage1.setStageOrder(1);
        stage1.setPlan(plan);
        stage1.setStatus(TreatmentPlanStageStatus.PENDING);

        TreatmentPlanItem item1 = new TreatmentPlanItem();
        item1.setPlanItemId(5L);
        item1.setPlan(plan);
        item1.setStageOrder(1);
        item1.setStage(stage1);
        item1.setStatus(TreatmentPlanItemStatus.PLANNED);

        com.cvdcms.entity.vo.TreatmentPlanStageVO stage2 = new com.cvdcms.entity.vo.TreatmentPlanStageVO();
        stage2.setStageId(6L);
        stage2.setStageOrder(2);
        stage2.setPlan(plan);
        stage2.setStatus(TreatmentPlanStageStatus.COMPLETED);

        TreatmentPlanItem item2 = new TreatmentPlanItem();
        item2.setPlanItemId(6L);
        item2.setPlan(plan);
        item2.setStageOrder(2);
        item2.setStage(stage2);
        item2.setStatus(TreatmentPlanItemStatus.COMPLETED);

        stage1.setItems(List.of(item1));
        stage2.setItems(List.of(item2));
        plan.getStages().add(stage1);
        plan.getStages().add(stage2);
        plan.syncItemsFromStages();

        when(planRepository.findById(2L)).thenReturn(Optional.of(plan));
        when(planRepository.findByIdWithDetails(2L)).thenReturn(Optional.of(plan));
        when(planRepository.save(any(TreatmentPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        TreatmentPlanResponseDTO result = treatmentPlanServiceImpl.syncPlanProgressAndStatus(2L);

        assertNotNull(result);
        assertEquals(2, result.getTotalStages());
        assertEquals(1, result.getCompletedStages());
        assertEquals(50, result.getProgressPercent());
        assertEquals("IN_PROGRESS", result.getStatus(), "Káº¿ hoáº¡ch 50% tiáº¿n Ä‘á»™ pháº£i á»Ÿ tráº¡ng thÃ¡i IN_PROGRESS");
    }

    @Test
    @DisplayName("FT15->FT16: HoÃ n tÃ¡c bÆ°á»›c vá» PLANNED khi chÆ°a láº­p HÄ thÃ¬ tá»± Ä‘á»™ng CANCELLED dá»‹ch vá»¥ thá»±c hiá»‡n")
    void testRevertItemStatus_CancelsUnbilledPerformedService() {
        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanId(2L);
        plan.setStatus(TreatmentPlanStatus.IN_PROGRESS);

        com.cvdcms.entity.vo.TreatmentPlanStageVO stage = new com.cvdcms.entity.vo.TreatmentPlanStageVO();
        stage.setStageId(5L);
        stage.setStageOrder(1);
        stage.setPlan(plan);
        stage.setStatus(TreatmentPlanStageStatus.IN_PROGRESS);

        TreatmentPlanItem item = new TreatmentPlanItem();
        item.setPlanItemId(5L);
        item.setPlan(plan);
        item.setStageOrder(1);
        item.setStage(stage);
        item.setStatus(TreatmentPlanItemStatus.COMPLETED);
        stage.setItems(new ArrayList<>(List.of(item)));
        plan.setStages(new ArrayList<>(List.of(stage)));
        plan.syncItemsFromStages();

        PerformedService ps = new PerformedService();
        ps.setPerformedId(24L);
        ps.setStatus(PerformedServiceStatus.COMPLETED);
        ps.setPlanItem(item);

        when(itemRepository.findById(5L)).thenReturn(Optional.of(item));
        when(performedServiceRepository.findByPlanItem_PlanItemIdAndStatusNot(5L, PerformedServiceStatus.CANCELLED))
                .thenReturn(List.of(ps));
        when(invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(24L)).thenReturn(false);
        when(planRepository.findById(2L)).thenReturn(Optional.of(plan));
        when(planRepository.findByIdWithDetails(2L)).thenReturn(Optional.of(plan));
        when(planRepository.save(any(TreatmentPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        treatmentPlanServiceImpl.updateItemStatus(5L, "PLANNED");

        assertEquals(TreatmentPlanItemStatus.PLANNED, item.getStatus());
        assertEquals(PerformedServiceStatus.CANCELLED, ps.getStatus(), "Báº£n ghi FT16 chÆ°a láº­p hÃ³a Ä‘Æ¡n pháº£i bá»‹ CANCELLED khi hoÃ n tÃ¡c");
        verify(performedServiceRepository, times(1)).save(ps);
    }

    @Test
    @DisplayName("FT15->FT16: Cháº·n hoÃ n tÃ¡c bÆ°á»›c KHDT náº¿u dá»‹ch vá»¥ Ä‘Ã£ Ä‘Æ°á»£c láº­p hÃ³a Ä‘Æ¡n")
    void testRevertItemStatus_BlockedWhenAlreadyBilled() {
        TreatmentPlanItem item = new TreatmentPlanItem();
        item.setPlanItemId(6L);
        item.setStatus(TreatmentPlanItemStatus.COMPLETED);

        PerformedService ps = new PerformedService();
        ps.setPerformedId(23L);
        ps.setStatus(PerformedServiceStatus.COMPLETED);
        ps.setPlanItem(item);

        when(itemRepository.findById(6L)).thenReturn(Optional.of(item));
        when(performedServiceRepository.findByPlanItem_PlanItemIdAndStatusNot(6L, PerformedServiceStatus.CANCELLED))
                .thenReturn(List.of(ps));
        when(invoiceItemRepository.existsByPerformedIdAndInvoiceNotCancelled(23L)).thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            treatmentPlanServiceImpl.updateItemStatus(6L, "PLANNED");
        });

        assertNotNull(ex.getMessage());
    }

    @Test
    @DisplayName("CV-DCMS - Lập kế hoạch điều trị niềng răng 25 triệu với lộ trình chia đợt")
    void testCreateTreatmentPlanWithInstallments() {
        when(patientProfileRepository.findById(1L)).thenReturn(Optional.of(mockPatient));
        when(branchRepository.findById(10L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findById(5L)).thenReturn(Optional.of(mockDoctor));
        when(planRepository.save(any(TreatmentPlan.class))).thenAnswer(invocation -> {
            TreatmentPlan p = invocation.getArgument(0);
            p.setPlanId(100L);
            return p;
        });

        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        java.time.LocalDate today = java.time.LocalDate.now();
        TreatmentPlanRequestDTO req = TreatmentPlanRequestDTO.builder()
                .patientId(1L)
                .branchId(10L)
                .doctorId(5L)
                .planName("Niềng răng mắc cài kim loại cao cấp")
                .totalEstimatedCost(new BigDecimal("25000000"))
                .finalEstimatedCost(new BigDecimal("25000000"))
                .isInstallment(true)
                .installments(List.of(
                        com.cvdcms.DTO.TreatmentPlanInstallmentDTO.builder()
                                .installmentOrder(1)
                                .phaseName("Đợt 1: Gắn mắc cài 2 hàm")
                                .expectedAmount(new BigDecimal("7000000"))
                                .expectedDate(today.plusMonths(1).format(fmt))
                                .build(),
                        com.cvdcms.DTO.TreatmentPlanInstallmentDTO.builder()
                                .installmentOrder(2)
                                .phaseName("Đợt 2: Tái khám siết răng tháng 1")
                                .expectedAmount(new BigDecimal("2000000"))
                                .expectedDate(today.plusMonths(2).format(fmt))
                                .build(),
                        com.cvdcms.DTO.TreatmentPlanInstallmentDTO.builder()
                                .installmentOrder(3)
                                .phaseName("Đợt 3: Tái khám siết răng tháng 2")
                                .expectedAmount(new BigDecimal("2000000"))
                                .expectedDate(today.plusMonths(3).format(fmt))
                                .build()
                ))
                .build();

        TreatmentPlanResponseDTO response = treatmentPlanServiceImpl.createPlan(req);

        assertNotNull(response);
        assertEquals(new BigDecimal("25000000"), response.getFinalEstimatedCost());
        assertTrue(response.getIsInstallment());
        assertEquals(3, response.getInstallments().size());
        assertEquals(BigDecimal.ZERO, response.getTotalPaidAmount());
        assertEquals(new BigDecimal("25000000"), response.getRemainingCost());
        assertEquals("PENDING", response.getInstallments().get(0).getStatus());
        assertEquals("Đợt 1: Gắn mắc cài 2 hàm", response.getNextInstallment().getPhaseName());
    }

    @Test
    @DisplayName("CV-DCMS - Thanh toán đợt linh hoạt (không fix cứng), tự động bù trừ lũy kế các đợt")
    void testRecordInstallmentPaymentFlexibleCascade() {
        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanId(200L);
        plan.setPlanCode("KHDT-NIENG-RANG");
        plan.setPlanName("Niềng răng chỉnh nha 25 triệu");
        plan.setTotalEstimatedCost(new BigDecimal("25000000"));
        plan.setFinalEstimatedCost(new BigDecimal("25000000"));
        plan.setIsInstallment(true);
        plan.setTotalPaidAmount(BigDecimal.ZERO);

        com.cvdcms.entity.vo.TreatmentPlanInstallmentVO i1 = new com.cvdcms.entity.vo.TreatmentPlanInstallmentVO();
        i1.setInstallmentId(1L);
        i1.setInstallmentOrder(1);
        i1.setPhaseName("Đợt 1: Đóng ban đầu");
        i1.setExpectedAmount(new BigDecimal("5000000"));
        i1.setPaidAmount(BigDecimal.ZERO);
        i1.setStatus(TreatmentPlanInstallmentStatus.PENDING);
        i1.setPlan(plan);

        com.cvdcms.entity.vo.TreatmentPlanInstallmentVO i2 = new com.cvdcms.entity.vo.TreatmentPlanInstallmentVO();
        i2.setInstallmentId(2L);
        i2.setInstallmentOrder(2);
        i2.setPhaseName("Đợt 2: Siết răng tháng 1");
        i2.setExpectedAmount(new BigDecimal("2000000"));
        i2.setPaidAmount(BigDecimal.ZERO);
        i2.setStatus(TreatmentPlanInstallmentStatus.PENDING);
        i2.setPlan(plan);

        com.cvdcms.entity.vo.TreatmentPlanInstallmentVO i3 = new com.cvdcms.entity.vo.TreatmentPlanInstallmentVO();
        i3.setInstallmentId(3L);
        i3.setInstallmentOrder(3);
        i3.setPhaseName("Đợt 3: Siết răng tháng 2");
        i3.setExpectedAmount(new BigDecimal("2000000"));
        i3.setPaidAmount(BigDecimal.ZERO);
        i3.setStatus(TreatmentPlanInstallmentStatus.PENDING);
        i3.setPlan(plan);

        plan.getInstallments().addAll(List.of(i1, i2, i3));

        when(planRepository.findByIdWithDetails(200L)).thenReturn(Optional.of(plan));
        when(planRepository.save(any(TreatmentPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        // Lần 1: Bệnh nhân đến đóng 6.000.000 đ (nhiều hơn đợt 1 là 5tr, dư 1tr tràn sang đợt 2)
        TreatmentPlanResponseDTO res1 = treatmentPlanServiceImpl.recordInstallmentPayment(
                200L, new BigDecimal("6000000"), null);

        assertEquals(new BigDecimal("6000000"), res1.getTotalPaidAmount());
        assertEquals(new BigDecimal("19000000"), res1.getRemainingCost());

        // Kiểm tra đợt 1: đủ 5tr -> PAID
        assertEquals("PAID", res1.getInstallments().get(0).getStatus());
        assertEquals(new BigDecimal("5000000"), res1.getInstallments().get(0).getPaidAmount());

        // Kiểm tra đợt 2: nhận 1tr/2tr -> PARTIAL
        assertEquals("PARTIAL", res1.getInstallments().get(1).getStatus());
        assertEquals(new BigDecimal("1000000"), res1.getInstallments().get(1).getPaidAmount());
        assertEquals(new BigDecimal("1000000"), res1.getInstallments().get(1).getRemainingAmount());

        // Kiểm tra đợt 3: chưa nhận tiền -> PENDING
        assertEquals("PENDING", res1.getInstallments().get(2).getStatus());
        assertEquals(BigDecimal.ZERO, res1.getInstallments().get(2).getPaidAmount());

        // Lần 2: Bệnh nhân đến đóng tiếp 3.000.000 đ (bù 1tr cho đợt 2 và 2tr cho đợt 3)
        TreatmentPlanResponseDTO res2 = treatmentPlanServiceImpl.recordInstallmentPayment(
                200L, new BigDecimal("3000000"), null);

        assertEquals(new BigDecimal("9000000"), res2.getTotalPaidAmount());
        assertEquals(new BigDecimal("16000000"), res2.getRemainingCost());

        // Bây giờ cả đợt 1, 2, 3 đều đã PAID
        assertEquals("PAID", res2.getInstallments().get(0).getStatus());
        assertEquals("PAID", res2.getInstallments().get(1).getStatus());
        assertEquals("PAID", res2.getInstallments().get(2).getStatus());
    }

    @Test
    @DisplayName("CV-DCMS - Lễ tân đánh dấu đã nhắc bệnh nhân trước lịch hẹn")
    void testMarkReminderSent() {
        TreatmentPlan plan = new TreatmentPlan();
        plan.setPlanId(300L);

        com.cvdcms.entity.vo.TreatmentPlanInstallmentVO inst = new com.cvdcms.entity.vo.TreatmentPlanInstallmentVO();
        inst.setInstallmentId(77L);
        inst.setInstallmentOrder(2);
        inst.setPhaseName("Đợt 2");
        inst.setExpectedAmount(new BigDecimal("2000000"));
        inst.setReminded(false);
        inst.setPlan(plan);
        plan.getInstallments().add(inst);

        when(planRepository.findAllWithPatientAndBranch()).thenReturn(List.of(plan));
        when(planRepository.save(any(TreatmentPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        com.cvdcms.DTO.TreatmentPlanInstallmentDTO result = treatmentPlanServiceImpl.markReminderSent(
                77L, "Đã gọi điện lúc 9h sáng, bệnh nhân xác nhận sẽ đến");

        assertTrue(result.getReminded());
        assertNotNull(result.getRemindedAt());
        assertTrue(inst.getNotes().contains("Đã gọi điện lúc 9h sáng"));
    }
}
