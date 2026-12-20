package com.cvdcms.repository;

import com.cvdcms.entity.Invoice;
import com.cvdcms.entity.enums.InvoicePaymentStatus;
import com.cvdcms.entity.enums.InvoiceStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByInvoiceCode(String invoiceCode);

    List<Invoice> findByVisit_VisitId(Long visitId);

    @Query("""
        SELECT COUNT(i) > 0 FROM Invoice i
        WHERE i.visit.visitId = :visitId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        """)
    boolean existsActiveByVisitId(@Param("visitId") Long visitId);

    default boolean existsByVisit_VisitIdAndStatusNot(Long visitId, InvoiceStatus status) {
        return existsActiveByVisitId(visitId);
    }

    @Query("""
        SELECT COUNT(i) > 0 FROM Invoice i
        WHERE i.loyaltyVoucherLedgerId = :voucherId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        """)
    boolean existsActiveByVoucherId(@Param("voucherId") Long voucherId);

    default boolean existsByVoucher_VoucherIdAndStatusNot(Long voucherId, InvoiceStatus status) {
        return existsActiveByVoucherId(voucherId);
    }

    @Query("""
        SELECT COUNT(i) > 0 FROM Invoice i
        WHERE i.loyaltyVoucherLedgerId = :voucherId
          AND i.invoiceId <> :invoiceId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        """)
    boolean existsActiveByVoucherIdAndInvoiceIdNot(@Param("voucherId") Long voucherId, @Param("invoiceId") Long invoiceId);

    default boolean existsByVoucher_VoucherIdAndInvoiceIdNotAndStatusNot(Long voucherId, Long invoiceId, InvoiceStatus status) {
        return existsActiveByVoucherIdAndInvoiceIdNot(voucherId, invoiceId);
    }

    @Query("""
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus NOT IN (com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED, com.cvdcms.entity.enums.InvoicePaymentStatus.PAID)
          AND NOT EXISTS (
              SELECT 1 FROM PatientLoyaltyLedger pt
              WHERE pt.referenceType = 'INVOICE'
                AND pt.referenceId = i.invoiceId
                AND pt.entryType = com.cvdcms.entity.enums.LoyaltyLedgerEntryType.POINT_REDEEM
          )
          AND (:excludeInvoiceId IS NULL OR i.invoiceId <> :excludeInvoiceId)
        """)
    List<Invoice> findPendingUnredeemedInvoicesByProfileId(
            @Param("profileId") Long profileId,
            @Param("excludeInvoiceId") Long excludeInvoiceId
    );

    default Integer sumPendingPointsRedeemedByProfileId(Long profileId, Long excludeInvoiceId) {
        List<Invoice> list = findPendingUnredeemedInvoicesByProfileId(profileId, excludeInvoiceId);
        if (list == null || list.isEmpty()) {
            return 0;
        }
        int sum = 0;
        for (Invoice inv : list) {
            Integer pts = inv.getPointsRedeemed();
            if (pts != null && pts > 0) {
                sum += pts;
            }
        }
        return sum;
    }

    @Query("""
        SELECT COUNT(i) FROM Invoice i
        WHERE i.promotion.promotionId = :promoId
          AND i.paymentStatus NOT IN (com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED, com.cvdcms.entity.enums.InvoicePaymentStatus.PAID)
          AND (:excludeInvoiceId IS NULL OR i.invoiceId <> :excludeInvoiceId)
        """)
    Long countPendingInvoicesByPromotionId(
            @Param("promoId") Long promoId,
            @Param("excludeInvoiceId") Long excludeInvoiceId
    );

    List<Invoice> findByPatientProfile_ProfileIdOrderByIssuedAtDesc(Long profileId);

    @Query("""
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        ORDER BY i.issuedAt DESC
        """)
    List<Invoice> findActiveByPatientProfileIdOrderByIssuedAtDesc(@Param("profileId") Long profileId);

    default List<Invoice> findByPatientProfile_ProfileIdAndStatusNotOrderByIssuedAtDesc(Long profileId, InvoiceStatus status) {
        return findActiveByPatientProfileIdOrderByIssuedAtDesc(profileId);
    }

    List<Invoice> findByPatientProfile_ProfileIdAndPaymentStatusIn(
            Long profileId,
            List<InvoicePaymentStatus> statuses
    );

    @Query("""
        SELECT i.patientProfile.profileId,
               COUNT(i),
               SUM(CASE WHEN i.totalAmount > i.paidAmount THEN 1 ELSE 0 END)
        FROM Invoice i
        WHERE i.patientProfile.profileId IN :profileIds
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        GROUP BY i.patientProfile.profileId
        """)
    List<Object[]> summarizeActiveInvoicePaymentByProfileIds(@Param("profileIds") Collection<Long> profileIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Invoice i WHERE i.invoiceId = :invoiceId")
    Optional<Invoice> findByIdForUpdate(@Param("invoiceId") Long invoiceId);

    @Query("""
        SELECT i FROM Invoice i
        LEFT JOIN FETCH i.patientProfile pp
        LEFT JOIN FETCH i.branch b
        LEFT JOIN FETCH i.cashier c
        LEFT JOIN FETCH i.visit v
        LEFT JOIN FETCH v.primaryDoctor pd
        WHERE i.invoiceId = :invoiceId
        """)
    Optional<Invoice> findWithDetailsById(@Param("invoiceId") Long invoiceId);

    @Query("""
        SELECT i FROM Invoice i
        JOIN i.patientProfile pp
        JOIN i.branch b
        WHERE (:branchId IS NULL OR b.branchId = :branchId)
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:onlyCancelled IS NULL
               OR (:onlyCancelled = TRUE AND i.paymentStatus = com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED)
               OR (:onlyCancelled = FALSE AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED))
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
          )
        """)
    Page<Invoice> findFilteredInvoicesInternal(
            @Param("branchId") Long branchId,
            @Param("paymentStatus") InvoicePaymentStatus paymentStatus,
            @Param("onlyCancelled") Boolean onlyCancelled,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    default Page<Invoice> findFilteredInvoices(
            Long branchId,
            InvoicePaymentStatus paymentStatus,
            InvoiceStatus status,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String keyword,
            Pageable pageable
    ) {
        Boolean onlyCancelled = status == null ? null : (status == InvoiceStatus.CANCELLED);
        return findFilteredInvoicesInternal(branchId, paymentStatus, onlyCancelled, startDate, endDate, keyword, pageable);
    }

    @Query("""
        SELECT COALESCE(SUM(i.totalAmount), 0),
               COALESCE(SUM(i.paidAmount), 0),
               COALESCE(SUM(CASE WHEN i.paymentStatus = com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED THEN 0 WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0)
        FROM Invoice i
        JOIN i.patientProfile pp
        JOIN i.branch b
        WHERE (:branchId IS NULL OR b.branchId = :branchId)
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND ((:onlyCancelled IS NULL AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED)
               OR (:onlyCancelled = TRUE AND i.paymentStatus = com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED)
               OR (:onlyCancelled = FALSE AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED))
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(i.invoiceCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
          )
        """)
    List<Object[]> sumFilteredInvoicesInternal(
            @Param("branchId") Long branchId,
            @Param("paymentStatus") InvoicePaymentStatus paymentStatus,
            @Param("onlyCancelled") Boolean onlyCancelled,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("keyword") String keyword
    );

    default List<Object[]> sumFilteredInvoices(
            Long branchId,
            InvoicePaymentStatus paymentStatus,
            InvoiceStatus status,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String keyword
    ) {
        Boolean onlyCancelled = status == null ? null : (status == InvoiceStatus.CANCELLED);
        return sumFilteredInvoicesInternal(branchId, paymentStatus, onlyCancelled, startDate, endDate, keyword);
    }

    @Query("""
        SELECT COALESCE(SUM(i.totalAmount), 0) FROM Invoice i
        WHERE (:branchId IS NULL OR i.branch.branchId = :branchId)
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
        """)
    BigDecimal sumTotalAmount(
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT COALESCE(SUM(i.paidAmount), 0) FROM Invoice i
        WHERE (:branchId IS NULL OR i.branch.branchId = :branchId)
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
        """)
    BigDecimal sumPaidAmount(
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0) FROM Invoice i
        WHERE (:branchId IS NULL OR i.branch.branchId = :branchId)
          AND i.paymentStatus IN (com.cvdcms.entity.enums.InvoicePaymentStatus.UNPAID, com.cvdcms.entity.enums.InvoicePaymentStatus.PARTIAL)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
        """)
    BigDecimal sumRemainingDebt(
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT COUNT(i) FROM Invoice i
        WHERE (:branchId IS NULL OR i.branch.branchId = :branchId)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
        """)
    long countInvoices(
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT DISTINCT i.patientProfile.profileId FROM Invoice i
        WHERE (:branchId IS NULL OR i.branch.branchId = :branchId)
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.totalAmount > i.paidAmount
        """)
    List<Long> findPatientProfileIdsWithDebt(@Param("branchId") Long branchId);

    @Query("""
        SELECT COALESCE(SUM(i.totalAmount), 0) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        """)
    BigDecimal sumTotalInvoicedByPatient(@Param("profileId") Long profileId);

    @Query("""
        SELECT COALESCE(SUM(i.paidAmount), 0) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        """)
    BigDecimal sumTotalPaidByPatient(@Param("profileId") Long profileId);

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus IN (com.cvdcms.entity.enums.InvoicePaymentStatus.UNPAID, com.cvdcms.entity.enums.InvoicePaymentStatus.PARTIAL)
        """)
    BigDecimal sumTotalDebtByPatient(@Param("profileId") Long profileId);

    @Query("""
        SELECT COALESCE(SUM(i.totalAmount), 0) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
        """)
    BigDecimal sumTotalInvoicedByPatientAndBranches(
            @Param("profileId") Long profileId,
            @Param("branchIds") List<Long> branchIds
    );

    @Query("""
        SELECT COALESCE(SUM(i.paidAmount), 0) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
        """)
    BigDecimal sumTotalPaidByPatientAndBranches(
            @Param("profileId") Long profileId,
            @Param("branchIds") List<Long> branchIds
    );

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus IN (com.cvdcms.entity.enums.InvoicePaymentStatus.UNPAID, com.cvdcms.entity.enums.InvoicePaymentStatus.PARTIAL)
          AND (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
        """)
    BigDecimal sumTotalDebtByPatientAndBranches(
            @Param("profileId") Long profileId,
            @Param("branchIds") List<Long> branchIds
    );

    @Query("""
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
        ORDER BY i.issuedAt DESC
        """)
    List<Invoice> findInvoicesByPatientAndBranches(
            @Param("profileId") Long profileId,
            @Param("branchIds") List<Long> branchIds
    );

    @Query("""
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus IN (com.cvdcms.entity.enums.InvoicePaymentStatus.UNPAID, com.cvdcms.entity.enums.InvoicePaymentStatus.PARTIAL)
          AND (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
        ORDER BY i.issuedAt DESC
        """)
    List<Invoice> findUnpaidInvoicesByPatientAndBranches(
            @Param("profileId") Long profileId,
            @Param("branchIds") List<Long> branchIds
    );

    @Query("""
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
        """)
    Page<Invoice> findActiveByPatientProfileId(@Param("profileId") Long profileId, Pageable pageable);

    default Page<Invoice> findByPatientProfile_ProfileIdAndStatusNot(Long profileId, InvoiceStatus status, Pageable pageable) {
        return findActiveByPatientProfileId(profileId, pageable);
    }

    @Query("""
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.branch.branchId IN :branchIds
        """)
    Page<Invoice> findActiveByPatientProfileIdAndBranches(
            @Param("profileId") Long profileId,
            @Param("branchIds") List<Long> branchIds,
            Pageable pageable
    );

    default Page<Invoice> findByPatientProfile_ProfileIdAndStatusNotAndBranch_BranchIdIn(
            Long profileId,
            InvoiceStatus status,
            List<Long> branchIds,
            Pageable pageable
    ) {
        return findActiveByPatientProfileIdAndBranches(profileId, branchIds, pageable);
    }

    @Query(value = """
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt < :endDate)
        """, countQuery = """
        SELECT COUNT(i) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt < :endDate)
        """)
    Page<Invoice> findInvoicesByPatientAndDatesInternal(
            @Param("profileId") Long profileId,
            @Param("paymentStatus") InvoicePaymentStatus paymentStatus,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    default Page<Invoice> findInvoicesByPatientAndDates(
            Long profileId,
            InvoiceStatus status,
            InvoicePaymentStatus paymentStatus,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        return findInvoicesByPatientAndDatesInternal(profileId, paymentStatus, startDate, endDate, pageable);
    }

    default Page<Invoice> findInvoicesByPatientAndDates(
            Long profileId,
            InvoiceStatus status,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        return findInvoicesByPatientAndDatesInternal(profileId, null, startDate, endDate, pageable);
    }

    @Query(value = """
        SELECT i FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.branch.branchId IN :branchIds
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt < :endDate)
        """, countQuery = """
        SELECT COUNT(i) FROM Invoice i
        WHERE i.patientProfile.profileId = :profileId
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.branch.branchId IN :branchIds
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt < :endDate)
        """)
    Page<Invoice> findInvoicesByPatientAndBranchesAndDatesInternal(
            @Param("profileId") Long profileId,
            @Param("branchIds") List<Long> branchIds,
            @Param("paymentStatus") InvoicePaymentStatus paymentStatus,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    default Page<Invoice> findInvoicesByPatientAndBranchesAndDates(
            Long profileId,
            InvoiceStatus status,
            List<Long> branchIds,
            InvoicePaymentStatus paymentStatus,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        return findInvoicesByPatientAndBranchesAndDatesInternal(profileId, branchIds, paymentStatus, startDate, endDate, pageable);
    }

    default Page<Invoice> findInvoicesByPatientAndBranchesAndDates(
            Long profileId,
            InvoiceStatus status,
            List<Long> branchIds,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        return findInvoicesByPatientAndBranchesAndDatesInternal(profileId, branchIds, null, startDate, endDate, pageable);
    }

    @Query(value = """
        SELECT new com.cvdcms.DTO.PatientDebtSummaryDTO(
            pp.profileId,
            pp.patientCode,
            pp.fullName,
            pp.phoneNumber,
            pp.depositBalance,
            COUNT(i.invoiceId),
            COALESCE(SUM(i.totalAmount), 0),
            COALESCE(SUM(i.paidAmount), 0),
            COALESCE(SUM(CASE WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0),
            MAX(i.issuedAt)
        )
        FROM Invoice i
        JOIN i.patientProfile pp
        WHERE i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.totalAmount > i.paidAmount
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:branchId IS NULL OR i.branch.branchId = :branchId)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
          )
        GROUP BY pp.profileId, pp.patientCode, pp.fullName, pp.phoneNumber, pp.depositBalance
        ORDER BY MAX(i.issuedAt) DESC
        """, countQuery = """
        SELECT COUNT(DISTINCT pp.profileId)
        FROM Invoice i
        JOIN i.patientProfile pp
        WHERE i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.totalAmount > i.paidAmount
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:branchId IS NULL OR i.branch.branchId = :branchId)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
          )
        """)
    Page<com.cvdcms.DTO.PatientDebtSummaryDTO> findPatientDebtsByBranch(
            @Param("branchId") Long branchId,
            @Param("paymentStatus") InvoicePaymentStatus paymentStatus,
            @Param("keyword") String keyword,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    @Query(value = """
        SELECT new com.cvdcms.DTO.PatientDebtSummaryDTO(
            pp.profileId,
            pp.patientCode,
            pp.fullName,
            pp.phoneNumber,
            pp.depositBalance,
            COUNT(i.invoiceId),
            COALESCE(SUM(i.totalAmount), 0),
            COALESCE(SUM(i.paidAmount), 0),
            COALESCE(SUM(CASE WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0),
            MAX(i.issuedAt)
        )
        FROM Invoice i
        JOIN i.patientProfile pp
        WHERE i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.totalAmount > i.paidAmount
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (i.branch.branchId IN :branchIds)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
          )
        GROUP BY pp.profileId, pp.patientCode, pp.fullName, pp.phoneNumber, pp.depositBalance
        ORDER BY MAX(i.issuedAt) DESC
        """, countQuery = """
        SELECT COUNT(DISTINCT pp.profileId)
        FROM Invoice i
        JOIN i.patientProfile pp
        WHERE i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.totalAmount > i.paidAmount
          AND (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (i.branch.branchId IN :branchIds)
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt <= :endDate)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
          )
        """)
    Page<com.cvdcms.DTO.PatientDebtSummaryDTO> findPatientDebtsByBranches(
            @Param("branchIds") List<Long> branchIds,
            @Param("paymentStatus") InvoicePaymentStatus paymentStatus,
            @Param("keyword") String keyword,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    @Query("""
        SELECT i.issuedAt, i.totalAmount
        FROM Invoice i
        WHERE (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt < :endDate)
        ORDER BY i.issuedAt ASC
        """)
    List<Object[]> findInvoiceAmountsForPeriod(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT i FROM Invoice i
        JOIN FETCH i.patientProfile pp
        JOIN FETCH i.branch b
        LEFT JOIN FETCH i.cashier c
        WHERE (:branchIds IS NULL OR b.branchId IN :branchIds)
          AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND (:startDate IS NULL OR i.issuedAt >= :startDate)
          AND (:endDate IS NULL OR i.issuedAt < :endDate)
        ORDER BY i.issuedAt DESC
        """)
    List<Invoice> findAllInvoicesForReport(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    default List<Object[]> sumInvoiceBreakdownByBranches(
            Collection<Long> branchIds,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {
        List<Invoice> invoices = findAllInvoicesForReport(branchIds, startDate, endDate);
        BigDecimal svc = BigDecimal.ZERO;
        BigDecimal med = BigDecimal.ZERO;
        BigDecimal surch = BigDecimal.ZERO;
        BigDecimal disc = BigDecimal.ZERO;
        BigDecimal promo = BigDecimal.ZERO;
        BigDecimal pt = BigDecimal.ZERO;
        BigDecimal tot = BigDecimal.ZERO;
        BigDecimal debt = BigDecimal.ZERO;
        BigDecimal vat = BigDecimal.ZERO;
        if (invoices != null) {
            for (Invoice inv : invoices) {
                svc = svc.add(inv.getTotalServiceAmount());
                med = med.add(inv.getTotalMedicineAmount());
                surch = surch.add(inv.getSurchargeAmount());
                disc = disc.add(inv.getDiscountAmount());
                promo = promo.add(inv.getPromotionDiscount());
                pt = pt.add(inv.getPointDiscount());
                tot = tot.add(inv.getTotalAmount() != null ? inv.getTotalAmount() : BigDecimal.ZERO);
                debt = debt.add(inv.getRemainingDebt());
                vat = vat.add(inv.getTotalVatAmount());
            }
        }
        return List.<Object[]>of(new Object[]{svc, med, surch, disc, promo, pt, tot, debt, vat});
    }

    @Query("""
        SELECT new com.cvdcms.DTO.PatientDebtSummaryDTO(
            pp.profileId,
            pp.patientCode,
            pp.fullName,
            pp.phoneNumber,
            pp.depositBalance,
            COUNT(i.invoiceId),
            COALESCE(SUM(i.totalAmount), 0),
            COALESCE(SUM(i.paidAmount), 0),
            COALESCE(SUM(CASE WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0),
            MAX(i.issuedAt)
        )
        FROM Invoice i
        JOIN i.patientProfile pp
        WHERE i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.totalAmount > i.paidAmount
          AND (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
        GROUP BY pp.profileId, pp.patientCode, pp.fullName, pp.phoneNumber, pp.depositBalance
        ORDER BY COALESCE(SUM(CASE WHEN i.totalAmount > i.paidAmount THEN (i.totalAmount - i.paidAmount) ELSE 0 END), 0) DESC
        """)
    List<com.cvdcms.DTO.PatientDebtSummaryDTO> findAllPatientDebtsByBranches(
            @Param("branchIds") Collection<Long> branchIds
    );

    @Query("""
        SELECT DISTINCT i.patientProfile.profileId FROM Invoice i
        WHERE i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          AND i.totalAmount > i.paidAmount
          AND (:branchIds IS NULL OR i.branch.branchId IN :branchIds)
        """)
    List<Long> findPatientProfileIdsWithDebtInBranches(@Param("branchIds") Collection<Long> branchIds);
}
