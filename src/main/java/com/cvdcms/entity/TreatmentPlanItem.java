package com.cvdcms.entity;

import com.cvdcms.entity.enums.TreatmentPlanItemStatus;
import com.cvdcms.entity.vo.TreatmentPlanStageVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(
        name = "treatment_plan_items",
        indexes = {
                @Index(name = "idx_plan_items_plan_stage", columnList = "plan_id, stage_order, status"),
                @Index(name = "idx_plan_items_service", columnList = "service_id"),
                @Index(name = "idx_plan_items_executed_visit", columnList = "executed_visit_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class TreatmentPlanItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "plan_item_id")
    private Long planItemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private TreatmentPlan plan;

    @Column(name = "stage_order", nullable = false)
    private Integer stageOrder = 1;

    @Column(name = "stage_name", nullable = false, length = 150)
    private String stageName = "Giai đoạn 1";

    @Column(name = "stage_expected_date")
    private LocalDate stageExpectedDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @Column(name = "combo_group_code", length = 50)
    private String comboGroupCode;

    @Column(name = "step_name", nullable = false, length = 200)
    private String stepName = "";

    @Column(name = "tooth_numbers", length = 150)
    private String toothNumbers;

    @Column(name = "quantity", nullable = false, precision = 8, scale = 2)
    private BigDecimal quantity = BigDecimal.ONE;

    @Column(name = "estimated_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal estimatedPrice = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "final_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal finalPrice = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "executed_visit_id")
    private Visit executedVisit;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TreatmentPlanItemStatus status = TreatmentPlanItemStatus.PLANNED;

    @Column(name = "notes", length = 255)
    private String notes;

    // ==================== Compatibility transients ====================

    @Transient
    private TreatmentPlanStageVO stageTransient;

    @Transient
    private LocalDateTime completedAt;

    @Transient
    public TreatmentPlanStageVO getStage() {
        if (this.stageTransient != null) {
            return this.stageTransient;
        }
        if (this.plan != null) {
            for (TreatmentPlanStageVO st : this.plan.getStages()) {
                if (st != null && Objects.equals(st.getStageOrder(), this.stageOrder)) {
                    this.stageTransient = st;
                    return st;
                }
            }
        }
        return null;
    }

    public void setStage(TreatmentPlanStageVO stage) {
        this.stageTransient = stage;
        if (stage != null) {
            if (stage.getStageOrder() != null) {
                this.stageOrder = stage.getStageOrder();
            }
            if (stage.getStageName() != null && !stage.getStageName().isBlank()) {
                this.stageName = stage.getStageName();
            }
            this.stageExpectedDate = stage.getExpectedEndDate();
            if (this.plan == null && stage.getPlan() != null) {
                this.plan = stage.getPlan();
            }
        }
    }

    @PrePersist
    @PreUpdate
    public void syncPricingAndStageDefaults() {
        if (this.stageOrder == null) this.stageOrder = 1;
        if (this.stageName == null || this.stageName.isBlank()) this.stageName = "Giai đoạn " + this.stageOrder;
        if (this.stepName == null) this.stepName = "";
        if (this.quantity == null) this.quantity = BigDecimal.ONE;
        if (this.estimatedPrice == null) this.estimatedPrice = BigDecimal.ZERO;
        if (this.discountAmount == null) this.discountAmount = BigDecimal.ZERO;
        if (this.finalPrice == null || this.finalPrice.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal gross = this.estimatedPrice.multiply(this.quantity);
            BigDecimal net = gross.subtract(this.discountAmount);
            this.finalPrice = net.compareTo(BigDecimal.ZERO) > 0 ? net : BigDecimal.ZERO;
        }
    }
}
