package com.cvdcms.repository;

import com.cvdcms.entity.ServiceCommission;
import com.cvdcms.entity.enums.CommissionRoleType;
import com.cvdcms.entity.enums.CommissionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface ServiceCommissionRepository extends JpaRepository<ServiceCommission, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT sc FROM ServiceCommission sc
            LEFT JOIN FETCH sc.staff
            LEFT JOIN FETCH sc.performedService
            LEFT JOIN FETCH sc.payroll
            WHERE sc.performedService.performedId = :performedId
            """)
    List<ServiceCommission> findByPerformedService_PerformedIdForUpdate(@Param("performedId") Long performedId);

    boolean existsByPerformedService_PerformedId(Long performedId);

    boolean existsByPerformedService_PerformedIdAndStaff_StaffIdAndRoleType(
            Long performedId, Long staffId, CommissionRoleType roleType);

    @Query("""
            SELECT sc FROM ServiceCommission sc
            JOIN FETCH sc.staff s
            LEFT JOIN FETCH sc.performedService ps
            WHERE sc.status = :status
              AND sc.payroll IS NULL
              AND s.staffId IN :staffIds
              AND (:start IS NULL OR sc.calculatedAt >= :start)
              AND (:end IS NULL OR sc.calculatedAt < :end)
            ORDER BY sc.calculatedAt ASC, sc.commissionId ASC
            """)
    List<ServiceCommission> findUnboundByStaffIdsAndPeriod(
            @Param("status") CommissionStatus status,
            @Param("staffIds") Collection<Long> staffIds,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}
