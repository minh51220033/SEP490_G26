package com.cvdcms.entity;

import com.cvdcms.entity.enums.PromotionRecordKind;
import com.cvdcms.entity.enums.PromotionType;
import com.cvdcms.entity.vo.PromotionConditionsVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "promotions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_promotions_code", columnNames = "promo_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Promotion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "promotion_id")
    private Long promotionId;

    @Column(name = "promo_code", nullable = false, length = 40, unique = true)
    private String promoCode;

    @Column(name = "promo_name", nullable = false, length = 150)
    private String promoName;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_kind", nullable = false, length = 20)
    private PromotionRecordKind recordKind = PromotionRecordKind.PROMOTION;

    @Column(name = "discount_type", nullable = false, length = 20)
    private String discountType = "PERCENT";

    @Column(name = "discount_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountValue = BigDecimal.ZERO;

    @Column(name = "min_accumulated_spend", nullable = false, precision = 15, scale = 2)
    private BigDecimal minAccumulatedSpend = BigDecimal.ZERO;

    @Column(name = "point_earn_multiplier", nullable = false, precision = 5, scale = 2)
    private BigDecimal pointEarnMultiplier = BigDecimal.ONE;

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Column(name = "used_count", nullable = false)
    private Integer usedCount = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "conditions_json", columnDefinition = "json")
    private PromotionConditionsVO conditions;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private Branch branchCache;

    @Transient
    private Promotion applicableTierCache;

    @Transient
    private Service applicableServiceCache;

    @Transient
    public PromotionConditionsVO getConditionsSafe() {
        if (this.conditions == null) {
            this.conditions = new PromotionConditionsVO();
        }
        return this.conditions;
    }

    @Transient
    public PromotionType getPromoType() {
        if ("FIXED".equalsIgnoreCase(discountType) || "FIXED_AMOUNT".equalsIgnoreCase(discountType)) {
            return PromotionType.FIXED_AMOUNT;
        }
        return PromotionType.PERCENTAGE;
    }

    public void setPromoType(PromotionType promoType) {
        if (promoType == PromotionType.FIXED_AMOUNT) {
            this.discountType = "FIXED";
        } else {
            this.discountType = "PERCENT";
        }
    }

    @Transient
    public String getDescription() {
        return conditions != null ? conditions.getDescription() : null;
    }

    public void setDescription(String description) {
        getConditionsSafe().setDescription(description);
    }

    @Transient
    public BigDecimal getMaxDiscountAmount() {
        return conditions != null ? conditions.getMaxDiscountAmount() : null;
    }

    public void setMaxDiscountAmount(BigDecimal maxDiscountAmount) {
        getConditionsSafe().setMaxDiscountAmount(maxDiscountAmount);
    }

    @Transient
    public BigDecimal getMinBillAmount() {
        return conditions != null && conditions.getMinBillAmount() != null
                ? conditions.getMinBillAmount()
                : BigDecimal.ZERO;
    }

    public void setMinBillAmount(BigDecimal minBillAmount) {
        getConditionsSafe().setMinBillAmount(minBillAmount != null ? minBillAmount : BigDecimal.ZERO);
    }

    @Transient
    public Integer getUsageLimit() {
        return conditions != null ? conditions.getUsageLimit() : null;
    }

    public void setUsageLimit(Integer usageLimit) {
        getConditionsSafe().setUsageLimit(usageLimit);
    }

    @Transient
    public Branch getBranch() {
        if (branchCache != null) {
            return branchCache;
        }
        if (conditions != null && conditions.getBranchId() != null) {
            Branch b = new Branch();
            b.setBranchId(conditions.getBranchId());
            b.setBranchName(conditions.getBranchName());
            return b;
        }
        return null;
    }

    public void setBranch(Branch branch) {
        this.branchCache = branch;
        if (branch != null) {
            getConditionsSafe().setBranchId(branch.getBranchId());
            getConditionsSafe().setBranchName(branch.getBranchName());
        } else if (this.conditions != null) {
            this.conditions.setBranchId(null);
            this.conditions.setBranchName(null);
        }
    }

    @Transient
    public Promotion getApplicableTier() {
        if (applicableTierCache != null) {
            return applicableTierCache;
        }
        if (conditions != null && conditions.getApplicableTierId() != null) {
            Promotion t = new Promotion();
            t.setPromotionId(conditions.getApplicableTierId());
            t.setPromoCode(conditions.getApplicableTierCode());
            t.setPromoName(conditions.getApplicableTierName());
            t.setRecordKind(PromotionRecordKind.MEMBERSHIP_TIER);
            t.setMinAccumulatedSpend(conditions.getApplicableTierMinSpent() != null
                    ? conditions.getApplicableTierMinSpent()
                    : BigDecimal.ZERO);
            t.setIsActive(true);
            return t;
        }
        return null;
    }

    public void setApplicableTier(Promotion applicableTier) {
        this.applicableTierCache = applicableTier;
        if (applicableTier != null) {
            getConditionsSafe().setApplicableTierId(applicableTier.getPromotionId());
            getConditionsSafe().setApplicableTierCode(applicableTier.getPromoCode());
            getConditionsSafe().setApplicableTierName(applicableTier.getPromoName());
            getConditionsSafe().setApplicableTierMinSpent(applicableTier.getMinAccumulatedSpend());
        } else if (this.conditions != null) {
            this.conditions.setApplicableTierId(null);
            this.conditions.setApplicableTierCode(null);
            this.conditions.setApplicableTierName(null);
            this.conditions.setApplicableTierMinSpent(null);
        }
    }

    public void setApplicableTierPromotion(Promotion tierPromo) {
        this.applicableTierCache = null;
        if (tierPromo != null) {
            getConditionsSafe().setApplicableTierId(tierPromo.getPromotionId());
            getConditionsSafe().setApplicableTierCode(tierPromo.getPromoCode());
            getConditionsSafe().setApplicableTierName(tierPromo.getPromoName());
            getConditionsSafe().setApplicableTierMinSpent(tierPromo.getMinAccumulatedSpend());
        } else if (this.conditions != null) {
            this.conditions.setApplicableTierId(null);
            this.conditions.setApplicableTierCode(null);
            this.conditions.setApplicableTierName(null);
            this.conditions.setApplicableTierMinSpent(null);
        }
    }

    @Transient
    public Service getApplicableService() {
        if (applicableServiceCache != null) {
            return applicableServiceCache;
        }
        if (conditions != null && conditions.getApplicableServiceId() != null) {
            Service s = new Service();
            s.setServiceId(conditions.getApplicableServiceId());
            s.setServiceName(conditions.getApplicableServiceName());
            return s;
        }
        return null;
    }

    public void setApplicableService(Service applicableService) {
        this.applicableServiceCache = applicableService;
        if (applicableService != null) {
            getConditionsSafe().setApplicableServiceId(applicableService.getServiceId());
            getConditionsSafe().setApplicableServiceName(applicableService.getServiceName());
        } else if (this.conditions != null) {
            this.conditions.setApplicableServiceId(null);
            this.conditions.setApplicableServiceName(null);
        }
    }

    // --- MembershipTier compatibility @Transient accessors ---

    @Transient
    public Long getTierId() {
        return this.promotionId;
    }

    public void setTierId(Long tierId) {
        this.promotionId = tierId;
    }

    @Transient
    public String getTierCode() {
        return this.promoCode;
    }

    public void setTierCode(String tierCode) {
        this.promoCode = tierCode;
    }

    @Transient
    public String getTierName() {
        return this.promoName;
    }

    public void setTierName(String tierName) {
        this.promoName = tierName;
    }

    @Transient
    public BigDecimal getMinTotalSpent() {
        return this.minAccumulatedSpend != null ? this.minAccumulatedSpend : BigDecimal.ZERO;
    }

    public void setMinTotalSpent(BigDecimal minTotalSpent) {
        this.minAccumulatedSpend = minTotalSpent != null ? minTotalSpent : BigDecimal.ZERO;
    }

    @Transient
    public BigDecimal getDiscountPercent() {
        return this.discountValue != null ? this.discountValue : BigDecimal.ZERO;
    }

    public void setDiscountPercent(BigDecimal discountPercent) {
        this.discountValue = discountPercent != null ? discountPercent : BigDecimal.ZERO;
    }

    @Transient
    public BigDecimal getSpendPerPoint() {
        return conditions != null && conditions.getSpendPerPoint() != null
                ? conditions.getSpendPerPoint()
                : new BigDecimal("10000.00");
    }

    public void setSpendPerPoint(BigDecimal spendPerPoint) {
        getConditionsSafe().setSpendPerPoint(spendPerPoint);
    }

    @Transient
    public BigDecimal getPointValue() {
        return conditions != null && conditions.getPointValue() != null
                ? conditions.getPointValue()
                : new BigDecimal("10.00");
    }

    public void setPointValue(BigDecimal pointValue) {
        getConditionsSafe().setPointValue(pointValue);
    }

    @Transient
    public Integer getDisplayOrder() {
        return conditions != null && conditions.getDisplayOrder() != null
                ? conditions.getDisplayOrder()
                : 0;
    }

    public void setDisplayOrder(Integer displayOrder) {
        getConditionsSafe().setDisplayOrder(displayOrder != null ? displayOrder : 0);
    }

    @Transient
    public String getFormattedDiscount() {
        if (discountValue == null) {
            return "0";
        }
        if (getPromoType() == PromotionType.PERCENTAGE) {
            return discountValue.stripTrailingZeros().toPlainString() + "%";
        } else {
            java.text.NumberFormat nf = java.text.NumberFormat.getInstance(new java.util.Locale("vi", "VN"));
            return nf.format(discountValue) + " đ";
        }
    }

    @Transient
    public String getDisplayLabel() {
        return promoName + " (" + getFormattedDiscount() + ")";
    }
}
