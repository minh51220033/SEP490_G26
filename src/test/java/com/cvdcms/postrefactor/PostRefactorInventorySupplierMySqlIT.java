package com.cvdcms.postrefactor;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.VisitPrescriptionVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.*;
import com.cvdcms.service.impl.PrescriptionServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * AGENT 1 (inv-qa) — Phase 2 Real-MySQL 8.0 Integration & Security Test Suite
 * Target: isolated `cv_dcms_post_refactor_test` (127.0.0.1:3307) via `postrefactor-mysql` profile.
 *
 * Covers Suites A–F:
 *  - Suite A: Supplier CRUD, normalization, lifecycle & schema length parity (INV-BUG-01)
 *  - Suite B: Material & Medication unified catalog, pharma_specs_json round-trip & cross-edit guard
 *  - Suite C: Stock Receipt, immediate payment, rollback atomicity & metadata truncation (INV-BUG-07)
 *  - Suite D: Stock Issue FEFO, expiry boundary, LOCKED/RECALLED & PRESCRIPTION_OUT guards (INV-BUG-03),
 *             inter-branch transfer & expiry mismatch (INV-BUG-08), rollback, parallel over-issue concurrency,
 *             and expired-stock low-stock masking (INV-BUG-06)
 *  - Suite E: Supplier Payment, debt summaries, concurrent overpayment race, clientRequestId rollback poisoning
 *             & backdated 5s dup guard (INV-BUG-05), and unallocated payment vs unpaid receipts (INV-BUG-09)
 *  - Suite F: Prescription -> Medicine Invoice FEFO deduction, cancel behavior, direct sync,
 *             and full MockMvc RBAC & privilege-escalation checks (INV-BUG-02)
 */
