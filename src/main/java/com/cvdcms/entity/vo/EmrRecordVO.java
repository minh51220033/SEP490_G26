package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.EmrCompactStatus;
import com.cvdcms.entity.enums.EmrRecordStatus;
import com.cvdcms.entity.enums.EmrSignatureStatus;
import com.cvdcms.entity.enums.EmrSignerType;
import com.cvdcms.entity.enums.EmrVersionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class EmrRecordVO {
    private String recordCode;
    private EmrRecordStatus status;
    private Integer currentVersionNumber;
    private LocalDateTime updatedAt;
    @Builder.Default
    private List<EmrVersionVO> versions = new ArrayList<>();

    public List<EmrVersionVO> getVersions() {
        if (versions == null) {
            versions = new ArrayList<>();
        }
        return versions;
    }

    public static EmrCompactStatus toCompactStatus(EmrRecordStatus status) {
        if (status == null) {
            return EmrCompactStatus.DRAFT;
        }
        return switch (status) {
            case PATIENT_SIGNATURE_PENDING, DOCTOR_SIGNATURE_PENDING, SIGNED -> EmrCompactStatus.SIGNED_LOCKED;
            case AMENDMENT_DRAFT -> EmrCompactStatus.REOPENED;
            default -> EmrCompactStatus.DRAFT;
        };
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EmrVersionVO {
        private Long versionId;
        private Integer versionNumber;
        private EmrVersionStatus status;
        private String contentHash;
        private String amendmentReason;
        private String sourceJson;
        private String sourceHash;
        private LocalDateTime createdAt;
        private LocalDateTime lockedAt;
        private LocalDateTime signedAt;
        private Boolean isDeleted;
        private LocalDateTime deletedAt;
        private String deletedBy;
        @Builder.Default
        private List<EmrDocumentVO> documents = new ArrayList<>();
        @Builder.Default
        private List<EmrSignatureVO> signatures = new ArrayList<>();

        public List<EmrDocumentVO> getDocuments() {
            if (documents == null) {
                documents = new ArrayList<>();
            }
            return documents;
        }

        public List<EmrSignatureVO> getSignatures() {
            if (signatures == null) {
                signatures = new ArrayList<>();
            }
            return signatures;
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EmrDocumentVO {
        private String documentCode;
        private String title;
        private String documentType;
        private Integer sortOrder;
        private String contentJson;
        private String documentHash;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EmrSignatureVO {
        private Long signatureId;
        private EmrSignerType signerType;
        private String signerName;
        private Long signerUserId;
        private String provider;
        private String externalTransactionId;
        private EmrSignatureStatus status;
        private LocalDateTime signedAt;
        private String signatureHash;
    }
}
