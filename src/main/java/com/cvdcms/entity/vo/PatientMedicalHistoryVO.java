package com.cvdcms.entity.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatientMedicalHistoryVO {
    private Boolean hasAllergies;
    private String allergyDetails;
    private Boolean hasCardiovascularDisease;
    private String cardiovascularDetails;
    private Boolean hasUnderlyingDisease;
    private String underlyingDiseaseDetails;
    private Boolean medicalHistoryCompleted;
}
