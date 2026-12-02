package com.cvdcms.entity;

import com.cvdcms.entity.enums.EmrCompactStatus;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.enums.VisitType;
import com.cvdcms.entity.vo.EmrRecordVO;
import com.cvdcms.entity.vo.VisitClinicalExamVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Lượt khám — khớp đúng 18 cột bảng visits trong cv_dcms_v2_compact.sql (Wave 6B):
 * gom ClinicalExamination, ReceptionCheckInKey, DoctorCoverGrant, Prescription, PrescriptionItem và EMR.
 */
@Entity
@Table(
        name = "visits",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_visits_code", columnNames = "visit_code"),
                @UniqueConstraint(name = "uk_visits_checkin_key", columnNames = "checkin_key_token")
        },
        indexes = {
                @Index(name = "idx_visits_branch_status_checkin", columnList = "branch_id, status, check_in_at"),
                @Index(name = "idx_visits_doctor_status", columnList = "primary_doctor_id, status"),
                @Index(name = "idx_visits_patient", columnList = "patient_id"),
                @Index(name = "idx_visits_appointment", columnList = "appointment_id"),
                @Index(name = "idx_visits_emr_status", columnList = "emr_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Visit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "visit_id")
    private Long visitId;

    @Column(name = "visit_code", nullable = false, length = 40, unique = true)
    private String visitCode;

    @Column(name = "checkin_key_token", length = 80, unique = true)
    private String checkinKeyToken;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @Column(name = "appointment_id")
    private Long appointmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "primary_doctor_id")
    private StaffProfile primaryDoctor;

    @Column(name = "room_resource_id")
    private Long roomId;

    @Column(name = "chair_resource_id")
    private Long chairId;

    @Enumerated(EnumType.STRING)
    @Column(name = "visit_type", nullable = false, length = 30)
    private VisitType visitType = VisitType.WALK_IN;

    @Column(name = "is_emergency", nullable = false)
    private Boolean isEmergency = false;

    @Column(name = "check_in_at")
    private LocalDateTime checkInAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private VisitStatus status = VisitStatus.WAITING;

    @Enumerated(EnumType.STRING)
    @Column(name = "emr_status", nullable = false, length = 20)
    private EmrCompactStatus emrStatus = EmrCompactStatus.DRAFT;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "clinical_exam_json", columnDefinition = "json")
    private VisitClinicalExamVO clinicalExam;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "prescription_json", columnDefinition = "json")
    private VisitPrescriptionVO prescriptionData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "emr_record_json", columnDefinition = "json")
    private EmrRecordVO emrRecord;

    public VisitClinicalExamVO clinicalExamOrCreate() {
        if (this.clinicalExam == null) {
            this.clinicalExam = new VisitClinicalExamVO();
        }
        return this.clinicalExam;
    }

    public VisitPrescriptionVO prescriptionDataOrCreate() {
        if (this.prescriptionData == null) {
            this.prescriptionData = new VisitPrescriptionVO();
        }
        return this.prescriptionData;
    }

    // ── Backward-compatible @Transient delegates stored in clinical_exam_json ──

    @Transient
    public Boolean getIsBookedAndOnTime() {
        return clinicalExam != null && Boolean.TRUE.equals(clinicalExam.getIsBookedAndOnTime());
    }

    public void setIsBookedAndOnTime(Boolean bookedAndOnTime) {
        clinicalExamOrCreate().setIsBookedAndOnTime(Boolean.TRUE.equals(bookedAndOnTime));
    }

    @Transient
    public String getInitialSymptoms() {
        return clinicalExam != null ? clinicalExam.getInitialSymptoms() : null;
    }

    public void setInitialSymptoms(String initialSymptoms) {
        clinicalExamOrCreate().setInitialSymptoms(initialSymptoms);
    }

    @Transient
    public LocalDateTime getActualStartTime() {
        return clinicalExam != null ? clinicalExam.getActualStartTime() : null;
    }

    public void setActualStartTime(LocalDateTime actualStartTime) {
        clinicalExamOrCreate().setActualStartTime(actualStartTime);
    }

    @Transient
    public LocalDateTime getActualEndTime() {
        return clinicalExam != null ? clinicalExam.getActualEndTime() : null;
    }

    public void setActualEndTime(LocalDateTime actualEndTime) {
        clinicalExamOrCreate().setActualEndTime(actualEndTime);
    }

    @Transient
    public String getNotes() {
        return clinicalExam != null ? clinicalExam.getNotes() : null;
    }

    public void setNotes(String notes) {
        clinicalExamOrCreate().setNotes(notes);
    }

    @Transient
    public LocalDateTime getCreatedAt() {
        if (clinicalExam != null && clinicalExam.getCreatedAt() != null) {
            return clinicalExam.getCreatedAt();
        }
        return checkInAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        clinicalExamOrCreate().setCreatedAt(createdAt);
    }

    public void syncEmrStatus() {
        this.emrStatus = EmrRecordVO.toCompactStatus(this.emrRecord != null ? this.emrRecord.getStatus() : null);
    }

    @Transient
    public boolean hasActiveCoverGrantForDoctor(Long doctorId, LocalDateTime now) {
        if (doctorId == null || clinicalExam == null || clinicalExam.getCoverGrants() == null) {
            return false;
        }
        LocalDateTime ref = now != null ? now : LocalDateTime.now();
        return clinicalExam.getCoverGrants().stream()
                .anyMatch(g -> doctorId.equals(g.getCoveringDoctorId()) && g.isActiveAt(ref));
    }

    @PrePersist
    public void prePersist() {
        if (this.checkInAt == null) {
            this.checkInAt = LocalDateTime.now();
        }
        if (clinicalExamOrCreate().getCreatedAt() == null) {
            clinicalExamOrCreate().setCreatedAt(this.checkInAt);
        }
        if (this.visitType == VisitType.EMERGENCY) {
            this.isEmergency = true;
        } else if (this.isEmergency == null) {
            this.isEmergency = false;
        }
        if (clinicalExamOrCreate().getIsBookedAndOnTime() == null) {
            clinicalExamOrCreate().setIsBookedAndOnTime(false);
        }
        if (this.visitCode == null || this.visitCode.isEmpty()) {
            this.visitCode = "VIS" + System.currentTimeMillis();
        }
    }
}
