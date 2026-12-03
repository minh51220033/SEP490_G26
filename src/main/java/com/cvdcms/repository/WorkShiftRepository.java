package com.cvdcms.repository;

import com.cvdcms.entity.WorkShift;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkShiftRepository extends JpaRepository<WorkShift, Long> {

    @Query("""
            SELECT ws FROM WorkShift ws
            JOIN FETCH ws.branch b
            WHERE b.branchId = :branchId
            ORDER BY ws.startTime ASC, ws.workShiftId ASC
            """)
    List<WorkShift> findByBranchIdWithBranchOrderByStartTimeAsc(@Param("branchId") Long branchId);

    @Query("""
            SELECT ws FROM WorkShift ws
            JOIN FETCH ws.branch
            WHERE ws.workShiftId = :id
            """)
    Optional<WorkShift> findByIdWithBranch(@Param("id") Long id);

    Optional<WorkShift> findByBranch_BranchIdAndShiftCodeIgnoreCase(Long branchId, String shiftCode);

    boolean existsByBranch_BranchIdAndShiftCodeIgnoreCase(Long branchId, String shiftCode);

    boolean existsByBranch_BranchIdAndShiftCodeIgnoreCaseAndWorkShiftIdNot(Long branchId, String shiftCode, Long excludeId);

    boolean existsByBranch_BranchIdAndShiftNameIgnoreCase(Long branchId, String shiftName);

    boolean existsByBranch_BranchIdAndShiftNameIgnoreCaseAndWorkShiftIdNot(Long branchId, String shiftName, Long excludeId);
}
