package com.cvdcms.repository;

import com.cvdcms.entity.CrmTask;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.CrmTaskType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CrmTaskRepository extends JpaRepository<CrmTask, Long> {

    List<CrmTaskType> CUSTOMER_CARE_TYPES = List.of(
            CrmTaskType.POST_VISIT_CARE,
            CrmTaskType.RECALL_REMINDER,
            CrmTaskType.COMPLAINT
    );

    boolean existsByTaskCode(String taskCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM CrmTask t WHERE t.taskId = :id")
    Optional<CrmTask> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM CrmTask t WHERE t.taskId = :id AND t.taskType = :taskType")
    Optional<CrmTask> lockByIdAndTaskType(@Param("id") Long id, @Param("taskType") CrmTaskType taskType);

    @Query("""
        SELECT t
        FROM CrmTask t
        LEFT JOIN FETCH t.patientProfile p
        LEFT JOIN FETCH t.branch b
        LEFT JOIN FETCH t.assignedStaff s
        LEFT JOIN FETCH t.appointment a
        LEFT JOIN FETCH a.patientProfile ap
        LEFT JOIN FETCH a.service srv
        WHERE t.taskId = :taskId
        """)
    Optional<CrmTask> findByIdWithDetails(@Param("taskId") Long taskId);

    @Query("""
        SELECT t
        FROM CrmTask t
        LEFT JOIN FETCH t.patientProfile p
        LEFT JOIN FETCH t.branch b
        LEFT JOIN FETCH t.assignedStaff s
        LEFT JOIN FETCH t.appointment a
        LEFT JOIN FETCH a.patientProfile ap
        LEFT JOIN FETCH a.service srv
        WHERE t.taskId = :taskId
          AND t.taskType = :taskType
        """)
    Optional<CrmTask> findByIdAndTaskTypeWithDetails(
            @Param("taskId") Long taskId,
            @Param("taskType") CrmTaskType taskType
    );

    @Query("""
        SELECT t
        FROM CrmTask t
        JOIN FETCH t.patientProfile p
        JOIN FETCH t.branch b
        LEFT JOIN FETCH t.assignedStaff s
        LEFT JOIN FETCH t.appointment a
        LEFT JOIN FETCH a.patientProfile ap
        LEFT JOIN FETCH a.service srv
        WHERE t.taskType IN :taskTypes
          AND (:branchId IS NULL OR b.branchId = :branchId)
        ORDER BY t.dueAt DESC, t.taskId DESC
        """)
    List<CrmTask> findAllByBranchAndTypesWithDetails(
            @Param("branchId") Long branchId,
            @Param("taskTypes") Collection<CrmTaskType> taskTypes
    );

    @Query("""
        SELECT t
        FROM CrmTask t
        JOIN FETCH t.patientProfile p
        JOIN FETCH t.branch b
        LEFT JOIN FETCH t.assignedStaff s
        LEFT JOIN FETCH t.appointment a
        LEFT JOIN FETCH a.patientProfile ap
        LEFT JOIN FETCH a.service srv
        WHERE t.taskType IN :taskTypes
          AND p.profileId = :profileId
        ORDER BY t.dueAt DESC, t.taskId DESC
        """)
    List<CrmTask> findByPatientProfileIdAndTypesWithDetails(
            @Param("profileId") Long profileId,
            @Param("taskTypes") Collection<CrmTaskType> taskTypes
    );

    @Query("""
        SELECT t
        FROM CrmTask t
        WHERE t.patientProfile.profileId = :profileId
          AND t.taskType IN :taskTypes
        """)
    List<CrmTask> findByPatientProfileIdAndTaskTypes(
            @Param("profileId") Long profileId,
            @Param("taskTypes") Collection<CrmTaskType> taskTypes
    );

    @Query("""
        SELECT t
        FROM CrmTask t
        LEFT JOIN FETCH t.branch b
        LEFT JOIN FETCH t.appointment a
        LEFT JOIN FETCH t.assignedStaff s
        LEFT JOIN FETCH t.patientProfile p
        WHERE t.taskType = :taskType
          AND (:filterByBranches = false OR b.branchId IN :branchIds)
        ORDER BY t.createdAt DESC, t.taskId DESC
        """)
    List<CrmTask> findByTaskTypeAndBranchesWithDetails(
            @Param("taskType") CrmTaskType taskType,
            @Param("filterByBranches") boolean filterByBranches,
            @Param("branchIds") Collection<Long> branchIds
    );

    List<CrmTask> findByTaskType(CrmTaskType taskType);

    List<CrmTask> findByTaskTypeIn(Collection<CrmTaskType> taskTypes);

    List<CrmTask> findByTaskTypeInAndStatusIn(Collection<CrmTaskType> taskTypes, Collection<String> statuses);

    List<CrmTask> findByTaskTypeAndStatusIn(CrmTaskType taskType, Collection<String> statuses);

    List<CrmTask> findByAppointment_AppointmentId(Long appointmentId);

    List<CrmTask> findByAppointment_AppointmentIdAndTaskTypeIn(
            Long appointmentId,
            Collection<CrmTaskType> taskTypes
    );

    Optional<CrmTask> findFirstByAppointment_AppointmentIdAndTaskTypeIn(
            Long appointmentId,
            Collection<CrmTaskType> taskTypes
    );

    Optional<CrmTask> findFirstByPatientProfile_ProfileIdAndTaskTypeAndCompletedAtIsNullOrderByTaskIdDesc(
            Long profileId,
            CrmTaskType taskType
    );

    List<CrmTask> findByTaskTypeInAndDueAtBetweenAndStatus(
            Collection<CrmTaskType> taskTypes,
            LocalDateTime start,
            LocalDateTime end,
            String status
    );

    long countByBranch_BranchIdAndTaskTypeIn(Long branchId, Collection<CrmTaskType> taskTypes);

    long countByBranch_BranchIdAndTaskTypeInAndStatus(Long branchId, Collection<CrmTaskType> taskTypes, String status);

    @Query("""
        SELECT COUNT(t)
        FROM CrmTask t
        WHERE t.taskType IN :taskTypes
          AND (:branchId IS NULL OR t.branch.branchId = :branchId)
          AND t.status IN :activeStatuses
          AND t.dueAt <= :endOfDay
        """)
    long countDueOrOverdueTasks(
            @Param("branchId") Long branchId,
            @Param("taskTypes") Collection<CrmTaskType> taskTypes,
            @Param("activeStatuses") Collection<String> activeStatuses,
            @Param("endOfDay") LocalDateTime endOfDay
    );

    @Query("""
        SELECT v
        FROM Visit v
        JOIN FETCH v.patientProfile p
        JOIN FETCH v.branch b
        LEFT JOIN FETCH v.primaryDoctor d
        WHERE (:branchId IS NULL OR b.branchId = :branchId)
          AND v.status = com.cvdcms.entity.enums.VisitStatus.COMPLETED
          AND (v.primaryDoctor IS NULL OR d.staffId IS NOT NULL)
        ORDER BY v.checkInAt DESC
        """)
    List<Visit> findCompletedVisitsByBranchForCare(@Param("branchId") Long branchId);

    @Query("""
        SELECT v
        FROM Visit v
        JOIN FETCH v.patientProfile p
        JOIN FETCH v.branch b
        LEFT JOIN FETCH v.primaryDoctor d
        WHERE (:branchId IS NULL OR b.branchId = :branchId)
          AND (v.primaryDoctor IS NULL OR d.staffId IS NOT NULL)
        ORDER BY v.checkInAt DESC
        """)
    List<Visit> findValidVisitsByBranchForLookup(@Param("branchId") Long branchId);

    @Query(value = """
        SELECT DISTINCT UPPER(u.primary_role)
        FROM users u
        WHERE u.user_id = :userId
          AND (u.status IS NULL OR UPPER(u.status) = 'ACTIVE')
        """, nativeQuery = true)
    List<String> findActiveRoleNamesByUserId(@Param("userId") Long userId);

    @Query(value = """
        SELECT DISTINCT b.branch_id
        FROM branches b
        WHERE b.is_active = 1
          AND (
              EXISTS (
                  SELECT 1
                  FROM users u
                  WHERE u.user_id = :userId
                    AND u.primary_branch_id = b.branch_id
              )
              OR EXISTS (
                  SELECT 1
                  FROM staff_profiles sp
                  WHERE sp.user_id = :userId
                    AND UPPER(sp.status) = 'ACTIVE'
                    AND sp.primary_branch_id = b.branch_id
              )
          )
        ORDER BY b.branch_id ASC
        """, nativeQuery = true)
    List<Long> findExplicitBranchIdsByUserId(@Param("userId") Long userId);

    @Query(value = """
        SELECT DISTINCT branch_id FROM (
            SELECT branch_id FROM crm_tasks WHERE assigned_staff_id = :staffId
            UNION
            SELECT branch_id FROM visits WHERE primary_doctor_id = :staffId
            UNION
            SELECT branch_id FROM appointments WHERE doctor_id = :staffId
        ) AS staff_branches
        WHERE branch_id IS NOT NULL
        ORDER BY branch_id ASC
        """, nativeQuery = true)
    List<Long> findInferredBranchIdsByStaffId(@Param("staffId") Long staffId);

    @Query(value = """
        SELECT DISTINCT sp.staff_id
        FROM staff_profiles sp
        LEFT JOIN users u ON u.user_id = sp.user_id
        WHERE UPPER(sp.status) = 'ACTIVE'
          AND (
              sp.primary_branch_id = :branchId
              OR u.primary_branch_id = :branchId
              OR (
                  u.primary_branch_id IS NULL
                  AND sp.primary_branch_id IS NULL
                  AND (
                      EXISTS (SELECT 1 FROM crm_tasks ct WHERE ct.assigned_staff_id = sp.staff_id AND ct.branch_id = :branchId)
                      OR EXISTS (SELECT 1 FROM visits v WHERE v.primary_doctor_id = sp.staff_id AND v.branch_id = :branchId)
                      OR EXISTS (SELECT 1 FROM appointments a WHERE a.doctor_id = sp.staff_id AND a.branch_id = :branchId)
                  )
              )
          )
        """, nativeQuery = true)
    List<Long> findActiveStaffIdsByBranch(@Param("branchId") Long branchId);

    @Query(value = """
        SELECT DISTINCT u.user_id
        FROM users u
        LEFT JOIN staff_profiles sp ON sp.user_id = u.user_id
        WHERE UPPER(u.status) = 'ACTIVE'
          AND UPPER(u.primary_role) IN ('LE_TAN', 'RECEPTIONIST')
          AND (
              u.primary_branch_id = :branchId
              OR (sp.staff_id IS NOT NULL AND UPPER(sp.status) = 'ACTIVE' AND sp.primary_branch_id = :branchId)
          )
        """, nativeQuery = true)
    List<Long> findActiveReceptionistUserIdsByBranch(@Param("branchId") Long branchId);
}
