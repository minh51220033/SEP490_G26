package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.NanopixSyncStatus;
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
public class NanopixSyncMetaVO {
    private String externalStudyUid;
    private String externalPatientId;
    private String rawPatientName;
    private String imageUrl;
    private NanopixSyncStatus syncStatus;
    private Long matchedProfileId;
    private Long matchedUserId;
    private Long matchedVisitId;
    private Long matchedItemId;
    private Long branchId;
    private Long linkedByStaffId;
    private String linkedByStaffName;
    private LocalDateTime linkedAt;
    private LocalDateTime capturedAt;
    private String deviceSerial;
    private String deviceModel;
    private String toothNumbers;
    private Boolean isManualLinked;
    private String notes;
    private String errorMessage;
}
