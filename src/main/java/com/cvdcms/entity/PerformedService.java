package com.cvdcms.entity;

import com.cvdcms.entity.enums.PerformedServiceStatus;
import com.cvdcms.entity.vo.PerformedExecutionResultVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "performed_services",
        indexes = {
                @Index(name = "idx_perf_visit_status", columnList = "visit_id, status"),
                @Index(name = "idx_perf_doctor_completed", columnList = "doctor_id, completed_at"),
                @Index(name = "idx_perf_plan_item", columnList = "plan_item_id"),
                @Index(name = "idx_perf_nanopix", columnList = "nanopix_study_uid")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class PerformedService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "performed_id")
    private Long performedId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_id", nullable = false)
    private Visit visit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_item_id")
    private TreatmentPlanItem planItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private Service service;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private StaffProfile doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assistant_id")
    private StaffProfile assistant;

    @Column(name = "step_name", length = 200)
    private String stepName;

    @Column(name = "tooth_numbers", length = 150)
    private String toothNumbers;

    @Column(name = "quantity", nullable = false, precision = 8, scale = 2)
    private BigDecimal quantity = BigDecimal.ONE;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "final_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal finalPrice = BigDecimal.ZERO;

    @Column(name = "nanopix_study_uid", length = 120)
    private String nanopixStudyUid;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "execution_and_result_json", columnDefinition = "json")
    private PerformedExecutionResultVO executionAndResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PerformedServiceStatus status = PerformedServiceStatus.COMPLETED;

    @Column(name = "clinical_notes", columnDefinition = "TEXT")
    private String clinicalNotes;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    // ==================== Transient delegates (loại bỏ FK bắc cầu patient_id/branch_id) ====================

    @Transient
    private PatientProfile patientProfileTransient;

    @Transient
    private Branch branchTransient;

    @Transient
    public PatientProfile getPatientProfile() {
        if (this.visit != null && this.visit.getPatientProfile() != null) {
            return this.visit.getPatientProfile();
        }
        return this.patientProfileTransient;
    }

    public void setPatientProfile(PatientProfile patientProfile) {
        this.patientProfileTransient = patientProfile;
    }

    @Transient
    public Branch getBranch() {
        if (this.visit != null && this.visit.getBranch() != null) {
            return this.visit.getBranch();
        }
        return this.branchTransient;
    }

    public void setBranch(Branch branch) {
        this.branchTransient = branch;
    }

    @Transient
    public PerformedExecutionResultVO executionAndResultOrCreate() {
        if (this.executionAndResult == null) {
            this.executionAndResult = new PerformedExecutionResultVO();
        }
        return this.executionAndResult;
    }

    @Transient
    public boolean isParaclinicalRecord() {
        return this.executionAndResult != null
                && PerformedExecutionResultVO.TYPE_PARACLINICAL.equals(this.executionAndResult.getRecordType());
    }

    @Transient
    public boolean isWorkflowRecord() {
        return this.executionAndResult != null
                && PerformedExecutionResultVO.TYPE_WORKFLOW.equals(this.executionAndResult.getRecordType());
    }

    @PrePersist
    public void prePersist() {
        if (this.status == null) {
            this.status = PerformedServiceStatus.COMPLETED;
        }
        if (this.completedAt == null && this.status == PerformedServiceStatus.COMPLETED) {
            this.completedAt = LocalDateTime.now();
        }
    }
}
