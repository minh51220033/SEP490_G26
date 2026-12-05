package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvoicePricingBreakdownVO {

    private BigDecimal totalServiceAmount;
    private BigDecimal totalMedicineAmount;

    private BigDecimal surchargeAmount;
    private String surchargeDescription;
    private BigDecimal surchargePaidAmount;
    private BigDecimal surchargeRemainingDebt;

    private BigDecimal discountAmount;
    private BigDecimal promotionDiscount;
    private BigDecimal pointDiscount;
    private Integer pointsRedeemed;
    private BigDecimal totalVatAmount;

    private String invoiceStatus; // DRAFT, CONFIRMED, CANCELLED
    private Long prescriptionId;
    private String prescriptionCode;

    private Long adjustedByStaffId;
    private String adjustedByStaffName;
    private String adjustmentReason;

    private String signatureHash;
    private String signatureUrl;

    private List<ItemExtraMeta> itemExtras;

    @JsonIgnore
    public List<ItemExtraMeta> getOrCreateItemExtras() {
        if (this.itemExtras == null) {
            this.itemExtras = new ArrayList<>();
        }
        return this.itemExtras;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ItemExtraMeta {
        private Integer lineOrder;
        private Long prescriptionItemId;
        private String usageInstruction;
        private BigDecimal vatRate;
        private BigDecimal vatAmount;
    }
}
