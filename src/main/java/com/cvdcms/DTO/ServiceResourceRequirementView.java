package com.cvdcms.DTO;

import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.Service;
import com.cvdcms.entity.enums.EquipmentType;
import com.cvdcms.entity.enums.ResourceRequirementKind;
import com.cvdcms.entity.enums.ResourceUsagePhase;
import com.cvdcms.entity.enums.RoomType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ServiceResourceRequirementView {
    private Long requirementId;
    private Service service;
    private ResourceRequirementKind resourceKind;
    private RoomType roomType;
    private ClinicResource room;
    private EquipmentType equipmentType;
    private ClinicResource equipment;
    private ResourceUsagePhase usagePhase = ResourceUsagePhase.PROCEDURE;
    private Boolean isRequired = true;
}
