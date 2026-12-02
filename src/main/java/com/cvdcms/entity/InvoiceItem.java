package com.cvdcms.entity;

import com.cvdcms.entity.enums.InvoiceItemPaymentStatus;
import com.cvdcms.entity.enums.InvoiceItemType;
import com.cvdcms.entity.vo.InvoicePricingBreakdownVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(
        name = "invoice_items",
        indexes = {
                @Index(name = "idx_inv_items_invoice", columnList = "invoice_id, line_order"),
                @Index(name = "idx_inv_items_performed", columnList = "performed_id"),
                @Index(name = "idx_inv_items_service", columnList = "service_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class InvoiceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invoice_item_id")
    private Long invoiceItemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 20)
    private InvoiceItemType itemType = InvoiceItemType.SERVICE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performed_id")
    private PerformedService performedService;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_item_id")
    private InventoryItem inventoryItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private InventoryBatch batch;

    @Column(name = "item_name", nullable = false, length = 200)
    private String itemName;

    @Column(name = "line_order", nullable = false)
    private Integer lineOrder = 1;

    @Column(name = "quantity", nullable = false, precision = 8, scale = 2)
    private BigDecimal quantity = BigDecimal.ONE;

    @Column(name = "unit", length = 30)
    private String unit;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "payable_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal payableAmount = BigDecimal.ZERO;

    @Column(name = "paid_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private InvoiceItemPaymentStatus paymentStatus = InvoiceItemPaymentStatus.UNPAID;

    // Transient compatibility fields (extra metadata backed by invoice.pricingBreakdown.itemExtras)
    @Transient
    private VisitPrescriptionVO.PrescriptionItemVO prescriptionItem;

    @Transient
    private String usageInstruction;

    @Transient
    private BigDecimal finalAmountTransient;

    @Transient
    private BigDecimal vatRate = BigDecimal.ZERO;

    @Transient
    private BigDecimal vatAmount = BigDecimal.ZERO;

    // ==================== Compatibility helpers ====================

    @Transient
    public Long getItemId() {
        return invoiceItemId;
    }

    public void setItemId(Long id) {
        this.invoiceItemId = id;
    }

    @Transient
    public InventoryItem getMedication() {
        return inventoryItem;
    }

    public void setMedication(InventoryItem item) {
        this.inventoryItem = item;
    }

    @Transient
    public BigDecimal getFinalAmount() {
        if (finalAmountTransient != null) {
            return finalAmountTransient;
        }
        BigDecimal p = payableAmount != null ? payableAmount : BigDecimal.ZERO;
        BigDecimal d = discountAmount != null ? discountAmount : BigDecimal.ZERO;
        BigDecimal sum = p.add(d);
        if (sum.compareTo(BigDecimal.ZERO) > 0) {
            return sum;
        }
        BigDecimal up = unitPrice != null ? unitPrice : BigDecimal.ZERO;
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ONE;
        return up.multiply(qty).setScale(2, RoundingMode.HALF_UP);
    }

    public void setFinalAmount(BigDecimal finalAmount) {
        this.finalAmountTransient = finalAmount;
        if (finalAmount != null && (this.payableAmount == null || this.payableAmount.compareTo(BigDecimal.ZERO) == 0)) {
            BigDecimal d = this.discountAmount != null ? this.discountAmount : BigDecimal.ZERO;
            this.payableAmount = finalAmount.subtract(d).max(BigDecimal.ZERO);
        }
    }

    @Transient
    public BigDecimal getRemainingDebt() {
        BigDecimal pay = payableAmount != null ? payableAmount : getFinalAmount();
        BigDecimal paid = paidAmount != null ? paidAmount : BigDecimal.ZERO;
        BigDecimal diff = pay.subtract(paid);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
    }

    public void setRemainingDebt(BigDecimal remainingDebt) {
        // Derived from payableAmount - paidAmount; no persistent column needed.
    }

    @Transient
    public String getUsageInstruction() {
        if (usageInstruction != null) {
            return usageInstruction;
        }
        InvoicePricingBreakdownVO.ItemExtraMeta extra = findExtraMeta();
        return extra != null ? extra.getUsageInstruction() : null;
    }

    @Transient
    public BigDecimal getVatRate() {
        if (vatRate != null && vatRate.compareTo(BigDecimal.ZERO) > 0) {
            return vatRate;
        }
        InvoicePricingBreakdownVO.ItemExtraMeta extra = findExtraMeta();
        return extra != null && extra.getVatRate() != null ? extra.getVatRate() : BigDecimal.ZERO;
    }

    @Transient
    public BigDecimal getVatAmount() {
        if (vatAmount != null && vatAmount.compareTo(BigDecimal.ZERO) > 0) {
            return vatAmount;
        }
        InvoicePricingBreakdownVO.ItemExtraMeta extra = findExtraMeta();
        return extra != null && extra.getVatAmount() != null ? extra.getVatAmount() : BigDecimal.ZERO;
    }

    private InvoicePricingBreakdownVO.ItemExtraMeta findExtraMeta() {
        if (invoice == null || invoice.getPricingBreakdown() == null || invoice.getPricingBreakdown().getItemExtras() == null) {
            return null;
        }
        if (lineOrder == null) {
            return null;
        }
        for (InvoicePricingBreakdownVO.ItemExtraMeta m : invoice.getPricingBreakdown().getItemExtras()) {
            if (m != null && lineOrder.equals(m.getLineOrder())) {
                return m;
            }
        }
        return null;
    }
}
