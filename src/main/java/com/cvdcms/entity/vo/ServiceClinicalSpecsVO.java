package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.ServiceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ServiceClinicalSpecsVO implements Serializable {

    private String resultTemplateJson;
    private String technicalRequirements;
    private String description;
    private String imageUrl;

    // Embedded category metadata for compatibility with legacy ServiceCategory views
    private Long categoryId;
    private ServiceType categoryType;
    @Builder.Default
    private Integer categoryDisplayOrder = 0;
    @Builder.Default
    private Boolean categoryIsActive = true;
}
