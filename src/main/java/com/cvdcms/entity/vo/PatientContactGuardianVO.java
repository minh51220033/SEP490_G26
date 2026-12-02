package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PatientContactGuardianVO {
    private String address;
    private String avatarUrl;
    private String healthInsuranceNumber;
    private String guardianName;
    private String guardianPhone;
    private String guardianRelationship;
    private String customerSource;
    private Boolean isDefault;
    private String accessType;
    private Long previousUserId;
    private LocalDateTime separatedAt;
    private LocalDateTime updatedAt;
}
