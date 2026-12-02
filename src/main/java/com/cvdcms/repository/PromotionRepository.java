package com.cvdcms.repository;

import com.cvdcms.entity.Promotion;
import com.cvdcms.entity.enums.PromotionRecordKind;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PromotionRepository extends JpaRepository<Promotion, Long> {

    Optional<Promotion> findByPromoCode(String promoCode);

    Optional<Promotion> findByPromoCodeAndRecordKind(String promoCode, PromotionRecordKind recordKind);

    boolean existsByPromoCode(String promoCode);

    boolean existsByPromoCodeAndPromotionIdNot(String promoCode, Long promotionId);

    List<Promotion> findAllByOrderByStartDateDesc();

    List<Promotion> findByRecordKindOrderByStartDateDesc(PromotionRecordKind recordKind);

    List<Promotion> findByRecordKindOrderByMinAccumulatedSpendAsc(PromotionRecordKind recordKind);

    List<Promotion> findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind recordKind);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Promotion p WHERE p.promotionId = :id")
    Optional<Promotion> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        SELECT p FROM Promotion p
        WHERE p.recordKind = com.cvdcms.entity.enums.PromotionRecordKind.PROMOTION
          AND p.isActive = true
          AND (p.startDate IS NULL OR p.startDate <= :now)
          AND (p.endDate IS NULL OR p.endDate >= :now)
        ORDER BY p.discountValue DESC, p.startDate DESC
    """)
    List<Promotion> findActivePromotionsInWindow(@Param("now") LocalDateTime now);

    default boolean existsByApplicableService_ServiceId(Long serviceId) {
        if (serviceId == null) {
            return false;
        }
        return findByRecordKindOrderByStartDateDesc(PromotionRecordKind.PROMOTION).stream()
                .anyMatch(p -> p.getConditions() != null && serviceId.equals(p.getConditions().getApplicableServiceId()));
    }

    default List<Promotion> findAvailablePromotions(Long branchId, LocalDateTime now) {
        return findActivePromotionsInWindow(now).stream()
                .filter(p -> p.getUsageLimit() == null || (p.getUsedCount() != null && p.getUsedCount() < p.getUsageLimit()))
                .filter(p -> {
                    if (branchId == null || p.getConditions() == null || p.getConditions().getBranchId() == null) {
                        return true;
                    }
                    return branchId.equals(p.getConditions().getBranchId());
                })
                .toList();
    }

    default List<Promotion> findActiveServicePromotions(LocalDateTime now) {
        return findActivePromotionsInWindow(now).stream()
                .filter(p -> p.getConditions() != null && p.getConditions().getApplicableServiceId() != null)
                .filter(p -> p.getUsageLimit() == null || (p.getUsedCount() != null && p.getUsedCount() < p.getUsageLimit()))
                .toList();
    }
}
