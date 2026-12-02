package com.cvdcms.repository;

import com.cvdcms.entity.LaboOrder;
import com.cvdcms.entity.enums.LaboOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LaboOrderRepository extends JpaRepository<LaboOrder, Long> {

    Optional<LaboOrder> findByLaboCodeIgnoreCase(String laboCode);

    @Query("SELECT lo FROM LaboOrder lo WHERE lo.visit.visitId = :visitId ORDER BY lo.createdAt DESC, lo.laboId DESC")
    List<LaboOrder> findByVisit_VisitIdOrderBySentDateDesc(@Param("visitId") Long visitId);

    @Query("SELECT lo FROM LaboOrder lo WHERE lo.visit.patientProfile.profileId = :profileId ORDER BY lo.createdAt DESC, lo.laboId DESC")
    List<LaboOrder> findByPatientProfile_ProfileIdOrderBySentDateDesc(@Param("profileId") Long profileId);

    @Query("SELECT lo FROM LaboOrder lo WHERE lo.status = :status ORDER BY lo.createdAt DESC, lo.laboId DESC")
    List<LaboOrder> findByStatusOrderBySentDateDesc(@Param("status") LaboOrderStatus status);

    @Query("SELECT lo FROM LaboOrder lo WHERE lo.supplier.supplierId = :supplierId ORDER BY lo.createdAt DESC, lo.laboId DESC")
    List<LaboOrder> findBySupplier_SupplierIdOrderBySentDateDesc(@Param("supplierId") Long supplierId);

    @Query("""
        SELECT lo FROM LaboOrder lo
        LEFT JOIN lo.visit v
        LEFT JOIN v.patientProfile p
        LEFT JOIN lo.supplier s
        WHERE (:visitId IS NULL OR v.visitId = :visitId)
          AND (:profileId IS NULL OR p.profileId = :profileId)
          AND (:status IS NULL OR lo.status = :status)
          AND (:supplierId IS NULL OR s.supplierId = :supplierId)
          AND (:keyword IS NULL OR :keyword = ''
               OR LOWER(lo.laboCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(lo.toothPositions) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(p.phoneNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(s.supplierName) LIKE LOWER(CONCAT('%', :keyword, '%')))
        ORDER BY lo.createdAt DESC, lo.laboId DESC
    """)
    List<LaboOrder> searchLaboOrders(
            @Param("keyword") String keyword,
            @Param("status") LaboOrderStatus status,
            @Param("supplierId") Long supplierId,
            @Param("visitId") Long visitId,
            @Param("profileId") Long profileId
    );

    long countByStatus(LaboOrderStatus status);
}
