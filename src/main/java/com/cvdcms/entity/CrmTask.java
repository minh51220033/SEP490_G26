package com.cvdcms.entity;

import com.cvdcms.entity.enums.CrmTaskType;
import com.cvdcms.entity.enums.CustomerCareTaskStatus;
import com.cvdcms.entity.enums.CustomerCareTaskType;
import com.cvdcms.entity.vo.CrmInteractionVO;
import com.cvdcms.entity.vo.CrmTaskPayloadVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "crm_tasks",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_crm_tasks_code", columnNames = "task_code")
        },
        indexes = {
                @Index(name = "idx_crm_tasks_type_status", columnList = "task_type, status, due_at"),
                @Index(name = "idx_crm_tasks_staff", columnList = "assigned_staff_id, status"),
                @Index(name = "idx_crm_tasks_patient", columnList = "patient_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class CrmTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "task_id")
    private Long taskId;

    @Column(name = "task_code", nullable = false, length = 40, unique = true)
    private String taskCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false, length = 30)
    private CrmTaskType taskType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_staff_id")
    private StaffProfile assignedStaff;

    @Column(name = "priority", nullable = false, length = 20)
    private String priority = "NORMAL";

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "OPEN";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "task_payload_json", columnDefinition = "JSON")
    private CrmTaskPayloadVO taskPayload;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "interactions_log_json", columnDefinition = "JSON")
    private List<CrmInteractionVO> interactionsLog = new ArrayList<>();

    @Column(name = "outcome_notes", columnDefinition = "TEXT")
    private String outcomeNotes;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (this.taskCode == null || this.taskCode.isEmpty()) {
            this.taskCode = "CRM" + System.currentTimeMillis()
                    + String.format("%04d", java.util.concurrent.ThreadLocalRandom.current().nextInt(10000));
        }
        if (this.priority == null || this.priority.isEmpty()) {
            this.priority = "NORMAL";
        }
        if (this.status == null || this.status.isEmpty()) {
            this.status = "OPEN";
        }
        if (this.interactionsLog == null) {
            this.interactionsLog = new ArrayList<>();
        }
    }

    // ---- Helper methods for convenient access across CRM domains ----

    @Transient
    public CrmTaskPayloadVO getOrCreatePayload() {
        if (this.taskPayload == null) {
            this.taskPayload = new CrmTaskPayloadVO();
        }
        return this.taskPayload;
    }

    @Transient
    public List<CrmInteractionVO> getOrCreateInteractionsLog() {
        if (this.interactionsLog == null) {
            this.interactionsLog = new ArrayList<>();
        }
        return this.interactionsLog;
    }

    @Transient
    public LocalDate getDueDate() {
        return this.dueAt != null ? this.dueAt.toLocalDate() : null;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueAt = dueDate != null ? dueDate.atStartOfDay() : null;
    }

    @Transient
    public CustomerCareTaskStatus getCareStatus() {
        if (this.status == null || this.status.isBlank()) {
            return CustomerCareTaskStatus.PENDING;
        }
        try {
            return CustomerCareTaskStatus.valueOf(this.status);
        } catch (IllegalArgumentException ex) {
            return CustomerCareTaskStatus.PENDING;
        }
    }

    public void setCareStatus(CustomerCareTaskStatus careStatus) {
        this.status = careStatus != null ? careStatus.name() : CustomerCareTaskStatus.PENDING.name();
        if (careStatus == CustomerCareTaskStatus.COMPLETED && this.completedAt == null) {
            this.completedAt = LocalDateTime.now();
        } else if (careStatus != CustomerCareTaskStatus.COMPLETED) {
            this.completedAt = null;
        }
    }

    @Transient
    public CustomerCareTaskType getCareTaskType() {
        if (this.taskPayload != null && this.taskPayload.getLegacyCareTaskType() != null) {
            try {
                return CustomerCareTaskType.valueOf(this.taskPayload.getLegacyCareTaskType());
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (this.taskType == CrmTaskType.POST_VISIT_CARE || this.taskType == CrmTaskType.COMPLAINT) {
            return CustomerCareTaskType.POST_TREATMENT_FOLLOWUP;
        }
        if (this.taskType == CrmTaskType.RECALL_REMINDER) {
            return CustomerCareTaskType.APPOINTMENT_REMINDER;
        }
        return null;
    }

    public void setCareTaskType(CustomerCareTaskType careTaskType) {
        if (careTaskType == null) {
            return;
        }
        getOrCreatePayload().setLegacyCareTaskType(careTaskType.name());
        this.taskType = mapToCrmTaskType(careTaskType, this.outcomeNotes);
    }

    public static CrmTaskType mapToCrmTaskType(CustomerCareTaskType careTaskType, String notes) {
        if (notes != null && notes.startsWith("[PHAN_ANH] ")) {
            return CrmTaskType.COMPLAINT;
        }
        if (careTaskType == null) {
            return CrmTaskType.POST_VISIT_CARE;
        }
        return switch (careTaskType) {
            case POST_TREATMENT_FOLLOWUP -> CrmTaskType.POST_VISIT_CARE;
            case APPOINTMENT_REMINDER, MEDICATION_REMINDER, NO_SHOW_RECALL,
                 DOCTOR_LEAVE_RESCHEDULE, PAYMENT_REMINDER -> CrmTaskType.RECALL_REMINDER;
        };
    }

    @Transient
    public String getNotes() {
        return this.outcomeNotes;
    }

    public void setNotes(String notes) {
        this.outcomeNotes = notes;
    }

    @Transient
    public Long getVisitId() {
        return this.taskPayload != null ? this.taskPayload.getVisitId() : null;
    }

    @Transient
    public Long getPrescriptionId() {
        return this.taskPayload != null ? this.taskPayload.getPrescriptionId() : null;
    }

    @Transient
    public Long getEscalatedToDoctorId() {
        return this.taskPayload != null ? this.taskPayload.getEscalatedToDoctorId() : null;
    }

    @Transient
    public String getDoctorResponse() {
        return this.taskPayload != null ? this.taskPayload.getDoctorResponse() : null;
    }

    @Transient
    public String getEscalationReason() {
        return this.taskPayload != null ? this.taskPayload.getEscalationReason() : null;
    }

    @Transient
    public LocalDateTime getEscalatedAt() {
        return this.taskPayload != null ? this.taskPayload.getEscalatedAt() : null;
    }

    @Transient
    public Long getEscalatedByUserId() {
        return this.taskPayload != null ? this.taskPayload.getEscalatedByUserId() : null;
    }

    @Transient
    public Long getLeaveRequestId() {
        return this.taskPayload != null ? this.taskPayload.getLeaveRequestId() : null;
    }

    @Transient
    public Long getInstallmentId() {
        return this.taskPayload != null ? this.taskPayload.getInstallmentId() : null;
    }

    @Transient
    public String getReminderStage() {
        return this.taskPayload != null ? this.taskPayload.getReminderStage() : null;
    }

    @Transient
    public LocalDateTime getLastRemindedAt() {
        return this.taskPayload != null ? this.taskPayload.getLastRemindedAt() : null;
    }
}
