package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PromotionConditionsVO implements Serializable {

    private String description;
    private Long branchId;
    private String branchName;
    private BigDecimal maxDiscountAmount;
    private BigDecimal minBillAmount;
    private Integer usageLimit;
    private Long applicableTierId;
    private String applicableTierCode;
    private String applicableTierName;
    private BigDecimal applicableTierMinSpent;
    private Long applicableServiceId;
    private String applicableServiceName;
    private List<Long> applicableServiceIds = new ArrayList<>();

    // Membership tier specific rules (when recordKind == MEMBERSHIP_TIER)
    private BigDecimal spendPerPoint;
    private BigDecimal pointValue;
    private Integer displayOrder;
}
