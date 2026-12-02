package com.cvdcms.repository;

import com.cvdcms.entity.PerformedService;
import com.cvdcms.entity.enums.PerformedServiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformedServiceRepository extends JpaRepository<PerformedService, Long> {

    @Query("SELECT ps FROM PerformedService ps " +
           "JOIN FETCH ps.service s " +
           "LEFT JOIN FETCH s.category " +
           "JOIN FETCH ps.doctor d " +
           "LEFT JOIN FETCH ps.assistant a " +
           "LEFT JOIN FETCH ps.planItem pi " +
           "LEFT JOIN FETCH pi.plan p " +
           "WHERE ps.visit.visitId = :visitId AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED " +
           "ORDER BY ps.completedAt DESC, ps.performedId DESC")
    List<PerformedService> findByVisitIdWithDetails(@Param("visitId") Long visitId);

    @Query("SELECT ps FROM PerformedService ps " +
           "JOIN FETCH ps.service s " +
           "LEFT JOIN FETCH s.category " +
           "JOIN FETCH ps.doctor d " +
           "LEFT JOIN FETCH ps.visit v " +
           "LEFT JOIN FETCH v.patientProfile pat " +
           "LEFT JOIN FETCH v.branch br " +
           "LEFT JOIN FETCH ps.planItem pi " +
           "WHERE ps.visit.visitId = :visitId " +
           "ORDER BY ps.performedId DESC")
    List<PerformedService> findAllByVisitIdWithDetails(@Param("visitId") Long visitId);

    @Query("SELECT ps FROM PerformedService ps " +
           "JOIN FETCH ps.service s " +
           "LEFT JOIN FETCH s.category " +
           "JOIN FETCH ps.doctor d " +
           "LEFT JOIN FETCH ps.visit v " +
           "LEFT JOIN FETCH v.patientProfile pat " +
           "LEFT JOIN FETCH v.branch br " +
           "LEFT JOIN FETCH ps.planItem pi " +
           "WHERE ps.visit.patientProfile.profileId = :profileId " +
           "ORDER BY ps.performedId DESC")
    List<PerformedService> findAllByProfileIdWithDetails(@Param("profileId") Long profileId);

    @Query("SELECT ps FROM PerformedService ps " +
           "JOIN FETCH ps.service s " +
           "LEFT JOIN FETCH s.category " +
           "JOIN FETCH ps.doctor d " +
           "LEFT JOIN FETCH ps.visit v " +
           "LEFT JOIN FETCH v.patientProfile pat " +
           "LEFT JOIN FETCH v.branch br " +
           "LEFT JOIN FETCH ps.planItem pi " +
           "WHERE ps.performedId = :id")
    Optional<PerformedService> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT ps FROM PerformedService ps " +
           "WHERE ps.visit.visitId = :visitId AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED " +
           "ORDER BY ps.completedAt DESC, ps.performedId DESC")
    List<PerformedService> findByVisit_VisitIdOrderByCompletedAtDesc(@Param("visitId") Long visitId);

    @Query("SELECT ps FROM PerformedService ps " +
           "WHERE ps.visit.patientProfile.profileId = :profileId AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED " +
           "ORDER BY ps.completedAt DESC, ps.performedId DESC")
    List<PerformedService> findByPatientProfile_ProfileIdOrderByCompletedAtDesc(@Param("profileId") Long profileId);

    @Query("SELECT ps FROM PerformedService ps " +
           "JOIN FETCH ps.service s " +
           "LEFT JOIN FETCH s.category " +
           "JOIN FETCH ps.doctor d " +
           "LEFT JOIN FETCH ps.visit v " +
           "LEFT JOIN FETCH ps.planItem pi " +
           "WHERE ps.visit.patientProfile.profileId = :profileId AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED " +
           "ORDER BY ps.completedAt DESC, ps.performedId DESC")
    List<PerformedService> findByProfileIdWithDetails(@Param("profileId") Long profileId);

    List<PerformedService> findByVisit_VisitIdAndStatus(Long visitId, PerformedServiceStatus status);

    @Query("SELECT CASE WHEN COUNT(ps) > 0 THEN true ELSE false END FROM PerformedService ps " +
           "WHERE ps.planItem.planItemId = :planItemId AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED AND ps.status <> :status")
    boolean existsByPlanItem_PlanItemIdAndStatusNot(@Param("planItemId") Long planItemId, @Param("status") PerformedServiceStatus status);

    @Query("SELECT ps FROM PerformedService ps " +
           "WHERE ps.planItem.planItemId = :planItemId AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED AND ps.status <> :status")
    List<PerformedService> findByPlanItem_PlanItemIdAndStatusNot(@Param("planItemId") Long planItemId, @Param("status") PerformedServiceStatus status);

    @Query("SELECT ps FROM PerformedService ps " +
           "WHERE ps.planItem.planItemId = :planItemId AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED")
    List<PerformedService> findByPlanItem_PlanItemId(@Param("planItemId") Long planItemId);

    @Query("SELECT ps FROM PerformedService ps " +
           "JOIN FETCH ps.visit v " +
           "LEFT JOIN FETCH v.patientProfile " +
           "LEFT JOIN FETCH v.branch " +
           "LEFT JOIN FETCH ps.service " +
           "WHERE ps.planItem.planItemId = :planItemId")
    List<PerformedService> findAllRecordsByPlanItemId(@Param("planItemId") Long planItemId);

    @Query("SELECT ps FROM PerformedService ps " +
           "WHERE ps.visit.visitId = :visitId AND ps.service.serviceId = :serviceId " +
           "AND ps.status = com.cvdcms.entity.enums.PerformedServiceStatus.COMPLETED AND ps.status <> :status")
    List<PerformedService> findByVisit_VisitIdAndService_ServiceIdAndStatusNot(
            @Param("visitId") Long visitId, @Param("serviceId") Long serviceId, @Param("status") PerformedServiceStatus status);

    @Query("SELECT ps FROM PerformedService ps " +
           "JOIN FETCH ps.visit v " +
           "JOIN FETCH v.patientProfile p " +
           "JOIN FETCH v.branch b " +
           "LEFT JOIN FETCH ps.service s " +
           "LEFT JOIN FETCH ps.doctor d " +
           "ORDER BY ps.performedId DESC")
    List<PerformedService> findAllWithVisitDetails();

    Optional<PerformedService> findByNanopixStudyUidIgnoreCase(String nanopixStudyUid);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ps FROM PerformedService ps WHERE ps.performedId = :id")
    Optional<PerformedService> findByIdForUpdate(@Param("id") Long id);
}
