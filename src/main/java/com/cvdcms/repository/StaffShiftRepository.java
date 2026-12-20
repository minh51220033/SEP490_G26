package com.cvdcms.repository;

import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.enums.ShiftCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface StaffShiftRepository extends JpaRepository<StaffShift, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StaffShift s WHERE s.shiftId = :shiftId")
    Optional<StaffShift> lockById(@Param("shiftId") Long shiftId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StaffShift s WHERE s.staff.staffId = :staffId AND s.shiftDate = :shiftDate ORDER BY s.shiftId ASC")
    List<StaffShift> lockByStaffAndDateOrderByIdAsc(@Param("staffId") Long staffId,
                                                    @Param("shiftDate") LocalDate shiftDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StaffShift s WHERE s.staff.staffId = :staffId AND s.shiftDate = :shiftDate AND s.status = :status ORDER BY s.shiftId ASC")
    List<StaffShift> lockByStaffAndDateAndStatusOrderByIdAsc(@Param("staffId") Long staffId,
                                                             @Param("shiftDate") LocalDate shiftDate,
                                                             @Param("status") String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StaffShift s WHERE s.staff.staffId = :staffId " +
            "AND s.shiftDate BETWEEN :from AND :to AND s.status = :status ORDER BY s.shiftId ASC")
    List<StaffShift> lockByStaffAndDateRangeAndStatusOrderByIdAsc(@Param("staffId") Long staffId,
                                                                  @Param("from") LocalDate from,
                                                                  @Param("to") LocalDate to,
                                                                  @Param("status") String status);

    @Query("SELECT s FROM StaffShift s JOIN FETCH s.staff JOIN FETCH s.branch LEFT JOIN FETCH s.workShift " +
            "WHERE s.branch.branchId = :branchId AND s.shiftDate BETWEEN :from AND :to " +
            "ORDER BY s.shiftDate ASC, s.startTime ASC, s.shiftId ASC")
    List<StaffShift> findByBranchAndDateRangeWithDetails(@Param("branchId") Long branchId,
                                                         @Param("from") LocalDate from,
                                                         @Param("to") LocalDate to);

    @Query("SELECT s FROM StaffShift s JOIN FETCH s.staff JOIN FETCH s.branch " +
            "WHERE s.shiftDate BETWEEN :from AND :to " +
            "ORDER BY s.shiftDate DESC, s.startTime ASC, s.shiftId ASC")
    List<StaffShift> findAllByDateRangeWithDetails(@Param("from") LocalDate from,
                                                   @Param("to") LocalDate to);

    @Query("SELECT s FROM StaffShift s JOIN FETCH s.staff JOIN FETCH s.branch " +
            "WHERE s.staff.staffId = :staffId AND s.shiftDate BETWEEN :from AND :to " +
            "ORDER BY s.shiftDate ASC, s.startTime ASC, s.shiftId ASC")
    List<StaffShift> findByStaffAndDateRangeWithDetails(@Param("staffId") Long staffId,
                                                        @Param("from") LocalDate from,
                                                        @Param("to") LocalDate to);

    @Query("SELECT s FROM StaffShift s JOIN FETCH s.staff JOIN FETCH s.branch " +
            "WHERE s.staff.staffId = :staffId AND s.shiftDate = :shiftDate AND s.status <> :excludedStatus " +
            "ORDER BY s.startTime ASC, s.shiftId ASC")
    List<StaffShift> findByStaffAndDateAndStatusNot(@Param("staffId") Long staffId,
                                                    @Param("shiftDate") LocalDate shiftDate,
                                                    @Param("excludedStatus") String excludedStatus);

    @Query("SELECT s FROM StaffShift s JOIN FETCH s.staff JOIN FETCH s.branch " +
            "WHERE s.staff.staffId = :staffId AND s.shiftDate = :shiftDate AND s.status = :status " +
            "ORDER BY s.startTime ASC, s.shiftId ASC")
    List<StaffShift> findByStaffAndDateAndStatus(@Param("staffId") Long staffId,
                                                 @Param("shiftDate") LocalDate shiftDate,
                                                 @Param("status") String status);

    @Query("SELECT s FROM StaffShift s JOIN FETCH s.staff JOIN FETCH s.branch " +
            "WHERE s.branch.branchId = :branchId AND s.shiftDate = :shiftDate AND s.status = :status " +
            "ORDER BY s.startTime ASC, s.shiftId ASC")
    List<StaffShift> findByBranchAndDateAndStatus(@Param("branchId") Long branchId,
                                                  @Param("shiftDate") LocalDate shiftDate,
                                                  @Param("status") String status);

    @Query("SELECT s FROM StaffShift s JOIN FETCH s.staff JOIN FETCH s.branch " +
            "WHERE s.branch.branchId = :branchId AND s.shiftDate = :shiftDate " +
            "AND s.shiftCode = :shiftCode AND s.roomResourceId = :roomResourceId AND s.status = :status " +
            "ORDER BY s.shiftId ASC")
    List<StaffShift> findByBranchAndDateAndShiftCodeAndRoomAndStatus(@Param("branchId") Long branchId,
                                                                     @Param("shiftDate") LocalDate shiftDate,
                                                                     @Param("shiftCode") ShiftCode shiftCode,
                                                                     @Param("roomResourceId") Long roomResourceId,
                                                                     @Param("status") String status);

    @Query("SELECT s FROM StaffShift s WHERE s.branch.branchId = :branchId " +
            "AND s.shiftCode = :shiftCode AND s.shiftDate >= :fromDate AND s.status = :status")
    List<StaffShift> findUpcomingByBranchAndShiftCode(@Param("branchId") Long branchId,
                                                      @Param("shiftCode") ShiftCode shiftCode,
                                                      @Param("fromDate") LocalDate fromDate,
                                                      @Param("status") String status);

    List<StaffShift> findByStaff_StaffIdAndShiftDateBetween(Long staffId, LocalDate from, LocalDate to);

    List<StaffShift> findByStaff_StaffIdAndShiftCodeAndShiftDateBetween(Long staffId,
                                                                        ShiftCode shiftCode,
                                                                        LocalDate from,
                                                                        LocalDate to);

    List<StaffShift> findByBranch_BranchIdAndShiftDateBetweenAndRoomResourceIdIsNotNullAndStatusIn(
            Long branchId,
            LocalDate from,
            LocalDate to,
            Collection<String> statuses);

    boolean existsByBranch_BranchIdAndStaff_StaffIdAndRoomResourceIdAndStatus(
            Long branchId, Long staffId, Long roomResourceId, String status);
}
