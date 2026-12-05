package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkflowDefinitionVO implements Serializable {

    private Long templateId;
    private String templateCode;
    private String templateName;
    private String description;
    private Long clinicId;
    @Builder.Default
    private WorkflowTemplateStatus status = WorkflowTemplateStatus.DRAFT;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Builder.Default
    private List<WorkflowVersionVO> versions = new ArrayList<>();

    public List<WorkflowVersionVO> getVersions() {
        if (versions == null) {
            versions = new ArrayList<>();
        }
        return versions;
    }

    public WorkflowVersionVO findVersionById(Long versionId) {
        if (versionId == null) {
            return null;
        }
        return getVersions().stream()
                .filter(v -> Objects.equals(v.getVersionId(), versionId))
                .findFirst()
                .orElse(null);
    }

    @JsonIgnore
    public WorkflowVersionVO getActiveOrLatestVersion() {
        return getVersions().stream()
                .filter(v -> v.getStatus() == WorkflowVersionStatus.PUBLISHED)
                .max(Comparator.comparing(v -> v.getVersionNumber() != null ? v.getVersionNumber() : 0))
                .or(() -> getVersions().stream()
                        .max(Comparator.comparing(v -> v.getVersionNumber() != null ? v.getVersionNumber() : 0)))
                .orElse(null);
    }

    public WorkflowStepVO findStepById(Long stepId) {
        if (stepId == null) {
            return null;
        }
        for (WorkflowVersionVO version : getVersions()) {
            for (WorkflowStepVO step : version.getSteps()) {
                if (Objects.equals(step.getStepId(), stepId)) {
                    return step;
                }
            }
        }
        return null;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowVersionVO implements Serializable {
        private Long versionId;
        private Integer versionNumber;
        @Builder.Default
        private WorkflowVersionStatus status = WorkflowVersionStatus.DRAFT;
        @Builder.Default
        private FlowMode flowMode = FlowMode.CONTINUOUS;
        private LocalDateTime effectiveFrom;
        private LocalDateTime effectiveTo;
        private String changeSummary;
        private Long createdBy;
        private LocalDateTime createdAt;
        private Long approvedBy;
        private LocalDateTime publishedAt;
        @Builder.Default
        private List<WorkflowSectionVO> sections = new ArrayList<>();
        @Builder.Default
        private List<WorkflowStepVO> steps = new ArrayList<>();
        @Builder.Default
        private List<WorkflowTransitionRuleVO> transitionRules = new ArrayList<>();

        public List<WorkflowSectionVO> getSections() {
            if (sections == null) {
                sections = new ArrayList<>();
            }
            return sections;
        }

        public List<WorkflowStepVO> getSteps() {
            if (steps == null) {
                steps = new ArrayList<>();
            }
            return steps;
        }

        public List<WorkflowTransitionRuleVO> getTransitionRules() {
            if (transitionRules == null) {
                transitionRules = new ArrayList<>();
            }
            return transitionRules;
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowSectionVO implements Serializable {
        private Long sectionId;
        private SectionCode sectionCode;
        private String sectionTitle;
        private String content;
        @Builder.Default
        private Integer displayOrder = 0;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowStepVO implements Serializable {
        private Long stepId;
        private Long parentStepId;
        private String stepCode;
        private String stepName;
        private String stepDescription;
        @Builder.Default
        private StepType stepType = StepType.CLINICAL;
        private String frameKey;
        private Integer sequenceOrder;
        @Builder.Default
        private Boolean isOptional = false;
        private String completionCriteria;
        private String customFieldsJson;
        private Long adhocExecutionId;
        @Builder.Default
        private Boolean requiresClinicalApproval = false;
        private Integer estimatedDurationMinutes;
        private BigDecimal stepPrice;
        private QueueType targetQueueType;
        @Builder.Default
        private Integer queuePriority = 0;
        @Builder.Default
        private StepStatus status = StepStatus.ACTIVE;
        @Builder.Default
        private List<WorkflowStepRoleVO> roles = new ArrayList<>();
        @Builder.Default
        private List<WorkflowStepParaclinicalVO> paraclinicalServices = new ArrayList<>();

        public List<WorkflowStepRoleVO> getRoles() {
            if (roles == null) {
                roles = new ArrayList<>();
            }
            return roles;
        }

        public List<WorkflowStepParaclinicalVO> getParaclinicalServices() {
            if (paraclinicalServices == null) {
                paraclinicalServices = new ArrayList<>();
            }
            return paraclinicalServices;
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowStepRoleVO implements Serializable {
        private Long roleId;
        private String roleName;
        @Builder.Default
        private Boolean isPrimary = false;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowStepParaclinicalVO implements Serializable {
        private Long serviceId;
        @Builder.Default
        private Boolean isRequired = true;
        @Builder.Default
        private Boolean resultRequired = true;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowTransitionRuleVO implements Serializable {
        private Long ruleId;
        private Long fromStepId;
        private Long toStepId;
        private String conditionExpression;
        @Builder.Default
        private Integer priorityOrder = 0;
        @Builder.Default
        private Boolean isDefault = false;
    }
}
