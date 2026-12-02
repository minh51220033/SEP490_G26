package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.EquipmentAllocationMode;
import com.cvdcms.entity.enums.EquipmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ClinicResourceSpecsVO {
    // Room metadata
    private String floorLabel;
    private String zoneLabel;
    private Integer floorOrder;

    // Dental chair turnover metadata
    private LocalDateTime turnoverStartedAt;
    private Integer turnoverDurationMinutes;

    // Equipment metadata
    private EquipmentType equipmentType;
    private EquipmentAllocationMode allocationMode;
    private String deviceSerialNumber;
    private Long currentRoomId;
    private String manufacturer;
    private LocalDate lastMaintenanceDate;
    private LocalDate nextMaintenanceDate;
}
