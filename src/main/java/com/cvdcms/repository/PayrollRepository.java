package com.cvdcms.repository;

import com.cvdcms.entity.Payroll;
import com.cvdcms.entity.enums.PayrollPeriodStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollRepository extends JpaRepository<Payroll, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payroll p JOIN FETCH p.branch JOIN FETCH p.staff WHERE p.payrollId = :payrollId")
    Optional<Payroll> findByIdForUpdate(@Param("payrollId") Long payrollId);

    @Query("SELECT p FROM Payroll p JOIN FETCH p.branch JOIN FETCH p.staff WHERE p.payrollId = :payrollId")
    Optional<Payroll> findWithDetailsById(@Param("payrollId") Long payrollId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payroll p JOIN FETCH p.branch JOIN FETCH p.staff " +
            "WHERE p.branch.branchId = :branchId AND p.periodCode = :periodCode " +
            "ORDER BY p.staff.staffId ASC, p.payrollId ASC")
    List<Payroll> lockByBranchAndPeriodCode(@Param("branchId") Long branchId,
                                            @Param("periodCode") String periodCode);

    @Query("SELECT p FROM Payroll p JOIN FETCH p.branch JOIN FETCH p.staff " +
            "WHERE p.branch.branchId = :branchId AND p.periodCode = :periodCode " +
            "ORDER BY p.staff.fullName ASC, p.payrollId ASC")
    List<Payroll> findByBranchAndPeriodCodeWithDetails(@Param("branchId") Long branchId,
                                                       @Param("periodCode") String periodCode);

    @Query("SELECT p FROM Payroll p JOIN FETCH p.branch JOIN FETCH p.staff " +
            "WHERE (:branchIds IS NULL OR p.branch.branchId IN :branchIds) " +
            "ORDER BY p.periodCode DESC, p.branch.branchId ASC, p.payrollId ASC")
    List<Payroll> findAllWithDetailsByBranches(@Param("branchIds") Collection<Long> branchIds);

    @Query("SELECT p FROM Payroll p JOIN FETCH p.branch JOIN FETCH p.staff " +
            "WHERE p.periodStatus = :periodStatus")
    List<Payroll> findByPeriodStatusWithDetails(@Param("periodStatus") PayrollPeriodStatus periodStatus);

    Optional<Payroll> findByPeriodCodeAndStaff_StaffId(String periodCode, Long staffId);

    boolean existsByBranch_BranchIdAndPeriodCode(Long branchId, String periodCode);

    boolean existsByPeriodCodeAndStaff_StaffId(String periodCode, Long staffId);

    List<Payroll> findByBranch_BranchIdAndPeriodCode(Long branchId, String periodCode);

    void deleteByBranch_BranchIdAndPeriodCode(Long branchId, String periodCode);
}
