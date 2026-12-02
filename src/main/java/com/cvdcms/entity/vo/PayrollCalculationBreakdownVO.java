package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PayrollCalculationBreakdownVO {

    private String periodName;
    private Integer month;
    private Integer year;
    private String workflowStatus;

    private BigDecimal allowanceAmount;
    private BigDecimal bonusAmount;
    private BigDecimal deductionAmount;
    private BigDecimal advanceAllocatedAmount;
    private BigDecimal remainingPayable;
    private BigDecimal nonTaxableIncome;

    private BigDecimal insuranceEmployeeDeduction;
    private BigDecimal insuranceEmployerAmount;
    private String insuranceParticipationStatus;
    private BigDecimal insuranceBaseSalarySnapshot;
    private BigDecimal insuranceEmployeeRateSnapshot;
    private BigDecimal insuranceEmployerRateSnapshot;
    private String insuranceBasisNote;

    private BigDecimal personalDeductionAmount;
    private BigDecimal dependentDeductionAmount;
    private BigDecimal taxableIncome;
    private BigDecimal assessableIncome;
    private BigDecimal pitAmount;
    private String taxPolicyCode;
    private String pitCalculationMethod;
    private String pitScheduleSnapshot;
    private String taxCalculationDetail;

    private Long submittedByStaffId;
    private LocalDateTime submittedAt;
    private Long approvedByStaffId;
    private LocalDateTime approvedAt;
    private String rejectionReason;
    private Long paidByStaffId;
    private LocalDateTime paidAt;
    private String paymentMethod;
    private String paymentReference;

    private List<Long> commissionIds;
    private List<AdvanceAllocationSnapshot> advanceAllocations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AdvanceAllocationSnapshot {
        private Long advanceId;
        private BigDecimal allocatedAmount;
        private String status;
    }
}
