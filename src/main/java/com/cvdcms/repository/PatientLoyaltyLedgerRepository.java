package com.cvdcms.repository;

import com.cvdcms.entity.PatientLoyaltyLedger;
import com.cvdcms.entity.enums.LoyaltyLedgerEntryType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PatientLoyaltyLedgerRepository extends JpaRepository<PatientLoyaltyLedger, Long> {

    List<PatientLoyaltyLedger> findByPatientProfile_ProfileIdOrderByCreatedAtDesc(Long profileId);

    List<PatientLoyaltyLedger> findByPatientProfile_ProfileIdAndEntryTypeInOrderByCreatedAtDesc(
            Long profileId,
            Collection<LoyaltyLedgerEntryType> entryTypes
    );

    Optional<PatientLoyaltyLedger> findByVoucherCode(String voucherCode);

    boolean existsByVoucherCode(String voucherCode);

    boolean existsByReferenceTypeAndReferenceId(String referenceType, Long referenceId);

    List<PatientLoyaltyLedger> findByReferenceTypeAndReferenceId(String referenceType, Long referenceId);

    boolean existsByReferenceTypeAndReferenceIdAndEntryType(
            String referenceType,
            Long referenceId,
            LoyaltyLedgerEntryType entryType
    );

    boolean existsByNotesContaining(String keyword);

    long countByPromotion_PromotionId(Long promotionId);

    long countByPromotion_PromotionIdAndPatientProfile_ProfileId(Long promotionId, Long profileId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM PatientLoyaltyLedger l WHERE l.ledgerId = :id")
    Optional<PatientLoyaltyLedger> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        SELECT l FROM PatientLoyaltyLedger l
        JOIN FETCH l.patientProfile pp
        WHERE l.promotion.promotionId = :promotionId
          AND l.entryType IN (
              com.cvdcms.entity.enums.LoyaltyLedgerEntryType.VOUCHER_ISSUED,
              com.cvdcms.entity.enums.LoyaltyLedgerEntryType.VOUCHER_REDEEMED,
              com.cvdcms.entity.enums.LoyaltyLedgerEntryType.VOUCHER_EXPIRED
          )
        ORDER BY l.expiresAt DESC, l.createdAt DESC
    """)
    List<PatientLoyaltyLedger> findVouchersByPromotionId(@Param("promotionId") Long promotionId);

    @Query("""
        SELECT l FROM PatientLoyaltyLedger l
        JOIN FETCH l.promotion p
        WHERE l.patientProfile.profileId = :profileId
          AND l.entryType = com.cvdcms.entity.enums.LoyaltyLedgerEntryType.VOUCHER_ISSUED
          AND (l.expiresAt IS NULL OR l.expiresAt >= :now)
          AND NOT EXISTS (
              SELECT 1 FROM Invoice i
              WHERE i.loyaltyVoucherLedgerId = l.ledgerId
                AND i.paymentStatus <> com.cvdcms.entity.enums.InvoicePaymentStatus.CANCELLED
          )
        ORDER BY l.expiresAt ASC
    """)
    List<PatientLoyaltyLedger> findAvailableVouchersForPatient(
            @Param("profileId") Long profileId,
            @Param("now") LocalDateTime now
    );
}
