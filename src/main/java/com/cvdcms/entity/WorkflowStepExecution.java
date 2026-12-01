package com.cvdcms.entity;

import com.cvdcms.entity.enums.QueueType;
import com.cvdcms.entity.enums.StepType;
import com.cvdcms.entity.enums.WorkflowStepExecutionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "workflow_step_executions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_wse", columnNames = {"execution_id", "step_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
public class WorkflowStepExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "step_execution_id")
    private Long stepExecutionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "execution_id", nullable = false)
    private WorkflowExecution execution;

    @Column(name = "step_id", nullable = false)
    private Long stepId;

    @Column(name = "step_code", length = 30)
    private String stepCode;

    @Column(name = "step_name", length = 200)
    private String stepName;

    @Column(name = "step_description", columnDefinition = "TEXT")
    private String stepDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "step_type", length = 30)
    private StepType stepType = StepType.CLINICAL;

    @Column(name = "frame_key", length = 40)
    private String frameKey;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder = 0;

    @Column(name = "is_optional", nullable = false)
    private Boolean isOptional = false;

    @Column(name = "requires_clinical_approval", nullable = false)
    private Boolean requiresClinicalApproval = false;

    @Column(name = "step_price", precision = 15, scale = 2)
    private BigDecimal stepPrice;

    @Column(name = "adhoc_execution_id")
    private Long adhocExecutionId;

    @Column(name = "custom_fields_json", columnDefinition = "TEXT")
    private String customFieldsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_queue_type", length = 30)
    private QueueType targetQueueType;

    @Column(name = "completion_criteria", columnDefinition = "TEXT")
    private String completionCriteria;

    /** Thứ tự hiển thị riêng của ca khám (giữ nguyên sequenceOrder của mẫu khi chèn bước phát sinh). */
    @Column(name = "step_order")
    private Integer stepOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WorkflowStepExecutionStatus status = WorkflowStepExecutionStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_staff_id")
    private StaffProfile assignedStaff;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "result_note", columnDefinition = "TEXT")
    private String resultNote;

    @Column(name = "result_data", columnDefinition = "json")
    private String resultData;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;
}
