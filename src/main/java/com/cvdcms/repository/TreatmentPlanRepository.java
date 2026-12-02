package com.cvdcms.repository;

import com.cvdcms.entity.TreatmentPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TreatmentPlanRepository extends JpaRepository<TreatmentPlan, Long> {

    @Query("SELECT DISTINCT p FROM TreatmentPlan p " +
           "LEFT JOIN FETCH p.items it " +
           "LEFT JOIN FETCH it.service srv " +
           "LEFT JOIN FETCH p.doctor d " +
           "LEFT JOIN FETCH p.visit v " +
           "LEFT JOIN FETCH p.patientProfile pat " +
           "LEFT JOIN FETCH p.branch br " +
           "WHERE p.patientProfile.profileId = :profileId " +
           "ORDER BY p.createdAt DESC")
    List<TreatmentPlan> findByProfileIdWithDetails(@Param("profileId") Long profileId);

    @Query("SELECT DISTINCT p FROM TreatmentPlan p " +
           "LEFT JOIN FETCH p.items it " +
           "LEFT JOIN FETCH it.service srv " +
           "LEFT JOIN FETCH p.doctor d " +
           "LEFT JOIN FETCH p.visit v " +
           "LEFT JOIN FETCH p.patientProfile pat " +
           "LEFT JOIN FETCH p.branch br " +
           "WHERE p.planId = :planId")
    Optional<TreatmentPlan> findByIdWithDetails(@Param("planId") Long planId);

    @Query("SELECT DISTINCT p FROM TreatmentPlan p " +
           "LEFT JOIN FETCH p.patientProfile pat " +
           "LEFT JOIN FETCH p.branch br " +
           "LEFT JOIN FETCH p.doctor d " +
           "ORDER BY p.planId DESC")
    List<TreatmentPlan> findAllWithPatientAndBranch();

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM TreatmentPlan p WHERE p.planId = :planId")
    Optional<TreatmentPlan> findByIdForUpdate(@Param("planId") Long planId);
}
