package com.cvdcms.repository;

import com.cvdcms.entity.Branch;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/** Serializes appointment capacity mutations for one branch. */
public interface AppointmentBookingLockRepository extends JpaRepository<Branch, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000")})
    @Query("SELECT b FROM Branch b WHERE b.branchId = :branchId")
    Optional<Branch> findByIdForBooking(@Param("branchId") Long branchId);
}
