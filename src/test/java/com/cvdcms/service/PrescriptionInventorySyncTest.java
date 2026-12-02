package com.cvdcms.service;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionItemVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.impl.PrescriptionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Bộ kiểm thử đồng bộ Kê đơn thuốc ↔ Kho thuốc (FEFO, hạn sử dụng, chi nhánh, idempotency, sửa/hủy đơn).
 * Bao phủ TEST 01 – TEST 14 & TEST 16.
 */
@ExtendWith(MockitoExtension.class)
class PrescriptionInventorySyncTest {

    @Mock private VisitPrescriptionStore visitPrescriptionStore;
    @Mock private InventoryItemRepository inventoryItemRepository;
    @Mock private VisitRepository visitRepository;
    @Mock private StaffProfileRepository staffProfileRepository;
    @Mock private PatientProfileRepository patientProfileRepository;
    @Mock private InventoryBatchRepository inventoryBatchRepository;
    @Mock private StockMovementRepository stockMovementRepository;

    private PrescriptionServiceImpl prescriptionService;

    private Branch branchA;
    private Branch branchB;
    private StaffProfile doctor;
    private User doctorUser;
    private PatientProfile patient;
    private Visit visit;
    private InventoryItem medPara;
    private InventoryItem medVitC;

    @BeforeEach
    void setUp() {
        prescriptionService = new PrescriptionServiceImpl(
                visitPrescriptionStore,
                inventoryItemRepository,
                visitRepository,
                staffProfileRepository,
                patientProfileRepository,
                inventoryBatchRepository,
                stockMovementRepository
        );

        branchA = new Branch();
        branchA.setBranchId(1L);
        branchA.setBranchName("Chi nhánh A");
        branchA.setIsActive(true);

        branchB = new Branch();
        branchB.setBranchId(2L);
        branchB.setBranchName("Chi nhánh B");
        branchB.setIsActive(true);

        doctorUser = new User();
        doctorUser.setUserId(10L);
        doctorUser.setUsername("bs_a");

        doctor = new StaffProfile();
        doctor.setStaffId(10L);
        doctor.setUser(doctorUser);
        doctor.setFullName("BS. Nguyễn Văn A");
        doctor.setStatus(StaffStatus.ACTIVE);

        patient = new PatientProfile();
        patient.setProfileId(20L);
        patient.setPatientCode("BN001");
        patient.setFullName("Trần Thị B");
        patient.setPreferredBranch(branchA);

        visit = new Visit();
        visit.setVisitId(100L);
        visit.setVisitCode("VIS-100");
        visit.setStatus(VisitStatus.IN_EXAM);
        visit.setBranch(branchA);
        visit.setPatientProfile(patient);
        visit.setPrimaryDoctor(doctor);

        medPara = new InventoryItem();
        medPara.setItemId(1L);
        medPara.setItemType(InventoryItemType.MEDICATION);
        medPara.setItemCode("PARA500");
        medPara.setItemName("Paracetamol 500mg");
        medPara.setCategoryName("Thuốc");
        medPara.setBaseUnit("Viên");
        medPara.setMinStockThreshold(new BigDecimal("10"));
        medPara.setSalePrice(new BigDecimal("2500"));
        medPara.setIsActive(true);

        medVitC = new InventoryItem();
        medVitC.setItemId(2L);
        medVitC.setItemType(InventoryItemType.MEDICATION);
        medVitC.setItemCode("VITC500");
        medVitC.setItemName("Vitamin C 500mg");
        medVitC.setCategoryName("Thuốc");
        medVitC.setBaseUnit("Viên");
        medVitC.setMinStockThreshold(new BigDecimal("10"));
        medVitC.setSalePrice(new BigDecimal("1500"));
        medVitC.setIsActive(true);
    }

    private InventoryBatch batch(Long id, Branch branch, InventoryItem item, String number, LocalDate expiry, BigDecimal qty, BatchStatus status) {
        InventoryBatch b = new InventoryBatch();
        b.setBatchId(id);
        b.setBranch(branch);
        b.setItem(item);
        b.setBatchNumber(number);
        b.setExpiryDate(expiry);
        b.setQtyOnHand(qty);
        b.setStatus(status);
        return b;
    }

