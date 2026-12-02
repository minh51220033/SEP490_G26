package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.TreatmentPlan;
import com.cvdcms.entity.TreatmentPlanItem;
import com.cvdcms.entity.enums.TreatmentPlanStageStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Value Object lưu trong cột treatment_plans.stages_meta_json (Wave 6B),
 * thay thế hoàn toàn bảng treatment_plan_stages.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TreatmentPlanStageVO implements Serializable {

    private Long stageId;
    private Integer stageOrder = 1;
    private String stageName;
    private String description;
    private TreatmentPlanStageStatus status = TreatmentPlanStageStatus.PENDING;
    private LocalDateTime completedAt;
    private LocalDate expectedEndDate;

    @JsonIgnore
    private transient TreatmentPlan plan;

    @JsonIgnore
    private transient List<TreatmentPlanItem> items = new ArrayList<>();

    @JsonIgnore
    public List<TreatmentPlanItem> getItems() {
        if (this.items == null) {
            this.items = new ArrayList<>();
        }
        return this.items;
    }
}