@SpringBootTest
@ActiveProfiles("postrefactor-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
public class PostRefactorInventorySupplierMySqlIT {

    // Base seeded IDs (READ-ONLY — never mutated destructively)
    private static final Long BRANCH_1_ID = 1L;
    private static final Long BRANCH_2_ID = 2L;
    private static final Long BRANCH_INACTIVE_ID = 3L;

    private static final Long USER_SYS_ADMIN_ID = 1L;
    private static final Long USER_INV_B1_ID = 3L;
    private static final Long USER_INV_B2_ID = 4L;
    private static final Long USER_INV_RO_B1_ID = 5L;
    private static final Long USER_ACC_B1_ID = 6L;
    private static final Long USER_DOC_B1_ID = 7L;
    private static final Long USER_RECEP_B1_ID = 9L;
    private static final Long USER_PATIENT_A_ID = 13L;

    private static final Long STAFF_DOC_B1_ID = 6L;
    private static final Long PATIENT_A_ID = 1L;

    private static final Long SUP_ACTIVE_1_ID = 1L;
    private static final Long SUP_INACTIVE_ID = 4L;
    private static final Long ITEM_AMOX_ID = 2L;
    private static final Long ITEM_INACTIVE_ID = 6L;

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;

    @Autowired private SupplierService supplierService;
    @Autowired private MaterialService materialService;
    @Autowired private MedicationService medicationService;
    @Autowired private BranchInventoryService branchInventoryService;
    @Autowired private MaterialBatchService materialBatchService;
    @Autowired private StockReceiptService stockReceiptService;
    @Autowired private StockIssueService stockIssueService;
    @Autowired private SupplierPaymentService supplierPaymentService;
    @Autowired private PrescriptionServiceImpl prescriptionService;
    @Autowired private InvoiceService invoiceService;
    @Autowired private VisitPrescriptionStore visitPrescriptionStore;

    @Autowired private SupplierRepository supplierRepository;
    @Autowired private InventoryItemRepository inventoryItemRepository;
    @Autowired private InventoryBatchRepository inventoryBatchRepository;
    @Autowired private StockMovementRepository stockMovementRepository;
    @Autowired private FinancialTransactionRepository financialTransactionRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PatientProfileRepository patientProfileRepository;
    @Autowired private StaffProfileRepository staffProfileRepository;
    @Autowired private VisitRepository visitRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    // ==================== HELPERS ====================

    private String uid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private String uniqueTaxCode() {
        // 10 digits guaranteed unique per call
        long num = 1_000_000_000L + (Math.abs(UUID.randomUUID().getMostSignificantBits()) % 8_999_999_999L);
        return String.valueOf(num);
    }

    private MockHttpSession sessionFor(Long userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new AssertionError("Seeded user missing: " + userId));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", u);
        session.setAttribute("roleNames", userRepository.findActiveRoleNamesByUserId(userId));
        return session;
    }

    private Supplier createFreshSupplier(String prefix) {
        SupplierCreateDTO dto = new SupplierCreateDTO();
        dto.setSupplierCode(prefix + "_" + uid());
        dto.setSupplierName("NCC Test " + prefix + " " + uid());
        dto.setTaxCode(uniqueTaxCode());
        dto.setPhoneNumber("0901234567");
        dto.setAddress("123 Test Street");
        return supplierService.create(dto);
    }

    private InventoryItem createFreshMaterial(String prefix, String category, String unit, BigDecimal threshold) {
        MaterialCreateDTO dto = new MaterialCreateDTO();
        dto.setMaterialCode(prefix + "_" + uid());
        dto.setMaterialName("Vat tu " + prefix + " " + uid());
        dto.setCategory(category);
        dto.setUnit(unit);
        dto.setMinStockThreshold(threshold);
        return materialService.create(dto);
    }

    private InventoryItem createFreshMedication(String prefix, BigDecimal salePrice) {
        MedicationDTO dto = MedicationDTO.builder()
                .drugCode(prefix + "_" + uid())
                .drugName("Thuoc Test " + prefix + " " + uid())
                .activeIngredient("Active-" + prefix)
                .unit("Viên")
                .usageInstruction("Uống sau ăn sáng/tối")
                .salePrice(salePrice)
                .build();
        MedicationDTO created = medicationService.createMedication(dto);
        return inventoryItemRepository.findById(created.getMedicationId()).orElseThrow();
    }

    private InventoryBatch createDirectBatch(Long branchId, InventoryItem item, Supplier supplier,
                                             String batchNo, LocalDate expiryDate,
                                             BigDecimal qty, BigDecimal unitCost, BatchStatus status) {
        InventoryBatch b = new InventoryBatch();
        b.setBranch(branchRepository.findById(branchId).orElseThrow());
        b.setItem(item);
        b.setSupplier(supplier);
        b.setBatchNumber(batchNo);
        b.setExpiryDate(expiryDate);
        b.setQtyImported(qty);
        b.setQtyOnHand(qty);
        b.setQtyReserved(BigDecimal.ZERO);
        b.setImportUnitCost(unitCost);
        b.setStatus(status);
        return inventoryBatchRepository.saveAndFlush(b);
    }

    private StockReceiptCreateDTO buildReceiptDto(Long branchId, Long supplierId, List<StockReceiptCreateDTO.Item> items) {
        StockReceiptCreateDTO dto = new StockReceiptCreateDTO();
        dto.setBranchId(branchId);
        dto.setSupplierId(supplierId);
        dto.setSupplierInvoiceNo("HD-" + uid());
        dto.setReceiptDate(LocalDate.now());
        dto.setAttachmentUrl("/uploads/invoices/test_" + uid() + ".pdf");
        dto.setNotes("Phieu nhap test");
        dto.setItems(items);
        return dto;
    }

    private StockReceiptCreateDTO.Item receiptItem(Long materialId, String batchNo, LocalDate expiry,
                                                   String qty, String unitPrice) {
        StockReceiptCreateDTO.Item item = new StockReceiptCreateDTO.Item();
        item.setMaterialId(materialId);
        item.setBatchNumber(batchNo);
        item.setExpiryDate(expiry);
        item.setQuantity(new BigDecimal(qty));
        item.setUnitPrice(new BigDecimal(unitPrice));
        return item;
    }

    private StockIssueCreateDTO buildIssueDto(Long branchId, String type, List<StockIssueCreateDTO.Item> items) {
        StockIssueCreateDTO dto = new StockIssueCreateDTO();
        dto.setBranchId(branchId);
        dto.setIssueType(type);
        dto.setIssueDate(LocalDate.now());
        dto.setNotes("Phieu xuat test");
        dto.setItems(items);
        return dto;
    }

    private StockIssueCreateDTO.Item issueItem(Long materialId, Long batchId, String qty) {
        StockIssueCreateDTO.Item item = new StockIssueCreateDTO.Item();
        item.setMaterialId(materialId);
        item.setBatchId(batchId);
        item.setQuantity(new BigDecimal(qty));
        return item;
    }

    private Visit createFreshVisit(Long branchId, VisitStatus status) {
        Visit v = new Visit();
        v.setVisitCode("VIS-IT-" + uid());
        v.setBranch(branchRepository.findById(branchId).orElseThrow());
        v.setPatientProfile(patientProfileRepository.findById(PATIENT_A_ID).orElseThrow());
        v.setPrimaryDoctor(staffProfileRepository.findById(STAFF_DOC_B1_ID).orElseThrow());
        v.setVisitType(VisitType.WALK_IN);
        v.setStatus(status);
        v.setEmrStatus(EmrCompactStatus.DRAFT);
        v.setCheckInAt(LocalDateTime.now().minusMinutes(30));
        return visitRepository.saveAndFlush(v);
    }

    // ==================== SUITE A: SUPPLIER CRUD & SCHEMA PARITY ====================

    @Test
    @DisplayName("TC-SUP-01..04: Supplier create, normalization, duplicate checks, update & activate/deactivate lifecycle")
    void testA1_supplierCrudLifecycleNormalizationAndDuplicates() {
        String codeRaw = "  sup_it_" + uid().toLowerCase(Locale.ROOT) + "  ";
        String expectedCode = codeRaw.trim().toUpperCase(Locale.ROOT);
        String tax = uniqueTaxCode();

        SupplierCreateDTO createDto = new SupplierCreateDTO();
        createDto.setSupplierCode(codeRaw);
        createDto.setSupplierName("  Công   ty   Nha  Khoa  IT  ");
        createDto.setTaxCode(tax);
        createDto.setPhoneNumber("   ");
        createDto.setAddress("  123 Cầu Giấy  ");

        Supplier saved = supplierService.create(createDto);
        assertNotNull(saved.getSupplierId());
        assertEquals(expectedCode, saved.getSupplierCode());
        assertEquals("Công ty Nha Khoa IT", saved.getSupplierName());
        assertEquals(tax, saved.getTaxCode());
        assertNull(saved.getPhoneNumber());
        assertEquals("123 Cầu Giấy", saved.getAddress());
        assertTrue(saved.getIsActive());

        // Duplicate supplierCode (case-insensitive) -> 400
        SupplierCreateDTO dupCode = new SupplierCreateDTO();
        dupCode.setSupplierCode(expectedCode.toLowerCase(Locale.ROOT));
        dupCode.setSupplierName("Duplicate Code");
        assertThrows(IllegalArgumentException.class, () -> supplierService.create(dupCode));

        // Duplicate taxCode -> 400
        SupplierCreateDTO dupTax = new SupplierCreateDTO();
        dupTax.setSupplierCode("SUP_DUP_" + uid());
        dupTax.setSupplierName("Duplicate Tax");
        dupTax.setTaxCode(tax);
        assertThrows(IllegalArgumentException.class, () -> supplierService.create(dupTax));

        // Deactivate & double-deactivate guard
        Supplier deactivated = supplierService.deactivate(saved.getSupplierId());
        assertFalse(deactivated.getIsActive());
        assertThrows(IllegalArgumentException.class, () -> supplierService.deactivate(saved.getSupplierId()));

        // Update preserves isActive == false and allows keeping own code/taxCode
        SupplierUpdateDTO upd = new SupplierUpdateDTO();
        upd.setSupplierCode(expectedCode);
        upd.setSupplierName("Công ty Nha Khoa IT Updated");
        upd.setTaxCode(tax);
        upd.setPhoneNumber("0912345678");
        upd.setAddress("456 Xuân Thủy");
        Supplier updated = supplierService.update(saved.getSupplierId(), upd);
        assertFalse(updated.getIsActive(), "update() must preserve isActive");
        assertEquals("0912345678", updated.getPhoneNumber());

        // Activate & double-activate guard
        Supplier activated = supplierService.activate(saved.getSupplierId());
        assertTrue(activated.getIsActive());
        assertThrows(IllegalArgumentException.class, () -> supplierService.activate(saved.getSupplierId()));

        // Search by taxCode
        Page<Supplier> found = supplierService.search(tax, true, PageRequest.of(0, 10));
        assertEquals(1, found.getTotalElements());
        assertEquals(saved.getSupplierId(), found.getContent().get(0).getSupplierId());
    }

    @Test
    @DisplayName("TC-SUP-05 [INV-BUG-01]: Supplier name of 160 chars must not cause 500 MySQL DataTruncation (DTO allows 200 vs DDL VARCHAR(150))")
    void testA2_supplierName160CharsMustNotCrashWithMysqlTruncation_INV_BUG_01() throws Exception {
        SupplierCreateDTO dto = new SupplierCreateDTO();
        dto.setSupplierCode("SUP_LEN_" + uid());
        dto.setSupplierName("A".repeat(160));
        dto.setTaxCode(uniqueTaxCode());
        dto.setPhoneNumber("0909888777");

        // Expected correct behavior: either cleanly rejected with 400 (DTO/Entity aligned to 150) OR cleanly created with 201 (DDL expanded to 200).
        // Must NEVER fail with HTTP 500 / uncaught DataIntegrityViolationException!
        MvcResult result;
        try {
            result = mockMvc.perform(post("/api/suppliers")
                            .session(sessionFor(USER_INV_B1_ID))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andReturn();
        } catch (Exception ex) {
            fail("INV-BUG-01: 160-char supplierName passed DTO @Size(max=200) and crashed MySQL VARCHAR(150): " + ex.getMessage());
            return;
        }

        int status = result.getResponse().getStatus();
        assertTrue(status == 201 || status == 400,
                "INV-BUG-01: 160-char supplierName caused HTTP " + status
                        + " instead of 201 (if schema supports 200) or 400 (if DTO enforces 150). Body: "
                        + result.getResponse().getContentAsString());
    }

    @Test
    @DisplayName("TC-SUP-06: Seeded suppliers 1..4 load cleanly with phone_number populated")
    void testA3_seededSuppliersLoadCleanly() {
        Supplier s1 = supplierService.getById(SUP_ACTIVE_1_ID);
        assertEquals("SUP-ACTIVE-1", s1.getSupplierCode());
        assertEquals("0901112233", s1.getPhoneNumber());
        assertTrue(s1.getIsActive());

        Supplier s4 = supplierService.getById(SUP_INACTIVE_ID);
        assertEquals("SUP-INACTIVE", s4.getSupplierCode());
        assertFalse(s4.getIsActive());
    }

    // ==================== SUITE B: MATERIAL & MEDICATION CATALOG ====================

    @Test
    @DisplayName("TC-MAT-01..02: Material DENTAL_MATERIAL vs CONSUMABLE creation, search, categories & lifecycle")
    void testB1_materialCreateDentalAndConsumable() {
        InventoryItem dental = createFreshMaterial("MATD", "Trám răng", "Tuýp", new BigDecimal("12.50"));
        assertEquals(InventoryItemType.DENTAL_MATERIAL, dental.getItemType());
        assertEquals(new BigDecimal("12.50"), dental.getMinStockThreshold());
        assertFalse(Boolean.TRUE.equals(dental.getIsPrescriptionDrug()));

        InventoryItem consumable = createFreshMaterial("MATC", "Tiêu hao", "Hộp", new BigDecimal("5.00"));
        assertEquals(InventoryItemType.CONSUMABLE, consumable.getItemType());

        Page<InventoryItem> searched = materialService.search(dental.getItemCode(), "Trám răng", true, PageRequest.of(0, 10));
        assertEquals(1, searched.getTotalElements());
        assertEquals(dental.getItemId(), searched.getContent().get(0).getItemId());

        // Deactivate & activate
        assertFalse(materialService.deactivate(dental.getItemId()).getIsActive());
        assertTrue(materialService.activate(dental.getItemId()).getIsActive());
    }

    @Test
    @DisplayName("TC-MAT-03..04: Medication pharma_specs_json MySQL round-trip, cross-edit guard & delete constraints")
    void testB2_medicationPharmaSpecsRoundTripCrossEditGuardAndDelete() {
        InventoryItem med = createFreshMedication("MEDIT", new BigDecimal("4500.00"));

        // Reload directly from DB to verify JSON column persistence
        InventoryItem reloaded = inventoryItemRepository.findById(med.getItemId()).orElseThrow();
        assertEquals(InventoryItemType.MEDICATION, reloaded.getItemType());
        assertTrue(Boolean.TRUE.equals(reloaded.getIsPrescriptionDrug()));
        assertEquals("Active-MEDIT", reloaded.getActiveIngredient());
        assertEquals("Uống sau ăn sáng/tối", reloaded.getUsageInstruction());
        assertEquals(0, new BigDecimal("4500.00").compareTo(reloaded.getSellingPrice()));

        // MaterialServiceImpl.update MUST block changing code/name/unit on a MEDICATION
        MaterialUpdateDTO illegalEdit = new MaterialUpdateDTO();
        illegalEdit.setMaterialCode(reloaded.getItemCode());
        illegalEdit.setMaterialName("Tampered Drug Name");
        illegalEdit.setCategory("Thuốc");
        illegalEdit.setUnit("Viên");
        illegalEdit.setMinStockThreshold(new BigDecimal("15.00"));
        assertThrows(IllegalArgumentException.class, () -> materialService.update(reloaded.getItemId(), illegalEdit));

        // MaterialServiceImpl.update ALLOWS changing minStockThreshold when code/name/unit unchanged
        MaterialUpdateDTO allowedEdit = new MaterialUpdateDTO();
        allowedEdit.setMaterialCode(reloaded.getItemCode());
        allowedEdit.setMaterialName(reloaded.getItemName());
        allowedEdit.setCategory("Thuốc");
        allowedEdit.setUnit("Viên");
        allowedEdit.setMinStockThreshold(new BigDecimal("25.00"));
        InventoryItem updatedMed = materialService.update(reloaded.getItemId(), allowedEdit);
        assertEquals(0, new BigDecimal("25.00").compareTo(updatedMed.getMinStockThreshold()));

        // Unreferenced medication can be deleted; referenced medication (seeded ID=1) is blocked
        assertThrows(IllegalArgumentException.class, () -> medicationService.deleteMedication(1L));
        medicationService.deleteMedication(reloaded.getItemId());
        assertTrue(inventoryItemRepository.findById(reloaded.getItemId()).isEmpty());
    }

    // ==================== SUITE C: STOCK RECEIPT, ROLLBACK & METADATA ====================

    @Test
    @DisplayName("TC-REC-01..02: Stock receipt creates batch, increments existing batch, records immediate payment & reconciles debt")
    void testC1_stockReceiptBatchUpsertAndImmediatePayment() {
        Supplier sup = createFreshSupplier("SUPREC");
        InventoryItem mat = createFreshMaterial("MREC", "Trám răng", "Ống", new BigDecimal("10.00"));
        String batchNo = "LOT-" + uid();
        LocalDate exp = LocalDate.now().plusMonths(12);

        // Receipt 1: 10 units @ 100,000 = 1,000,000; immediate payment = 400,000 -> debt = 600,000
        StockReceiptCreateDTO r1 = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), batchNo, exp, "10.00", "100000.00")));
        r1.setPaidAmount(new BigDecimal("400000.00"));
        r1.setPaymentMethod("BANK_TRANSFER");
        r1.setPaymentReferenceNo("FT-REC-" + uid());

        StockReceiptResponseDTO res1 = stockReceiptService.create(r1, USER_INV_B1_ID);
        assertNotNull(res1.getReceiptId());
        assertEquals(0, new BigDecimal("1000000.00").compareTo(res1.getTotalAmount()));
        assertEquals(0, new BigDecimal("400000.00").compareTo(res1.getPaidAmount()));
        assertEquals(0, new BigDecimal("600000.00").compareTo(res1.getRemainingDebt()));

        // Receipt 2: increment SAME batch (+5 units @ 110,000 = 550,000), unpaid -> total debt = 1,150,000
        StockReceiptCreateDTO r2 = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), batchNo, exp, "5.00", "110000.00")));
        StockReceiptResponseDTO res2 = stockReceiptService.create(r2, USER_INV_B1_ID);
        assertEquals(0, new BigDecimal("550000.00").compareTo(res2.getTotalAmount()));

        // Verify InventoryBatch updated cumulatively
        BigDecimal totalOnHand = inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_1_ID, mat.getItemId());
        assertEquals(0, new BigDecimal("15.00").compareTo(totalOnHand));

        // Verify SupplierDebtSummary reconciles accurately
        SupplierDebtSummaryDTO debt = supplierPaymentService.getSupplierDebtDetailForFinance(
                BRANCH_1_ID, sup.getSupplierId(), USER_ACC_B1_ID);
        assertEquals(2, debt.getReceiptCount());
        assertEquals(0, new BigDecimal("1550000.00").compareTo(debt.getTotalImportAmount()));
        assertEquals(0, new BigDecimal("400000.00").compareTo(debt.getTotalPaidAmount()));
        assertEquals(0, new BigDecimal("1150000.00").compareTo(debt.getRemainingDebt()));
    }

    @Test
    @DisplayName("TC-REC-03: Stock receipt rejects invalid dates, attachments, inactive refs, duplicate batches, mismatched expiry & over-payment")
    void testC2_stockReceiptValidations() {
        Supplier sup = createFreshSupplier("SUPVAL");
        InventoryItem mat = createFreshMaterial("MVAL", "Trám răng", "Ống", new BigDecimal("10.00"));
        LocalDate validExp = LocalDate.now().plusMonths(6);

        // Future receiptDate
        StockReceiptCreateDTO futureDate = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), "B1", validExp, "5", "10000")));
        futureDate.setReceiptDate(LocalDate.now().plusDays(1));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(futureDate, USER_INV_B1_ID)).getStatusCode());

        // Expiry before receiptDate
        StockReceiptCreateDTO expiredReceipt = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), "B2", LocalDate.now().minusDays(1), "5", "10000")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(expiredReceipt, USER_INV_B1_ID)).getStatusCode());

        // Path traversal attachmentUrl
        StockReceiptCreateDTO badUrl = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), "B3", validExp, "5", "10000")));
        badUrl.setAttachmentUrl("/uploads/invoices/../../etc/passwd.pdf");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(badUrl, USER_INV_B1_ID)).getStatusCode());

        // Inactive branch 3 (using sys_admin who can access branch 3)
        StockReceiptCreateDTO inactiveBranch = buildReceiptDto(BRANCH_INACTIVE_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), "B4", validExp, "5", "10000")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(inactiveBranch, USER_SYS_ADMIN_ID)).getStatusCode());

        // Inactive supplier 4
        StockReceiptCreateDTO inactiveSup = buildReceiptDto(BRANCH_1_ID, SUP_INACTIVE_ID,
                List.of(receiptItem(mat.getItemId(), "B5", validExp, "5", "10000")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(inactiveSup, USER_INV_B1_ID)).getStatusCode());

        // Inactive item 6
        StockReceiptCreateDTO inactiveItem = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(ITEM_INACTIVE_ID, "B6", validExp, "5", "10000")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(inactiveItem, USER_INV_B1_ID)).getStatusCode());

        // Duplicate (item, batchNumber) in same receipt
        StockReceiptCreateDTO dupLines = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(), List.of(
                receiptItem(mat.getItemId(), "SAME-LOT", validExp, "5", "10000"),
                receiptItem(mat.getItemId(), "same-lot", validExp, "3", "10000")
        ));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(dupLines, USER_INV_B1_ID)).getStatusCode());

        // Existing batch with mismatched expiryDate
        String existLot = "LOT-MISM-" + uid();
        createDirectBatch(BRANCH_1_ID, mat, sup, existLot, validExp, new BigDecimal("5.00"), new BigDecimal("10000.00"), BatchStatus.ACTIVE);
        StockReceiptCreateDTO mismExp = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), existLot, validExp.plusDays(10), "5", "10000")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(mismExp, USER_INV_B1_ID)).getStatusCode());
    }

    @Test
    @DisplayName("TC-REC-04: Stock receipt atomically rolls back batch & movements on mid-loop or paidAmount > total failure")
    void testC3_stockReceiptTransactionRollback() {
        Supplier sup = createFreshSupplier("SUPRB");
        InventoryItem mat = createFreshMaterial("MRB", "Trám răng", "Ống", new BigDecimal("10.00"));
        LocalDate exp = LocalDate.now().plusMonths(6);

        // Case 1: Item #1 valid (would create batch), Item #2 is inactive item -> MUST rollback Item #1 batch
        StockReceiptCreateDTO failMidLoop = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(), List.of(
                receiptItem(mat.getItemId(), "RB-LOT-1", exp, "10", "50000"),
                receiptItem(ITEM_INACTIVE_ID, "RB-LOT-2", exp, "5", "50000")
        ));
        assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(failMidLoop, USER_INV_B1_ID));
        assertEquals(0, BigDecimal.ZERO.compareTo(inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_1_ID, mat.getItemId())),
                "Mid-loop failure must roll back item #1 batch creation");

        // Case 2: All items valid, but paidAmount > totalAmount -> MUST rollback batches created in loop
        StockReceiptCreateDTO failOverpaid = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), "RB-LOT-3", exp, "2", "50000")));
        failOverpaid.setPaidAmount(new BigDecimal("200000.00")); // total is only 100,000
        assertThrows(ResponseStatusException.class, () -> stockReceiptService.create(failOverpaid, USER_INV_B1_ID));
        assertEquals(0, BigDecimal.ZERO.compareTo(inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_1_ID, mat.getItemId())),
                "paidAmount > total failure must roll back all batches saved in the loop");
    }

    @Test
    @DisplayName("TC-REC-05 [INV-BUG-07]: Long invoiceNo + attachmentUrl + notes (>255 combined) preserves inv & att URL without corrupting attachment")
    void testC4_stockReceiptLongMetadataPreserved_INV_BUG_07() {
        Supplier sup = createFreshSupplier("SUPMETA");
        InventoryItem mat = createFreshMaterial("MMETA", "Trám răng", "Ống", new BigDecimal("10.00"));
        String invoiceNo = "INV-2026-LONG-00001-00002-00003-00004-00005"; // 43 chars (<= 50)
        String attachmentUrl = "/uploads/invoices/inv_2026_very_long_invoice_document_name_for_supplier_abc_xyz_001.pdf"; // 87 chars (<= 500)
        String notes = "Ghi chú chi tiết lô hàng nhập kho rất dài dùng để kiểm thử việc mã hóa metadata vào stock_movements.notes không bị cắt mất trường inv hoặc att";

        StockReceiptCreateDTO dto = buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                List.of(receiptItem(mat.getItemId(), "META-" + uid(), LocalDate.now().plusMonths(6), "5", "20000")));
        dto.setSupplierInvoiceNo(invoiceNo);
        dto.setAttachmentUrl(attachmentUrl);
        dto.setNotes(notes);

        StockReceiptResponseDTO created = stockReceiptService.create(dto, USER_INV_B1_ID);
        StockReceiptResponseDTO reloaded = stockReceiptService.getById(created.getReceiptId(), USER_INV_B1_ID);

        assertEquals(invoiceNo, reloaded.getSupplierInvoiceNo(), "supplierInvoiceNo must be preserved intact");
        assertEquals(attachmentUrl, reloaded.getAttachmentUrl(), "attachmentUrl must never be truncated or corrupted");
        assertNotNull(reloaded.getNotes(), "note prefix must still be stored within DDL VARCHAR(255) budget");
        assertTrue(reloaded.getNotes().startsWith("Ghi chú chi tiết"), "note content must remain readable");
        // Note: full >255 combined metadata persistence is tracked as formal Schema-Change Proposal INV-MED-01 (widen stock_movements.notes to TEXT).
    }

    // ==================== SUITE D: STOCK ISSUE, FEFO, TRANSFER, CONCURRENCY & LOW STOCK ====================

    @Test
    @DisplayName("TC-ISS-01..02: Auto-FEFO deducts today-boundary -> near -> long, skips expired & marks depleted OUT_OF_STOCK")
    void testD1_stockIssueFefoAndExpiryBoundary() {
        Supplier sup = createFreshSupplier("SUPFEFO");
        InventoryItem mat = createFreshMaterial("MFEFO", "Trám răng", "Ống", new BigDecimal("5.00"));
        LocalDate today = LocalDate.now();

        InventoryBatch bExp = createDirectBatch(BRANCH_1_ID, mat, sup, "EXP-" + uid(), today.minusDays(5), new BigDecimal("30.00"), new BigDecimal("10000"), BatchStatus.EXPIRED);
        InventoryBatch bToday = createDirectBatch(BRANCH_1_ID, mat, sup, "TODAY-" + uid(), today, new BigDecimal("4.00"), new BigDecimal("10000"), BatchStatus.ACTIVE);
        InventoryBatch bNear = createDirectBatch(BRANCH_1_ID, mat, sup, "NEAR-" + uid(), today.plusDays(15), new BigDecimal("6.00"), new BigDecimal("10000"), BatchStatus.ACTIVE);
        InventoryBatch bLong = createDirectBatch(BRANCH_1_ID, mat, sup, "LONG-" + uid(), today.plusDays(180), new BigDecimal("20.00"), new BigDecimal("10000"), BatchStatus.ACTIVE);

        StockIssueCreateDTO dto = buildIssueDto(BRANCH_1_ID, "INTERNAL_USE",
                List.of(issueItem(mat.getItemId(), null, "12.00")));
        StockIssueResponseDTO res = stockIssueService.create(dto, USER_INV_B1_ID);

        assertEquals(3, res.getItems().size(), "Should span 3 non-expired batches in FEFO order");
        assertEquals(bToday.getBatchId(), res.getItems().get(0).getBatchId());
        assertEquals(0, new BigDecimal("4.00").compareTo(res.getItems().get(0).getQuantity()));
        assertEquals(bNear.getBatchId(), res.getItems().get(1).getBatchId());
        assertEquals(0, new BigDecimal("6.00").compareTo(res.getItems().get(1).getQuantity()));
        assertEquals(bLong.getBatchId(), res.getItems().get(2).getBatchId());
        assertEquals(0, new BigDecimal("2.00").compareTo(res.getItems().get(2).getQuantity()));

        // Reload from MySQL
        InventoryBatch rExp = inventoryBatchRepository.findById(bExp.getBatchId()).orElseThrow();
        InventoryBatch rToday = inventoryBatchRepository.findById(bToday.getBatchId()).orElseThrow();
        InventoryBatch rNear = inventoryBatchRepository.findById(bNear.getBatchId()).orElseThrow();
        InventoryBatch rLong = inventoryBatchRepository.findById(bLong.getBatchId()).orElseThrow();

        assertEquals(0, new BigDecimal("30.00").compareTo(rExp.getQtyOnHand()), "Expired batch must be untouched");
        assertEquals(0, BigDecimal.ZERO.compareTo(rToday.getQtyOnHand()));
        assertEquals(BatchStatus.OUT_OF_STOCK, rToday.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(rNear.getQtyOnHand()));
        assertEquals(BatchStatus.OUT_OF_STOCK, rNear.getStatus());
        assertEquals(0, new BigDecimal("18.00").compareTo(rLong.getQtyOnHand()));
        assertEquals(BatchStatus.ACTIVE, rLong.getStatus());
    }

    @Test
    @DisplayName("TC-ISS-03..05: Expired batch blocked for INTERNAL_USE/TRANSFER/OTHER; DISCARD_EXPIRED works; OTHER requires reason")
    void testD2_expiredGuardDiscardExpiredAndOtherReason() {
        Supplier sup = createFreshSupplier("SUPEXP");
        InventoryItem mat = createFreshMaterial("MEXP", "Trám răng", "Ống", new BigDecimal("5.00"));
        InventoryBatch bExp = createDirectBatch(BRANCH_1_ID, mat, sup, "EXP-" + uid(), LocalDate.now().minusDays(3), new BigDecimal("10.00"), new BigDecimal("10000"), BatchStatus.EXPIRED);

        // Explicit expired batch blocked for INTERNAL_USE
        StockIssueCreateDTO internalExp = buildIssueDto(BRANCH_1_ID, "INTERNAL_USE",
                List.of(issueItem(mat.getItemId(), bExp.getBatchId(), "2.00")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockIssueService.create(internalExp, USER_INV_B1_ID)).getStatusCode());

        // Explicit expired batch blocked for TRANSFER
        StockIssueCreateDTO transferExp = buildIssueDto(BRANCH_1_ID, "TRANSFER",
                List.of(issueItem(mat.getItemId(), bExp.getBatchId(), "2.00")));
        transferExp.setDestinationBranchId(BRANCH_2_ID);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockIssueService.create(transferExp, USER_INV_B1_ID)).getStatusCode());

        // OTHER without reason blocked
        StockIssueCreateDTO otherNoReason = buildIssueDto(BRANCH_1_ID, "OTHER",
                List.of(issueItem(mat.getItemId(), bExp.getBatchId(), "2.00")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockIssueService.create(otherNoReason, USER_INV_B1_ID)).getStatusCode());

        // DISCARD_EXPIRED auto-mode succeeds on expired batch
        StockIssueCreateDTO discard = buildIssueDto(BRANCH_1_ID, "DISCARD_EXPIRED",
                List.of(issueItem(mat.getItemId(), null, "4.00")));
        StockIssueResponseDTO res = stockIssueService.create(discard, USER_INV_B1_ID);
        assertEquals("DISCARD_EXPIRED", res.getIssueType());
        assertEquals(0, new BigDecimal("6.00").compareTo(
                inventoryBatchRepository.findById(bExp.getBatchId()).orElseThrow().getQtyOnHand()));
    }

    @Test
    @DisplayName("TC-ISS-08a [INV-BUG-03]: Explicit batchId issue MUST reject LOCKED and RECALLED batches")
    void testD3_explicitBatchMustRejectLockedAndRecalled_INV_BUG_03() {
        Supplier sup = createFreshSupplier("SUPLOCK");
        InventoryItem mat = createFreshMaterial("MLOCK", "Trám răng", "Ống", new BigDecimal("5.00"));
        InventoryBatch locked = createDirectBatch(BRANCH_1_ID, mat, sup, "LCK-" + uid(), LocalDate.now().plusDays(120), new BigDecimal("10.00"), new BigDecimal("10000"), BatchStatus.LOCKED);
        InventoryBatch recalled = createDirectBatch(BRANCH_1_ID, mat, sup, "RCL-" + uid(), LocalDate.now().plusDays(120), new BigDecimal("10.00"), new BigDecimal("10000"), BatchStatus.RECALLED);

        StockIssueCreateDTO reqLocked = buildIssueDto(BRANCH_1_ID, "INTERNAL_USE",
                List.of(issueItem(mat.getItemId(), locked.getBatchId(), "2.00")));
        assertThrows(ResponseStatusException.class, () -> stockIssueService.create(reqLocked, USER_INV_B1_ID),
                "INV-BUG-03: Issuing a LOCKED batch via explicit batchId must be rejected!");

        StockIssueCreateDTO reqRecalled = buildIssueDto(BRANCH_1_ID, "INTERNAL_USE",
                List.of(issueItem(mat.getItemId(), recalled.getBatchId(), "2.00")));
        assertThrows(ResponseStatusException.class, () -> stockIssueService.create(reqRecalled, USER_INV_B1_ID),
                "INV-BUG-03: Issuing a RECALLED batch via explicit batchId must be rejected!");
    }

    @Test
    @DisplayName("TC-ISS-08b [INV-BUG-03]: Manual StockIssueService.create MUST reject PRESCRIPTION_OUT and never allow expired bypass")
    void testD4_manualIssueMustRejectPrescriptionOutType_INV_BUG_03() {
        Supplier sup = createFreshSupplier("SUPRXB");
        InventoryItem mat = createFreshMaterial("MRXB", "Trám răng", "Ống", new BigDecimal("5.00"));
        InventoryBatch exp = createDirectBatch(BRANCH_1_ID, mat, sup, "EXP-RX-" + uid(), LocalDate.now().minusDays(2), new BigDecimal("10.00"), new BigDecimal("10000"), BatchStatus.EXPIRED);

        StockIssueCreateDTO bypass = buildIssueDto(BRANCH_1_ID, "PRESCRIPTION_OUT",
                List.of(issueItem(mat.getItemId(), exp.getBatchId(), "3.00")));
        assertThrows(ResponseStatusException.class, () -> stockIssueService.create(bypass, USER_INV_B1_ID),
                "INV-BUG-03: Manual issue API must reject PRESCRIPTION_OUT and must not bypass expired-batch guard!");
    }

    @Test
    @DisplayName("TC-ISS-04..07: Over-issue guard, inter-branch transfer (TRANSFER_OUT + TRANSFER_IN) & multi-item rollback")
    void testD5_overIssueTransferAndRollback() {
        Supplier sup = createFreshSupplier("SUPTRF");
        InventoryItem mat1 = createFreshMaterial("MTRF1", "Trám răng", "Ống", new BigDecimal("5.00"));
        InventoryItem mat2 = createFreshMaterial("MTRF2", "Trám răng", "Ống", new BigDecimal("5.00"));
        LocalDate exp = LocalDate.now().plusDays(150);
        String lot1 = "TRF1-" + uid();

        createDirectBatch(BRANCH_1_ID, mat1, sup, lot1, exp, new BigDecimal("10.00"), new BigDecimal("50000"), BatchStatus.ACTIVE);
        createDirectBatch(BRANCH_1_ID, mat2, sup, "TRF2-" + uid(), exp, new BigDecimal("2.00"), new BigDecimal("50000"), BatchStatus.ACTIVE);

        // Over-issue blocked
        StockIssueCreateDTO over = buildIssueDto(BRANCH_1_ID, "INTERNAL_USE",
                List.of(issueItem(mat1.getItemId(), null, "11.00")));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockIssueService.create(over, USER_INV_B1_ID)).getStatusCode());

        // Same-branch transfer blocked
        StockIssueCreateDTO sameBranch = buildIssueDto(BRANCH_1_ID, "TRANSFER",
                List.of(issueItem(mat1.getItemId(), null, "2.00")));
        sameBranch.setDestinationBranchId(BRANCH_1_ID);
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> stockIssueService.create(sameBranch, USER_INV_B1_ID)).getStatusCode());

        // Rollback test: Transfer mat1 (qty 4, valid) + mat2 (qty 5 > 2, over-issue) -> BOTH source & dest must be unchanged!
        StockIssueCreateDTO failTransfer = buildIssueDto(BRANCH_1_ID, "TRANSFER", List.of(
                issueItem(mat1.getItemId(), null, "4.00"),
                issueItem(mat2.getItemId(), null, "5.00")
        ));
        failTransfer.setDestinationBranchId(BRANCH_2_ID);
        assertThrows(ResponseStatusException.class, () -> stockIssueService.create(failTransfer, USER_INV_B1_ID));
        assertEquals(0, new BigDecimal("10.00").compareTo(inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_1_ID, mat1.getItemId())),
                "Source branch mat1 must roll back");
        assertEquals(0, BigDecimal.ZERO.compareTo(inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_2_ID, mat1.getItemId())),
                "Destination branch mat1 credit must roll back");

        // Valid transfer Branch 1 -> Branch 2 (qty 4)
        StockIssueCreateDTO okTransfer = buildIssueDto(BRANCH_1_ID, "TRANSFER",
                List.of(issueItem(mat1.getItemId(), null, "4.00")));
        okTransfer.setDestinationBranchId(BRANCH_2_ID);
        StockIssueResponseDTO res = stockIssueService.create(okTransfer, USER_INV_B1_ID);
        assertEquals("TRANSFER", res.getIssueType());
        assertEquals(BRANCH_2_ID, res.getDestinationBranchId());

        assertEquals(0, new BigDecimal("6.00").compareTo(inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_1_ID, mat1.getItemId())));
        assertEquals(0, new BigDecimal("4.00").compareTo(inventoryBatchRepository.sumOnHandByBranchAndItem(BRANCH_2_ID, mat1.getItemId())));

        List<StockMovement> outMovs = stockMovementRepository.findByMovementCodeWithDetails(res.getIssueCode(), StockMovementType.TRANSFER_OUT);
        List<StockMovement> inMovs = stockMovementRepository.findByMovementCodeWithDetails(res.getIssueCode(), StockMovementType.TRANSFER_IN);
        assertEquals(1, outMovs.size());
        assertEquals(1, inMovs.size());
        assertEquals(0, new BigDecimal("-4.00").compareTo(outMovs.get(0).getQtyChange()));
        assertEquals(0, new BigDecimal("4.00").compareTo(inMovs.get(0).getQtyChange()));
    }

    @Test
    @DisplayName("TC-ISS-09 [INV-BUG-08]: Transfer into destination batch with same batchNumber but different expiryDate must be rejected")
    void testD6_transferMustRejectMismatchedDestExpiry_INV_BUG_08() {
        Supplier sup = createFreshSupplier("SUPEXPTRF");
        InventoryItem mat = createFreshMaterial("MEXPTRF", "Trám răng", "Ống", new BigDecimal("5.00"));
        String sharedBatchNo = "SHARED-" + uid();

        createDirectBatch(BRANCH_1_ID, mat, sup, sharedBatchNo, LocalDate.now().plusDays(90), new BigDecimal("10.00"), new BigDecimal("10000"), BatchStatus.ACTIVE);
        createDirectBatch(BRANCH_2_ID, mat, sup, sharedBatchNo, LocalDate.now().plusDays(200), new BigDecimal("5.00"), new BigDecimal("10000"), BatchStatus.ACTIVE);

        StockIssueCreateDTO transfer = buildIssueDto(BRANCH_1_ID, "TRANSFER",
                List.of(issueItem(mat.getItemId(), null, "3.00")));
        transfer.setDestinationBranchId(BRANCH_2_ID);

        assertThrows(ResponseStatusException.class, () -> stockIssueService.create(transfer, USER_INV_B1_ID),
                "INV-BUG-08: creditDestinationBranch must not silently merge batches with different expiryDate!");
    }

    @Test
    @DisplayName("TC-ISS-10: Parallel concurrency over-issue race (5 threads x 4 units on 10-unit batch) never goes negative")
    void testD7_concurrentParallelOverIssueRace() throws Exception {
        Supplier sup = createFreshSupplier("SUPCONC");
        InventoryItem mat = createFreshMaterial("MCONC", "Trám răng", "Ống", new BigDecimal("5.00"));
        InventoryBatch batch = createDirectBatch(BRANCH_1_ID, mat, sup, "CONC-" + uid(), LocalDate.now().plusDays(120),
                new BigDecimal("10.00"), new BigDecimal("20000"), BatchStatus.ACTIVE);

        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        StockIssueCreateDTO req = buildIssueDto(BRANCH_1_ID, "INTERNAL_USE",
                                List.of(issueItem(mat.getItemId(), batch.getBatchId(), "4.00")));
                        stockIssueService.create(req, USER_INV_B1_ID);
                        succeeded.incrementAndGet();
                    } catch (ResponseStatusException rse) {
                        if (rse.getStatusCode() == HttpStatus.BAD_REQUEST) {
                            rejected.incrementAndGet();
                        } else {
                            unexpected.add(rse);
                        }
                    } catch (Throwable t) {
                        unexpected.add(t);
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            for (Future<?> f : futures) {
                f.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertTrue(unexpected.isEmpty(), "Unexpected concurrency exceptions: " + unexpected);
        assertEquals(2, succeeded.get(), "Exactly 2 of 5 threads (2 x 4 = 8 <= 10) must succeed");
        assertEquals(3, rejected.get(), "Exactly 3 threads must be rejected by over-issue guard");

        BigDecimal remaining = inventoryBatchRepository.findById(batch.getBatchId()).orElseThrow().getQtyOnHand();
        assertEquals(0, new BigDecimal("2.00").compareTo(remaining), "Batch qtyOnHand must be exactly 2.00 (never negative)");
    }

    @Test
    @DisplayName("TC-ISS-12 [INV-BUG-06]: Expired-only stock (0 valid + 50 expired) MUST trigger lowStock=true in BranchInventoryService")
    void testD8_expiredStockMustNotMaskLowStockAlert_INV_BUG_06() {
        // Seeded MED-AMOX (item_id=2) at Branch 1 has ONLY 1 batch: 50 EXPIRED units, 0 valid units, minStockThreshold=10
        Page<InventoryItemDTO> lowStockPage = branchInventoryService.search(
                BRANCH_1_ID, "MED-AMOX", true, PageRequest.of(0, 10));

        assertEquals(1, lowStockPage.getTotalElements(),
                "INV-BUG-06: MED-AMOX has 0 usable stock (50 expired) <= threshold 10, so lowStock=true MUST include it!");
        assertEquals(0, BigDecimal.ZERO.compareTo(lowStockPage.getContent().get(0).getCurrentStock()),
                "INV-BUG-06: currentStock in /api/inventory must exclude expired batches!");
    }

    // ==================== SUITE E: SUPPLIER PAYMENT, DEBT, CONCURRENCY & IDEMPOTENCY ====================

    @Test
    @DisplayName("TC-PAY-01..02: Supplier payment linked to receipt, debt update & overpayment/validation guards")
    void testE1_supplierPaymentAndGuards() {
        Supplier sup = createFreshSupplier("SUPPAY");
        InventoryItem mat = createFreshMaterial("MPAY", "Trám răng", "Ống", new BigDecimal("5.00"));

        StockReceiptResponseDTO receipt = stockReceiptService.create(
                buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                        List.of(receiptItem(mat.getItemId(), "PAY-" + uid(), LocalDate.now().plusMonths(6), "10", "50000"))),
                USER_INV_B1_ID);
        // Receipt total = 500,000

        // Overpayment > receipt remaining -> 400
        SupplierPaymentCreateDTO overpay = new SupplierPaymentCreateDTO();
        overpay.setBranchId(BRANCH_1_ID);
        overpay.setSupplierId(sup.getSupplierId());
        overpay.setReceiptId(receipt.getReceiptId());
        overpay.setAmount(new BigDecimal("600000.00"));
        overpay.setPaymentMethod("CASH");
        overpay.setClientRequestId("OVER-" + uid());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> supplierPaymentService.createPaymentForFinance(overpay, USER_ACC_B1_ID)).getStatusCode());

        // Future paymentDate -> 400
        SupplierPaymentCreateDTO future = new SupplierPaymentCreateDTO();
        future.setBranchId(BRANCH_1_ID);
        future.setSupplierId(sup.getSupplierId());
        future.setAmount(new BigDecimal("100000.00"));
        future.setPaymentDate(LocalDate.now().plusDays(1));
        future.setPaymentMethod("CASH");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> supplierPaymentService.createPaymentForFinance(future, USER_ACC_B1_ID)).getStatusCode());

        // Valid partial payment 300,000
        SupplierPaymentCreateDTO validPay = new SupplierPaymentCreateDTO();
        validPay.setBranchId(BRANCH_1_ID);
        validPay.setSupplierId(sup.getSupplierId());
        validPay.setReceiptId(receipt.getReceiptId());
        validPay.setAmount(new BigDecimal("300000.00"));
        validPay.setPaymentMethod("BANK_TRANSFER");
        validPay.setReferenceNo("FT-PAY-" + uid());
        validPay.setClientRequestId("PAY1-" + uid());

        SupplierPaymentResponseDTO paid = supplierPaymentService.createPaymentForFinance(validPay, USER_ACC_B1_ID);
        assertNotNull(paid.getSupplierPaymentId());
        assertEquals(receipt.getReceiptCode(), paid.getReceiptCode());

        // Verify remaining debt = 200,000
        SupplierDebtSummaryDTO debt = supplierPaymentService.getSupplierDebtDetailForFinance(BRANCH_1_ID, sup.getSupplierId(), USER_ACC_B1_ID);
        assertEquals(0, new BigDecimal("200000.00").compareTo(debt.getRemainingDebt()));

        // Pay remaining 200,000 -> settled
        SupplierPaymentCreateDTO settle = new SupplierPaymentCreateDTO();
        settle.setBranchId(BRANCH_1_ID);
        settle.setSupplierId(sup.getSupplierId());
        settle.setReceiptId(receipt.getReceiptId());
        settle.setAmount(new BigDecimal("200000.00"));
        settle.setPaymentMethod("CASH");
        settle.setClientRequestId("PAY2-" + uid());
        supplierPaymentService.createPaymentForFinance(settle, USER_ACC_B1_ID);

        // Paying already-settled receipt -> 400
        SupplierPaymentCreateDTO extra = new SupplierPaymentCreateDTO();
        extra.setBranchId(BRANCH_1_ID);
        extra.setSupplierId(sup.getSupplierId());
        extra.setReceiptId(receipt.getReceiptId());
        extra.setAmount(new BigDecimal("1000.00"));
        extra.setPaymentMethod("CASH");
        extra.setClientRequestId("PAY3-" + uid());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> supplierPaymentService.createPaymentForFinance(extra, USER_ACC_B1_ID)).getStatusCode());
    }

    @Test
    @DisplayName("TC-PAY-04: Concurrent supplier overpayment race (5 threads x 600k on 1M debt) allows exactly 1 payment")
    void testE2_supplierPaymentConcurrentOverpaymentRace() throws Exception {
        Supplier sup = createFreshSupplier("SUPPAYC");
        InventoryItem mat = createFreshMaterial("MPAYC", "Trám răng", "Ống", new BigDecimal("5.00"));
        stockReceiptService.create(
                buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                        List.of(receiptItem(mat.getItemId(), "PAYC-" + uid(), LocalDate.now().plusMonths(6), "10", "100000"))),
                USER_INV_B1_ID); // Debt = 1,000,000

        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final int idx = i;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        SupplierPaymentCreateDTO req = new SupplierPaymentCreateDTO();
                        req.setBranchId(BRANCH_1_ID);
                        req.setSupplierId(sup.getSupplierId());
                        // Distinct amounts per thread (600,001..600,005) prove READ_COMMITTED + FOR UPDATE debt check (not 5s same-amount dup guard) prevents overpayment!
                        req.setAmount(new BigDecimal(600001 + idx).setScale(2));
                        req.setPaymentMethod("BANK_TRANSFER");
                        req.setClientRequestId("CONC-PAY-" + idx + "-" + uid());
                        supplierPaymentService.createPaymentForFinance(req, USER_ACC_B1_ID);
                        succeeded.incrementAndGet();
                    } catch (ResponseStatusException rse) {
                        if (rse.getStatusCode() == HttpStatus.BAD_REQUEST) {
                            rejected.incrementAndGet();
                        } else {
                            unexpected.add(rse);
                        }
                    } catch (Throwable t) {
                        unexpected.add(t);
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            for (Future<?> f : futures) {
                f.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertTrue(unexpected.isEmpty(), "Unexpected concurrency exceptions: " + unexpected);
        assertEquals(1, succeeded.get(), "Exactly 1 payment of 600,000 against 1,000,000 debt must succeed");
        assertEquals(4, rejected.get(), "4 concurrent overpayment attempts must be rejected");

        SupplierDebtSummaryDTO debt = supplierPaymentService.getSupplierDebtDetailForFinance(BRANCH_1_ID, sup.getSupplierId(), USER_ACC_B1_ID);
        assertTrue(debt.getTotalPaidAmount().compareTo(new BigDecimal("600001.00")) >= 0
                        && debt.getTotalPaidAmount().compareTo(new BigDecimal("600005.00")) <= 0,
                "Exactly one 600,00x payment must be persisted, got totalPaid=" + debt.getTotalPaidAmount());
        assertEquals(0, new BigDecimal("1000000.00").subtract(debt.getTotalPaidAmount()).compareTo(debt.getRemainingDebt()));
    }

    @Test
    @DisplayName("TC-PAY-03a [INV-BUG-05]: Failed payment must NOT poison clientRequestId for subsequent valid retry")
    void testE3_failedPaymentMustNotPoisonClientRequestId_INV_BUG_05() {
        Supplier sup = createFreshSupplier("SUPIDEM");
        InventoryItem mat = createFreshMaterial("MIDEM", "Trám răng", "Ống", new BigDecimal("5.00"));
        stockReceiptService.create(
                buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                        List.of(receiptItem(mat.getItemId(), "IDEM-" + uid(), LocalDate.now().plusMonths(6), "5", "100000"))),
                USER_INV_B1_ID); // Debt = 500,000

        String sharedReqId = "RETRY-REQ-" + uid();

        // Attempt 1: fails due to excessive amount (900k > 500k)
        SupplierPaymentCreateDTO badAttempt = new SupplierPaymentCreateDTO();
        badAttempt.setBranchId(BRANCH_1_ID);
        badAttempt.setSupplierId(sup.getSupplierId());
        badAttempt.setAmount(new BigDecimal("900000.00"));
        badAttempt.setPaymentMethod("CASH");
        badAttempt.setClientRequestId(sharedReqId);
        assertThrows(ResponseStatusException.class, () -> supplierPaymentService.createPaymentForFinance(badAttempt, USER_ACC_B1_ID));

        // Attempt 2: immediate retry with SAME clientRequestId and valid amount (200k) MUST succeed!
        SupplierPaymentCreateDTO validRetry = new SupplierPaymentCreateDTO();
        validRetry.setBranchId(BRANCH_1_ID);
        validRetry.setSupplierId(sup.getSupplierId());
        validRetry.setAmount(new BigDecimal("200000.00"));
        validRetry.setPaymentMethod("CASH");
        validRetry.setClientRequestId(sharedReqId);

        SupplierPaymentResponseDTO saved = assertDoesNotThrow(
                () -> supplierPaymentService.createPaymentForFinance(validRetry, USER_ACC_B1_ID),
                "INV-BUG-05: Failed/rolled-back attempt poisoned in-memory recentRequestIds for 30s!");
        assertNotNull(saved.getSupplierPaymentId());

        // Attempt 3: duplicate retry AFTER success with same clientRequestId MUST be rejected
        assertThrows(ResponseStatusException.class,
                () -> supplierPaymentService.createPaymentForFinance(validRetry, USER_ACC_B1_ID));
    }

    @Test
    @DisplayName("TC-PAY-03b [INV-BUG-05]: Rapid duplicate backdated payments (paymentDate < today) within 5s must be blocked")
    void testE4_backdatedDuplicatePaymentMustBeBlocked_INV_BUG_05() {
        Supplier sup = createFreshSupplier("SUPBACK");
        InventoryItem mat = createFreshMaterial("MBACK", "Trám răng", "Ống", new BigDecimal("5.00"));
        stockReceiptService.create(
                buildReceiptDto(BRANCH_1_ID, sup.getSupplierId(),
                        List.of(receiptItem(mat.getItemId(), "BACK-" + uid(), LocalDate.now().plusMonths(6), "10", "100000"))),
                USER_INV_B1_ID); // Debt = 1,000,000

        SupplierPaymentCreateDTO p1 = new SupplierPaymentCreateDTO();
        p1.setBranchId(BRANCH_1_ID);
        p1.setSupplierId(sup.getSupplierId());
        p1.setPaymentDate(LocalDate.now().minusDays(1));
        p1.setAmount(new BigDecimal("100000.00"));
        p1.setPaymentMethod("CASH");
        supplierPaymentService.createPaymentForFinance(p1, USER_ACC_B1_ID);

        // Immediately send identical payment again (no clientRequestId)
        SupplierPaymentCreateDTO p2 = new SupplierPaymentCreateDTO();
        p2.setBranchId(BRANCH_1_ID);
        p2.setSupplierId(sup.getSupplierId());
        p2.setPaymentDate(LocalDate.now().minusDays(1));
        p2.setAmount(new BigDecimal("100000.00"));
        p2.setPaymentMethod("CASH");

        assertThrows(ResponseStatusException.class,
                () -> supplierPaymentService.createPaymentForFinance(p2, USER_ACC_B1_ID),
                "INV-BUG-05: Backdated payment bypassed 5-second duplicate guard because transactedAt was set to past date noon!");
    }

    @Test
    @DisplayName("TC-PAY-05 [INV-BUG-09]: Sum of unpaid receipt debts must not exceed total supplier remaining debt when unallocated payments exist")
    void testE5_unpaidReceiptsMustReconcileWithTotalDebt_INV_BUG_09() {
        // Seeded SUP-ACTIVE-1 (id=1) at Branch 1: totalImport=875k, totalPaid=300k (200k linked + 100k unallocated) => remaining=575k
        SupplierDebtSummaryDTO summary = supplierPaymentService.getSupplierDebtDetailForFinance(
                BRANCH_1_ID, SUP_ACTIVE_1_ID, USER_ACC_B1_ID);
        List<StockReceiptResponseDTO> unpaid = supplierPaymentService.getUnpaidReceiptsForFinance(
                BRANCH_1_ID, SUP_ACTIVE_1_ID, USER_ACC_B1_ID);

        BigDecimal sumUnpaidReceipts = unpaid.stream()
                .map(r -> r.getRemainingDebt() != null ? r.getRemainingDebt() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertTrue(sumUnpaidReceipts.compareTo(summary.getRemainingDebt()) <= 0,
                "INV-BUG-09: Sum of unpaid receipt debts (" + sumUnpaidReceipts
                        + ") exceeds total supplier remaining debt (" + summary.getRemainingDebt() + ")!");
    }

    // ==================== SUITE F: PRESCRIPTION INTEGRATION & FULL MOCKMVC SECURITY ====================

    @Test
    @DisplayName("TC-RX-01: Prescription creation does NOT deduct inventory and is idempotent on clientRequestId")
    void testF1_prescriptionCreationDoesNotDeductStockAndIsIdempotent() {
        Supplier sup = createFreshSupplier("SUPRX1");
        InventoryItem med = createFreshMedication("MEDRX1", new BigDecimal("3000.00"));
        InventoryBatch batch = createDirectBatch(BRANCH_1_ID, med, sup, "RX1-" + uid(), LocalDate.now().plusDays(90),
                new BigDecimal("20.00"), new BigDecimal("1000.00"), BatchStatus.ACTIVE);
        Visit visit = createFreshVisit(BRANCH_1_ID, VisitStatus.IN_EXAM);

        String clientReqId = "RX-IDEM-" + uid();
        PrescriptionRequestDTO req = PrescriptionRequestDTO.builder()
                .visitId(visit.getVisitId())
                .patientId(PATIENT_A_ID)
                .doctorId(STAFF_DOC_B1_ID)
                .diagnosisText("Viêm lợi")
                .clientRequestId(clientReqId)
                .items(List.of(PrescriptionItemRequestDTO.builder()
                        .medicationId(med.getItemId())
                        .quantity(new BigDecimal("6"))
                        .dosage("1 viên x 2")
                        .durationDays(3)
                        .unit("Viên")
                        .build()))
                .build();

        PrescriptionResponseDTO created = prescriptionService.createPrescription(req);
        assertFalse(Boolean.TRUE.equals(created.getInventoryDeducted()), "Doctor prescription creation must NOT deduct stock");
        assertEquals(0, new BigDecimal("20.00").compareTo(
                inventoryBatchRepository.findById(batch.getBatchId()).orElseThrow().getQtyOnHand()));

        // Duplicate clientRequestId returns same prescription
        PrescriptionResponseDTO dup = prescriptionService.createPrescription(req);
        assertEquals(created.getPrescriptionId(), dup.getPrescriptionId());
        assertEquals(created.getPrescriptionCode(), dup.getPrescriptionCode());
    }

    @Test
    @DisplayName("TC-RX-02..04: Medicine Invoice deducts FEFO (partial -> complete) and invoice cancel preserves stock")
    void testF2_medicineInvoiceDeductsFefoAndCancelPreservesStock() {
        Supplier sup = createFreshSupplier("SUPRX2");
        InventoryItem med = createFreshMedication("MEDRX2", new BigDecimal("2500.00"));
        InventoryBatch b1 = createDirectBatch(BRANCH_1_ID, med, sup, "RX2-NEAR-" + uid(), LocalDate.now().plusDays(20),
                new BigDecimal("4.00"), new BigDecimal("1000.00"), BatchStatus.ACTIVE);
        InventoryBatch b2 = createDirectBatch(BRANCH_1_ID, med, sup, "RX2-LONG-" + uid(), LocalDate.now().plusDays(180),
                new BigDecimal("10.00"), new BigDecimal("1000.00"), BatchStatus.ACTIVE);

        Visit visit = createFreshVisit(BRANCH_1_ID, VisitStatus.IN_EXAM);
        PrescriptionRequestDTO rxReq = PrescriptionRequestDTO.builder()
                .visitId(visit.getVisitId())
                .patientId(PATIENT_A_ID)
                .doctorId(STAFF_DOC_B1_ID)
                .diagnosisText("Nhổ răng khôn")
                .items(List.of(PrescriptionItemRequestDTO.builder()
                        .medicationId(med.getItemId())
                        .quantity(new BigDecimal("10"))
                        .unit("Viên")
                        .build()))
                .build();
        PrescriptionResponseDTO rx = prescriptionService.createPrescription(rxReq);
        Long rxItemId = rx.getItems().get(0).getItemId();

        // Reload visit so we do not clobber prescription_json persisted by createPrescription
        Visit reloadedVisit = visitRepository.findById(visit.getVisitId()).orElseThrow();
        reloadedVisit.setStatus(VisitStatus.WAITING_PAYMENT);
        visitRepository.saveAndFlush(reloadedVisit);

        // Partial purchase: 6 of 10 -> deducts 4 from b1 (OUT_OF_STOCK) + 2 from b2 (8 left)
        MedicineInvoiceCreateRequestDTO inv1Req = new MedicineInvoiceCreateRequestDTO(
                rx.getPrescriptionId(), "Mua đợt 1",
                List.of(new MedicineInvoiceCreateRequestDTO.Item(rxItemId, new BigDecimal("6"))));
        Invoice inv1 = invoiceService.createMedicineInvoice(inv1Req, USER_ACC_B1_ID);
        assertEquals(InvoiceType.MEDICINE, inv1.getInvoiceType());
        assertEquals(0, new BigDecimal("15000.00").compareTo(inv1.getTotalAmount()));

        assertEquals(0, BigDecimal.ZERO.compareTo(inventoryBatchRepository.findById(b1.getBatchId()).orElseThrow().getQtyOnHand()));
        assertEquals(BatchStatus.OUT_OF_STOCK, inventoryBatchRepository.findById(b1.getBatchId()).orElseThrow().getStatus());
        assertEquals(0, new BigDecimal("8.00").compareTo(inventoryBatchRepository.findById(b2.getBatchId()).orElseThrow().getQtyOnHand()));
        assertEquals("CLINIC_PURCHASE_PARTIAL", prescriptionService.getPrescriptionById(rx.getPrescriptionId()).getStatus());

        // Remaining purchase: 4 of 10 -> deducts 4 from b2 (4 left) -> CLINIC_PURCHASE_COMPLETED
        MedicineInvoiceCreateRequestDTO inv2Req = new MedicineInvoiceCreateRequestDTO(
                rx.getPrescriptionId(), "Mua đợt 2",
                List.of(new MedicineInvoiceCreateRequestDTO.Item(rxItemId, new BigDecimal("4"))));
        Invoice inv2 = invoiceService.createMedicineInvoice(inv2Req, USER_ACC_B1_ID);
        assertEquals(0, new BigDecimal("4.00").compareTo(inventoryBatchRepository.findById(b2.getBatchId()).orElseThrow().getQtyOnHand()));
        assertEquals("CLINIC_PURCHASE_COMPLETED", prescriptionService.getPrescriptionById(rx.getPrescriptionId()).getStatus());

        // Verify PRESCRIPTION_DISPENSE movements logged
        List<StockMovement> movs = stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", rx.getPrescriptionId());
        BigDecimal totalDeducted = movs.stream()
                .filter(m -> m.getMovementType() == StockMovementType.PRESCRIPTION_DISPENSE)
                .map(StockMovement::getQtyChange)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("-10.00").compareTo(totalDeducted));

        // Cancel unpaid inv2 -> by business rule, stock & boughtQuantity are preserved
        invoiceService.cancelInvoice(inv2.getInvoiceId(), "Hủy chứng từ nhầm", USER_ACC_B1_ID);
        assertEquals(0, new BigDecimal("4.00").compareTo(inventoryBatchRepository.findById(b2.getBatchId()).orElseThrow().getQtyOnHand()));
        assertEquals("CLINIC_PURCHASE_COMPLETED", prescriptionService.getPrescriptionById(rx.getPrescriptionId()).getStatus());
    }

    @Test
    @DisplayName("TC-RX-05: Direct prescription FEFO deduction + cancel restores exact original batch quantity via ADJUSTMENT")
    void testF3_directPrescriptionFefoDeductAndCancelRestoresStock() {
        Supplier sup = createFreshSupplier("SUPRX3");
        InventoryItem med = createFreshMedication("MEDRX3", new BigDecimal("2000.00"));
        InventoryBatch batch = createDirectBatch(BRANCH_1_ID, med, sup, "RX3-" + uid(), LocalDate.now().plusDays(120),
                new BigDecimal("15.00"), new BigDecimal("1000.00"), BatchStatus.ACTIVE);
        Visit visit = createFreshVisit(BRANCH_1_ID, VisitStatus.IN_EXAM);

        PrescriptionRequestDTO rxReq = PrescriptionRequestDTO.builder()
                .visitId(visit.getVisitId())
                .patientId(PATIENT_A_ID)
                .doctorId(STAFF_DOC_B1_ID)
                .diagnosisText("Test hoàn kho")
                .items(List.of(PrescriptionItemRequestDTO.builder()
                        .medicationId(med.getItemId())
                        .quantity(new BigDecimal("5"))
                        .unit("Viên")
                        .build()))
                .build();
        PrescriptionResponseDTO rx = prescriptionService.createPrescription(rxReq);

        // Simulate deducted state via deductInventoryFefoForPrescription
        VisitPrescriptionVO.PrescriptionEntryVO entry = visitPrescriptionStore.findById(rx.getPrescriptionId()).orElseThrow();
        StaffProfile loadedDoctor = staffProfileRepository.findByUser_UserId(USER_DOC_B1_ID).orElseThrow();
        TreeMap<Long, BigDecimal> qtyMap = new TreeMap<>(Map.of(med.getItemId(), new BigDecimal("5")));
        prescriptionService.deductInventoryFefoForPrescription(
                entry, entry.getBranch(), loadedDoctor, qtyMap,
                Map.of(med.getItemId(), med), Map.of(med.getItemId(), med.getItemName()),
                "Test FEFO", "Test note");
        entry.setInventoryDeducted(true);
        visitPrescriptionStore.save(entry);
        assertEquals(0, new BigDecimal("10.00").compareTo(inventoryBatchRepository.findById(batch.getBatchId()).orElseThrow().getQtyOnHand()));

        // Cancel prescription -> must restore 5 units back to batch (qtyOnHand == 15.00)
        prescriptionService.cancelPrescription(rx.getPrescriptionId(), "Đổi phác đồ");
        assertEquals(0, new BigDecimal("15.00").compareTo(inventoryBatchRepository.findById(batch.getBatchId()).orElseThrow().getQtyOnHand()));
    }

    @Test
    @DisplayName("TC-SEC-01..02: Unauthenticated -> 401/302; Cross-branch isolation for inv_mgr_b1 accessing Branch 2 -> 403")
    void testF4_mockMvcUnauthenticatedAndCrossBranchIsolation() throws Exception {
        // Unauthenticated REST -> 401
        mockMvc.perform(get("/api/suppliers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/materials")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/inventory").param("branchId", "1")).andExpect(status().isUnauthorized());

        // Unauthenticated MVC -> redirect /login
        mockMvc.perform(get("/inventory")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/suppliers")).andExpect(status().is3xxRedirection());

        // inv_mgr_b1 allowed on Branch 1, blocked (403) on Branch 2
        MockHttpSession invB1 = sessionFor(USER_INV_B1_ID);
        mockMvc.perform(get("/api/inventory").param("branchId", "1").session(invB1))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/inventory").param("branchId", "2").session(invB1))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/batches").param("branchId", "2").session(invB1))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/receipts").param("branchId", "2").session(invB1))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/issues").param("branchId", "2").session(invB1))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/supplier-payments/debts").param("branchId", "2").session(invB1))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-SEC-03a: Receptionist & Patient blocked (403) on inventory/suppliers; Accountant allowed on /supplier-payments only")
    void testF5_mockMvcRbacReceptionistPatientAccountant() throws Exception {
        MockHttpSession recep = sessionFor(USER_RECEP_B1_ID);
        mockMvc.perform(get("/api/inventory").param("branchId", "1").session(recep)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/suppliers").session(recep)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/materials").session(recep)).andExpect(status().isForbidden());

        MockHttpSession patient = sessionFor(USER_PATIENT_A_ID);
        mockMvc.perform(get("/api/inventory").param("branchId", "1").session(patient)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/suppliers").session(patient)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/materials").session(patient)).andExpect(status().isForbidden());

        MockHttpSession acc = sessionFor(USER_ACC_B1_ID);
        mockMvc.perform(get("/api/inventory").param("branchId", "1").session(acc)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/supplier-payments/debts").param("branchId", "1").session(acc)).andExpect(status().isForbidden());
        mockMvc.perform(get("/supplier-payments/api/unpaid-receipts")
                        .param("branchId", "1").param("supplierId", "1").session(acc))
                .andExpect(status().isOk());

        // CSRF required on /supplier-payments/pay
        mockMvc.perform(post("/supplier-payments/pay").session(acc)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/supplier-payments/pay").session(acc).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TC-SEC-03b [INV-BUG-02]: Doctor (BAC_SI) MUST receive 403 on /api/materials (while preserving intentional LABO_SUPPLIERS on /api/suppliers)")
    void testF6_doctorMustNotMutateMaterialsOrGeneralSuppliers_INV_BUG_02() throws Exception {
        MockHttpSession docSession = sessionFor(USER_DOC_B1_ID);

        MaterialCreateDTO matDto = new MaterialCreateDTO();
        matDto.setMaterialCode("DOC_ESC_" + uid());
        matDto.setMaterialName("Doctor Escalated Material");
        matDto.setCategory("Trám răng");
        matDto.setUnit("Ống");
        matDto.setMinStockThreshold(new BigDecimal("10.00"));

        MvcResult matRes = mockMvc.perform(post("/api/materials")
                        .session(docSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(matDto)))
                .andReturn();
        assertEquals(403, matRes.getResponse().getStatus(),
                "INV-BUG-02: Doctor (BAC_SI) MUST receive 403 on POST /api/materials, but got "
                        + matRes.getResponse().getStatus() + " body=" + matRes.getResponse().getContentAsString());

        // Doctor also MUST receive 403 on /api/inventory/** (stock/receipts/issues)
        mockMvc.perform(get("/api/inventory").param("branchId", "1").session(docSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/inventory/receipts").session(docSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"branchId\":1}"))
                .andExpect(status().isForbidden());

        // Note: Doctor's Labo page (templates/doctor/labo-management.html:1751) intentionally calls /api/suppliers with LABO_SUPPLIERS permission;
        // verify GET /api/suppliers remains accessible for Labo workflow without regression.
        mockMvc.perform(get("/api/suppliers").session(docSession))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC-SEC-03c [INV-BUG-02]: Read-only inventory user (INVENTORY_STOCK only) MUST get 403 on POST receipts & issues")
    void testF7_readOnlyInventoryUserMustNotCreateReceiptsOrIssues_INV_BUG_02() throws Exception {
        MockHttpSession roSession = sessionFor(USER_INV_RO_B1_ID);

        // Read stock IS allowed
        mockMvc.perform(get("/api/inventory").param("branchId", "1").session(roSession))
                .andExpect(status().isOk());

        // Write receipt MUST be 403 Forbidden (user lacks INVENTORY_RECEIPT)
        MvcResult recRes = mockMvc.perform(post("/api/inventory/receipts")
                        .session(roSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":1}"))
                .andReturn();
        assertEquals(403, recRes.getResponse().getStatus(),
                "INV-BUG-02: User with ONLY INVENTORY_STOCK permission must get 403 on POST /api/inventory/receipts, got "
                        + recRes.getResponse().getStatus());

        // Write issue MUST be 403 Forbidden (user lacks INVENTORY_ISSUE)
        MvcResult issRes = mockMvc.perform(post("/api/inventory/issues")
                        .session(roSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":1}"))
                .andReturn();
        assertEquals(403, issRes.getResponse().getStatus(),
                "INV-BUG-02: User with ONLY INVENTORY_STOCK permission must get 403 on POST /api/inventory/issues, got "
                        + issRes.getResponse().getStatus());
    }
}
