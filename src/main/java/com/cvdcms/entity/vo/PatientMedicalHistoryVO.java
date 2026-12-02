package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PatientMedicalHistoryVO {
    private Boolean hasAllergies;
    private String allergyDetails;
    private Boolean hasCardiovascularDisease;
    private String cardiovascularDetails;
    private Boolean hasUnderlyingDisease;
    private String underlyingDiseaseDetails;
    private Boolean medicalHistoryCompleted;
}
