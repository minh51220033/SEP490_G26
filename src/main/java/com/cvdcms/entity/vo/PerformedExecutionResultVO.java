package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.PerformedService;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.enums.LabExternalStatus;
import com.cvdcms.entity.enums.ParaclinicalOrderItemStatus;
import com.cvdcms.entity.enums.ParaclinicalOrderStatus;
import com.cvdcms.entity.enums.QueueType;
import com.cvdcms.entity.enums.StepType;
import com.cvdcms.entity.enums.WorkflowExecutionStatus;
import com.cvdcms.entity.enums.WorkflowStepExecutionStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Value Object lưu trong cột performed_services.execution_and_result_json (Wave 6B):
 * hợp nhất tiến độ thực thi workflow lâm sàng (WorkflowExecution + WorkflowStepExecution)
 * và chỉ định/kết quả cận lâm sàng + NanoPix + Lab gửi mẫu ngoài (ParaclinicalOrder + ParaclinicalOrderItem + LabExternalOrder).
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PerformedExecutionResultVO implements Serializable {

    public static final String TYPE_SERVICE = "SERVICE";
    public static final String TYPE_PARACLINICAL = "PARACLINICAL";
    public static final String TYPE_WORKFLOW = "WORKFLOW";

    private String recordType = TYPE_SERVICE;
    private ParaclinicalMetaVO paraclinical;
    private WorkflowMetaVO workflow;

    public ParaclinicalMetaVO paraclinicalOrCreate() {
        if (this.paraclinical == null) {
            this.paraclinical = new ParaclinicalMetaVO();
        }
        return this.paraclinical;
    }

    public WorkflowMetaVO workflowOrCreate() {
        if (this.workflow == null) {
            this.workflow = new WorkflowMetaVO();
        }
        return this.workflow;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ParaclinicalMetaVO implements Serializable {
        private Long orderId;
        private String orderCode;
        private ParaclinicalOrderStatus orderStatus = ParaclinicalOrderStatus.ORDERED;
        private LocalDateTime orderTime;
        private LocalDateTime orderCompletedAt;

        private ParaclinicalOrderItemStatus itemStatus = ParaclinicalOrderItemStatus.WAITING;
        private Long technicianId;
        private String technicianName;
        private LocalDateTime performedAt;
        private String resultSummary;
        private String resultsJson;
        private Boolean syncedToBilling = false;
        private LabExternalMetaVO labExternal;

        @JsonIgnore
        private transient StaffProfile technician;

        public void setTechnician(StaffProfile technician) {
            this.technician = technician;
            if (technician != null) {
                this.technicianId = technician.getStaffId();
                this.technicianName = technician.getFullName();
            }
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class LabExternalMetaVO implements Serializable {
        private Long labOrderId;
        private String labPartnerName;
        private String sampleCode;
        private String sampleType;
        private LocalDateTime sentAt;
        private LocalDateTime expectedResultDate;
        private LocalDateTime receivedResultAt;
        private LabExternalStatus labStatus = LabExternalStatus.SENT;
        private String resultFileUrl;
        private String notes;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowMetaVO implements Serializable {
        private Long versionId;
        private Integer versionNumber;
        private Long planStageId;
        private Long currentStepId;
        private String currentStepName;
        private WorkflowExecutionStatus status = WorkflowExecutionStatus.IN_PROGRESS;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
        private List<WorkflowStepVO> steps = new ArrayList<>();

        public List<WorkflowStepVO> getSteps() {
            if (this.steps == null) {
                this.steps = new ArrayList<>();
            }
            return this.steps;
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkflowStepVO implements Serializable {
        private Long stepExecutionId;
        private Long stepId;
        private String stepCode;
        private String stepName;
        private String stepDescription;
        private StepType stepType = StepType.CLINICAL;
        private String frameKey;
        private Integer sequenceOrder = 0;
        private Boolean isOptional = false;
        private Boolean requiresClinicalApproval = false;
        private BigDecimal stepPrice;
        private Long adhocExecutionId;
        private String customFieldsJson;
        private QueueType targetQueueType;
        private String completionCriteria;
        private Integer stepOrder;
        private WorkflowStepExecutionStatus status = WorkflowStepExecutionStatus.PENDING;
        private Long assignedStaffId;
        private String assignedStaffName;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
        private String resultNote;
        private String resultData;
        private Long approvedBy;
        private LocalDateTime approvedAt;

        @JsonIgnore
        private transient PerformedService executionOwner;
        @JsonIgnore
        private transient StaffProfile assignedStaff;

        public void setAssignedStaff(StaffProfile assignedStaff) {
            this.assignedStaff = assignedStaff;
            if (assignedStaff != null) {
                this.assignedStaffId = assignedStaff.getStaffId();
                this.assignedStaffName = assignedStaff.getFullName();
            } else {
                this.assignedStaffId = null;
                this.assignedStaffName = null;
            }
        }
    }
}
