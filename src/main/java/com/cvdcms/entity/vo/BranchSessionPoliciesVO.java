package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.PreferredSession;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BranchSessionPoliciesVO {

    @Builder.Default
    private List<SessionWindowVO> windows = new ArrayList<>();

    @Builder.Default
    private List<SessionPolicyVO> datePolicies = new ArrayList<>();

    // Thông tin vận hành bổ sung của chi nhánh (lưu bền vững trong branches.session_policies_json)
    private LocalTime openingTime;
    private LocalTime closingTime;
    private String workingDays;
    private String imageUrl;
    private String allowedIpRange;
    private String tvConfigJson;
    private Boolean resourceEngineEnabled;
    private Long managerUserId;

    @JsonIgnore
    public List<SessionWindowVO> getWindowsSafe() {
        if (windows == null) {
            windows = new ArrayList<>();
        }
        return windows;
    }

    @JsonIgnore
    public List<SessionPolicyVO> getDatePoliciesSafe() {
        if (datePolicies == null) {
            datePolicies = new ArrayList<>();
        }
        return datePolicies;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SessionWindowVO {
        private Long windowId;
        private PreferredSession preferredSession;
        private LocalTime startTime;
        private LocalTime endTime;
        @Builder.Default
        private Boolean isActive = true;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SessionPolicyVO {
        private Long policyId;
        private LocalDate appointmentDate;
        private PreferredSession preferredSession;
        private Integer branchCapacity;
        private Integer doctorCapacity;
    }
}
