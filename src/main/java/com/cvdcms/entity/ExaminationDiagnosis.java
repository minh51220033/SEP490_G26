package com.cvdcms.entity;

import com.cvdcms.DTO.Icd10DiseaseDTO;
import com.cvdcms.entity.enums.DiagnosisType;
import com.cvdcms.util.Icd10DentalCatalog;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Chẩn đoán theo lượt khám — khớp bảng visit_diagnoses trong cv_dcms_v2_compact.sql (10 cột).
 * Dùng icd10_code trực tiếp (từ Icd10DentalCatalog) và bỏ FK bắc cầu patient_id/branch_id.
 */
@Entity
@Table(name = "visit_diagnoses")
@Getter
@Setter
@NoArgsConstructor
public class ExaminationDiagnosis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "diagnosis_id")
    private Long diagnosisId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_id", nullable = false)
    private Visit visit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id")
    private StaffProfile doctor;

    @Column(name = "icd10_code", length = 20)
    private String icd10Code;

    @Column(name = "diagnosis_text", nullable = false, length = 255)
    private String diagnosisText;

    @Enumerated(EnumType.STRING)
    @Column(name = "diagnosis_type", nullable = false, length = 20)
    private DiagnosisType diagnosisType = DiagnosisType.MAIN;

    @Column(name = "tooth_numbers", length = 150)
    private String toothNumbers;

    @Column(name = "surface_codes", length = 50)
    private String surfaceCodes;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.doctor == null && this.visit != null) {
            this.doctor = this.visit.getPrimaryDoctor();
        }
    }

    @Transient
    public Icd10DiseaseDTO getIcd10DiseaseInfo() {
        return icd10Code == null ? null : Icd10DentalCatalog.findByCode(icd10Code).orElse(null);
    }

    @Transient
    public String getIcd10DiseaseNameVi() {
        return Icd10DentalCatalog.resolveNameVi(icd10Code);
    }

    @Transient
    public String getIcd10DiseaseNameEn() {
        return Icd10DentalCatalog.resolveNameEn(icd10Code);
    }
}
