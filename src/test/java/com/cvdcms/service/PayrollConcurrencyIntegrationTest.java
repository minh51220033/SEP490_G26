package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.*;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.PayrollService;
import com.cvdcms.service.SalaryAdvanceService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Explicit reset of tagged financial DEMO data, followed by past-dated fixtures.
 * Replaces the old concurrency test at the user's request.
 * No TRUNCATE, no disabled foreign keys, no deletion by year alone.
 * All cleanup and inserts share one transaction. Failure rolls them back.
 * Not executed by normal test runs. Run only with -Ddemo.finance.reset=true.
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "demo.finance.reset", matches = "true")
public class PayrollConcurrencyIntegrationTest {
    @Autowired private EntityManager em;
    @Autowired private PayrollService payrollService;
    @Autowired private SalaryAdvanceService advanceService;
    @Autowired private UserRepository users;
    @Autowired private PlatformTransactionManager transactionManager;

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal SALARY = new BigDecimal("8000000.00");
    private static final BigDecimal ONE_MILLION = new BigDecimal("1000000.00");
    private static final String PREFIX = "DEMO FT32 PAST | ";
    private long branchId;
    private long adminId;
    private String tag;
    private Branch branch;
    private User admin;
    private StaffProfile staff;

    @Test
    void resetTaggedDemoAndCreatePastDatedFixtures() {
        branchId = Long.parseLong(System.getProperty("demo.branchId", "1"));
        adminId = Long.parseLong(System.getProperty("demo.adminUserId", "1"));
        String database = System.getProperty("demo.database", "cv_dcms_db");
        tag = "D26B" + branchId + "-";
        assertTrue(tag.length() < 16, "branchId is too long for fixture codes");
        assertTrue(LocalDate.of(2026, 9, 30).isBefore(LocalDate.now()),
                "This fixture requires a date after 2026-09-30");
        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            assertEquals(database, String.valueOf(em.createNativeQuery("SELECT DATABASE()").getSingleResult()),
                    "Wrong database. demo.database checks the name; it does not change datasource URL");
            branch = em.find(Branch.class, branchId);
            admin = em.find(User.class, adminId);
            assertNotNull(branch, "Missing branch. Correct demo.branchId");
            assertNotNull(admin, "Missing Admin user. Correct demo.adminUserId");
            assertTrue(users.hasActiveAdminRole(adminId), "The chosen user must have an active Admin role");
            assertTrue(Boolean.TRUE.equals(admin.getIsActive()) && "ACTIVE".equalsIgnoreCase(admin.getStatus()),
                    "Admin account must be active");

            cleanupTaggedData();
            em.clear();
            branch = em.find(Branch.class, branchId);
            admin = em.find(User.class, adminId);
            assertEquals(0L, number("SELECT COUNT(*) FROM payroll_periods WHERE branch_id=" + branchId
                            + " AND year=2026 AND month BETWEEN 6 AND 9"),
                    "Months 6-9/2026 contain non-demo payrolls. Reset rolled back; no data was removed");
            prepareDemoStaff();

            // June advance is actually paid, allocated and settled by June payroll.
            FinancialTransaction settled = advance("SETTLED", "Tạm ứng tháng 6 - sẽ được cấn đủ vào lương",
                    ONE_MILLION, SalaryAdvanceStatus.PAID, LocalDate.of(2026, 6, 10));
            payroll(6, PayrollStatus.PAID, settled);
            payroll(7, PayrollStatus.APPROVED, null);
            payroll(8, PayrollStatus.SUBMITTED, null);
            payroll(9, PayrollStatus.DRAFT, null);

            advance("PENDING", "Đề nghị tạm ứng để chi sinh hoạt", new BigDecimal("500000"),
                    SalaryAdvanceStatus.PENDING, LocalDate.of(2026, 9, 10));
            advance("APPROVED", "Tạm ứng đã duyệt, chờ kế toán chi", new BigDecimal("800000"),
                    SalaryAdvanceStatus.APPROVED, LocalDate.of(2026, 9, 11));
            advance("PAID", "Tạm ứng đã nhận, chờ cấn vào kỳ lương tiếp theo", ONE_MILLION,
                    SalaryAdvanceStatus.PAID, LocalDate.of(2026, 9, 12));
            advance("REJECTED", "Yêu cầu tạm ứng chưa đủ thông tin", new BigDecimal("300000"),
                    SalaryAdvanceStatus.REJECTED, LocalDate.of(2026, 9, 13));
            manualExpense(false);
            manualExpense(true);
            em.flush();
            em.clear();

            assertEquals(4L, number("SELECT COUNT(*) FROM payroll_periods WHERE branch_id=" + branchId
                    + " AND period_name LIKE 'DEMO FT32 PAST | %'"));
            assertEquals(5L, number("SELECT COUNT(*) FROM salary_advances WHERE advance_code LIKE '" + tag + "TU-%'"));
            assertEquals(1L, number("SELECT COUNT(*) FROM salary_advances WHERE advance_code='" + tag
                    + "TU-SETTLED' AND status='SETTLED' AND remaining_amount=0 AND allocated_amount=1000000"));
            assertEquals(5L, number("SELECT COUNT(*) FROM operating_expenses WHERE expense_code LIKE '" + tag + "CP-%'"));
            BigDecimal expenseTotal = (BigDecimal) em.createNativeQuery(
                    "SELECT SUM(amount) FROM operating_expenses WHERE expense_code LIKE '" + tag
                            + "CP-%' AND is_cancelled=0").getSingleResult();
            assertEquals(0, new BigDecimal("9500000").compareTo(expenseTotal));
            assertEquals(0L, number("SELECT COUNT(*) FROM salary_advances WHERE advance_code LIKE '" + tag
                    + "TU-%' AND (created_at>=CURRENT_DATE OR approved_at>=CURRENT_DATE OR paid_at>=CURRENT_DATE)"));
            assertEquals(0L, number("SELECT COUNT(*) FROM operating_expenses WHERE expense_code LIKE '" + tag
                    + "CP-%' AND (expense_date>=CURRENT_DATE OR created_at>=CURRENT_DATE OR cancelled_at>=CURRENT_DATE)"));
            assertEquals(0L, number("SELECT COUNT(*) FROM payroll_periods WHERE branch_id=" + branchId
                    + " AND period_name LIKE 'DEMO FT32 PAST | %' AND (created_at>=CURRENT_DATE"
                    + " OR updated_at>=CURRENT_DATE OR submitted_at>=CURRENT_DATE OR approved_at>=CURRENT_DATE OR paid_at>=CURRENT_DATE)"));
        });
        System.out.println("RESET COMMITTED: " + database + ", branch " + branchId);
        System.out.println("Payroll: 06/2026 PAID (7m + advance 1m), 07 APPROVED (8m), 08 SUBMITTED (8m), 09 DRAFT (8m).");
        System.out.println("Advances: PENDING 500k, APPROVED 800k, PAID 1m, SETTLED 1m, REJECTED 300k.");
        System.out.println("Expenses: 5 tagged records; 4 active total 9.5m, 1 cancelled 200k. Filter by year 2026 / code " + tag);
    }

    private void cleanupTaggedData() {
        List<Long> periods = ids("SELECT period_id FROM payroll_periods WHERE branch_id=" + branchId
                + " AND (period_name LIKE 'Kỳ lương Concurrency %' OR period_name LIKE 'Kỳ lương Race Condition %'"
                + " OR period_name LIKE 'DEMO FT32 %')");
        List<Long> items = ids("SELECT item_id FROM payroll_items WHERE period_id IN " + in(periods));
        List<Long> advances = ids("SELECT advance_id FROM salary_advances WHERE branch_id=" + branchId
                + " AND (advance_code LIKE 'ADV-CONC-%' OR advance_code LIKE '" + tag + "TU-%')");
        List<Long> relatedAdvances = ids("SELECT DISTINCT advance_id FROM salary_advance_allocations WHERE item_id IN " + in(items));
        assertTrue(new HashSet<>(advances).containsAll(relatedAdvances),
                "A target payroll uses an untagged advance. No changes; inspect this link first");
        assertEquals(0L, number("SELECT COUNT(*) FROM salary_advance_allocations WHERE advance_id IN "
                        + in(advances) + " AND item_id NOT IN " + in(items)),
                "A test advance is linked to a payroll outside this reset. No changes");
        assertEquals(0L, number("SELECT COUNT(*) FROM service_commissions WHERE payroll_item_id IN " + in(items)),
                "A target payroll has service commissions. No changes; inspect before deleting");
        List<Long> expenses = ids("SELECT expense_id FROM operating_expenses WHERE payroll_period_id IN " + in(periods)
                + " OR salary_advance_id IN " + in(advances)
                + " OR (branch_id=" + branchId + " AND (expense_code IN ('EXP_TEST_CANCELLED','EXP_TEST_SPECIAL_CHARS')"
                + " OR expense_code LIKE '" + tag + "CP-%'))");
        assertEquals(0L, number("SELECT COUNT(*) FROM operating_expenses WHERE expense_id IN " + in(expenses)
                        + " AND ((payroll_period_id IS NOT NULL AND payroll_period_id NOT IN " + in(periods) + ")"
                        + " OR (salary_advance_id IS NOT NULL AND salary_advance_id NOT IN " + in(advances) + "))"),
                "A test expense references financial data outside the reset. No changes");
        System.out.println("Reset scope: payrolls=" + periods + "; advances=" + advances + "; expenses=" + expenses);
        deleteAudit("operating_expenses", expenses);
        deleteAudit("payroll_periods", periods);
        deleteAudit("payroll_items", items);
        deleteAudit("salary_advances", advances);
        exec("DELETE FROM operating_expenses WHERE expense_id IN " + in(expenses));
        exec("DELETE FROM salary_advance_allocations WHERE item_id IN " + in(items));
        exec("DELETE FROM payroll_items WHERE item_id IN " + in(items));
        exec("DELETE FROM payroll_periods WHERE period_id IN " + in(periods));
        exec("DELETE FROM salary_advances WHERE advance_id IN " + in(advances));
        // Keep staff/roles/accounts: other modules can reference these records.
    }

    private void prepareDemoStaff() {
        String code = tag + "NV";
        List<StaffProfile> existing = em.createQuery("SELECT s FROM StaffProfile s WHERE s.staffCode=:code", StaffProfile.class)
                .setParameter("code", code).getResultList();
        if (!existing.isEmpty()) {
            staff = existing.get(0);
            assertEquals(0L, number("SELECT COUNT(*) FROM payroll_items WHERE staff_id=" + staff.getStaffId()),
                    "Demo employee has payrolls outside reset. Transaction rolled back");
            assertEquals(0L, number("SELECT COUNT(*) FROM salary_advances WHERE staff_id=" + staff.getStaffId()),
                    "Demo employee has manually created advances. Transaction rolled back");
            assertTrue(staff.getActiveBranchIds().contains(branchId) || (staff.getPrimaryBranch() != null && staff.getPrimaryBranch().getBranchId().equals(branchId)),
                    "Demo employee needs an active assignment in the selected branch");
            assertEquals(StaffStatus.ACTIVE, staff.getStatus());
            assertEquals(0, SALARY.compareTo(staff.getBaseSalary()));
            return;
        }
        staff = new StaffProfile();
        staff.setStaffCode(code);
        staff.setFullName("Nguyễn Minh An (DEMO tài chính)");
        staff.setPrimaryBranch(branch);
        staff.setBaseSalary(SALARY);
        staff.setAllowanceAmount(ZERO);
        staff.setInsuranceSalary(ZERO);
        staff.setStatus(StaffStatus.ACTIVE);
        staff.setHireDate(LocalDate.of(2026, 1, 5));
        staff.getOrCreateEmploymentProfile().setBranchAssignments(List.of(
                StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                        .branchId(branchId)
                        .branchCode(branch.getBranchCode())
                        .branchName(branch.getBranchName())
                        .isPrimary(true)
                        .status(AssignmentStatus.ACTIVE)
                        .startDate(LocalDate.of(2026, 1, 5))
                        .build()
        ));
        em.persist(staff);
        em.flush();
        exec("UPDATE staff_profiles SET created_at='2026-01-05 08:00:00', updated_at='2026-01-05 08:00:00' WHERE staff_id=" + staff.getStaffId());
    }

    private FinancialTransaction advance(String code, String reason, BigDecimal amount, SalaryAdvanceStatus target, LocalDate date) {
        FinancialTransaction a = new FinancialTransaction();
        a.setTxCode(tag + "TU-" + code);
        a.setTxCategory(FinancialTxCategory.SALARY_ADVANCE);
        a.setDirection(FinancialDirection.OUT);
        a.setStaff(staff); a.setBranch(branch); a.setAmount(amount);
        a.setNotes(reason);
        a.setRefundMethod(RefundMethod.BANK_TRANSFER);
        a.setStatus(FinancialTxStatus.PENDING);
        a.setCreatedBy(admin);
        em.persist(a); em.flush();
        if (target == SalaryAdvanceStatus.APPROVED || target == SalaryAdvanceStatus.PAID) {
            advanceService.approveAdvance(a.getTxId(), adminId);
        }
        if (target == SalaryAdvanceStatus.PAID) {
            advanceService.payAdvance(a.getTxId(), RefundMethod.BANK_TRANSFER, adminId);
        }
        if (target == SalaryAdvanceStatus.REJECTED) {
            advanceService.rejectAdvance(a.getTxId(), "Cần bổ sung thông tin trước khi duyệt", adminId);
        }
        em.flush(); em.refresh(a);
        if (target == SalaryAdvanceStatus.PAID) {
            backdateExpense("salary_advance_id", a.getTxId(), tag + "CP-TU-" + code, date.plusDays(2));
        }
        return a;
    }

    private void payroll(int month, PayrollStatus target, FinancialTransaction advance) {
        BigDecimal allocated = advance == null ? ZERO : advance.getAmount();
        BigDecimal remaining = SALARY.subtract(allocated);
        LocalDate created = LocalDate.of(2026, month, 25);
        Payroll p = new Payroll();
        p.setPeriodCode(Payroll.formatPeriodCode(2026, month));
        p.setBranch(branch); p.setStaff(staff);
        p.setPeriodStatus(PayrollPeriodStatus.DRAFT);
        p.setWorkingDays(ZERO);
        p.setBaseSalarySnapshot(SALARY);
        p.setCommissionAmount(ZERO);
        p.setGrossIncome(SALARY);
        p.setNetSalary(SALARY);
        p.setPaymentStatus(PayrollItemStatus.UNPAID.name());
        p.setNotes("DEMO: lương tháng cố định 8 triệu; ngày công 0 là dữ liệu mẫu, không giảm lương.");
        p.setCalculationBreakdown(PayrollCalculationBreakdownVO.builder()
                .periodName(PREFIX + "Lương tháng " + month + "/2026")
                .month(month).year(2026)
                .workflowStatus(PayrollStatus.DRAFT.name())
                .advanceAllocatedAmount(allocated)
                .remainingPayable(remaining)
                .advanceAllocations(advance != null ? List.of(
                        PayrollCalculationBreakdownVO.AdvanceAllocationSnapshot.builder()
                                .advanceId(advance.getTxId())
                                .allocatedAmount(allocated)
                                .status("RESERVED")
                                .build()) : List.of())
                .build());
        em.persist(p);
        em.flush();
        if (target != PayrollStatus.DRAFT) payrollService.submitPeriod(p.getPayrollId(), adminId);
        if (target == PayrollStatus.APPROVED || target == PayrollStatus.PAID) payrollService.approvePeriod(p.getPayrollId(), adminId);
        if (target == PayrollStatus.PAID) payrollService.payPeriod(p.getPayrollId(), RefundMethod.BANK_TRANSFER,
                tag + "LUONG-" + month, adminId);
        em.flush(); em.refresh(p);
    }

    private void manualExpense(boolean cancelled) {
        FinancialTransaction e = new FinancialTransaction();
        e.setTxCode(tag + (cancelled ? "CP-HUY" : "CP-THUCONG"));
        e.setTxCategory(FinancialTxCategory.OPERATING_EXPENSE);
        e.setDirection(FinancialDirection.OUT);
        e.setBranch(branch); e.setCategory(cancelled ? "Văn phòng phẩm" : "Điện nước");
        e.setAmount(new BigDecimal(cancelled ? "200000" : "500000"));
        e.setExpenseDate(LocalDate.of(2026, 9, 15));
        e.setRefundMethod(RefundMethod.CASH);
        e.setDescription(cancelled ? "DEMO: phiếu nhập nhầm, đã hủy" : "DEMO: chi phí điện nước tháng 9/2026");
        e.setStatus(cancelled ? FinancialTxStatus.CANCELLED : FinancialTxStatus.COMPLETED);
        e.setCreatedBy(admin);
        em.persist(e); em.flush();
    }

    private void backdateExpense(String foreignKey, long id, String code, LocalDate date) {
        int count = exec("UPDATE operating_expenses SET expense_code='" + code + "', expense_date='" + date
                + "', created_at=" + stamp(date, "10:00:00") + " WHERE " + foreignKey + "=" + id);
        assertEquals(1, count, "Expected one linked expense");
    }
    private void deleteAudit(String table, List<Long> ids) {
        exec("DELETE FROM system_audit_logs WHERE entity_table='" + table + "' AND entity_id IN " + in(ids));
    }
    private int exec(String sql) { return em.createNativeQuery(sql).executeUpdate(); }
    private long number(String sql) { return ((Number) em.createNativeQuery(sql).getSingleResult()).longValue(); }
    private List<Long> ids(String sql) {
        List<?> rows = em.createNativeQuery(sql).getResultList();
        return rows.stream().map(x -> ((Number) x).longValue()).collect(Collectors.toList());
    }
    // Only database-returned numeric IDs are interpolated. Empty sets never match.
    private String in(List<Long> ids) {
        return ids.isEmpty() ? "(-1)" : ids.stream().map(String::valueOf).collect(Collectors.joining(",", "(", ")"));
    }
    private String stamp(LocalDate date, String time) { return "'" + date + " " + time + "'"; }
}
