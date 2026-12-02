package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.TreatmentPlan;
import com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Value Object lưu trong cột treatment_plans.installments_schedule_json (Wave 6B),
 * thay thế hoàn toàn bảng treatment_plan_installments.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TreatmentPlanInstallmentVO implements Serializable {

    private Long installmentId;
    private Long stageId;
    private Integer installmentOrder = 1;
    private String phaseName;
    private LocalDate expectedDate;
    private BigDecimal expectedAmount = BigDecimal.ZERO;
    private BigDecimal paidAmount = BigDecimal.ZERO;
    private TreatmentPlanInstallmentStatus status = TreatmentPlanInstallmentStatus.PENDING;
    private String notes;
    private Boolean reminded = false;
    private LocalDateTime remindedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @JsonIgnore
    private transient TreatmentPlan plan;

    @JsonIgnore
    private transient TreatmentPlanStageVO stage;

    @JsonIgnore
    public TreatmentPlanStageVO getStage() {
        if (this.stage != null) {
            return this.stage;
        }
        if (this.stageId != null && this.plan != null) {
            for (TreatmentPlanStageVO st : this.plan.getStages()) {
                if (this.stageId.equals(st.getStageId())) {
                    return st;
                }
            }
        }
        return null;
    }

    public void setStage(TreatmentPlanStageVO stage) {
        this.stage = stage;
        this.stageId = stage != null ? stage.getStageId() : null;
    }

    @JsonIgnore
    public BigDecimal getRemainingAmount() {
        BigDecimal exp = expectedAmount != null ? expectedAmount : BigDecimal.ZERO;
        BigDecimal paid = paidAmount != null ? paidAmount : BigDecimal.ZERO;
        BigDecimal diff = exp.subtract(paid);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
    }
}
