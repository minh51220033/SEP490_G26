package com.cvdcms.entity;

import com.cvdcms.entity.enums.LoyaltyLedgerEntryType;
import com.cvdcms.entity.enums.PointTransactionType;
import com.cvdcms.entity.enums.VoucherStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "patient_loyalty_ledger",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_loyalty_voucher_code", columnNames = "voucher_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class PatientLoyaltyLedger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ledger_id")
    private Long ledgerId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promotion_id")
    private Promotion promotion;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 30)
    private LoyaltyLedgerEntryType entryType;

    @Column(name = "voucher_code", length = 50, unique = true)
    private String voucherCode;

    @Column(name = "points_delta", nullable = false)
    private Integer pointsDelta = 0;

    @Column(name = "points_balance_after", nullable = false)
    private Integer pointsBalanceAfter = 0;

    @Column(name = "discount_value_snapshot", precision = 15, scale = 2)
    private BigDecimal discountValueSnapshot;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "reference_type", length = 40)
    private String referenceType;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "notes", length = 255)
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // --- PointTransaction compatibility @Transient accessors ---

    @Transient
    public Long getTransactionId() {
        return this.ledgerId;
    }

    @Transient
    public PointTransactionType getTransactionType() {
        if (entryType == null) {
            return PointTransactionType.ADJUST;
        }
        return switch (entryType) {
            case POINT_EARN -> PointTransactionType.EARN;
            case POINT_REDEEM -> PointTransactionType.REDEEM;
            default -> PointTransactionType.ADJUST;
        };
    }

    @Transient
    public Integer getPoints() {
        return this.pointsDelta;
    }

    @Transient
    public Integer getBalanceAfter() {
        return this.pointsBalanceAfter;
    }

    @Transient
    public String getReason() {
        return this.notes;
    }

    // --- PatientVoucher compatibility @Transient accessors ---

    @Transient
    public Long getVoucherId() {
        return this.ledgerId;
    }

    @Transient
    public VoucherStatus getStatus() {
        if (entryType == LoyaltyLedgerEntryType.VOUCHER_REDEEMED) {
            return VoucherStatus.USED;
        }
        if (entryType == LoyaltyLedgerEntryType.VOUCHER_EXPIRED) {
            return VoucherStatus.EXPIRED;
        }
        if (expiresAt != null && expiresAt.isBefore(LocalDateTime.now())) {
            return VoucherStatus.EXPIRED;
        }
        return VoucherStatus.AVAILABLE;
    }

    public void setStatus(VoucherStatus status) {
        if (status == VoucherStatus.USED) {
            this.entryType = LoyaltyLedgerEntryType.VOUCHER_REDEEMED;
        } else if (status == VoucherStatus.EXPIRED) {
            this.entryType = LoyaltyLedgerEntryType.VOUCHER_EXPIRED;
        } else {
            this.entryType = LoyaltyLedgerEntryType.VOUCHER_ISSUED;
        }
    }

    @Transient
    public String getDisplayLabel() {
        if (promotion != null) {
            return voucherCode + " - " + promotion.getPromoName() + " (" + promotion.getFormattedDiscount() + ")";
        }
        return voucherCode;
    }
}
