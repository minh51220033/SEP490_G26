package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.InsuranceParticipationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Thông tin thuế TNCN và bảo hiểm xã hội của nhân sự (staff_profiles.tax_insurance_profile_json).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StaffTaxInsuranceProfileVO {
    private String taxCode;

    @Builder.Default
    private Boolean isTaxResident = true;

    @Builder.Default
    private String contractType = "FULL_CONTRACT";

    @Builder.Default
    private Boolean hasPersonalDeduction = true;

    @Builder.Default
    private Integer dependentCount = 0;

    @Builder.Default
    private Boolean hasTaxCommitment = false;

    @Builder.Default
    private BigDecimal allowanceAmount = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal insuranceSalary = BigDecimal.ZERO;

    @Builder.Default
    private InsuranceParticipationStatus insuranceParticipationStatus = InsuranceParticipationStatus.UNVERIFIED;

    private LocalDate insuranceEffectiveFrom;
    private LocalDate insuranceEffectiveTo;
    private BigDecimal insuranceEmployeeRateOverride;
    private BigDecimal insuranceEmployerRateOverride;
    private String insuranceExemptionReason;
}
