package com.cvdcms.service;

import com.cvdcms.DTO.MedicationDTO;
import com.cvdcms.DTO.MaterialUpdateDTO;
import com.cvdcms.DTO.StockReceiptCreateDTO;
import com.cvdcms.DTO.StockReceiptResponseDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.InventoryItemType;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.repository.*;
import com.cvdcms.service.BranchAccessService;
import com.cvdcms.service.VisitPrescriptionStore;
import com.cvdcms.service.impl.MaterialServiceImpl;
import com.cvdcms.service.impl.MedicationServiceImpl;
import com.cvdcms.service.impl.StockReceiptServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử đồng bộ danh mục thuốc (medications) → danh mục kho vật tư (materials).
 * Mức kiểm thử: unit test (Mockito) ở Service layer, không kết nối database thật.
 */
@ExtendWith(MockitoExtension.class)
class MedicationInventorySyncUnitTest {

    @Mock private VisitPrescriptionStore visitPrescriptionStore;
    @Mock private InventoryItemRepository inventoryItemRepository;

    // Phục vụ kiểm thử nhập kho (case 8)
    @Mock private BranchRepository branchRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private StockMovementRepository stockMovementRepository;
    @Mock private InventoryBatchRepository batchRepository;
    @Mock private StaffProfileRepository staffRepository;
    @Mock private UserRepository userRepository;
    @Mock private FinancialTransactionRepository financialTransactionRepository;
    @Mock private BranchAccessService accessService;

    private MedicationServiceImpl medicationService;

    @BeforeEach
    void setUp() {
        medicationService = new MedicationServiceImpl(inventoryItemRepository, visitPrescriptionStore);
    }

    private MedicationDTO dto(String code, String name, String unit) {
        return MedicationDTO.builder()
                .drugCode(code).drugName(name).activeIngredient("Amoxicillin").unit(unit)
                .usageInstruction("Uống sau ăn").build();
    }

