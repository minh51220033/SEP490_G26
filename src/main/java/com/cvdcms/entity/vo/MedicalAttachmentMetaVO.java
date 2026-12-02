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
public class MedicalAttachmentMetaVO {
    private String photoStage;
    private String photoCategory;
    private Long performedServiceId;
    private String fileType;
    private String documentType;
    private String caption;
    private String notes;
    private Long sourcePhotoId;
    private String mimeType;
    private Long byteSize;
    private String sha256;
    private String storageName;
    private LocalDateTime capturedAt;
}
