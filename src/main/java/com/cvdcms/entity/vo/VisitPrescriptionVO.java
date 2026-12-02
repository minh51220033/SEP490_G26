package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.PrescriptionPurchaseChoice;
import com.cvdcms.entity.enums.PrescriptionStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Value Object lưu trữ trong cột visits.prescription_json (Wave 6B):
 * gom toàn bộ Prescription + PrescriptionItem thuộc 1 lượt khám.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class VisitPrescriptionVO implements Serializable {

    private List<PrescriptionEntryVO> prescriptions = new ArrayList<>();

    public List<PrescriptionEntryVO> getPrescriptions() {
        if (this.prescriptions == null) {
            this.prescriptions = new ArrayList<>();
        }
        return this.prescriptions;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PrescriptionEntryVO implements Serializable {
        private Long prescriptionId;
        private String prescriptionCode;
        private Long doctorId;
        private String doctorName;
        private String diagnosisText;
        private String adviceNotes;
        private LocalDate followupDate;
        private PrescriptionStatus status = PrescriptionStatus.PENDING;
        private PrescriptionPurchaseChoice purchaseChoice;
        private String choiceNote;
        private Long handledByStaffId;
        private String handledByName;
        private LocalDateTime handledAt;
        private LocalDateTime createdAt;
        private Boolean inventoryDeducted = false;
        private String clientRequestId;
        private List<PrescriptionItemVO> items = new ArrayList<>();

        @JsonIgnore
        private transient Visit visit;
        @JsonIgnore
        private transient PatientProfile patientProfile;
        @JsonIgnore
        private transient Branch branch;
        @JsonIgnore
        private transient StaffProfile doctor;
        @JsonIgnore
        private transient StaffProfile handledBy;

        public boolean isInventoryDeducted() {
            return Boolean.TRUE.equals(this.inventoryDeducted);
        }

        public List<PrescriptionItemVO> getItems() {
            if (this.items == null) {
                this.items = new ArrayList<>();
            }
            return this.items;
        }

        @JsonIgnore
        public PatientProfile getPatientProfile() {
            if (this.patientProfile != null) return this.patientProfile;
            return this.visit != null ? this.visit.getPatientProfile() : null;
        }

        @JsonIgnore
        public Branch getBranch() {
            if (this.branch != null) return this.branch;
            return this.visit != null ? this.visit.getBranch() : null;
        }

        @JsonIgnore
        public StaffProfile getDoctor() {
            if (this.doctor != null) return this.doctor;
            return this.visit != null ? this.visit.getPrimaryDoctor() : null;
        }

        public void setDoctor(StaffProfile doctor) {
            this.doctor = doctor;
            if (doctor != null) {
                this.doctorId = doctor.getStaffId();
                this.doctorName = doctor.getFullName();
            }
        }

        public void setHandledBy(StaffProfile handledBy) {
            this.handledBy = handledBy;
            if (handledBy != null) {
                this.handledByStaffId = handledBy.getStaffId();
                this.handledByName = handledBy.getFullName();
            }
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PrescriptionItemVO implements Serializable {
        private Long itemId;
        private Long medicationId;
        private String drugName;
        private String dosage;
        private Integer durationDays = 5;
        private BigDecimal quantity = BigDecimal.ONE;
        private BigDecimal boughtQuantity = BigDecimal.ZERO;
        private String unit = "Viên";
        private String usageInstruction;
        private BigDecimal unitPrice = BigDecimal.ZERO;

        @JsonIgnore
        private transient PrescriptionEntryVO prescription;
        @JsonIgnore
        private transient InventoryItem medication;

        public void setMedication(InventoryItem medication) {
            this.medication = medication;
            if (medication != null) {
                this.medicationId = medication.getItemId();
            }
        }

        @JsonIgnore
        public BigDecimal getRemainingQuantity() {
            BigDecimal q = quantity != null ? quantity : BigDecimal.ZERO;
            BigDecimal b = boughtQuantity != null ? boughtQuantity : BigDecimal.ZERO;
            BigDecimal rem = q.subtract(b);
            return rem.compareTo(BigDecimal.ZERO) > 0 ? rem : BigDecimal.ZERO;
        }

        @JsonIgnore
        public boolean isFullyBought() {
            return getRemainingQuantity().compareTo(BigDecimal.ZERO) <= 0;
        }
    }
}