    private void stubSaveMedicationWithId(long id) {
        when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class))).thenAnswer(inv -> {
            InventoryItem m = inv.getArgument(0);
            m.setItemId(id);
            return m;
        });
    }

    // 1. Tạo thuốc mới → tạo đúng một mặt hàng kho, đúng mã/tên/đơn vị/nhóm, có liên kết
    @Test
    void createMedication_createsExactlyOneLinkedMaterial() {
        when(inventoryItemRepository.findByItemCodeIgnoreCase("AMOX500")).thenReturn(Optional.empty());
        stubSaveMedicationWithId(7L);

        MedicationDTO result = medicationService.createMedication(dto(" amox500 ", "Amoxicillin 500mg", "Viên"));

        assertEquals(7L, result.getMedicationId());
        ArgumentCaptor<InventoryItem> captor = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository, times(1)).saveAndFlush(captor.capture());
        InventoryItem m = captor.getValue();
        assertEquals("AMOX500", m.getItemCode());
        assertEquals("Amoxicillin 500mg", m.getItemName());
        assertEquals("Viên", m.getBaseUnit());
        assertEquals(MedicationServiceImpl.MEDICATION_MATERIAL_CATEGORY, m.getCategoryName());
        assertTrue(m.isMedication());
        assertTrue(m.getIsActive());
        assertEquals(0, new BigDecimal("10.00").compareTo(m.getMinStockThreshold()));
    }

    // 2. Mã thuốc trùng → từ chối, không lưu thuốc, không tạo hàng kho
    @Test
    void createMedication_duplicateDrugCode_rejectedWithoutChanges() {
        InventoryItem existingMed = new InventoryItem();
        existingMed.setItemId(7L);
        existingMed.setItemCode("AMOX500");
        existingMed.setItemType(InventoryItemType.MEDICATION);
        when(inventoryItemRepository.findByItemCodeIgnoreCase("AMOX500")).thenReturn(Optional.of(existingMed));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> medicationService.createMedication(dto("AMOX500", "Amoxicillin", "Viên")));
        assertTrue(ex.getMessage().contains("đã tồn tại"));
        verify(inventoryItemRepository, never()).saveAndFlush(any());
        verify(inventoryItemRepository, never()).save(any());
    }

    // 3. Mã thuốc trùng mã vật tư không liên quan → báo xung đột, không liên kết nhầm
    @Test
    void createMedication_codeConflictsWithUnrelatedMaterial_rejected() {
        InventoryItem gloves = new InventoryItem();
        gloves.setItemId(50L);
        gloves.setItemCode("VT-TH-GANG");
        gloves.setItemName("Găng tay y tế");
        gloves.setCategoryName("Tiêu hao");
        gloves.setItemType(InventoryItemType.CONSUMABLE);
        when(inventoryItemRepository.findByItemCodeIgnoreCase("VT-TH-GANG")).thenReturn(Optional.of(gloves));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> medicationService.createMedication(dto("VT-TH-GANG", "Thuốc X", "Viên")));
        assertTrue(ex.getMessage().contains("Găng tay y tế"));
        assertFalse(gloves.isMedication(), "Không được liên kết thuốc vào vật tư không liên quan");
        verify(inventoryItemRepository, never()).saveAndFlush(any());
    }

    // 4. Tạo hàng kho thất bại → exception được ném ra (không nuốt lỗi) để transaction rollback cả thuốc
    @Test
    void createMedication_materialSaveFails_exceptionPropagatesForRollback() throws Exception {
        when(inventoryItemRepository.findByItemCodeIgnoreCase("AMOX500")).thenReturn(Optional.empty());
        when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class)))
                .thenThrow(new DataIntegrityViolationException("uk_inv_items_code"));

        assertThrows(DataIntegrityViolationException.class,
                () -> medicationService.createMedication(dto("AMOX500", "Amoxicillin", "Viên")));

        Method m = MedicationServiceImpl.class.getMethod("createMedication", MedicationDTO.class);
        Transactional tx = m.getAnnotation(Transactional.class);
        assertNotNull(tx, "createMedication phải chạy trong transaction");
        assertFalse(tx.readOnly());
        assertTrue(List.of(tx.rollbackFor()).contains(Exception.class));
    }

    // 5. Gửi request lặp → lần 2 bị chặn (kiểm tra trước) hoặc bởi UNIQUE của DB; không sinh hàng kho thứ hai
    @Test
    void createMedication_repeatedSubmit_neverCreatesSecondMaterial() {
        InventoryItem savedMed = new InventoryItem();
        savedMed.setItemId(9L);
        savedMed.setItemCode("AMOX500");
        savedMed.setItemType(InventoryItemType.MEDICATION);
        when(inventoryItemRepository.findByItemCodeIgnoreCase("AMOX500"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(savedMed));
        stubSaveMedicationWithId(9L);

        medicationService.createMedication(dto("AMOX500", "Amoxicillin", "Viên"));
        assertThrows(IllegalArgumentException.class,
                () -> medicationService.createMedication(dto("AMOX500", "Amoxicillin", "Viên")));

        verify(inventoryItemRepository, times(1)).saveAndFlush(any(InventoryItem.class));
    }

    @Test
    void createMedication_concurrentSubmit_dbUniqueViolationStopsBeforeMaterial() {
        when(inventoryItemRepository.findByItemCodeIgnoreCase("AMOX500")).thenReturn(Optional.empty());
        when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class)))
                .thenThrow(new DataIntegrityViolationException("uk_drug_code"));

        assertThrows(DataIntegrityViolationException.class,
                () -> medicationService.createMedication(dto("AMOX500", "Amoxicillin", "Viên")));
    }

    // 7. Thuốc mới không tạo tồn kho: service đồng bộ không phụ thuộc repository tồn kho/lô/phiếu nhập
    @Test
    void medicationService_hasNoInventoryOrBatchDependencies() {
        for (var field : MedicationServiceImpl.class.getDeclaredFields()) {
            Class<?> t = field.getType();
            assertNotEquals(InventoryBatchRepository.class, t);
            assertNotEquals(StockMovementRepository.class, t);
        }
    }

    @Test
    void newMedicationMaterial_isListedForReceiptForm() {
        InventoryItem linked = new InventoryItem();
        linked.setItemId(7L);
        linked.setItemCode("AMOX500");
        linked.setItemName("Amoxicillin 500mg");
        linked.setBaseUnit("Viên");
        linked.setItemType(InventoryItemType.MEDICATION);
        linked.setIsActive(true);
        when(inventoryItemRepository.findByIsActiveTrueOrderByItemNameAsc()).thenReturn(List.of(linked));

        List<InventoryItem> active = new MaterialServiceImpl(inventoryItemRepository).listActive();
        assertEquals(1, active.stream().filter(x -> Long.valueOf(7L).equals(x.getItemId())).count());
    }

    // 8. Nhập 1 lô thuốc → tồn kho cập nhật đúng một lần theo nghiệp vụ nhập kho hiện có
    @Test
    void receiptOfMedicationMaterial_updatesInventoryOnce() {
        StockReceiptServiceImpl receiptService = new StockReceiptServiceImpl(
                branchRepository, supplierRepository, inventoryItemRepository,
                batchRepository, stockMovementRepository,
                staffRepository, userRepository, financialTransactionRepository, accessService);

        Branch branch = new Branch();
        branch.setBranchId(1L);
        branch.setBranchCode("CN01");
        branch.setBranchName("Cơ sở Quận 1");
        branch.setIsActive(true);
        Supplier supplier = new Supplier();
        supplier.setSupplierId(10L);
        supplier.setSupplierCode("NCC-01");
        supplier.setSupplierName("NCC Dược");
        supplier.setIsActive(true);
        StaffProfile staff = new StaffProfile();
        staff.setStaffId(5L);
        staff.setStaffCode("NV001");
        staff.setFullName("Quản lý kho");
        staff.setStatus(StaffStatus.ACTIVE);
        InventoryItem drug = new InventoryItem();
        drug.setItemId(200L);
        drug.setItemCode("AMOX500");
        drug.setItemName("Amoxicillin 500mg");
        drug.setCategoryName("Thuốc");
        drug.setBaseUnit("Viên");
        drug.setItemType(InventoryItemType.MEDICATION);
        drug.setIsActive(true);

        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch));
        when(supplierRepository.findById(10L)).thenReturn(Optional.of(supplier));
        when(staffRepository.findByUser_UserId(1L)).thenReturn(Optional.of(staff));
        when(inventoryItemRepository.findById(200L)).thenReturn(Optional.of(drug));
        when(batchRepository.findForUpdate(1L, 200L, "LO-T01")).thenReturn(Optional.empty());
        when(batchRepository.save(any(InventoryBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(inv -> {
            StockMovement r = inv.getArgument(0);
            if (r.getMovementId() == null) r.setMovementId(99L);
            return r;
        });

        StockReceiptCreateDTO dto = new StockReceiptCreateDTO();
        dto.setBranchId(1L);
        dto.setSupplierId(10L);
        dto.setReceiptDate(LocalDate.now());
        dto.setAttachmentUrl("/uploads/invoices/med_receipt.png");
        StockReceiptCreateDTO.Item item = new StockReceiptCreateDTO.Item();
        item.setMaterialId(200L);
        item.setBatchNumber("LO-T01");
        item.setExpiryDate(LocalDate.now().plusMonths(18));
        item.setQuantity(new BigDecimal("100.000"));
        item.setUnitPrice(new BigDecimal("1500.00"));
        dto.setItems(List.of(item));

        StockReceiptResponseDTO response = receiptService.create(dto, 1L);

        assertNotNull(response);
        verify(batchRepository, times(1)).save(argThat(b ->
                b.getQtyOnHand().compareTo(new BigDecimal("100.000")) == 0));
        verify(stockMovementRepository, times(1)).save(any(StockMovement.class));
    }

    // Trạng thái: ngừng thuốc → ẩn mặt hàng kho khỏi form nhập, không xóa lịch sử
    @Test
    void toggleMedication_syncsMaterialStatusWithoutDeleting() {
        InventoryItem med = new InventoryItem();
        med.setItemId(7L);
        med.setItemType(InventoryItemType.MEDICATION);
        med.setIsActive(true);
        when(inventoryItemRepository.findById(7L)).thenReturn(Optional.of(med));

        medicationService.toggleMedicationStatus(7L);

        assertFalse(med.getIsActive());
        verify(inventoryItemRepository).save(med);
        verify(inventoryItemRepository, never()).delete(any());
    }

    // Không xóa thuốc khi mặt hàng kho đã có lịch sử nhập kho
    @Test
    void deleteMedication_blockedWhenMaterialHasStockHistory() {
        InventoryItem med = new InventoryItem();
        med.setItemId(7L);
        med.setItemName("Amoxicillin");
        med.setItemType(InventoryItemType.MEDICATION);
        when(inventoryItemRepository.findById(7L)).thenReturn(Optional.of(med));
        when(visitPrescriptionStore.countItemsByMedicationId(7L)).thenReturn(0L);
        when(inventoryItemRepository.countBatches(7L)).thenReturn(1L);

        assertThrows(IllegalArgumentException.class, () -> medicationService.deleteMedication(7L));
        verify(inventoryItemRepository, never()).delete(any());
        verify(inventoryItemRepository, never()).deleteById(any());
    }

    // 9. Vật tư thông thường (không phải thuốc) vẫn sửa được như trước
    @Test
    void regularMaterial_updateStillWorks() {
        InventoryItem regular = new InventoryItem();
        regular.setItemId(100L);
        regular.setItemCode("VT-COMP-01");
        regular.setItemName("Composite 3M");
        regular.setCategoryName("Trám răng");
        regular.setBaseUnit("Ống");
        regular.setItemType(InventoryItemType.DENTAL_MATERIAL);
        regular.setIsActive(true);
        when(inventoryItemRepository.findById(100L)).thenReturn(Optional.of(regular));
        when(inventoryItemRepository.existsByItemCodeIgnoreCaseAndItemIdNot("VT-COMP-02", 100L)).thenReturn(false);
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

        MaterialUpdateDTO upd = new MaterialUpdateDTO();
        upd.setMaterialCode("VT-COMP-02");
        upd.setMaterialName("Composite 3M Z350");
        upd.setCategory("Trám răng");
        upd.setUnit("Ống");
        upd.setMinStockThreshold(new BigDecimal("5"));

        InventoryItem saved = new MaterialServiceImpl(inventoryItemRepository).update(100L, upd);
        assertEquals("VT-COMP-02", saved.getItemCode());
        assertFalse(saved.isMedication());
    }

    @Test
    void linkedMaterial_cannotRenameFromInventoryModule() {
        InventoryItem linked = new InventoryItem();
        linked.setItemId(200L);
        linked.setItemCode("AMOX500");
        linked.setItemName("Amoxicillin 500mg");
        linked.setBaseUnit("Viên");
        linked.setItemType(InventoryItemType.MEDICATION);
        when(inventoryItemRepository.findById(200L)).thenReturn(Optional.of(linked));

        MaterialUpdateDTO upd = new MaterialUpdateDTO();
        upd.setMaterialCode("AMOX500");
        upd.setMaterialName("Tên khác");
        upd.setCategory("Thuốc");
        upd.setUnit("Viên");

        assertThrows(IllegalArgumentException.class,
                () -> new MaterialServiceImpl(inventoryItemRepository).update(200L, upd));
        verify(inventoryItemRepository, never()).save(any());
    }

    // 10. Kê đơn không bị ảnh hưởng: đồng bộ kho không ghi vào prescription_items
    @Test
    void createMedication_doesNotTouchPrescriptionItems() {
        when(inventoryItemRepository.findByItemCodeIgnoreCase("AMOX500")).thenReturn(Optional.empty());
        stubSaveMedicationWithId(7L);

        medicationService.createMedication(dto("AMOX500", "Amoxicillin", "Viên"));

        verifyNoInteractions(visitPrescriptionStore);
    }
}
