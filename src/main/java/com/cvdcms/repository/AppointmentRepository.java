package com.cvdcms.repository;

import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.enums.AppointmentStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repository truy vấn lịch hẹn (appointments) phục vụ liên kết và tổng hợp công việc CSKH (FT44).
 * Sử dụng INNER JOIN FETCH cho patientProfile & branch và kiểm tra tính toàn vẹn khoá ngoại
 * để tránh lỗi EntityNotFoundException khi dữ liệu test có khoá ngoại mồ côi.
 */
@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000")})
    @Query("SELECT a FROM Appointment a WHERE a.appointmentId = :id")
    Optional<Appointment> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000")})
    @Query("SELECT a FROM Appointment a WHERE a.appointmentId IN :appointmentIds ORDER BY a.appointmentId ASC")
    List<Appointment> findByIdInForUpdateOrderByAppointmentIdAsc(@Param("appointmentIds") Collection<Long> appointmentIds);

    @Query("""
        SELECT new com.cvdcms.repository.AppointmentLockSnapshot(
            a.appointmentId, p.profileId, b.branchId, d.staffId,
            a.appointmentDate, a.expectedTime, a.schedulingSnapshot, a.status)
        FROM Appointment a
        LEFT JOIN a.patientProfile p
        LEFT JOIN a.branch b
        LEFT JOIN a.doctor d
        WHERE a.appointmentId = :id
    """)
    Optional<AppointmentLockSnapshot> findLockSnapshotById(@Param("id") Long id);

    @Query("SELECT a FROM Appointment a LEFT JOIN FETCH a.service srv WHERE a.appointmentId = :id")
    Optional<Appointment> findByIdWithService(@Param("id") Long id);

    List<Appointment> findByPatientProfile_ProfileIdOrderByAppointmentDateDesc(Long profileId);

    List<Appointment> findByDoctor_StaffIdAndAppointmentDate(Long doctorId, LocalDate appointmentDate);

    List<Appointment> findByBranch_BranchIdAndAppointmentDate(Long branchId, LocalDate appointmentDate);

    List<Appointment> findByAppointmentDate(LocalDate appointmentDate);

    List<Appointment> findByAppointmentDateBetween(LocalDate startDate, LocalDate endDate);

    long countByAppointmentDate(LocalDate appointmentDate);

    long countByAppointmentDateBetween(LocalDate startDate, LocalDate endDate);

    @Query("""
        SELECT COUNT(a) FROM Appointment a
        WHERE (:branchIds IS NULL OR a.branch.branchId IN :branchIds)
          AND a.appointmentDate = :date
          AND (a.status IS NULL OR a.status <> com.cvdcms.entity.enums.AppointmentStatus.CANCELLED)
    """)
    long countActiveAppointmentsByBranchesAndDate(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("date") LocalDate date
    );

    long countByAppointmentDateBeforeAndStatusIn(LocalDate date, List<AppointmentStatus> statuses);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.branch.branchId = :branchId AND a.appointmentDate >= :startDate AND a.status IN :statuses")
    long countPendingAppointmentsByBranch(
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDate startDate,
            @Param("statuses") List<AppointmentStatus> statuses
    );
    /**
     * Lấy danh sách lịch hẹn hợp lệ theo chi nhánh kèm thông tin bệnh nhân, bác sĩ và dịch vụ.
     */
    @Query("""
        SELECT a
        FROM Appointment a
        JOIN FETCH a.patientProfile p
        JOIN FETCH a.branch b
        LEFT JOIN FETCH a.doctor d
        LEFT JOIN FETCH a.service srv
        WHERE (:branchId IS NULL OR b.branchId = :branchId)
          AND (a.doctor IS NULL OR d.staffId IS NOT NULL)
          AND (a.service IS NULL OR srv.serviceId IS NOT NULL)
        ORDER BY a.appointmentDate DESC, a.appointmentId DESC
        """)
    List<Appointment> findByBranchWithDetails(@Param("branchId") Long branchId);

    /**
     * Lấy danh sách lịch hẹn hợp lệ của một bệnh nhân cụ thể.
     */
    @Query("""
        SELECT a
        FROM Appointment a
        JOIN FETCH a.patientProfile p
        JOIN FETCH a.branch b
        LEFT JOIN FETCH a.doctor d
        LEFT JOIN FETCH a.service srv
        WHERE p.profileId = :profileId
          AND (a.doctor IS NULL OR d.staffId IS NOT NULL)
          AND (a.service IS NULL OR srv.serviceId IS NOT NULL)
        ORDER BY a.appointmentDate DESC, a.appointmentId DESC
        """)
    List<Appointment> findByProfileIdWithDetails(@Param("profileId") Long profileId);
    Optional<Appointment> findByAppointmentCode(String appointmentCode);

    @Query("""
        SELECT a.source, COUNT(a)
        FROM Appointment a
        WHERE (:branchIds IS NULL OR a.branch.branchId IN :branchIds)
          AND (:startDate IS NULL OR a.appointmentDate >= :startDate)
          AND (:endDate IS NULL OR a.appointmentDate <= :endDate)
          AND (a.status IS NULL OR a.status <> com.cvdcms.entity.enums.AppointmentStatus.CANCELLED)
        GROUP BY a.source
    """)
    List<Object[]> countAppointmentsBySourceAndBranches(
            @Param("branchIds") java.util.Collection<Long> branchIds,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("SELECT a FROM Appointment a " +
           "LEFT JOIN FETCH a.patientProfile p " +
           "LEFT JOIN FETCH a.doctor d " +
           "LEFT JOIN FETCH a.service s " +
           "LEFT JOIN FETCH a.branch b " +
           "WHERE (:startDate IS NULL OR a.appointmentDate >= :startDate) " +
           "AND (:endDate IS NULL OR a.appointmentDate <= :endDate) " +
           "AND (:doctorId IS NULL OR a.doctor.staffId = :doctorId) " +
           "AND (:status IS NULL OR a.status = :status) " +
           "AND (:keyword IS NULL OR LOWER(p.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR LOWER(p.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR p.phoneNumber LIKE CONCAT('%', :keyword, '%') " +
           "     OR LOWER(a.appointmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY a.appointmentDate ASC, a.expectedTime ASC")
    List<Appointment> filterAppointments(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("doctorId") Long doctorId,
            @Param("status") AppointmentStatus status,
            @Param("keyword") String keyword
    );

    // FT42: Tìm các lịch hẹn của bác sĩ trong khoảng ngày nghỉ có trạng thái hoạt động (PENDING, CONFIRMED)
    @Query("""
        SELECT a
        FROM Appointment a
        JOIN FETCH a.patientProfile p
        LEFT JOIN FETCH p.ownerUser u
        JOIN FETCH a.branch b
        LEFT JOIN FETCH a.doctor d
        LEFT JOIN FETCH a.service srv
        WHERE d.staffId = :doctorId
          AND a.appointmentDate BETWEEN :startDate AND :endDate
          AND a.status IN :statuses
        ORDER BY a.appointmentDate ASC, a.expectedTime ASC
    """)
    List<Appointment> findAffectedAppointments(
            @Param("doctorId") Long doctorId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("statuses") List<AppointmentStatus> statuses
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.branch b
        LEFT JOIN FETCH a.doctor d
        LEFT JOIN FETCH a.service srv
        LEFT JOIN FETCH a.assignedRoom ar
        WHERE d.staffId IN :doctorIds
          AND a.appointmentDate = :appointmentDate
          AND a.status IN :statuses
        ORDER BY a.expectedTime ASC, a.appointmentId ASC
    """)
    List<Appointment> findActiveByDoctorIdsAndDateWithDetails(
            @Param("doctorIds") Collection<Long> doctorIds,
            @Param("appointmentDate") LocalDate appointmentDate,
            @Param("statuses") Collection<AppointmentStatus> statuses);

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.branch b
        LEFT JOIN FETCH a.doctor d
        LEFT JOIN FETCH a.service srv
        LEFT JOIN FETCH a.assignedRoom ar
        LEFT JOIN FETCH a.assignedChair ac
        WHERE b.branchId = :branchId
          AND a.appointmentDate = :appointmentDate
          AND a.status IN :statuses
        ORDER BY a.expectedTime ASC, a.appointmentId ASC
    """)
    List<Appointment> findActiveByBranchIdAndDateWithDetails(
            @Param("branchId") Long branchId,
            @Param("appointmentDate") LocalDate appointmentDate,
            @Param("statuses") Collection<AppointmentStatus> statuses);
}