    private PrescriptionRequestDTO requestWith(InventoryItem med, BigDecimal qty, String clientReqId) {
        return PrescriptionRequestDTO.builder()
                .visitId(visit.getVisitId())
                .doctorId(doctor.getStaffId())
                .diagnosisText("K02.1 - Sâu ngà răng")
                .clientRequestId(clientReqId)
                .items(List.of(PrescriptionItemRequestDTO.builder()
                        .medicationId(med.getItemId())
                        .drugName(med.getItemName())
                        .quantity(qty)
                        .unit(med.getBaseUnit())
                        .usageInstruction("Uống sau ăn")
                        .build()))
                .build();
    }

    @Test
    @DisplayName("TEST 01 & 02 & 03 & 04: Hiển thị đúng tồn khả dụng (có hàng, chưa nhập kho = 0, chỉ còn lô hết hạn = 0, nhiều lô chỉ tính lô còn hạn)")
    void getActiveMedicationsForBranch_computesAccurateAvailableAndExpiredStock() {
        when(inventoryItemRepository.findByItemTypeAndIsActiveTrueOrderByItemNameAsc(InventoryItemType.MEDICATION))
                .thenReturn(List.of(medPara, medVitC));

        InventoryBatch validSoon = batch(1L, branchA, medPara, "LO-A", LocalDate.now().plusDays(30), new BigDecimal("50"), BatchStatus.ACTIVE);
        InventoryBatch validLater = batch(2L, branchA, medPara, "LO-B", LocalDate.now().plusDays(180), new BigDecimal("100"), BatchStatus.ACTIVE);
        when(inventoryBatchRepository.findActiveAvailableBatchesByBranchAndItemIds(eq(1L), anyCollection(), any(LocalDate.class)))
                .thenReturn(List.of(validSoon, validLater));

        // VitC chỉ có lô hết hạn (40 viên hết hạn, 0 còn hạn)
        List<Object[]> expiredRows = new ArrayList<>();
        expiredRows.add(new Object[]{medVitC.getItemId(), new BigDecimal("40")});
        when(inventoryBatchRepository.sumExpiredStockByBranchAndItemIds(eq(1L), anyCollection(), any(LocalDate.class)))
                .thenReturn(expiredRows);

        List<MedicationDTO> list = prescriptionService.getActiveMedicationsForBranch(1L);
        assertEquals(2, list.size());

        MedicationDTO paraDto = list.stream().filter(m -> m.getMedicationId().equals(1L)).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("150").compareTo(paraDto.getAvailableStock()));
        assertEquals("IN_STOCK", paraDto.getStockStatus());
        assertEquals("LO-A", paraDto.getNearestBatchNumber());
        assertEquals(validSoon.getExpiryDate(), paraDto.getNearestExpiryDate());

