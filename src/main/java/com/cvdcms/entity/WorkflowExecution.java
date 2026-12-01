package com.cvdcms.entity;

import com.cvdcms.entity.enums.WorkflowExecutionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "workflow_executions")
@Getter
@Setter
@NoArgsConstructor
public class WorkflowExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "execution_id")
    private Long executionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @Column(name = "version_id")
    private Long versionId;

    @Column(name = "version_number")
    private Integer versionNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_id", nullable = false)
    private Visit visit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    /** Liên kết tùy chọn tới hạng mục trong Kế hoạch điều trị để đồng bộ tiến độ & giữ continuity nhiều buổi khám. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_item_id")
    private TreatmentPlanItem planItem;

    /** Liên kết tùy chọn tới cả Giai đoạn (1 dịch vụ nhiều bước) trong Kế hoạch điều trị để đồng bộ từng bước 1-1. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_stage_id")
    private TreatmentPlanStage planStage;

    @Column(name = "current_step_id")
    private Long currentStepId;

    @Column(name = "current_step_name", length = 200)
    private String currentStepName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WorkflowExecutionStatus status = WorkflowExecutionStatus.IN_PROGRESS;

    @CreationTimestamp
    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
