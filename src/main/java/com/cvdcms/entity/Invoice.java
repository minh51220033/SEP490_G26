package com.cvdcms.entity;

import com.cvdcms.entity.enums.InvoicePaymentStatus;
import com.cvdcms.entity.enums.InvoiceStatus;
import com.cvdcms.entity.enums.InvoiceType;
import com.cvdcms.entity.vo.InvoicePricingBreakdownVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "invoices",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_invoices_code", columnNames = "invoice_code")
        },
        indexes = {
                @Index(name = "idx_invoices_branch_status_issued", columnList = "branch_id, payment_status, issued_at"),
                @Index(name = "idx_invoices_patient", columnList = "patient_id"),
                @Index(name = "idx_invoices_visit", columnList = "visit_id"),
                @Index(name = "idx_invoices_plan", columnList = "plan_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "invoice_code", nullable = false, length = 40, unique = true)
    private String invoiceCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "invoice_type", nullable = false, length = 20)
    private InvoiceType invoiceType = InvoiceType.SERVICE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id")
    private Visit visit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id")
    private TreatmentPlan treatmentPlan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cashier_id")
    private StaffProfile cashier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promotion_id")
    private Promotion promotion;

    @Column(name = "loyalty_voucher_ledger_id")
    private Long loyaltyVoucherLedgerId;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "paid_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private InvoicePaymentStatus paymentStatus = InvoicePaymentStatus.UNPAID;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pricing_breakdown_json", columnDefinition = "json")
    private InvoicePricingBreakdownVO pricingBreakdown;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "issued_at", nullable = false, updatable = false)
    private LocalDateTime issuedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceItem> items = new ArrayList<>();

    // Transient references for compatibility with in-memory workflows and templates
    @Transient
    private PatientLoyaltyLedger voucherTransient;

    @Transient
    private VisitPrescriptionVO.PrescriptionEntryVO prescriptionTransient;

    @Transient
    private StaffProfile adjustedByTransient;

    @Transient
    private BigDecimal remainingDebtOverride;

    @PrePersist
    public void prePersist() {
        if (this.invoiceCode == null || this.invoiceCode.isEmpty()) {
            this.invoiceCode = "HD" + System.currentTimeMillis();
        }
        if (this.paymentStatus == null) {
            this.paymentStatus = InvoicePaymentStatus.UNPAID;
        }
        if (this.pricingBreakdown != null && this.pricingBreakdown.getInvoiceStatus() == null) {
            this.pricingBreakdown.setInvoiceStatus(
                    this.paymentStatus == InvoicePaymentStatus.CANCELLED
                            ? InvoiceStatus.CANCELLED.name()
                            : InvoiceStatus.CONFIRMED.name()
            );
        }
    }

    @Transient
    public InvoicePricingBreakdownVO getPricingBreakdownSafe() {
        if (this.pricingBreakdown == null) {
            this.pricingBreakdown = new InvoicePricingBreakdownVO();
        }
        return this.pricingBreakdown;
    }

    // ==================== Derived & JSON-backed compatibility getters/setters ====================

    @Transient
    public BigDecimal getRemainingDebt() {
        if (this.paymentStatus == InvoicePaymentStatus.CANCELLED) {
            return BigDecimal.ZERO;
        }
        if (this.totalAmount != null || this.paidAmount != null) {
            BigDecimal tot = this.totalAmount != null ? this.totalAmount : BigDecimal.ZERO;
            BigDecimal paid = this.paidAmount != null ? this.paidAmount : BigDecimal.ZERO;
            BigDecimal diff = tot.subtract(paid);
            return diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
        }
        return remainingDebtOverride != null ? remainingDebtOverride : BigDecimal.ZERO;
    }

    public void setRemainingDebt(BigDecimal remainingDebt) {
        this.remainingDebtOverride = remainingDebt;
    }

    @Transient
    public InvoiceStatus getStatus() {
        if (this.paymentStatus == InvoicePaymentStatus.CANCELLED) {
            return InvoiceStatus.CANCELLED;
        }
        if (this.pricingBreakdown != null && this.pricingBreakdown.getInvoiceStatus() != null) {
            try {
                return InvoiceStatus.valueOf(this.pricingBreakdown.getInvoiceStatus());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return InvoiceStatus.CONFIRMED;
    }

    public void setStatus(InvoiceStatus status) {
        InvoiceStatus safe = status != null ? status : InvoiceStatus.CONFIRMED;
        getPricingBreakdownSafe().setInvoiceStatus(safe.name());
        if (safe == InvoiceStatus.CANCELLED) {
            this.paymentStatus = InvoicePaymentStatus.CANCELLED;
        }
    }

    @Transient
    public PatientLoyaltyLedger getVoucher() {
        return voucherTransient;
    }

    public void setVoucher(PatientLoyaltyLedger voucher) {
        this.voucherTransient = voucher;
        this.loyaltyVoucherLedgerId = voucher != null ? voucher.getLedgerId() : null;
    }

    @Transient
    public VisitPrescriptionVO.PrescriptionEntryVO getPrescription() {
        return prescriptionTransient;
    }

    public void setPrescription(VisitPrescriptionVO.PrescriptionEntryVO prescription) {
        this.prescriptionTransient = prescription;
        if (prescription != null) {
            getPricingBreakdownSafe().setPrescriptionId(prescription.getPrescriptionId());
            getPricingBreakdownSafe().setPrescriptionCode(prescription.getPrescriptionCode());
        } else if (this.pricingBreakdown != null) {
            this.pricingBreakdown.setPrescriptionId(null);
            this.pricingBreakdown.setPrescriptionCode(null);
        }
    }

    @Transient
    public Long getPrescriptionId() {
        if (prescriptionTransient != null && prescriptionTransient.getPrescriptionId() != null) {
            return prescriptionTransient.getPrescriptionId();
        }
        return pricingBreakdown != null ? pricingBreakdown.getPrescriptionId() : null;
    }

    @Transient
    public BigDecimal getTotalServiceAmount() {
        return pricingBreakdown != null && pricingBreakdown.getTotalServiceAmount() != null
                ? pricingBreakdown.getTotalServiceAmount() : BigDecimal.ZERO;
    }

    public void setTotalServiceAmount(BigDecimal v) {
        getPricingBreakdownSafe().setTotalServiceAmount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getTotalMedicineAmount() {
        return pricingBreakdown != null && pricingBreakdown.getTotalMedicineAmount() != null
                ? pricingBreakdown.getTotalMedicineAmount() : BigDecimal.ZERO;
    }

    public void setTotalMedicineAmount(BigDecimal v) {
        getPricingBreakdownSafe().setTotalMedicineAmount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getSurchargeAmount() {
        return pricingBreakdown != null && pricingBreakdown.getSurchargeAmount() != null
                ? pricingBreakdown.getSurchargeAmount() : BigDecimal.ZERO;
    }

    public void setSurchargeAmount(BigDecimal v) {
        getPricingBreakdownSafe().setSurchargeAmount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public String getSurchargeDescription() {
        return pricingBreakdown != null ? pricingBreakdown.getSurchargeDescription() : null;
    }

    public void setSurchargeDescription(String v) {
        getPricingBreakdownSafe().setSurchargeDescription(v);
    }

    @Transient
    public BigDecimal getSurchargePaidAmount() {
        return pricingBreakdown != null && pricingBreakdown.getSurchargePaidAmount() != null
                ? pricingBreakdown.getSurchargePaidAmount() : BigDecimal.ZERO;
    }

    public void setSurchargePaidAmount(BigDecimal v) {
        getPricingBreakdownSafe().setSurchargePaidAmount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getSurchargeRemainingDebt() {
        if (pricingBreakdown != null && pricingBreakdown.getSurchargeRemainingDebt() != null) {
            return pricingBreakdown.getSurchargeRemainingDebt();
        }
        return getSurchargeAmount().subtract(getSurchargePaidAmount()).max(BigDecimal.ZERO);
    }

    public void setSurchargeRemainingDebt(BigDecimal v) {
        getPricingBreakdownSafe().setSurchargeRemainingDebt(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getDiscountAmount() {
        BigDecimal raw = pricingBreakdown != null && pricingBreakdown.getDiscountAmount() != null
                ? pricingBreakdown.getDiscountAmount() : BigDecimal.ZERO;
        if (raw.signum() > 0 && this.invoiceId != null && this.totalAmount != null) {
            BigDecimal promo = getPromotionDiscount();
            BigDecimal pt = getPointDiscount();
            if (promo.signum() > 0 || pt.signum() > 0) {
                BigDecimal gross = getTotalServiceAmount()
                        .add(getTotalMedicineAmount())
                        .add(getSurchargeAmount())
                        .add(getTotalVatAmount());
                BigDecimal impliedDiscount = gross.subtract(this.totalAmount);
                if (gross.signum() > 0 && impliedDiscount.signum() >= 0
                        && raw.add(promo).add(pt).compareTo(impliedDiscount) > 0) {
                    if (promo.signum() > 0 && raw.compareTo(promo) >= 0
                            && raw.add(pt).compareTo(impliedDiscount) == 0) {
                        return raw.subtract(promo);
                    }
                    BigDecimal promoAndPt = promo.add(pt);
                    if (raw.compareTo(promoAndPt) >= 0
                            && raw.compareTo(impliedDiscount) == 0) {
                        return raw.subtract(promoAndPt);
                    }
                }
            }
        }
        return raw;
    }

    public void setDiscountAmount(BigDecimal v) {
        getPricingBreakdownSafe().setDiscountAmount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getPromotionDiscount() {
        return pricingBreakdown != null && pricingBreakdown.getPromotionDiscount() != null
                ? pricingBreakdown.getPromotionDiscount() : BigDecimal.ZERO;
    }

    public void setPromotionDiscount(BigDecimal v) {
        getPricingBreakdownSafe().setPromotionDiscount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getPointDiscount() {
        return pricingBreakdown != null && pricingBreakdown.getPointDiscount() != null
                ? pricingBreakdown.getPointDiscount() : BigDecimal.ZERO;
    }

    public void setPointDiscount(BigDecimal v) {
        getPricingBreakdownSafe().setPointDiscount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public Integer getPointsRedeemed() {
        return pricingBreakdown != null && pricingBreakdown.getPointsRedeemed() != null
                ? pricingBreakdown.getPointsRedeemed() : 0;
    }

    public void setPointsRedeemed(Integer v) {
        getPricingBreakdownSafe().setPointsRedeemed(v != null ? v : 0);
    }

    @Transient
    public BigDecimal getTotalVatAmount() {
        return pricingBreakdown != null && pricingBreakdown.getTotalVatAmount() != null
                ? pricingBreakdown.getTotalVatAmount() : BigDecimal.ZERO;
    }

    public void setTotalVatAmount(BigDecimal v) {
        getPricingBreakdownSafe().setTotalVatAmount(v != null ? v : BigDecimal.ZERO);
    }

    @Transient
    public StaffProfile getAdjustedBy() {
        if (adjustedByTransient != null) {
            return adjustedByTransient;
        }
        if (pricingBreakdown != null && (pricingBreakdown.getAdjustedByStaffId() != null || pricingBreakdown.getAdjustedByStaffName() != null)) {
            StaffProfile s = new StaffProfile();
            s.setStaffId(pricingBreakdown.getAdjustedByStaffId());
            s.setFullName(pricingBreakdown.getAdjustedByStaffName());
            return s;
        }
        return null;
    }

    public void setAdjustedBy(StaffProfile staff) {
        this.adjustedByTransient = staff;
        getPricingBreakdownSafe().setAdjustedByStaffId(staff != null ? staff.getStaffId() : null);
        getPricingBreakdownSafe().setAdjustedByStaffName(staff != null ? staff.getFullName() : null);
    }

    @Transient
    public String getAdjustmentReason() {
        return pricingBreakdown != null ? pricingBreakdown.getAdjustmentReason() : null;
    }

    public void setAdjustmentReason(String reason) {
        getPricingBreakdownSafe().setAdjustmentReason(reason);
    }

    @Transient
    public String getSignatureHash() {
        return pricingBreakdown != null ? pricingBreakdown.getSignatureHash() : null;
    }

    public void setSignatureHash(String hash) {
        getPricingBreakdownSafe().setSignatureHash(hash);
    }

    @Transient
    public String getSignatureUrl() {
        return pricingBreakdown != null ? pricingBreakdown.getSignatureUrl() : null;
    }

    public void setSignatureUrl(String url) {
        getPricingBreakdownSafe().setSignatureUrl(url);
    }

    @Transient
    public BigDecimal getTotalDiscount() {
        return getDiscountAmount().add(getPromotionDiscount()).add(getPointDiscount());
    }
}
