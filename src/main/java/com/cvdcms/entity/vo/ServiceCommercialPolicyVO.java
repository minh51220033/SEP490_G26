package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.CommissionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ServiceCommercialPolicyVO implements Serializable {

    @Builder.Default
    private BigDecimal surchargeAmount = BigDecimal.ZERO;

    private BigDecimal vatRate;

    @Builder.Default
    private List<ComboItemVO> comboItems = new ArrayList<>();

    @Builder.Default
    private List<CommissionPolicyVO> commissionPolicies = new ArrayList<>();

    @JsonIgnore
    public List<ComboItemVO> getOrCreateComboItems() {
        if (comboItems == null) {
            comboItems = new ArrayList<>();
        }
        return comboItems;
    }

    @JsonIgnore
    public List<CommissionPolicyVO> getOrCreateCommissionPolicies() {
        if (commissionPolicies == null) {
            commissionPolicies = new ArrayList<>();
        }
        return commissionPolicies;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ComboItemVO implements Serializable {
        private Long comboItemId;
        private Long serviceId;
        private String serviceCode;
        private String serviceName;
        @Builder.Default
        private Integer sequenceOrder = 1;
        @Builder.Default
        private Integer defaultQuantity = 1;
        private String notes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CommissionPolicyVO implements Serializable {
        private Long policyId;
        private String policyName;
        private Long roleId;
        private Long staffId;
        @Builder.Default
        private CommissionType commissionType = CommissionType.PERCENTAGE;
        private BigDecimal commissionValue;
        @Builder.Default
        private Boolean isActive = false;
    }
}
