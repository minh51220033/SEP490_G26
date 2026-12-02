package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class InventoryPharmaSpecsVO {

    private String activeIngredient;
    private String concentration;
    private String dosageForm;
    private String route;
    private String usageInstruction;
    private BigDecimal vatRate;
    private String unitConversion;
}
