package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PatientOdontogramStateVO {
    private List<OdontogramEntry> entries;
    private Long nextSequenceId;
    private LocalDateTime lastUpdatedAt;

    @JsonIgnore
    public List<OdontogramEntry> getOrCreateEntries() {
        if (this.entries == null) {
            this.entries = new ArrayList<>();
        }
        return this.entries;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OdontogramEntry {
        private Long odontogramId;
        private Long visitId;
        private String visitCode;
        private LocalDate chartDate;
        private String chartType;
        private String note;
        private String payloadJson;
        private Integer statusCount;
        private Integer planCount;
        private Integer affectedTeethCount;
        private Long createdByUserId;
        private String createdByName;
        private LocalDateTime createdAt;
        private Long updatedByUserId;
        private String updatedByName;
        private LocalDateTime updatedAt;
        private Boolean isDeleted;
    }
}
