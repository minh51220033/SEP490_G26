package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.EquipmentType;
import com.cvdcms.entity.enums.ResourceRequirementKind;
import com.cvdcms.entity.enums.ResourceUsagePhase;
import com.cvdcms.entity.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ServiceSchedulingConfigVO implements Serializable {

    @Builder.Default
    private Integer estimatedDurationMinutes = 30;

    @Builder.Default
    private Integer preparationDurationMinutes = 0;

    @Builder.Default
    private Integer procedureDurationMinutes = 30;

    @Builder.Default
    private Integer turnoverDurationMinutes = 0;

    @Builder.Default
    private Boolean requiresChair = true;

    @Builder.Default
    private Boolean isRoomExclusive = false;

    @Builder.Default
    private Boolean doctorRequiredInPrep = false;

    @Builder.Default
    private Boolean doctorRequiredInTurnover = false;

    @Builder.Default
    private Boolean isDefaultConsultation = false;

    @Builder.Default
    private Boolean allowSameVisit = true;

    private Integer warrantyMonths;

    @Builder.Default
    private List<ResourceRequirementVO> resourceRequirements = new ArrayList<>();

    @JsonIgnore
    public List<ResourceRequirementVO> getOrCreateResourceRequirements() {
        if (resourceRequirements == null) {
            resourceRequirements = new ArrayList<>();
        }
        return resourceRequirements;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ResourceRequirementVO implements Serializable {
        private Long requirementId;
        private ResourceRequirementKind resourceKind;
        private RoomType roomType;
        private Long roomId;
        private EquipmentType equipmentType;
        private Long equipmentId;
        @Builder.Default
        private ResourceUsagePhase usagePhase = ResourceUsagePhase.PROCEDURE;
        @Builder.Default
        private Boolean isRequired = true;
    }
}
