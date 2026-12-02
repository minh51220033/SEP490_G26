package com.cvdcms.service;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.PayrollCalculationBreakdownVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.impl.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
@DisplayName("CreatePayrollPeriod")
@TestMethodOrder(MethodOrderer.MethodName.class)
public class PayrollPeriodCreateReportTest {

    @Mock private PayrollRepository payrollRepository;
    @Mock private FinancialTransactionRepository financialTransactionRepository;
    @Mock private StaffShiftRepository staffShiftRepository;
    @Mock private StaffProfileRepository staffProfileRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private UserRepository userRepository;

    private PayrollServiceImpl payrollService;

    private Branch mockBranch;
    private StaffProfile mockAccountantStaff;

    @BeforeEach
    void setUp() {
        payrollService = new PayrollServiceImpl(
                payrollRepository, financialTransactionRepository, staffShiftRepository,
                staffProfileRepository, branchRepository, userRepository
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

        mockAccountantStaff = new StaffProfile();
        mockAccountantStaff.setStaffId(20L);
        mockAccountantStaff.setFullName("Nguyễn Văn Kế Toán");
        mockAccountantStaff.setStaffCode("KT01");
        mockAccountantStaff.setStatus(StaffStatus.ACTIVE);
        mockAccountantStaff.setPrimaryBranch(mockBranch);
        mockAccountantStaff.setBaseSalary(new BigDecimal("12000000"));
        mockAccountantStaff.setAllowanceAmount(new BigDecimal("1500000"));
    }

    private PayrollPeriodCreateDTO periodInput() {
        PayrollPeriodCreateDTO d = new PayrollPeriodCreateDTO();
        d.setBranchId(1L);
        d.setMonth(11);
        d.setYear(2026);
        return d;
    }

    @Test
    @DisplayName("UTCID01 - N - Lương cố định tháng lấy trực tiếp từ StaffProfile, ngày công tham khảo không tự trừ lương")
    void UTCID01() throws Exception {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(payrollRepository.existsByBranch_BranchIdAndPeriodCode(1L, "2026-10")).thenReturn(false);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE)).thenReturn(List.of(mockAccountantStaff));
        when(financialTransactionRepository.findPaidSalaryAdvancesByStaffForUpdate(20L)).thenReturn(Collections.emptyList());

        PayrollPeriodCreateDTO createDTO = new PayrollPeriodCreateDTO();
        createDTO.setBranchId(1L);
        createDTO.setMonth(10);
        createDTO.setYear(2026);

        PayrollService.PayrollPeriodView period = payrollService.createPeriod(createDTO, 1L);
        assertNotNull(period);

