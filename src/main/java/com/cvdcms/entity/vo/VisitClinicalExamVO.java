package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Value Object lưu trữ trong cột visits.clinical_exam_json (Wave 6B):
 * gom ClinicalExamination, DoctorCoverGrant và các trường vận hành check-in/lâm sàng của Visit.
 */
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
@JsonIgnoreProperties(ignoreUnknown = true)
public class VisitClinicalExamVO implements Serializable {

    // Operational metadata moved from legacy visits columns
    private Boolean isBookedAndOnTime = false;
    private String initialSymptoms;
    private LocalDateTime actualStartTime;
    private LocalDateTime actualEndTime;
    private String notes;
    private LocalDateTime createdAt;

    // ClinicalExamination fields (1:1 per Visit)
    private Boolean examInitialized = false;
    private Long examDoctorId;
    private String chiefComplaint;
    private String historyIllness;
    private String vitalSignsJson;
    private String extraoralExam;
    private String intraoralExam;
    private String periodontalStatus;
    private String odontogramChartJson;
    private String summaryAssessment;
    private LocalDateTime examTime;

    // DoctorCoverGrant list (1:N per Visit)
    private List<CoverGrantVO> coverGrants = new ArrayList<>();

    // Danh sách lịch sử các lần ghi nhận khám sơ bộ trong ca khám
    private List<GeneralExamLogVO> examHistory = new ArrayList<>();

    public List<CoverGrantVO> getCoverGrants() {
        if (this.coverGrants == null) {
            this.coverGrants = new ArrayList<>();
        }
        return this.coverGrants;
    }

    public List<GeneralExamLogVO> getExamHistory() {
        if (this.examHistory == null) {
            this.examHistory = new ArrayList<>();
        }
        return this.examHistory;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GeneralExamLogVO implements Serializable {
        private Long logId;
        private String recordedAt;
        private String doctorName;
        private String initialSymptoms;
        private Boolean hasAllergies;
        private String allergyDetails;
        private String underlyingSummary;
        private String tmjStatus;
        private String hygieneStatus;
        private String gingivaStatus;
        private String summaryAssessment;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @EqualsAndHashCode
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CoverGrantVO implements Serializable {
        private Long id;
        private Long coveringDoctorId;
        private String coveringDoctorName;
        private Long grantedByUserId;
        private String grantedByUsername;
        private String reason;
        private LocalDateTime grantedAt;
        private LocalDateTime expiresAt;
        private LocalDateTime revokedAt;

        public boolean isActiveAt(LocalDateTime now) {
            return revokedAt == null && expiresAt != null && expiresAt.isAfter(now);
        }
    }
}
