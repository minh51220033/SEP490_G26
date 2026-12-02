package com.cvdcms.service;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.LoyaltyService;
import com.cvdcms.service.PayrollService.PayrollPeriodView;
import com.cvdcms.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class FinanceFt24Ft25Ft32UnitTest {

    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private SystemAuditLogRepository invoiceAuditLogRepository;
    @Mock
    private PatientProfileRepository patientProfileRepository;
    @Mock
    private BranchRepository branchRepository;
    @Mock
    private StaffProfileRepository staffProfileRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FinancialTransactionRepository financialTransactionRepository;
    @Mock
    private LoyaltyService loyaltyService;

    @Mock
    private PayrollRepository payrollRepository;
    @Mock
    private StaffShiftRepository staffShiftRepository;
    @Mock
    private ServiceRepository serviceRepository;
    @Mock
    private SystemAuditLogRepository systemAuditLogRepository;

    private DebtServiceImpl debtService;
    private RefundServiceImpl refundService;
    private OperatingExpenseServiceImpl operatingExpenseService;
    private SalaryAdvanceServiceImpl salaryAdvanceService;
    private PayrollServiceImpl payrollService;
    private OwnerDistributionServiceImpl ownerDistributionService;
    private CommissionPolicyServiceImpl commissionPolicyService;

    private Branch mockBranch;
    private User mockAdminUser;
    private User mockAccountantUser;
    private StaffProfile mockAccountantStaff;
    private StaffProfile mockDoctorStaff;
    private PatientProfile mockPatient;

    @BeforeEach
    void setUp() {
        debtService = new DebtServiceImpl(invoiceRepository, patientProfileRepository);
        refundService = new RefundServiceImpl(
                financialTransactionRepository, invoiceRepository, invoiceAuditLogRepository,
                patientProfileRepository, branchRepository, staffProfileRepository,
                userRepository, loyaltyService
        );
        operatingExpenseService = new OperatingExpenseServiceImpl(
                financialTransactionRepository, branchRepository, staffProfileRepository, userRepository,
                systemAuditLogRepository
        );
        salaryAdvanceService = new SalaryAdvanceServiceImpl(
                financialTransactionRepository, staffProfileRepository, branchRepository, userRepository
        );
        payrollService = new PayrollServiceImpl(
                payrollRepository, financialTransactionRepository, staffShiftRepository,
                staffProfileRepository, branchRepository, userRepository
        );
        ownerDistributionService = new OwnerDistributionServiceImpl(
                financialTransactionRepository, staffProfileRepository, branchRepository, userRepository
        );
        commissionPolicyService = new CommissionPolicyServiceImpl(
                serviceRepository, staffProfileRepository, userRepository
        );

        lenient().when(payrollRepository.save(any(Payroll.class))).thenAnswer(inv -> {
            Payroll item = inv.getArgument(0);
            if (item.getPayrollId() == null) {
                item.setPayrollId(999L);
            }
            return item;
        });

        mockBranch = new Branch();
        mockBranch.setBranchId(1L);
        mockBranch.setBranchName("Cơ sở Cầu Giấy");

        mockAdminUser = new User();
        mockAdminUser.setUserId(1L);
        mockAdminUser.setUsername("admin");
        mockAdminUser.setIsActive(true);
        mockAdminUser.setStatus("ACTIVE");

        mockAccountantUser = new User();
        mockAccountantUser.setUserId(2L);
        mockAccountantUser.setUsername("ketoan");
        mockAccountantUser.setIsActive(true);
        mockAccountantUser.setStatus("ACTIVE");

        mockAccountantStaff = new StaffProfile();
        mockAccountantStaff.setStaffId(20L);
        mockAccountantStaff.setFullName("Nguyễn Văn Kế Toán");
        mockAccountantStaff.setStaffCode("KT01");
        mockAccountantStaff.setStatus(StaffStatus.ACTIVE);
        mockAccountantStaff.setPrimaryBranch(mockBranch);
        mockAccountantStaff.setBaseSalary(new BigDecimal("12000000"));
        mockAccountantStaff.setAllowanceAmount(new BigDecimal("1500000"));

        mockDoctorStaff = new StaffProfile();
        mockDoctorStaff.setStaffId(30L);
        mockDoctorStaff.setFullName("Bác Sĩ Lê Hoàng");
        mockDoctorStaff.setStaffCode("BS01");
        mockDoctorStaff.setStatus(StaffStatus.ACTIVE);
        mockDoctorStaff.setBaseSalary(new BigDecimal("25000000"));
        mockDoctorStaff.setAllowanceAmount(new BigDecimal("3000000"));

        mockPatient = new PatientProfile();
        mockPatient.setProfileId(100L);
        mockPatient.setFullName("Trần Bệnh Nhân");
        mockPatient.setPatientCode("BN001");
        mockPatient.setPhoneNumber("0987654321");
    }

    // =========================================================================
    // NHÓM 1: FT24 - CÔNG NỢ, HOÀN TIỀN, ĐIỀU CHỈNH NỢ
    // =========================================================================

    @Test
    @DisplayName("Case 1: Công nợ chỉ tính từ hóa đơn còn nợ, loại bỏ CANCELLED và không cộng dồn từ Treatment Plan")
    void testCase1_DebtsCalculationExcludesCancelledAndPlans() {
        PatientDebtSummaryDTO dto = new PatientDebtSummaryDTO(
                100L, "BN001", "Trần Bệnh Nhân", "0987654321",
                BigDecimal.ZERO, 1L, new BigDecimal("5000000"), new BigDecimal("2000000"), new BigDecimal("3000000"),
                LocalDateTime.now()
        );
        Page<PatientDebtSummaryDTO> page = new PageImpl<>(List.of(dto));

        when(invoiceRepository.findPatientDebtsByBranch(
                eq(1L), any(), any(), any(), any(), any()))
                .thenReturn(page);

        Page<PatientDebtSummaryDTO> result = debtService.getPatientDebts(1L, List.of(1L), null, null, PageRequest.of(0, 10));

        assertEquals(1, result.getTotalElements());
        PatientDebtSummaryDTO item = result.getContent().get(0);
        assertEquals(new BigDecimal("3000000"), item.getTotalDebt());
        assertEquals(new BigDecimal("2000000"), item.getTotalPaid());
        assertEquals(new BigDecimal("5000000"), item.getTotalBilled());
    }

    @Test
    @DisplayName("Case 2: Hóa đơn bị hủy (CANCELLED) không được hoàn tiền")
    void testCase2_CancelledInvoiceCannotBeRefunded() {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(10L);
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setPaidAmount(new BigDecimal("2000000"));

        when(invoiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(invoice));

        RefundRequestDTO req = new RefundRequestDTO();
        req.setInvoiceId(10L);
        req.setAmount(new BigDecimal("1000000"));
        req.setRefundMethod(RefundMethod.CASH);
        req.setReason("Khách không hài lòng");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                refundService.processRefund(req, 1L)
        );
        assertTrue(ex.getMessage().contains("đã bị hủy"));
    }

    @Test
    @DisplayName("Case 3: Hoàn tiền dịch vụ với reduceInvoiceTotal = true giảm cả nghĩa vụ nợ và ghi 2 audit logs")
    void testCase3_RefundWithReduceInvoiceTotal() {
        Invoice invoice = new Invoice();
        invoice.setInvoiceId(10L);
        invoice.setStatus(InvoiceStatus.CONFIRMED);
        invoice.setBranch(mockBranch);
        invoice.setPatientProfile(mockPatient);
        invoice.setTotalServiceAmount(new BigDecimal("10000000"));
        invoice.setTotalMedicineAmount(BigDecimal.ZERO);
        invoice.setDiscountAmount(BigDecimal.ZERO);
        invoice.setPromotionDiscount(BigDecimal.ZERO);
        invoice.setPointDiscount(BigDecimal.ZERO);
        invoice.setTotalAmount(new BigDecimal("10000000"));
        invoice.setPaidAmount(new BigDecimal("6000000"));
        invoice.setRemainingDebt(new BigDecimal("4000000"));
        invoice.setPaymentStatus(InvoicePaymentStatus.PARTIAL);

        when(invoiceRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(invoice));
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(staffProfileRepository.findByUser_UserId(1L)).thenReturn(Optional.of(mockAccountantStaff));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(financialTransactionRepository.save(any(FinancialTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        RefundRequestDTO req = new RefundRequestDTO();
        req.setInvoiceId(10L);
        req.setAmount(new BigDecimal("2000000"));
        req.setRefundMethod(RefundMethod.BANK_TRANSFER);
        req.setReason("Hủy dịch vụ nha chu");
        req.setReduceInvoiceTotal(true); // Giảm cả nghĩa vụ nợ

        FinancialTransaction refund = refundService.processRefund(req, 1L);

        assertNotNull(refund);
        assertEquals(new BigDecimal("2000000"), refund.getAmount());
        // PaidAmount giảm từ 6tr -> 4tr
        assertEquals(new BigDecimal("4000000"), invoice.getPaidAmount());
        // TotalAmount giảm từ 10tr -> 8tr
        assertEquals(new BigDecimal("8000000"), invoice.getTotalAmount());
        // RemainingDebt vẫn là 8tr - 4tr = 4tr (không bị tăng lên 6tr)
        assertEquals(new BigDecimal("4000000"), invoice.getRemainingDebt());

        // Kiểm tra đủ 2 Audit Logs: REFUND và ADJUST
        verify(invoiceAuditLogRepository, times(2)).save(any(SystemAuditLog.class));
    }

    @Test
    @DisplayName("Case 4: Khóa chống submit đúp hoàn tiền thông qua idempotencyKey")
    void testCase4_RefundIdempotencyGuard() {
        FinancialTransaction existing = new FinancialTransaction();
        existing.setTxCategory(FinancialTxCategory.PATIENT_REFUND);
        existing.setRefundId(55L);
        existing.setIdempotencyKey("KEY-XYZ-123");
        existing.setAmount(new BigDecimal("500000"));
        existing.setBranch(mockBranch);
        existing.setPatientProfile(mockPatient);
        Invoice inv = new Invoice();
        inv.setInvoiceId(10L);
        existing.setInvoice(inv);
        existing.setReduceInvoiceTotal(false);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(staffProfileRepository.findByUser_UserId(1L)).thenReturn(Optional.of(mockAccountantStaff));
        when(financialTransactionRepository.findByIdempotencyKeyNative(any(), eq("KEY-XYZ-123"))).thenReturn(Optional.of(existing));

        RefundRequestDTO req = new RefundRequestDTO();
        req.setIdempotencyKey("KEY-XYZ-123");
        req.setInvoiceId(10L);
        req.setAmount(new BigDecimal("500000"));
        req.setReason("Khách yêu cầu hoàn tiền");

        FinancialTransaction result = refundService.processRefund(req, 1L);
        assertEquals(55L, result.getRefundId());
        verify(invoiceRepository, never()).findById(any());
    }

    // =========================================================================
    // NHÓM 2: FT25 - CHI PHÍ VẬN HÀNH
    // =========================================================================

    @Test
    @DisplayName("Case 5: Khai báo chi phí vận hành thủ công thành công")
    void testCase5_CreateManualOperatingExpense() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(financialTransactionRepository.save(any(FinancialTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        OperatingExpenseRequestDTO dto = new OperatingExpenseRequestDTO();
        dto.setBranchId(1L);
        dto.setCategory("Chi phí thuê mặt bằng");
        dto.setAmount(new BigDecimal("25000000"));
        dto.setExpenseDate(LocalDate.now());
        dto.setRecipientName("Chủ nhà số 15 Cầu Giấy");
        dto.setPaymentMethod(RefundMethod.BANK_TRANSFER);
        dto.setDescription("Tiền thuê nhà tháng 10/2026");

        FinancialTransaction expense = operatingExpenseService.createManualExpense(dto, 1L);

        assertNotNull(expense);
        assertEquals(ExpenseSourceType.MANUAL, expense.getSourceType());
        assertEquals(new BigDecimal("25000000"), expense.getAmount());
        assertFalse(expense.getIsCancelled());
    }

    @Test
    @DisplayName("Case 6: Ngăn chặn sửa/hủy phiếu chi từ Bảng lương hoặc Tạm ứng từ màn hình chi phí vận hành")
    void testCase6_PreventCancellingSystemOperatingExpense() {
        FinancialTransaction systemExpense = new FinancialTransaction();
        systemExpense.setTxCategory(FinancialTxCategory.PAYROLL_PAYOUT);
        systemExpense.setExpenseId(100L);
        systemExpense.setSourceType(ExpenseSourceType.PAYROLL); // Tạo từ bảng lương
        systemExpense.setIsCancelled(false);
        systemExpense.setBranch(mockBranch);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(financialTransactionRepository.findById(100L)).thenReturn(Optional.of(systemExpense));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                operatingExpenseService.cancelExpense(100L, "Kế toán muốn hủy", 1L)
        );
        assertTrue(ex.getMessage().contains("Không thể hủy phiếu chi tự động"));
    }

    // =========================================================================
    // NHÓM 3: FT32 - BẢNG LƯƠNG, TẠM ỨNG & PHÂN CHIA LỢI NHUẬN
    // =========================================================================

    @Test
    @DisplayName("Case 7: Lương cố định tháng lấy trực tiếp từ StaffProfile, ngày công tham khảo không tự trừ lương")
    void testCase7_FixedMonthlySalaryWithoutAttendancePenalty() {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(payrollRepository.existsByBranch_BranchIdAndPeriodCode(1L, "2026-10")).thenReturn(false);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));

        // Nhân viên có lương cơ bản 12tr, phụ cấp 1.5tr
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE))
                .thenReturn(List.of(mockAccountantStaff));
        when(financialTransactionRepository.findPaidSalaryAdvancesByStaffForUpdate(any()))
                .thenReturn(Collections.emptyList());

        PayrollPeriodCreateDTO createDTO = new PayrollPeriodCreateDTO();
        createDTO.setBranchId(1L);
        createDTO.setMonth(10);
        createDTO.setYear(2026);

        PayrollPeriodView period = payrollService.createPeriod(createDTO, 1L);
        assertNotNull(period);

        // Verify item saved with baseSalarySnapshot = baseSalary (không bị trừ lương theo ngày công)
        verify(payrollRepository).save(argThat(item ->
                item.getBaseSalarySnapshot().compareTo(new BigDecimal("12000000")) == 0 &&
                item.getCalculationBreakdown().getAllowanceAmount().compareTo(new BigDecimal("1500000")) == 0 &&
                item.getNetSalary().compareTo(new BigDecimal("13500000")) == 0
        ));
    }

    @Test
    @DisplayName("Case 8: Khấu trừ tạm ứng vào bảng lương tự động và không làm lương thực chi âm")
    void testCase8_SalaryAdvanceDeductionCannotMakeRemainingNegative() {
        FinancialTransaction advance = new FinancialTransaction();
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setAdvanceId(1L);
        advance.setStaff(mockAccountantStaff);
        advance.setAmount(new BigDecimal("20000000")); // Tạm ứng 20tr (lớn hơn lương net 13.5tr)
        advance.setRemainingAmount(new BigDecimal("20000000"));
        advance.setStatus(FinancialTxStatus.PAID);

        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));

        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE))
                .thenReturn(List.of(mockAccountantStaff));
        when(financialTransactionRepository.findPaidSalaryAdvancesByStaffForUpdate(20L))
                .thenReturn(List.of(advance));

        PayrollPeriodCreateDTO createDTO = new PayrollPeriodCreateDTO();
        createDTO.setBranchId(1L);
        createDTO.setMonth(10);
        createDTO.setYear(2026);

        payrollService.createPeriod(createDTO, 1L);

        // Net = 13.5tr, tạm ứng 20tr -> chỉ khấu trừ tối đa 13.5tr, thực trả = 0đ (không âm)
        verify(payrollRepository).save(argThat(item ->
                item.getNetSalary().compareTo(new BigDecimal("13500000")) == 0 &&
                item.getCalculationBreakdown().getAdvanceAllocatedAmount().compareTo(new BigDecimal("13500000")) == 0 &&
                item.getCalculationBreakdown().getRemainingPayable().compareTo(BigDecimal.ZERO) == 0
        ));
    }

    @Test
    @DisplayName("Case 9: Chi tạm ứng (payAdvance) tạo 1 phiếu chi vận hành duy nhất")
    void testCase9_PayAdvanceCreatesSingleOperatingExpense() {
        FinancialTransaction advance = new FinancialTransaction();
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setAdvanceId(5L);
        advance.setAdvanceCode("TU123");
        advance.setStaff(mockAccountantStaff);
        advance.setBranch(mockBranch);
        advance.setAmount(new BigDecimal("5000000"));
        advance.setReason("Chi tiêu cá nhân");
        advance.setStatus(FinancialTxStatus.APPROVED);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(financialTransactionRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(advance));
        when(financialTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(financialTransactionRepository.findOperatingExpensesByBranches(List.of(1L))).thenReturn(Collections.emptyList());

        FinancialTransaction paid = salaryAdvanceService.payAdvance(5L, RefundMethod.BANK_TRANSFER, 1L);

        assertEquals(FinancialTxStatus.PAID, paid.getStatus());
        assertEquals(new BigDecimal("5000000"), paid.getRemainingAmount());

        // Kiểm tra phiếu chi OperatingExpense được tạo
        verify(financialTransactionRepository, times(1)).save(argThat(exp ->
                exp.getTxCategory() == FinancialTxCategory.OPERATING_EXPENSE &&
                exp.getSourceType() == ExpenseSourceType.SALARY_ADVANCE &&
                exp.getAmount().compareTo(new BigDecimal("5000000")) == 0 &&
                exp.getSalaryAdvanceTxId().equals(5L)
        ));
    }

    @Test
    @DisplayName("Case 10: Chi trả bảng lương (payPeriod) tạo 1 phiếu chi vận hành và tất toán tạm ứng")
    void testCase10_PayPeriodCreatesOperatingExpenseAndSettlesAdvances() {
        Payroll item = new Payroll();
        item.setPayrollId(99L);
        item.setPeriodCode("2026-10");
        item.setBranch(mockBranch);
        item.setStaff(mockAccountantStaff);
        item.setPeriodStatus(PayrollPeriodStatus.CONFIRMED);
        item.setBaseSalarySnapshot(new BigDecimal("15000000"));
        item.setGrossIncome(new BigDecimal("15000000"));
        item.setNetSalary(new BigDecimal("15000000"));
        item.setCalculationBreakdown(com.cvdcms.entity.vo.PayrollCalculationBreakdownVO.builder()
                .periodName("Bảng lương 10/2026")
                .month(10)
                .year(2026)
                .workflowStatus(PayrollStatus.APPROVED.name())
                .allowanceAmount(BigDecimal.ZERO)
                .bonusAmount(BigDecimal.ZERO)
                .deductionAmount(BigDecimal.ZERO)
                .advanceAllocatedAmount(new BigDecimal("5000000"))
                .remainingPayable(new BigDecimal("10000000"))
                .advanceAllocations(new ArrayList<>(List.of(
                        com.cvdcms.entity.vo.PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot.builder()
                                .advanceId(5L)
                                .allocatedAmount(new BigDecimal("5000000"))
                                .status(AdvanceAllocationStatus.RESERVED.name())
                                .build()
                )))
                .build());

        FinancialTransaction activeAdv = new FinancialTransaction();
        activeAdv.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        activeAdv.setAdvanceId(5L);
        activeAdv.setAmount(new BigDecimal("5000000"));
        activeAdv.setAllocatedAmount(BigDecimal.ZERO);
        activeAdv.setRemainingAmount(new BigDecimal("5000000"));
        activeAdv.setStatus(FinancialTxStatus.PAID);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(payrollRepository.findWithDetailsById(99L)).thenReturn(Optional.of(item));
        when(payrollRepository.lockByBranchAndPeriodCode(1L, "2026-10")).thenReturn(List.of(item));
        when(payrollRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(financialTransactionRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(activeAdv));
        when(financialTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PayrollPeriodView paidPeriod = payrollService.payPeriod(99L, RefundMethod.BANK_TRANSFER, "REF-123", 1L);

        assertEquals(PayrollStatus.PAID, paidPeriod.getStatus());
        // Tạm ứng đã được khấu trừ hết và đổi status thành SETTLED
        assertEquals(BigDecimal.ZERO, activeAdv.getRemainingAmount());
        assertEquals(FinancialTxStatus.SETTLED, activeAdv.getStatus());

        // Kiểm tra tạo đúng 1 phiếu chi PAYROLL_PAYOUT
        verify(financialTransactionRepository, times(1)).save(argThat(exp ->
                exp.getTxCategory() == FinancialTxCategory.PAYROLL_PAYOUT &&
                exp.getSourceType() == ExpenseSourceType.PAYROLL &&
                exp.getAmount().compareTo(new BigDecimal("10000000")) == 0
        ));
    }

    @Test
    @DisplayName("Case 11: Cho phép tất toán bảng lương có thực chi = 0đ mà không tạo phiếu chi 0đ")
    void testCase11_ZeroPayablePayrollDoesNotCreateZeroExpense() {
        Payroll item = new Payroll();
        item.setPayrollId(101L);
        item.setPeriodCode("2026-10");
        item.setBranch(mockBranch);
        item.setStaff(mockAccountantStaff);
        item.setPeriodStatus(PayrollPeriodStatus.CONFIRMED);
        item.setBaseSalarySnapshot(BigDecimal.ZERO);
        item.setGrossIncome(BigDecimal.ZERO);
        item.setNetSalary(BigDecimal.ZERO);
        item.setCalculationBreakdown(com.cvdcms.entity.vo.PayrollCalculationBreakdownVO.builder()
                .month(10)
                .year(2026)
                .workflowStatus(PayrollStatus.APPROVED.name())
                .allowanceAmount(BigDecimal.ZERO)
                .bonusAmount(BigDecimal.ZERO)
                .deductionAmount(BigDecimal.ZERO)
                .advanceAllocatedAmount(BigDecimal.ZERO)
                .remainingPayable(BigDecimal.ZERO)
                .build());

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(payrollRepository.findWithDetailsById(101L)).thenReturn(Optional.of(item));
        when(payrollRepository.lockByBranchAndPeriodCode(1L, "2026-10")).thenReturn(List.of(item));
        when(payrollRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        PayrollPeriodView paid = payrollService.payPeriod(101L, RefundMethod.BANK_TRANSFER, "REF-0", 1L);

        assertEquals(PayrollStatus.PAID, paid.getStatus());
        // KHÔNG được tạo phiếu chi 0đ
        verify(financialTransactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Case 12: Luồng phê duyệt bảng lương bắt buộc qua Admin (SUBMITTED -> APPROVED)")
    void testCase12_PayrollApprovalWorkflowEnforced() {
        Payroll item = new Payroll();
        item.setPayrollId(102L);
        item.setPeriodCode("2026-10");
        item.setBranch(mockBranch);
        item.setStaff(mockAccountantStaff);
        item.setPeriodStatus(PayrollPeriodStatus.DRAFT);
        item.setCalculationBreakdown(com.cvdcms.entity.vo.PayrollCalculationBreakdownVO.builder()
                .month(10)
                .year(2026)
                .workflowStatus(PayrollStatus.SUBMITTED.name())
                .build());

        // User không có quyền admin bị từ chối
        when(userRepository.hasActiveAdminRole(2L)).thenReturn(false);
        assertThrows(AccessDeniedException.class, () ->
                payrollService.approvePeriod(102L, 2L)
        );

        // User có quyền admin được duyệt
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(payrollRepository.findWithDetailsById(102L)).thenReturn(Optional.of(item));
        when(payrollRepository.lockByBranchAndPeriodCode(1L, "2026-10")).thenReturn(List.of(item));
        when(payrollRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        PayrollPeriodView approved = payrollService.approvePeriod(102L, 1L);
        assertEquals(PayrollStatus.APPROVED, approved.getStatus());
    }

    @Test
    @DisplayName("Case 13: Phân chia lợi nhuận chủ phòng khám tách biệt hoàn toàn khỏi OperatingExpense")
    void testCase13_OwnerDistributionSeparateFromOperatingExpense() {
        FinancialTransaction dist = new FinancialTransaction();
        dist.setTxCategory(FinancialTxCategory.OWNER_DISTRIBUTION);
        dist.setDistributionId(88L);
        dist.setStatus(FinancialTxStatus.APPROVED);
        dist.setTotalDistributedAmount(new BigDecimal("100000000"));

        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(financialTransactionRepository.findWithDetailsById(88L)).thenReturn(Optional.of(dist));
        when(financialTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FinancialTransaction paidDist = ownerDistributionService.payDistribution(88L, RefundMethod.BANK_TRANSFER, "DIST-001", 1L);

        assertEquals(FinancialTxStatus.PAID, paidDist.getStatus());
        // Tuyệt đối không tạo OperatingExpense
        verify(financialTransactionRepository, never()).save(argThat(tx ->
                tx.getTxCategory() == FinancialTxCategory.OPERATING_EXPENSE
        ));
    }

    @Test
    @DisplayName("Case 14: Phân quyền chi nhánh (Branch scoping) từ chối truy cập ngoài chi nhánh phân công")
    void testCase14_BranchScopingDeniesUnauthorizedAccess() {
        when(userRepository.hasActiveAdminRole(2L)).thenReturn(false);
        when(staffProfileRepository.findByUser_UserId(2L)).thenReturn(Optional.of(mockAccountantStaff));

        OperatingExpenseRequestDTO dto = new OperatingExpenseRequestDTO();
        dto.setBranchId(999L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(mockAccountantUser));

        assertThrows(AccessDeniedException.class, () ->
                operatingExpenseService.createManualExpense(dto, 2L)
        );
    }

    @Test
    @DisplayName("Case 15: Chống trừ trùng tạm ứng qua 2 kỳ lương liên tiếp (Sequential advance allocation)")
    void testCase15_SequentialAdvanceAllocationDoubleCountPrevented() {
        FinancialTransaction advance = new FinancialTransaction();
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setAdvanceId(10L);
        advance.setStaff(mockAccountantStaff);
        advance.setAmount(new BigDecimal("5000000"));
        advance.setRemainingAmount(new BigDecimal("5000000"));
        advance.setStatus(FinancialTxStatus.PAID);

        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE))
                .thenReturn(List.of(mockAccountantStaff));
        when(financialTransactionRepository.findPaidSalaryAdvancesByStaffForUpdate(20L))
                .thenReturn(List.of(advance));

        // Kỳ tháng 10: Chưa có kỳ nào giữ chỗ -> allocation = 5tr
        when(payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.DRAFT))
                .thenReturn(Collections.emptyList());
        when(payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.CONFIRMED))
                .thenReturn(Collections.emptyList());

        List<Payroll> savedMonth10 = new ArrayList<>();
        when(payrollRepository.save(any(Payroll.class))).thenAnswer(inv -> {
            Payroll p = inv.getArgument(0);
            if (p.getPayrollId() == null) p.setPayrollId(101L);
            savedMonth10.add(p);
            return p;
        });

        PayrollPeriodCreateDTO createMonth10 = new PayrollPeriodCreateDTO();
        createMonth10.setBranchId(1L);
        createMonth10.setMonth(10);
        createMonth10.setYear(2026);

        payrollService.createPeriod(createMonth10, 1L);

        assertFalse(savedMonth10.isEmpty());
        Payroll month10Row = savedMonth10.get(0);
        assertEquals(0, new BigDecimal("5000000").compareTo(month10Row.getCalculationBreakdown().getAdvanceAllocatedAmount()));

        // Bây giờ kỳ tháng 11 được tạo trước khi tháng 10 được thanh toán:
        // findByPeriodStatusWithDetails(DRAFT) trả về month10Row (đã giữ chỗ 5tr)
        when(payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.DRAFT))
                .thenReturn(List.of(month10Row));

        PayrollPeriodCreateDTO createMonth11 = new PayrollPeriodCreateDTO();
        createMonth11.setBranchId(1L);
        createMonth11.setMonth(11);
        createMonth11.setYear(2026);

        payrollService.createPeriod(createMonth11, 1L);

        // Verify kỳ tháng 11: khoản tạm ứng khả dụng = 5tr - 5tr = 0tr -> advanceAllocatedAmount = 0
        verify(payrollRepository).save(argThat(item ->
                "2026-11".equals(item.getPeriodCode()) &&
                item.getCalculationBreakdown().getAdvanceAllocatedAmount().compareTo(BigDecimal.ZERO) == 0 &&
                item.getCalculationBreakdown().getRemainingPayable().compareTo(new BigDecimal("13500000")) == 0
        ));
    }

    @Test
    @DisplayName("Case 16: Ngăn tính lương trùng cho một nhân viên trên nhiều chi nhánh trong cùng tháng/năm")
    void testCase16_PreventDuplicateSalaryAcrossBranchesForStaffInSameMonth() {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE))
                .thenReturn(List.of(mockAccountantStaff));

        // Nhân viên đã có bảng lương tháng 10/2026 tại chi nhánh khác
        when(payrollRepository.existsByPeriodCodeAndStaff_StaffId("2026-10", 20L)).thenReturn(true);

        PayrollPeriodCreateDTO createDTO = new PayrollPeriodCreateDTO();
        createDTO.setBranchId(1L);
        createDTO.setMonth(10);
        createDTO.setYear(2026);

        payrollService.createPeriod(createDTO, 1L);

        // Nhân viên bị bỏ qua, không được tạo dòng lương mới ở chi nhánh 1
        verify(payrollRepository, never()).save(argThat(item ->
                item.getStaff().getStaffId().equals(20L)
        ));
    }

    @Test
    @DisplayName("Case 17: Kế toán không có quyền duyệt hoặc từ chối tạm ứng lương (Chỉ Admin)")
    void testCase17_AccountantCannotApproveOrRejectSalaryAdvance() {
        when(userRepository.hasActiveAdminRole(2L)).thenReturn(false);

        // Kế toán duyệt tạm ứng -> bị AccessDeniedException
        assertThrows(AccessDeniedException.class, () ->
                salaryAdvanceService.approveAdvance(5L, 2L)
        );

        // Kế toán từ chối tạm ứng -> bị AccessDeniedException
        assertThrows(AccessDeniedException.class, () ->
                salaryAdvanceService.rejectAdvance(5L, "Từ chối", 2L)
        );
    }

    @Test
    @DisplayName("Case 18: Kế toán không có quyền bật/tắt hoặc chỉnh sửa chính sách hoa hồng")
    void testCase18_AccountantCannotModifyCommissionPolicy() {
        when(userRepository.hasActiveAdminRole(2L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () ->
                commissionPolicyService.togglePolicyStatus(1L, false, 2L)
        );

        CommissionPolicyDTO req = new CommissionPolicyDTO();
        assertThrows(AccessDeniedException.class, () ->
                commissionPolicyService.savePolicy(req, 2L)
        );
    }

    @Test
    @DisplayName("Case 19: Phát hiện xung đột khi gửi cùng idempotencyKey nhưng khác hóa đơn hoặc số tiền hoàn")
    void testCase19_IdempotencyKeyConflictDetection() {
        FinancialTransaction existing = new FinancialTransaction();
        existing.setTxCategory(FinancialTxCategory.PATIENT_REFUND);
        existing.setRefundId(55L);
        existing.setIdempotencyKey("KEY-XYZ-999");
        existing.setAmount(new BigDecimal("500000"));
        existing.setBranch(mockBranch);
        existing.setPatientProfile(mockPatient);
        existing.setReduceInvoiceTotal(false);
        Invoice inv = new Invoice();
        inv.setInvoiceId(10L);
        existing.setInvoice(inv);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(staffProfileRepository.findByUser_UserId(1L)).thenReturn(Optional.of(mockAccountantStaff));
        when(financialTransactionRepository.findByIdempotencyKeyNative(any(), eq("KEY-XYZ-999"))).thenReturn(Optional.of(existing));

        RefundRequestDTO req = new RefundRequestDTO();
        req.setIdempotencyKey("KEY-XYZ-999");
        req.setInvoiceId(10L);
        req.setAmount(new BigDecimal("1000000")); // Khác số tiền so với giao dịch gốc đã lưu
        req.setReason("Khách yêu cầu hoàn tiền");
        req.setReduceInvoiceTotal(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                refundService.processRefund(req, 1L)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("khác") || ex.getMessage().toLowerCase().contains("xung đột"));
    }

    @Test
    @DisplayName("Case 20A: Phân phối lợi nhuận chủ sở hữu từ chối trùng lặp người nhận")
    void testCase20A_OwnerDistributionDuplicateRecipientRejected() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(staffProfileRepository.findById(20L)).thenReturn(Optional.of(mockAccountantStaff));

        OwnerDistributionRequestDTO dto = new OwnerDistributionRequestDTO();
        dto.setDistributableAmount(new BigDecimal("20000000"));
        dto.setRetainedAmount(new BigDecimal("5000000")); // Ngân sách khả dụng = 15tr

        OwnerDistributionItemDTO item1 = new OwnerDistributionItemDTO();
        item1.setRecipientStaffId(20L);
        item1.setAmount(new BigDecimal("5000000"));

        OwnerDistributionItemDTO item2 = new OwnerDistributionItemDTO();
        item2.setRecipientStaffId(20L); // Trùng staffId 20L
        item2.setAmount(new BigDecimal("5000000"));

        dto.setItems(List.of(item1, item2)); // Tổng = 10tr <= 15tr ngân sách, chỉ vi phạm trùng người nhận

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                ownerDistributionService.createProposal(dto, 1L)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("trùng lặp"));
    }

    @Test
    @DisplayName("Case 20B: Phân phối lợi nhuận chủ sở hữu từ chối vượt ngân sách khả dụng")
    void testCase20B_OwnerDistributionBudgetOverrunRejected() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(staffProfileRepository.findById(20L)).thenReturn(Optional.of(mockAccountantStaff));
        when(staffProfileRepository.findById(30L)).thenReturn(Optional.of(mockDoctorStaff));

        OwnerDistributionRequestDTO dto = new OwnerDistributionRequestDTO();
        dto.setDistributableAmount(new BigDecimal("20000000"));
        dto.setRetainedAmount(new BigDecimal("5000000")); // Ngân sách khả dụng = 15tr

        OwnerDistributionItemDTO item1 = new OwnerDistributionItemDTO();
        item1.setRecipientStaffId(20L);
        item1.setAmount(new BigDecimal("10000000"));

        OwnerDistributionItemDTO item2 = new OwnerDistributionItemDTO();
        item2.setRecipientStaffId(30L); // Khác staffId (20L vs 30L)
        item2.setAmount(new BigDecimal("10000000")); // Tổng = 20tr > 15tr ngân sách

        dto.setItems(List.of(item1, item2));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                ownerDistributionService.createProposal(dto, 1L)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("vượt quá"));
    }

    @Test
    @DisplayName("Case 21: Cập nhật chi phí vận hành thủ công và chặn sửa phiếu chi hệ thống (PAYROLL)")
    void testCase21_UpdateManualExpenseAndPreventSystemExpenseEdit() {
        FinancialTransaction manualExp = new FinancialTransaction();
        manualExp.setTxCategory(FinancialTxCategory.OPERATING_EXPENSE);
        manualExp.setExpenseId(201L);
        manualExp.setSourceType(ExpenseSourceType.MANUAL);
        manualExp.setCategory("Văn phòng phẩm");
        manualExp.setAmount(new BigDecimal("500000"));
        manualExp.setIsCancelled(false);
        manualExp.setBranch(mockBranch);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(financialTransactionRepository.findById(201L)).thenReturn(Optional.of(manualExp));
        when(financialTransactionRepository.save(any(FinancialTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        OperatingExpenseRequestDTO updateDTO = new OperatingExpenseRequestDTO();
        updateDTO.setCategory("Văn phòng phẩm cao cấp");
        updateDTO.setAmount(new BigDecimal("750000"));
        updateDTO.setDescription("Sửa số tiền do mua thêm");

        FinancialTransaction updated = operatingExpenseService.updateManualExpense(201L, updateDTO, "Sửa số tiền do mua thêm", 1L);
        assertEquals(new BigDecimal("750000"), updated.getAmount());
        assertEquals("Văn phòng phẩm cao cấp", updated.getCategory());
        verify(systemAuditLogRepository, times(1)).save(any(SystemAuditLog.class));

        // Chặn sửa phiếu chi từ PAYROLL
        FinancialTransaction systemExp = new FinancialTransaction();
        systemExp.setTxCategory(FinancialTxCategory.PAYROLL_PAYOUT);
        systemExp.setExpenseId(202L);
        systemExp.setSourceType(ExpenseSourceType.PAYROLL);
        systemExp.setBranch(mockBranch);
        when(financialTransactionRepository.findById(202L)).thenReturn(Optional.of(systemExp));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                operatingExpenseService.updateManualExpense(202L, updateDTO, "Sửa", 1L)
        );
        assertTrue(ex.getMessage().contains("Chỉ có thể chỉnh sửa phiếu chi thủ công"));
    }

    @Test
    @DisplayName("Case 22: Phát hiện xung đột Idempotency khi cùng key nhưng đổi cờ reduceInvoiceTotal")
    void testCase22_RefundIdempotencyConflictOnReduceInvoiceTotal() {
        FinancialTransaction existing = new FinancialTransaction();
        existing.setTxCategory(FinancialTxCategory.PATIENT_REFUND);
        existing.setRefundId(66L);
        existing.setIdempotencyKey("KEY-XYZ-FLAG");
        existing.setAmount(new BigDecimal("500000"));
        existing.setBranch(mockBranch);
        existing.setPatientProfile(mockPatient);
        existing.setReduceInvoiceTotal(false);
        Invoice inv = new Invoice();
        inv.setInvoiceId(10L);
        existing.setInvoice(inv);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(staffProfileRepository.findByUser_UserId(1L)).thenReturn(Optional.of(mockAccountantStaff));
        when(financialTransactionRepository.findByIdempotencyKeyNative(any(), eq("KEY-XYZ-FLAG"))).thenReturn(Optional.of(existing));

        RefundRequestDTO req = new RefundRequestDTO();
        req.setIdempotencyKey("KEY-XYZ-FLAG");
        req.setInvoiceId(10L);
        req.setAmount(new BigDecimal("500000"));
        req.setReason("Khách yêu cầu hoàn tiền");
        req.setReduceInvoiceTotal(true); // Đổi từ false sang true

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                refundService.processRefund(req, 1L)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("xung đột"));
    }

    @Test
    @DisplayName("Case 23: Chặn sửa, bật tắt, xóa chính sách hoa hồng khi actor null hoặc không phải Admin")
    void testCase23_CommissionPolicyRejectsNullOrNonAdminActor() {
        CommissionPolicyDTO dto = new CommissionPolicyDTO();
        dto.setPolicyName("Hoa hồng bác sĩ");
        dto.setCommissionValue(new BigDecimal("10"));

        // Actor null bị AccessDeniedException
        assertThrows(AccessDeniedException.class, () ->
                commissionPolicyService.savePolicy(dto, null)
        );
        assertThrows(AccessDeniedException.class, () ->
                commissionPolicyService.togglePolicyStatus(1L, true, null)
        );
        assertThrows(AccessDeniedException.class, () ->
                commissionPolicyService.deletePolicy(1L, null)
        );
    }

    @Test
    @DisplayName("Case 24A: Admin duyệt tạm ứng lương lưu đúng danh tính User Admin (không null dù Admin không có StaffProfile)")
    void testCase24A_AdminApproveAdvanceSetsUserApprover() {
        FinancialTransaction advance = new FinancialTransaction();
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setAdvanceId(100L);
        advance.setStatus(FinancialTxStatus.PENDING);
        advance.setAmount(new BigDecimal("3000000"));
        advance.setStaff(mockAccountantStaff);
        advance.setBranch(mockBranch);

        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(financialTransactionRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(advance));
        when(financialTransactionRepository.save(any(FinancialTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        FinancialTransaction approved = salaryAdvanceService.approveAdvance(100L, 1L);

        assertEquals(FinancialTxStatus.APPROVED, approved.getStatus());
        assertNotNull(approved.getApprovedBy(), "Người duyệt phải được lưu thông tin User Admin, không được để null");
        assertEquals(mockAdminUser.getUserId(), approved.getApprovedByUser().getUserId());
        assertNotNull(approved.getApprovedAt());
    }

    @Test
    @DisplayName("Case 24B: Admin chi tiền tạm ứng lương thành công và tự động tạo phiếu chi chi phí vận hành")
    void testCase24B_AdminPayAdvanceCreatesOperatingExpense() {
        FinancialTransaction advance = new FinancialTransaction();
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setAdvanceId(101L);
        advance.setAdvanceCode("TU-101");
        advance.setStatus(FinancialTxStatus.APPROVED);
        advance.setAmount(new BigDecimal("4000000"));
        advance.setStaff(mockAccountantStaff);
        advance.setBranch(mockBranch);
        advance.setReason("Tạm ứng sinh hoạt gia đình");

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(financialTransactionRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(advance));
        when(financialTransactionRepository.save(any(FinancialTransaction.class))).thenAnswer(inv -> inv.getArgument(0));
        when(financialTransactionRepository.findOperatingExpensesByBranches(List.of(1L))).thenReturn(Collections.emptyList());

        FinancialTransaction paid = salaryAdvanceService.payAdvance(101L, RefundMethod.BANK_TRANSFER, 1L);

        assertEquals(FinancialTxStatus.PAID, paid.getStatus());
        assertNotNull(paid.getPaidAt());
        verify(financialTransactionRepository).save(argThat(expense ->
                expense.getTxCategory() == FinancialTxCategory.OPERATING_EXPENSE &&
                expense.getAmount().compareTo(new BigDecimal("4000000")) == 0 &&
                expense.getSourceType() == ExpenseSourceType.SALARY_ADVANCE &&
                expense.getRecipientName().equals(mockAccountantStaff.getFullName()) &&
                expense.getBranch().equals(mockBranch) &&
                expense.getCreatedBy().equals(mockAdminUser)
        ));
    }

    @Test
    @DisplayName("Case 24C: Tạo tạm ứng từ chối nhân viên không hoạt động hoặc không có phân công tại chi nhánh")
    void testCase24C_CreateAdvanceValidationStaffInactiveOrNoBranchAssignment() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);

        // Subcase 1: Nhân viên không ở trạng thái ACTIVE
        StaffProfile inactiveStaff = new StaffProfile();
        inactiveStaff.setStaffId(25L);
        inactiveStaff.setFullName("Nguyễn Văn Inactive");
        inactiveStaff.setStatus(StaffStatus.INACTIVE);
        when(staffProfileRepository.findById(25L)).thenReturn(Optional.of(inactiveStaff));

        SalaryAdvanceRequestDTO dto1 = new SalaryAdvanceRequestDTO();
        dto1.setStaffId(25L);
        dto1.setBranchId(1L);
        dto1.setAmount(new BigDecimal("2000000"));
        dto1.setReason("Cần tiền gấp");

        IllegalArgumentException ex1 = assertThrows(IllegalArgumentException.class, () ->
                salaryAdvanceService.createAdvanceRequest(dto1, 1L)
        );
        assertTrue(ex1.getMessage().contains("không ở trạng thái hoạt động"));

        // Subcase 2: Nhân viên ACTIVE nhưng không phân công tại chi nhánh
        mockAccountantStaff.setPrimaryBranch(null);
        when(staffProfileRepository.findById(20L)).thenReturn(Optional.of(mockAccountantStaff));

        SalaryAdvanceRequestDTO dto2 = new SalaryAdvanceRequestDTO();
        dto2.setStaffId(20L);
        dto2.setBranchId(1L);
        dto2.setAmount(new BigDecimal("2000000"));
        dto2.setReason("Cần tiền gấp");

        IllegalArgumentException ex2 = assertThrows(IllegalArgumentException.class, () ->
                salaryAdvanceService.createAdvanceRequest(dto2, 1L)
        );
        assertTrue(ex2.getMessage().contains("không có phân công hoạt động"));
    }

    @Test
    @DisplayName("Case 24D: Admin tạo hộ yêu cầu tạm ứng cho nhân viên đủ điều kiện thành công")
    void testCase24D_AdminCanCreateAdvanceOnBehalfOfActiveStaff() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockAdminUser));
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(staffProfileRepository.findById(20L)).thenReturn(Optional.of(mockAccountantStaff));
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(financialTransactionRepository.save(any(FinancialTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        SalaryAdvanceRequestDTO dto = new SalaryAdvanceRequestDTO();
        dto.setStaffId(20L);
        dto.setBranchId(1L);
        dto.setAmount(new BigDecimal("3500000"));
        dto.setReason("Tạm ứng sinh hoạt phí");
        dto.setPaymentMethod(RefundMethod.BANK_TRANSFER);

        FinancialTransaction created = salaryAdvanceService.createAdvanceRequest(dto, 1L);

        assertNotNull(created);
        assertEquals(new BigDecimal("3500000"), created.getAmount());
        assertEquals(FinancialTxStatus.PENDING, created.getStatus());
        assertEquals(mockAccountantStaff, created.getStaff());
        assertEquals(mockAdminUser, created.getCreatedBy(), "Người tạo phiếu là Admin (tạo hộ)");
    }
}