        verify(payrollRepository).save(argThat(item ->
                item.getBaseSalarySnapshot().compareTo(new BigDecimal("12000000")) == 0 &&
                item.getCalculationBreakdown().getAllowanceAmount().compareTo(new BigDecimal("1500000")) == 0 &&
                item.getNetSalary().compareTo(new BigDecimal("13500000")) == 0
        ));
    }

    @Test
    @DisplayName("UTCID02 - B - Khấu trừ tạm ứng vào bảng lương tự động và không làm lương thực chi âm")
    void UTCID02() throws Exception {
        FinancialTransaction advance = new FinancialTransaction();
        advance.setTxId(1L);
        advance.setStaff(mockAccountantStaff);
        advance.setAmount(new BigDecimal("20000000"));
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setStatus(FinancialTxStatus.PAID);

        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE)).thenReturn(List.of(mockAccountantStaff));
        when(financialTransactionRepository.findPaidSalaryAdvancesByStaffForUpdate(20L)).thenReturn(List.of(advance));

        PayrollPeriodCreateDTO createDTO = new PayrollPeriodCreateDTO();
        createDTO.setBranchId(1L);
        createDTO.setMonth(10);
        createDTO.setYear(2026);

        payrollService.createPeriod(createDTO, 1L);

        verify(payrollRepository).save(argThat(item ->
                item.getNetSalary().compareTo(new BigDecimal("13500000")) == 0 &&
                item.getCalculationBreakdown().getAdvanceAllocatedAmount().compareTo(new BigDecimal("13500000")) == 0 &&
                item.getCalculationBreakdown().getRemainingPayable().compareTo(BigDecimal.ZERO) == 0
        ));
    }

    @Test
    @DisplayName("UTCID03 - N - Chống trừ trùng tạm ứng qua 2 kỳ lương liên tiếp (Sequential advance allocation)")
    void UTCID03() throws Exception {
        FinancialTransaction advance = new FinancialTransaction();
        advance.setTxId(10L);
        advance.setStaff(mockAccountantStaff);
        advance.setAmount(new BigDecimal("5000000"));
        advance.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        advance.setStatus(FinancialTxStatus.PAID);

        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE)).thenReturn(List.of(mockAccountantStaff));
        when(financialTransactionRepository.findPaidSalaryAdvancesByStaffForUpdate(20L)).thenReturn(List.of(advance));
        when(payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.DRAFT)).thenReturn(Collections.emptyList());
        when(payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.CONFIRMED)).thenReturn(Collections.emptyList());

        PayrollPeriodCreateDTO createMonth10 = new PayrollPeriodCreateDTO();
        createMonth10.setBranchId(1L);
        createMonth10.setMonth(10);
        createMonth10.setYear(2026);

        payrollService.createPeriod(createMonth10, 1L);

        verify(payrollRepository).save(argThat(item ->
                "2026-10".equals(item.getPeriodCode()) &&
                item.getCalculationBreakdown().getAdvanceAllocatedAmount().compareTo(new BigDecimal("5000000")) == 0
        ));

        // Kỳ tháng 11: tháng 10 đã giữ chỗ 5tr
        Payroll month10Row = new Payroll();
        month10Row.setPayrollId(101L);
        month10Row.setCalculationBreakdown(PayrollCalculationBreakdownVO.builder()
                .advanceAllocations(List.of(PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot.builder()
                        .advanceId(10L)
                        .allocatedAmount(new BigDecimal("5000000"))
                        .status("RESERVED")
                        .build()))
                .build());
        when(payrollRepository.findByPeriodStatusWithDetails(PayrollPeriodStatus.DRAFT)).thenReturn(List.of(month10Row));

        PayrollPeriodCreateDTO createMonth11 = new PayrollPeriodCreateDTO();
        createMonth11.setBranchId(1L);
        createMonth11.setMonth(11);
        createMonth11.setYear(2026);

        payrollService.createPeriod(createMonth11, 1L);

        verify(payrollRepository).save(argThat(item ->
                "2026-11".equals(item.getPeriodCode()) &&
                item.getCalculationBreakdown().getAdvanceAllocatedAmount().compareTo(BigDecimal.ZERO) == 0 &&
                item.getCalculationBreakdown().getRemainingPayable().compareTo(new BigDecimal("13500000")) == 0
        ));
    }

    @Test
    @DisplayName("UTCID04 - A - Ngăn tính lương trùng cho một nhân viên trên nhiều chi nhánh trong cùng tháng/năm")
    void UTCID04() throws Exception {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE)).thenReturn(List.of(mockAccountantStaff));
        when(payrollRepository.existsByPeriodCodeAndStaff_StaffId("2026-10", 20L)).thenReturn(true);

        PayrollPeriodCreateDTO createDTO = new PayrollPeriodCreateDTO();
        createDTO.setBranchId(1L);
        createDTO.setMonth(10);
        createDTO.setYear(2026);

        assertThrows(IllegalStateException.class, () -> payrollService.createPeriod(createDTO, 1L));
        verify(payrollRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTCID05 - A - Chưa đăng nhập không tạo kỳ lương")
    void UTCID05() throws Exception {
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> payrollService.createPeriod(new PayrollPeriodCreateDTO(), null));
        verify(payrollRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTCID06 - A - Không tạo trùng kỳ lương theo chi nhánh, tháng, năm")
    void UTCID06() throws Exception {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(payrollRepository.existsByBranch_BranchIdAndPeriodCode(1L, "2026-11")).thenReturn(true);
        PayrollPeriodCreateDTO d = periodInput();
        assertThrows(IllegalStateException.class, () -> payrollService.createPeriod(d, 1L));
        verify(payrollRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTCID07 - A - Không tìm thấy chi nhánh tạo kỳ lương")
    void UTCID07() throws Exception {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> payrollService.createPeriod(periodInput(), 1L));
        verify(payrollRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTCID08 - N - Không có nhân sự ACTIVE thì báo lỗi không đủ điều kiện lập bảng lương")
    void UTCID08() throws Exception {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE)).thenReturn(Collections.emptyList());
        assertThrows(IllegalStateException.class, () -> payrollService.createPeriod(periodInput(), 1L));
        verify(payrollRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTCID09 - N - Tên kỳ lương được trim khi người dùng truyền vào")
    void UTCID09() throws Exception {
        when(userRepository.hasActiveAdminRole(1L)).thenReturn(true);
        when(branchRepository.findById(1L)).thenReturn(Optional.of(mockBranch));
        when(staffProfileRepository.findByStatus(StaffStatus.ACTIVE)).thenReturn(List.of(mockAccountantStaff));
        PayrollPeriodCreateDTO d = periodInput();
        d.setPeriodName("  Lương tháng 11  ");
        assertEquals("Lương tháng 11", payrollService.createPeriod(d, 1L).getPeriodName());
    }
}
