package com.cvdcms.service;

import com.cvdcms.DTO.*;
import com.cvdcms.controller.BranchInventoryController;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.BranchAccessService;
import com.cvdcms.service.BranchInventoryService;
import com.cvdcms.service.impl.StockIssueServiceImpl;
import com.cvdcms.service.impl.StockReceiptServiceImpl;
import com.cvdcms.service.impl.SupplierPaymentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryWorkflowUnitTest {

    @Mock private BranchRepository branchRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private InventoryItemRepository inventoryItemRepository;
    @Mock private InventoryBatchRepository batchRepository;
    @Mock private StockMovementRepository stockMovementRepository;
    @Mock private StaffProfileRepository staffRepository;
    @Mock private UserRepository userRepository;
    @Mock private FinancialTransactionRepository financialTransactionRepository;
    @Mock private BranchAccessService accessService;

    private StockReceiptServiceImpl receiptService;
    private StockIssueServiceImpl issueService;
    private SupplierPaymentServiceImpl paymentService;

    private Branch branch1;
    private Branch branch2;
    private Supplier supplier;
    private InventoryItem material;
    private StaffProfile staff;
    private User staffUser;

    @BeforeEach
    void setUp() {
        receiptService = new StockReceiptServiceImpl(
                branchRepository, supplierRepository, inventoryItemRepository,
                batchRepository, stockMovementRepository,
                staffRepository, userRepository, financialTransactionRepository, accessService
        );
        issueService = new StockIssueServiceImpl(
                branchRepository, inventoryItemRepository, batchRepository,
                stockMovementRepository, staffRepository,
                userRepository, accessService
        );
        paymentService = new SupplierPaymentServiceImpl(
                supplierRepository, branchRepository, stockMovementRepository,
                financialTransactionRepository, staffRepository, userRepository, accessService
        );

        branch1 = new Branch();
        branch1.setBranchId(1L);
        branch1.setBranchCode("CN01");
        branch1.setBranchName("Cơ sở Quận 1");
        branch1.setIsActive(true);

        branch2 = new Branch();
        branch2.setBranchId(2L);
        branch2.setBranchCode("CN02");
        branch2.setBranchName("Cơ sở Đống Đa");
        branch2.setIsActive(true);

        supplier = new Supplier();
        supplier.setSupplierId(10L);
        supplier.setSupplierCode("NCC-3M");
        supplier.setSupplierName("Công ty 3M");
        supplier.setIsActive(true);

        material = new InventoryItem();
        material.setItemId(100L);
        material.setItemType(InventoryItemType.DENTAL_MATERIAL);
        material.setItemCode("VT-COMP-01");
        material.setItemName("Composite 3M");
        material.setCategoryName("Trám răng");
        material.setBaseUnit("Ống");
        material.setIsActive(true);

        staffUser = new User();
        staffUser.setUserId(1L);
        staffUser.setUsername("kho_user");

        staff = new StaffProfile();
        staff.setStaffId(5L);
        staff.setUser(staffUser);
        staff.setStaffCode("NV001");
        staff.setFullName("Nguyễn Văn Kho");
        staff.setStatus(StaffStatus.ACTIVE);
    }

    @Test
    void testReceiptNewBatch_UpdatesInventoryAndBatchBy10() {
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(supplierRepository.findById(10L)).thenReturn(Optional.of(supplier));
        when(staffRepository.findByUser_UserId(1L)).thenReturn(Optional.of(staff));
        when(inventoryItemRepository.findById(100L)).thenReturn(Optional.of(material));
        when(batchRepository.findForUpdate(1L, 100L, "LO-01")).thenReturn(Optional.empty());
        when(batchRepository.save(any(InventoryBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(inv -> {
            StockMovement m = inv.getArgument(0);
            m.setMovementId(99L);
            return m;
        });

        StockReceiptCreateDTO dto = new StockReceiptCreateDTO();
        dto.setBranchId(1L);
        dto.setSupplierId(10L);
        dto.setReceiptDate(LocalDate.now());
        dto.setAttachmentUrl("/uploads/invoices/inv_test_01.png");
        StockReceiptCreateDTO.Item item = new StockReceiptCreateDTO.Item();
        item.setMaterialId(100L);
        item.setBatchNumber("LO-01");
        item.setExpiryDate(LocalDate.now().plusMonths(12));
        item.setQuantity(new BigDecimal("10.000"));
        item.setUnitPrice(new BigDecimal("250000.00"));
        dto.setItems(List.of(item));

        StockReceiptResponseDTO response = receiptService.create(dto, 1L);

        assertNotNull(response);
        assertEquals(new BigDecimal("2500000.00"), response.getTotalAmount());
        verify(batchRepository).save(argThat(b ->
                b.getQtyOnHand().compareTo(new BigDecimal("10.00")) == 0
                        && b.getStatus() == BatchStatus.ACTIVE
        ));
        verify(stockMovementRepository).save(argThat(m ->
                m.getMovementType() == StockMovementType.RECEIPT
                        && m.getQtyChange().compareTo(new BigDecimal("10.00")) == 0
                        && m.getQtyBalanceAfter().compareTo(new BigDecimal("10.00")) == 0
        ));
    }

    @Test
    void testReceiptExistingBatch_RejectsMismatchedExpiryDate() {
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(supplierRepository.findById(10L)).thenReturn(Optional.of(supplier));
        when(staffRepository.findByUser_UserId(1L)).thenReturn(Optional.of(staff));
        when(inventoryItemRepository.findById(100L)).thenReturn(Optional.of(material));

        InventoryBatch existingBatch = new InventoryBatch();
        existingBatch.setBranch(branch1);
        existingBatch.setItem(material);
        existingBatch.setBatchNumber("LO-01");
        existingBatch.setExpiryDate(LocalDate.now().plusMonths(6));
        existingBatch.setQtyOnHand(new BigDecimal("5.00"));
        when(batchRepository.findForUpdate(1L, 100L, "LO-01")).thenReturn(Optional.of(existingBatch));

        StockReceiptCreateDTO dto = new StockReceiptCreateDTO();
        dto.setBranchId(1L);
        dto.setSupplierId(10L);
        dto.setReceiptDate(LocalDate.now());
        dto.setAttachmentUrl("/uploads/invoices/inv_test_01.png");
        StockReceiptCreateDTO.Item item = new StockReceiptCreateDTO.Item();
        item.setMaterialId(100L);
        item.setBatchNumber("LO-01");
        item.setExpiryDate(LocalDate.now().plusMonths(12)); // Lệch hạn dùng so với lô đã có
        item.setQuantity(new BigDecimal("5.000"));
        item.setUnitPrice(new BigDecimal("250000.00"));
        dto.setItems(List.of(item));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> receiptService.create(dto, 1L));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void testIssueExceedingAvailableStock_Rejected() {
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(staffRepository.findByUser_UserId(1L)).thenReturn(Optional.of(staff));
        when(inventoryItemRepository.findById(100L)).thenReturn(Optional.of(material));

        InventoryBatch batch = new InventoryBatch();
        batch.setBatchId(50L);
        batch.setBranch(branch1);
        batch.setItem(material);
        batch.setBatchNumber("LO-01");
        batch.setExpiryDate(LocalDate.now().plusMonths(6));
        batch.setQtyOnHand(new BigDecimal("3.00")); // Chỉ còn 3
        batch.setStatus(BatchStatus.ACTIVE);
        when(batchRepository.findAvailableBatchesFefoForUpdate(eq(1L), eq(100L), any(LocalDate.class)))
                .thenReturn(List.of(batch));

        StockIssueCreateDTO dto = new StockIssueCreateDTO();
        dto.setBranchId(1L);
        dto.setIssueType("INTERNAL_USE");
        dto.setIssueDate(LocalDate.now());
        StockIssueCreateDTO.Item item = new StockIssueCreateDTO.Item();
        item.setMaterialId(100L);
        item.setQuantity(new BigDecimal("5.000")); // Yêu cầu xuất 5
        dto.setItems(List.of(item));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> issueService.create(dto, 1L));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(0, new BigDecimal("3.00").compareTo(batch.getQtyOnHand()));
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void testTransferBetweenBranches_DeductsSourceAndCreditsDestination() {
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(branchRepository.findById(2L)).thenReturn(Optional.of(branch2));
        when(staffRepository.findByUser_UserId(1L)).thenReturn(Optional.of(staff));
        when(inventoryItemRepository.findById(100L)).thenReturn(Optional.of(material));

        InventoryBatch sourceBatch = new InventoryBatch();
        sourceBatch.setBatchId(50L);
        sourceBatch.setBranch(branch1);
        sourceBatch.setItem(material);
        sourceBatch.setBatchNumber("LO-CHUYEN-01");
        sourceBatch.setExpiryDate(LocalDate.now().plusMonths(8));
        sourceBatch.setQtyOnHand(new BigDecimal("20.00"));
        sourceBatch.setImportUnitCost(new BigDecimal("100000.00"));
        sourceBatch.setSupplier(supplier);
        sourceBatch.setStatus(BatchStatus.ACTIVE);

        when(batchRepository.findAvailableBatchesFefoForUpdate(eq(1L), eq(100L), any(LocalDate.class)))
                .thenReturn(List.of(sourceBatch));
        when(batchRepository.findForUpdate(2L, 100L, "LO-CHUYEN-01")).thenReturn(Optional.empty());
        when(batchRepository.save(any(InventoryBatch.class))).thenAnswer(i -> i.getArgument(0));
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(i -> i.getArgument(0));

        StockIssueCreateDTO dto = new StockIssueCreateDTO();
        dto.setBranchId(1L);
        dto.setIssueType("TRANSFER");
        dto.setDestinationBranchId(2L);
        dto.setIssueDate(LocalDate.now());
        StockIssueCreateDTO.Item item = new StockIssueCreateDTO.Item();
        item.setMaterialId(100L);
        item.setQuantity(new BigDecimal("8.000"));
        dto.setItems(List.of(item));

        StockIssueResponseDTO res = issueService.create(dto, 1L);

        assertNotNull(res);
        // Nguồn giảm từ 20 xuống 12
        assertEquals(0, new BigDecimal("12.00").compareTo(sourceBatch.getQtyOnHand()));
        // Đích tăng 8
        verify(batchRepository).save(argThat(b ->
                b.getBranch().getBranchId().equals(2L)
                        && b.getQtyOnHand().compareTo(new BigDecimal("8.00")) == 0
        ));
        verify(stockMovementRepository).save(argThat(m ->
                m.getMovementType() == StockMovementType.TRANSFER_OUT
                        && m.getBranch().getBranchId().equals(1L)
                        && m.getQtyChange().compareTo(new BigDecimal("-8.00")) == 0
        ));
        verify(stockMovementRepository).save(argThat(m ->
                m.getMovementType() == StockMovementType.TRANSFER_IN
                        && m.getBranch().getBranchId().equals(2L)
                        && m.getQtyChange().compareTo(new BigDecimal("8.00")) == 0
        ));
    }

    @Test
    void testUnauthorizedBranchAccess_ThrowsForbidden() {
        when(accessService.canAccessBranch(99L, 1L)).thenReturn(false);

        StockIssueCreateDTO dto = new StockIssueCreateDTO();
        dto.setBranchId(1L);
        dto.setIssueType("INTERNAL_USE");
        dto.setItems(List.of(new StockIssueCreateDTO.Item()));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> issueService.create(dto, 99L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void testSupplierPaymentExceedingRemainingDebt_Rejected() {
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(supplierRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(supplier));
        when(stockMovementRepository.sumReceiptAmountByBranchAndSupplier(1L, 10L))
                .thenReturn(new BigDecimal("1000000.00"));
        when(financialTransactionRepository.sumSupplierPaidByBranchAndSupplier(1L, 10L))
                .thenReturn(new BigDecimal("700000.00")); // Còn nợ 300.000

        SupplierPaymentCreateDTO dto = new SupplierPaymentCreateDTO();
        dto.setBranchId(1L);
        dto.setSupplierId(10L);
        dto.setPaymentDate(LocalDate.now());
        dto.setPaymentMethod("BANK_TRANSFER");
        dto.setAmount(new BigDecimal("500000.00")); // Trả 500.000 > 300.000

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> paymentService.createPayment(dto, 1L));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(financialTransactionRepository, never()).save(any());
    }

    /**
     * Kiểm thử xuất kho nhiều dòng cùng 1 vật tư trong 1 phiếu:
     * Đảm bảo bộ nhớ đệm (in-transaction cache) cộng dồn số lượng trừ tồn kho chính xác.
     */
    @Test
    void testMultiRowIssueSameMaterial_AccumulatesDeductionCorrectly() {
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(staffRepository.findByUser_UserId(1L)).thenReturn(Optional.of(staff));
        when(inventoryItemRepository.findById(100L)).thenReturn(Optional.of(material));

        InventoryBatch batch1 = new InventoryBatch();
        batch1.setBatchId(101L);
        batch1.setBranch(branch1);
        batch1.setItem(material);
        batch1.setBatchNumber("LO-A");
        batch1.setExpiryDate(LocalDate.now().plusMonths(3));
        batch1.setQtyOnHand(new BigDecimal("6.00"));
        batch1.setImportUnitCost(new BigDecimal("50000.00"));
        batch1.setStatus(BatchStatus.ACTIVE);

        InventoryBatch batch2 = new InventoryBatch();
        batch2.setBatchId(102L);
        batch2.setBranch(branch1);
        batch2.setItem(material);
        batch2.setBatchNumber("LO-B");
        batch2.setExpiryDate(LocalDate.now().plusMonths(6));
        batch2.setQtyOnHand(new BigDecimal("4.00"));
        batch2.setImportUnitCost(new BigDecimal("55000.00"));
        batch2.setStatus(BatchStatus.ACTIVE);

        when(batchRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(batch1));
        when(batchRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(batch2));
        when(batchRepository.save(any(InventoryBatch.class))).thenAnswer(i -> i.getArgument(0));
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(i -> i.getArgument(0));

        StockIssueCreateDTO dto = new StockIssueCreateDTO();
        dto.setBranchId(1L);
        dto.setIssueType("INTERNAL_USE");
        dto.setIssueDate(LocalDate.now());

        StockIssueCreateDTO.Item row1 = new StockIssueCreateDTO.Item();
        row1.setMaterialId(100L);
        row1.setBatchId(101L);
        row1.setQuantity(new BigDecimal("4.000"));

        StockIssueCreateDTO.Item row2 = new StockIssueCreateDTO.Item();
        row2.setMaterialId(100L);
        row2.setBatchId(102L);
        row2.setQuantity(new BigDecimal("3.000"));

        dto.setItems(List.of(row1, row2));

        StockIssueResponseDTO res = issueService.create(dto, 1L);
        assertNotNull(res);
        assertEquals(0, new BigDecimal("2.00").compareTo(batch1.getQtyOnHand()));
        assertEquals(0, new BigDecimal("1.00").compareTo(batch2.getQtyOnHand()));
        assertEquals(0, new BigDecimal("3.00").compareTo(batch1.getQtyOnHand().add(batch2.getQtyOnHand())));
        verify(batchRepository, times(1)).findByIdForUpdate(101L);
        verify(batchRepository, times(1)).findByIdForUpdate(102L);
        verify(stockMovementRepository, times(2)).save(any(StockMovement.class));
    }

    /**
     * Kiểm thử kiểm tra định dạng Số lô (regex) khi tạo phiếu nhập kho:
     * Chặn số lô chứa khoảng trắng hoặc ký tự đặc biệt không hợp lệ.
     */
    @Test
    void testReceiptInvalidBatchNumberFormat_Rejected() {
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch1));
        when(supplierRepository.findById(10L)).thenReturn(Optional.of(supplier));
        when(staffRepository.findByUser_UserId(1L)).thenReturn(Optional.of(staff));

        StockReceiptCreateDTO dto = new StockReceiptCreateDTO();
        dto.setBranchId(1L);
        dto.setSupplierId(10L);
        dto.setReceiptDate(LocalDate.now());
        dto.setAttachmentUrl("/uploads/invoices/inv_test_01.png");
        StockReceiptCreateDTO.Item item = new StockReceiptCreateDTO.Item();
        item.setMaterialId(100L);
        item.setBatchNumber("LO CO KHOANG TRANG @@");
        item.setExpiryDate(LocalDate.now().plusMonths(12));
        item.setQuantity(new BigDecimal("5.000"));
        item.setUnitPrice(new BigDecimal("100000.00"));
        dto.setItems(List.of(item));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> receiptService.create(dto, 1L));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    /**
     * Kiểm thử endpoint GET /api/inventory/summary tính toán chính xác 4 chỉ số KPI Cards:
     * 1. Mặt hàng trong kho
     * 2. Cảnh báo sắp hết / chạm ngưỡng
     * 3. Lô hết hạn / sắp hết hạn còn tồn
     * 4. Tổng công nợ NCC tại chi nhánh
     */
    @Test
    void testBranchSummaryEndpoint_CalculatesKpisAccurately() {
        BranchInventoryService mockInvService = mock(BranchInventoryService.class);
        BranchInventoryController controller = new BranchInventoryController(
                mockInvService, accessService, batchRepository, paymentService
        );

        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);

        // 15 mặt hàng: 1 hết hàng (0 <= 5), 2 sắp hết (3 <= 5), 12 bình thường (20 > 5)
        List<Object[]> aggregated = new ArrayList<>();
        aggregated.add(new Object[]{1L, "CN01", "Cơ sở Quận 1", 100L, "VT0", "Item 0", "Cat", "Ống", BigDecimal.ZERO, new BigDecimal("5.00"), LocalDateTime.now()});
        for (int i = 1; i <= 2; i++) {
            aggregated.add(new Object[]{1L, "CN01", "Cơ sở Quận 1", 100L + i, "VT" + i, "Item " + i, "Cat", "Ống", new BigDecimal("3.00"), new BigDecimal("5.00"), LocalDateTime.now()});
        }
        for (int i = 3; i < 15; i++) {
            aggregated.add(new Object[]{1L, "CN01", "Cơ sở Quận 1", 100L + i, "VT" + i, "Item " + i, "Cat", "Ống", new BigDecimal("20.00"), new BigDecimal("5.00"), LocalDateTime.now()});
        }
        when(batchRepository.aggregateStockByBranch(1L, null)).thenReturn(aggregated);
        when(batchRepository.countExpiredBatchesWithStock(eq(1L), any(LocalDate.class))).thenReturn(2L);
        when(batchRepository.countExpiringSoonBatchesWithStock(eq(1L), any(LocalDate.class), any(LocalDate.class))).thenReturn(4L);

        when(supplierRepository.findAll()).thenReturn(List.of(supplier));
        when(stockMovementRepository.countReceiptsByBranchAndSupplier(1L, 10L)).thenReturn(2L);
        when(stockMovementRepository.sumReceiptAmountByBranchAndSupplier(1L, 10L)).thenReturn(new BigDecimal("5000000.00"));
        when(financialTransactionRepository.sumSupplierPaidByBranchAndSupplier(1L, 10L)).thenReturn(new BigDecimal("2000000.00"));

        User user = new User();
        user.setUserId(1L);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);

        Map<String, Object> summary = controller.getInventorySummary(1L, session);

        assertEquals(15L, summary.get("totalItems"));
        assertEquals(3L, summary.get("lowStockItems"));
        assertEquals(1L, summary.get("outOfStockItems"));
        assertEquals(6L, summary.get("expiringOrExpiredBatches"));
        assertEquals(2L, summary.get("expiredBatches"));
        assertEquals(4L, summary.get("expiringSoonBatches"));
        assertEquals(new BigDecimal("3000000.00"), summary.get("totalSupplierDebt"));
        assertEquals(1L, summary.get("suppliersWithDebtCount"));
    }

    @Test
    void testStockReceiptTotalQuantityHelper() {
        StockReceiptResponseDTO dto = new StockReceiptResponseDTO();
        assertEquals(BigDecimal.ZERO, dto.getTotalQuantity());

        StockReceiptResponseDTO.ItemDetail it1 = new StockReceiptResponseDTO.ItemDetail();
        it1.setQuantity(new BigDecimal("12.500"));
        StockReceiptResponseDTO.ItemDetail it2 = new StockReceiptResponseDTO.ItemDetail();
        it2.setQuantity(new BigDecimal("7.500"));

        dto.setItems(List.of(it1, it2));
        assertEquals(new BigDecimal("20.000"), dto.getTotalQuantity());
    }

    @Test
    void testPrintPreviewEndpoints_AllThreeOperations() {
        com.cvdcms.controller.InventoryPageController pageController =
                new com.cvdcms.controller.InventoryPageController(receiptService, issueService);

        User user = new User();
        user.setUserId(1L);
        user.setUsername("kho_user");

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);
        session.setAttribute("roleNames", List.of("QUAN_LY_KHO"));

        org.springframework.ui.ExtendedModelMap model = new org.springframework.ui.ExtendedModelMap();

        InventoryBatch sampleBatch = new InventoryBatch();
        sampleBatch.setBatchId(50L);
        sampleBatch.setBatchNumber("LO-01");
        sampleBatch.setExpiryDate(LocalDate.now().plusMonths(6));

        // 1. Nhập kho
        StockMovement receipt = new StockMovement();
        receipt.setMovementId(100L);
        receipt.setMovementCode("PNK-2026-001");
        receipt.setMovementType(StockMovementType.RECEIPT);
        receipt.setBranch(branch1);
        receipt.setSupplier(supplier);
        receipt.setItem(material);
        receipt.setBatch(sampleBatch);
        receipt.setPerformedBy(staffUser);
        receipt.setQtyChange(new BigDecimal("10.00"));
        receipt.setUnitCost(new BigDecimal("100000.00"));
        receipt.setMovementAt(LocalDateTime.now());
        when(stockMovementRepository.findById(100L)).thenReturn(Optional.of(receipt));
        when(stockMovementRepository.findByMovementCodeWithDetails("PNK-2026-001", StockMovementType.RECEIPT))
                .thenReturn(List.of(receipt));
        when(financialTransactionRepository.findSupplierPayments(1L, 10L, null, null)).thenReturn(List.of());
        when(accessService.canAccessBranch(1L, 1L)).thenReturn(true);

        String receiptView = pageController.printReceiptPage(100L, session, model);
        assertEquals("inventory/print-receipt", receiptView);
        assertNotNull(model.get("receipt"));
        assertNotNull(model.get("printedAt"));
        assertEquals("inventory", model.get("activeMenu"));

        // 2. Xuất kho thông thường
        StockMovement issue = new StockMovement();
        issue.setMovementId(200L);
        issue.setMovementCode("PXK-2026-001");
        issue.setMovementType(StockMovementType.ISSUE);
        issue.setReferenceType(StockIssueType.DISCARD_EXPIRED.name());
        issue.setBranch(branch1);
        issue.setItem(material);
        issue.setBatch(sampleBatch);
        issue.setPerformedBy(staffUser);
        issue.setQtyChange(new BigDecimal("-5.00"));
        issue.setUnitCost(new BigDecimal("100000.00"));
        issue.setMovementAt(LocalDateTime.now());
        when(stockMovementRepository.findById(200L)).thenReturn(Optional.of(issue));
        when(stockMovementRepository.findByMovementCodeWithDetails("PXK-2026-001", StockMovementType.ISSUE))
                .thenReturn(List.of(issue));

        org.springframework.ui.ExtendedModelMap modelIssue = new org.springframework.ui.ExtendedModelMap();
        String issueView = pageController.printIssuePage(200L, session, modelIssue);
        assertEquals("inventory/print-issue", issueView);
        assertNotNull(modelIssue.get("issue"));

        // 3. Điều chuyển kho liên chi nhánh
        StockMovement transfer = new StockMovement();
        transfer.setMovementId(300L);
        transfer.setMovementCode("PDC-2026-001");
        transfer.setMovementType(StockMovementType.TRANSFER_OUT);
        transfer.setReferenceType("TRANSFER_BRANCH");
        transfer.setReferenceId(2L);
        transfer.setBranch(branch1);
        transfer.setItem(material);
        transfer.setBatch(sampleBatch);
        transfer.setPerformedBy(staffUser);
        transfer.setQtyChange(new BigDecimal("-4.00"));
        transfer.setUnitCost(new BigDecimal("100000.00"));
        transfer.setMovementAt(LocalDateTime.now());
        when(stockMovementRepository.findById(300L)).thenReturn(Optional.of(transfer));
        when(stockMovementRepository.findByMovementCodeWithDetails("PDC-2026-001", StockMovementType.TRANSFER_OUT))
                .thenReturn(List.of(transfer));
        when(branchRepository.findById(2L)).thenReturn(Optional.of(branch2));

        // Gọi qua printIssuePage nhận diện TRANSFER -> print-transfer
        org.springframework.ui.ExtendedModelMap modelTrans1 = new org.springframework.ui.ExtendedModelMap();
        String transView1 = pageController.printIssuePage(300L, session, modelTrans1);
        assertEquals("inventory/print-transfer", transView1);

        // Gọi qua printTransferPage trực tiếp
        org.springframework.ui.ExtendedModelMap modelTrans2 = new org.springframework.ui.ExtendedModelMap();
        String transView2 = pageController.printTransferPage(300L, session, modelTrans2);
        assertEquals("inventory/print-transfer", transView2);
        assertNotNull(modelTrans2.get("issue"));
    }

    @Test
    void testPrintPreview_UnauthorizedBranchRejected() {
        com.cvdcms.controller.InventoryPageController pageController =
                new com.cvdcms.controller.InventoryPageController(receiptService, issueService);

        User user = new User();
        user.setUserId(99L);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);

        StockMovement receipt = new StockMovement();
        receipt.setMovementId(101L);
        receipt.setMovementCode("PNK-2026-101");
        receipt.setMovementType(StockMovementType.RECEIPT);
        receipt.setBranch(branch1);
        when(stockMovementRepository.findById(101L)).thenReturn(Optional.of(receipt));
        when(accessService.canAccessBranch(99L, 1L)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> pageController.printReceiptPage(101L, session, new org.springframework.ui.ExtendedModelMap()));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }
}
