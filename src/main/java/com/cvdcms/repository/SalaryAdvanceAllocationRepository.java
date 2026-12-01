package com.cvdcms.repository;

import com.cvdcms.entity.SalaryAdvanceAllocation;
import com.cvdcms.entity.enums.AdvanceAllocationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface SalaryAdvanceAllocationRepository extends JpaRepository<SalaryAdvanceAllocation, Long> {

    List<SalaryAdvanceAllocation> findByPayroll_PayrollId(Long payrollId);

    List<SalaryAdvanceAllocation> findByPayroll_PayrollIdAndStatus(Long payrollId, AdvanceAllocationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM SalaryAdvanceAllocation a WHERE a.payroll.payrollId = :payrollId AND a.status = :status ORDER BY a.allocationId ASC")
    List<SalaryAdvanceAllocation> findByPayroll_PayrollIdAndStatusForUpdate(
            @Param("payrollId") Long payrollId,
            @Param("status") AdvanceAllocationStatus status
    );

    List<SalaryAdvanceAllocation> findByAdvance_AdvanceIdAndStatus(Long advanceId, AdvanceAllocationStatus status);

    @Query("""
        SELECT COALESCE(SUM(a.allocatedAmount), 0) FROM SalaryAdvanceAllocation a
        WHERE a.advance.advanceId = :advanceId
          AND a.status = :status
          AND (:excludePayrollId IS NULL OR a.payroll.payrollId != :excludePayrollId)
    """)
    BigDecimal sumAllocatedByAdvanceAndStatusExcludingPayroll(
            @Param("advanceId") Long advanceId,
            @Param("status") AdvanceAllocationStatus status,
            @Param("excludePayrollId") Long excludePayrollId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM SalaryAdvanceAllocation a WHERE a.payroll.branch.branchId = :branchId AND a.payroll.periodCode = :periodCode")
    void deleteByBranchIdAndPeriodCode(@Param("branchId") Long branchId, @Param("periodCode") String periodCode);
}