        MedicationDTO vitCDto = list.stream().filter(m -> m.getMedicationId().equals(2L)).findFirst().orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(vitCDto.getAvailableStock()));
        assertEquals(0, new BigDecimal("40").compareTo(vitCDto.getExpiredStock()));
        assertEquals("EXPIRED_ONLY", vitCDto.getStockStatus());
    }

    @Test
    @DisplayName("TEST 05 & 06 & 16: Kê đơn xuất kho đúng FEFO (hết hạn sớm xuất trước), trừ lô và ghi lịch sử StockMovement truy vết")
    void createPrescription_deductsFefoAndCreatesTraceableStockIssue() {
        when(visitRepository.findById(100L)).thenReturn(Optional.of(visit));
        when(staffProfileRepository.findById(10L)).thenReturn(Optional.of(doctor));
        when(inventoryItemRepository.findById(1L)).thenReturn(Optional.of(medPara));
        when(visitPrescriptionStore.save(any(PrescriptionEntryVO.class))).thenAnswer(inv -> {
            PrescriptionEntryVO p = inv.getArgument(0);
            p.setPrescriptionId(999L);
            return p;
        });

        InventoryBatch lot1 = batch(11L, branchA, medPara, "LOT-EARLY", LocalDate.now().plusDays(15), new BigDecimal("6"), BatchStatus.ACTIVE);
        InventoryBatch lot2 = batch(12L, branchA, medPara, "LOT-LATER", LocalDate.now().plusDays(90), new BigDecimal("20"), BatchStatus.ACTIVE);

        when(inventoryBatchRepository.findAvailableBatchesFefoForUpdate(eq(1L), eq(1L), any(LocalDate.class)))
                .thenReturn(List.of(lot1, lot2));
        when(stockMovementRepository.saveAndFlush(any(StockMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", 999L)).thenReturn(Collections.emptyList());

        PrescriptionResponseDTO res = prescriptionService.createPrescription(requestWith(medPara, new BigDecimal("10"), "REQ-001"));
        assertEquals(999L, res.getPrescriptionId());

        PrescriptionEntryVO presc = new PrescriptionEntryVO();
        presc.setPrescriptionId(999L);
        presc.setPrescriptionCode(res.getPrescriptionCode());
        presc.setBranch(branchA);
        presc.setDoctor(doctor);

        TreeMap<Long, BigDecimal> reqMap = new TreeMap<>();
        reqMap.put(1L, new BigDecimal("10"));
        List<StockMovement> movements = prescriptionService.deductInventoryFefoForPrescription(
                presc, branchA, doctor, reqMap,
                Map.of(1L, medPara), Map.of(1L, medPara.getItemName()),
                "Xuất kho theo đơn thuốc", "Kê đơn FEFO");

        // FEFO: lot1 hết sạch (6 -> 0, OUT_OF_STOCK), lot2 trừ 4 (20 -> 16, ACTIVE)
        assertEquals(0, BigDecimal.ZERO.compareTo(lot1.getQtyOnHand()));
        assertEquals(BatchStatus.OUT_OF_STOCK, lot1.getStatus());
        assertEquals(0, new BigDecimal("16").compareTo(lot2.getQtyOnHand()));
        assertEquals(BatchStatus.ACTIVE, lot2.getStatus());
        assertEquals(0, new BigDecimal("16").compareTo(lot1.getQtyOnHand().add(lot2.getQtyOnHand())));

        ArgumentCaptor<StockMovement> movCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository, times(2)).saveAndFlush(movCaptor.capture());
        List<StockMovement> savedMovs = movCaptor.getAllValues();
        assertEquals(2, movements.size());
        assertEquals(2, savedMovs.size());
        assertEquals(StockMovementType.PRESCRIPTION_DISPENSE, savedMovs.get(0).getMovementType());
        assertEquals(branchA, savedMovs.get(0).getBranch());
        assertEquals(doctorUser, savedMovs.get(0).getPerformedBy());
        assertEquals("PRESCRIPTION", savedMovs.get(0).getReferenceType());
        assertEquals(999L, savedMovs.get(0).getReferenceId());
        assertEquals(0, new BigDecimal("-6").compareTo(savedMovs.get(0).getQtyChange()));
        assertEquals(0, new BigDecimal("-4").compareTo(savedMovs.get(1).getQtyChange()));
    }

    @Test
    @DisplayName("TEST 07: Kê vượt tồn kho khả dụng → ném lỗi rõ ràng, không trừ kho và không tạo phiếu xuất")
    void createPrescription_exceedsAvailableStock_rejectedWithoutDeduction() {
        InventoryBatch lot1 = batch(11L, branchA, medPara, "LOT-1", LocalDate.now().plusDays(30), new BigDecimal("5"), BatchStatus.ACTIVE);
        when(inventoryBatchRepository.findAvailableBatchesFefoForUpdate(eq(1L), eq(1L), any(LocalDate.class)))
                .thenReturn(List.of(lot1));

        PrescriptionEntryVO presc = new PrescriptionEntryVO();
        presc.setPrescriptionId(998L);
        presc.setPrescriptionCode("DT-OVER");
        presc.setBranch(branchA);
        presc.setDoctor(doctor);

        TreeMap<Long, BigDecimal> reqMap = new TreeMap<>();
        reqMap.put(1L, new BigDecimal("10"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> prescriptionService.deductInventoryFefoForPrescription(
                        presc, branchA, doctor, reqMap,
                        Map.of(1L, medPara), Map.of(1L, medPara.getItemName()),
                        "Xuất kho theo đơn", "Over"));
        assertTrue(ex.getMessage().contains("không đủ tồn kho khả dụng"));
        assertEquals(0, new BigDecimal("5").compareTo(lot1.getQtyOnHand()));
        verify(stockMovementRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("TEST 08 & 03: Kê thuốc tồn bằng 0 hoặc chỉ còn lô hết hạn → chặn xác nhận đơn")
    void createPrescription_expiredOnlyOrZeroStock_rejected() {
        InventoryBatch expiredLot = batch(21L, branchA, medVitC, "LOT-EXP", LocalDate.now().minusDays(5), new BigDecimal("30"), BatchStatus.EXPIRED);
        when(inventoryBatchRepository.findAvailableBatchesFefoForUpdate(eq(1L), eq(2L), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        when(inventoryBatchRepository.findExpiredBatchesForUpdate(eq(1L), eq(2L), any(LocalDate.class)))
                .thenReturn(List.of(expiredLot));

        PrescriptionEntryVO presc = new PrescriptionEntryVO();
        presc.setPrescriptionId(997L);
        presc.setPrescriptionCode("DT-EXP");
        presc.setBranch(branchA);
        presc.setDoctor(doctor);

        TreeMap<Long, BigDecimal> reqMap = new TreeMap<>();
        reqMap.put(2L, new BigDecimal("5"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> prescriptionService.deductInventoryFefoForPrescription(
                        presc, branchA, doctor, reqMap,
                        Map.of(2L, medVitC), Map.of(2L, medVitC.getItemName()),
                        "Xuất kho theo đơn", "Expired"));
        assertTrue(ex.getMessage().contains("hết hạn"));
        verify(stockMovementRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("TEST 09: Chống bấm lưu nhiều lần bằng clientRequestId → không trừ kho hai lần")
    void createPrescription_duplicateClientRequestId_idempotentNoDoubleDeduct() {
        PrescriptionEntryVO existing = new PrescriptionEntryVO();
        existing.setPrescriptionId(777L);
        existing.setPrescriptionCode("DT261127-ABC123");
        existing.setBranch(branchA);
        existing.setDoctor(doctor);
        existing.setPatientProfile(patient);
        existing.setVisit(visit);
        existing.setInventoryDeducted(true);

        when(visitPrescriptionStore.findByClientRequestId("REQ-DUP-1")).thenReturn(Optional.of(existing));
        when(stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", 777L)).thenReturn(Collections.emptyList());

        PrescriptionResponseDTO res = prescriptionService.createPrescription(requestWith(medPara, new BigDecimal("5"), "REQ-DUP-1"));

        assertEquals(777L, res.getPrescriptionId());
        verify(inventoryBatchRepository, never()).findAvailableBatchesFefoForUpdate(any(), any(), any());
        verify(stockMovementRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("TEST 12: Hủy đơn thuốc chưa cấp phát → hoàn kho về đúng lô gốc & ghi phiếu hoàn kho ADJUSTMENT (không xóa phiếu cũ)")
    void cancelPrescription_restoresOriginalBatchAndRecordsReturnIssue() {
        PrescriptionEntryVO p = new PrescriptionEntryVO();
        p.setPrescriptionId(888L);
        p.setPrescriptionCode("DT261127-CANCEL");
        p.setBranch(branchA);
        p.setDoctor(doctor);
        p.setPatientProfile(patient);
        p.setVisit(visit);
        p.setStatus(PrescriptionStatus.PENDING);
        p.setInventoryDeducted(true);

        InventoryBatch lot1 = batch(11L, branchA, medPara, "LOT-1", LocalDate.now().plusDays(60), BigDecimal.ZERO, BatchStatus.OUT_OF_STOCK);

        StockMovement outMov = new StockMovement();
        outMov.setMovementId(1L);
        outMov.setMovementType(StockMovementType.PRESCRIPTION_DISPENSE);
        outMov.setBranch(branchA);
        outMov.setItem(medPara);
        outMov.setBatch(lot1);
        outMov.setReferenceType("PRESCRIPTION");
        outMov.setReferenceId(888L);
        outMov.setQtyChange(new BigDecimal("-10"));

        when(visitPrescriptionStore.findByIdForUpdate(888L)).thenReturn(Optional.of(p));
        when(stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", 888L)).thenReturn(List.of(outMov));
        when(inventoryBatchRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(lot1));
        when(stockMovementRepository.saveAndFlush(any(StockMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        when(visitPrescriptionStore.save(any(PrescriptionEntryVO.class))).thenAnswer(inv -> inv.getArgument(0));

        PrescriptionResponseDTO res = prescriptionService.cancelPrescription(888L, "Đổi phác đồ");

        assertEquals("CANCELLED", res.getStatus());
        assertFalse(p.isInventoryDeducted());
        assertEquals(0, new BigDecimal("10").compareTo(lot1.getQtyOnHand()));
        assertEquals(BatchStatus.ACTIVE, lot1.getStatus());

        ArgumentCaptor<StockMovement> retCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).saveAndFlush(retCaptor.capture());
        assertEquals(StockMovementType.ADJUSTMENT, retCaptor.getValue().getMovementType());
        assertEquals(0, new BigDecimal("10").compareTo(retCaptor.getValue().getQtyChange()));
        verify(stockMovementRepository, never()).delete(any());
    }

    @Test
    @DisplayName("TEST 13: Cách ly chi nhánh — Bác sĩ ở chi nhánh A chỉ truy vấn kho chi nhánh A, không dùng tồn chi nhánh B")
    void createPrescription_branchIsolation_onlyQueriesVisitBranch() {
        // Chi nhánh A không có hàng (dù chi nhánh B có hàng)
        when(inventoryBatchRepository.findAvailableBatchesFefoForUpdate(eq(1L), eq(1L), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        when(inventoryBatchRepository.findExpiredBatchesForUpdate(eq(1L), eq(1L), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());

        PrescriptionEntryVO presc = new PrescriptionEntryVO();
        presc.setPrescriptionId(996L);
        presc.setPrescriptionCode("DT-BRANCH");
        presc.setBranch(branchA);
        presc.setDoctor(doctor);

        TreeMap<Long, BigDecimal> reqMap = new TreeMap<>();
        reqMap.put(1L, new BigDecimal("2"));

        assertThrows(IllegalStateException.class,
                () -> prescriptionService.deductInventoryFefoForPrescription(
                        presc, branchA, doctor, reqMap,
                        Map.of(1L, medPara), Map.of(1L, medPara.getItemName()),
                        "Xuất kho theo đơn", "Branch isolation"));
        verify(inventoryBatchRepository, never()).findAvailableBatchesFefoForUpdate(eq(2L), any(), any());
    }

    @Test
    @DisplayName("TEST 11: Sửa đơn thuốc đã xác nhận (giảm số lượng từ 10 xuống 6) → hoàn đúng 4 viên vào lô gốc & ghi phiếu hoàn kho ADJUSTMENT")
    void updatePrescription_reduceQuantity_returnsDeltaToOriginalBatch() {
        PrescriptionEntryVO p = new PrescriptionEntryVO();
        p.setPrescriptionId(889L);
        p.setPrescriptionCode("DT261127-EDIT");
        p.setBranch(branchA);
        p.setDoctor(doctor);
        p.setPatientProfile(patient);
        p.setVisit(visit);
        p.setStatus(PrescriptionStatus.PENDING);
        p.setInventoryDeducted(true);

        PrescriptionItemVO oldItem = new PrescriptionItemVO();
        oldItem.setPrescription(p);
        oldItem.setMedication(medPara);
        oldItem.setDrugName(medPara.getItemName());
        oldItem.setQuantity(new BigDecimal("10"));
        oldItem.setUnit("Viên");
        p.setItems(new ArrayList<>(List.of(oldItem)));

        InventoryBatch lot1 = batch(11L, branchA, medPara, "LOT-1", LocalDate.now().plusDays(60), new BigDecimal("5"), BatchStatus.ACTIVE);

        StockMovement outMov = new StockMovement();
        outMov.setMovementId(2L);
        outMov.setMovementType(StockMovementType.PRESCRIPTION_DISPENSE);
        outMov.setBranch(branchA);
        outMov.setItem(medPara);
        outMov.setBatch(lot1);
        outMov.setReferenceType("PRESCRIPTION");
        outMov.setReferenceId(889L);
        outMov.setQtyChange(new BigDecimal("-10"));

        when(visitPrescriptionStore.findByIdForUpdate(889L)).thenReturn(Optional.of(p));
        when(inventoryItemRepository.findById(1L)).thenReturn(Optional.of(medPara));
        when(stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", 889L)).thenReturn(List.of(outMov));
        when(inventoryBatchRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(lot1));
        when(stockMovementRepository.saveAndFlush(any(StockMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        when(visitPrescriptionStore.save(any(PrescriptionEntryVO.class))).thenAnswer(inv -> inv.getArgument(0));

        PrescriptionResponseDTO res = prescriptionService.updatePrescription(889L, requestWith(medPara, new BigDecimal("6"), null));

        assertEquals(1, res.getItems().size());
        assertEquals(0, new BigDecimal("6").compareTo(res.getItems().get(0).getQuantity()));
        // 5 + (10 - 6) = 9
        assertEquals(0, new BigDecimal("9").compareTo(lot1.getQtyOnHand()));

        ArgumentCaptor<StockMovement> retCaptor = ArgumentCaptor.forClass(StockMovement.class);
        verify(stockMovementRepository).saveAndFlush(retCaptor.capture());
        assertEquals(StockMovementType.ADJUSTMENT, retCaptor.getValue().getMovementType());
        assertEquals(0, new BigDecimal("4").compareTo(retCaptor.getValue().getQtyChange()));
    }
}
