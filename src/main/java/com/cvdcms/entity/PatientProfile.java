package com.cvdcms.entity;

import com.cvdcms.entity.vo.PatientContactGuardianVO;
import com.cvdcms.entity.vo.PatientMedicalHistoryVO;
import com.cvdcms.entity.vo.PatientOdontogramStateVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

@Entity
@Table(
        name = "patients",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_patients_code", columnNames = "patient_code"),
                @UniqueConstraint(name = "uk_patients_phone", columnNames = "phone_number"),
                @UniqueConstraint(name = "uk_patients_id_card", columnNames = "id_card_number")
        },
        indexes = {
                @Index(name = "idx_patients_owner_user", columnList = "owner_user_id"),
                @Index(name = "idx_patients_branch", columnList = "preferred_branch_id"),
                @Index(name = "idx_patients_tier", columnList = "membership_tier_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class PatientProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "patient_id")
    private Long profileId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_user_id")
    private User ownerUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preferred_branch_id")
    private Branch preferredBranch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "membership_tier_id")
    private Promotion membershipTier;

    @Column(name = "patient_code", unique = true, length = 30, nullable = false)
    private String patientCode;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "dob")
    private LocalDate dob;

    @Column(name = "gender", length = 20)
    private String gender;

    @Column(name = "phone_number", length = 25)
    private String phoneNumber;

    @Column(name = "id_card_number", length = 30)
    private String idCardNumber;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "medical_history_json", columnDefinition = "json")
    private PatientMedicalHistoryVO medicalHistory;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "contact_guardian_json", columnDefinition = "json")
    private PatientContactGuardianVO contactGuardian;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "odontogram_state_json", columnDefinition = "json")
    private PatientOdontogramStateVO odontogramState;

    @Column(name = "loyalty_points_balance", nullable = false)
    private Integer loyaltyPointsBalance = 0;

    @Column(name = "total_accumulated_spend", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAccumulatedSpend = BigDecimal.ZERO;

    @Column(name = "deposit_balance", nullable = false, precision = 15, scale = 2)
    private BigDecimal depositBalance = BigDecimal.ZERO;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "ACTIVE";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (this.patientCode == null || this.patientCode.isEmpty()) {
            this.patientCode = "BN" + System.currentTimeMillis()
                    + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
        }
        if (this.loyaltyPointsBalance == null) {
            this.loyaltyPointsBalance = 0;
        }
        if (this.totalAccumulatedSpend == null) {
            this.totalAccumulatedSpend = BigDecimal.ZERO;
        }
        if (this.depositBalance == null) {
            this.depositBalance = BigDecimal.ZERO;
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "ACTIVE";
        }
    }

    public PatientMedicalHistoryVO getOrCreateMedicalHistory() {
        if (this.medicalHistory == null) {
            this.medicalHistory = new PatientMedicalHistoryVO();
        }
        return this.medicalHistory;
    }

    public PatientContactGuardianVO getOrCreateContactGuardian() {
        if (this.contactGuardian == null) {
            this.contactGuardian = new PatientContactGuardianVO();
        }
        return this.contactGuardian;
    }

    public PatientOdontogramStateVO getOrCreateOdontogramState() {
        if (this.odontogramState == null) {
            this.odontogramState = new PatientOdontogramStateVO();
        }
        return this.odontogramState;
    }

    // --- Compatibility getters/setters ---

    @Transient
    public Long getPatientId() {
        return this.profileId;
    }

    public void setPatientId(Long patientId) {
        this.profileId = patientId;
    }

    @Transient
    public User getUser() {
        return this.ownerUser;
    }

    public void setUser(User user) {
        this.ownerUser = user;
    }

    @Transient
    public String getPhone() {
        return this.phoneNumber;
    }

    @Transient
    public String getAddress() {
        return contactGuardian != null ? contactGuardian.getAddress() : null;
    }

    public void setAddress(String address) {
        getOrCreateContactGuardian().setAddress(address);
    }

    @Transient
    public String getAvatarUrl() {
        return contactGuardian != null ? contactGuardian.getAvatarUrl() : null;
    }

    public void setAvatarUrl(String avatarUrl) {
        getOrCreateContactGuardian().setAvatarUrl(avatarUrl);
    }

    @Transient
    public String getHealthInsuranceNumber() {
        return contactGuardian != null ? contactGuardian.getHealthInsuranceNumber() : null;
    }

    public void setHealthInsuranceNumber(String healthInsuranceNumber) {
        getOrCreateContactGuardian().setHealthInsuranceNumber(healthInsuranceNumber);
    }

    @Transient
    public String getGuardianName() {
        return contactGuardian != null ? contactGuardian.getGuardianName() : null;
    }

    public void setGuardianName(String guardianName) {
        getOrCreateContactGuardian().setGuardianName(guardianName);
    }

    @Transient
    public String getGuardianPhone() {
        return contactGuardian != null ? contactGuardian.getGuardianPhone() : null;
    }

    public void setGuardianPhone(String guardianPhone) {
        getOrCreateContactGuardian().setGuardianPhone(guardianPhone);
    }

    @Transient
    public String getGuardianRelationship() {
        return contactGuardian != null ? contactGuardian.getGuardianRelationship() : null;
    }

    public void setGuardianRelationship(String guardianRelationship) {
        getOrCreateContactGuardian().setGuardianRelationship(guardianRelationship);
    }

    @Transient
    public String getCustomerSource() {
        return contactGuardian != null ? contactGuardian.getCustomerSource() : null;
    }

    public void setCustomerSource(String customerSource) {
        getOrCreateContactGuardian().setCustomerSource(customerSource);
    }

    @Transient
    public Boolean getIsDefault() {
        return contactGuardian != null && Boolean.TRUE.equals(contactGuardian.getIsDefault());
    }

    public void setIsDefault(Boolean isDefault) {
        getOrCreateContactGuardian().setIsDefault(isDefault);
    }

    @Transient
    public String getAccessType() {
        return contactGuardian != null ? contactGuardian.getAccessType() : null;
    }

    public void setAccessType(String accessType) {
        getOrCreateContactGuardian().setAccessType(accessType);
    }

    @Transient
    public Long getPreviousUserId() {
        return contactGuardian != null ? contactGuardian.getPreviousUserId() : null;
    }

    public void setPreviousUserId(Long previousUserId) {
        getOrCreateContactGuardian().setPreviousUserId(previousUserId);
    }

    @Transient
    public LocalDateTime getSeparatedAt() {
        return contactGuardian != null ? contactGuardian.getSeparatedAt() : null;
    }

    public void setSeparatedAt(LocalDateTime separatedAt) {
        getOrCreateContactGuardian().setSeparatedAt(separatedAt);
    }

    @Transient
    public LocalDateTime getUpdatedAt() {
        return contactGuardian != null ? contactGuardian.getUpdatedAt() : null;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        getOrCreateContactGuardian().setUpdatedAt(updatedAt);
    }

    @Transient
    public Boolean getHasAllergies() {
        return medicalHistory != null ? medicalHistory.getHasAllergies() : null;
    }

    public void setHasAllergies(Boolean hasAllergies) {
        getOrCreateMedicalHistory().setHasAllergies(hasAllergies);
    }

    @Transient
    public String getAllergyDetails() {
        return medicalHistory != null ? medicalHistory.getAllergyDetails() : null;
    }

    public void setAllergyDetails(String allergyDetails) {
        getOrCreateMedicalHistory().setAllergyDetails(allergyDetails);
    }

    @Transient
    public Boolean getHasCardiovascularDisease() {
        return medicalHistory != null ? medicalHistory.getHasCardiovascularDisease() : null;
    }

    public void setHasCardiovascularDisease(Boolean hasCardiovascularDisease) {
        getOrCreateMedicalHistory().setHasCardiovascularDisease(hasCardiovascularDisease);
    }

    @Transient
    public String getCardiovascularDetails() {
        return medicalHistory != null ? medicalHistory.getCardiovascularDetails() : null;
    }

    public void setCardiovascularDetails(String cardiovascularDetails) {
        getOrCreateMedicalHistory().setCardiovascularDetails(cardiovascularDetails);
    }

    @Transient
    public Boolean getHasUnderlyingDisease() {
        return medicalHistory != null ? medicalHistory.getHasUnderlyingDisease() : null;
    }

    public void setHasUnderlyingDisease(Boolean hasUnderlyingDisease) {
        getOrCreateMedicalHistory().setHasUnderlyingDisease(hasUnderlyingDisease);
    }

    @Transient
    public String getUnderlyingDiseaseDetails() {
        return medicalHistory != null ? medicalHistory.getUnderlyingDiseaseDetails() : null;
    }

    public void setUnderlyingDiseaseDetails(String underlyingDiseaseDetails) {
        getOrCreateMedicalHistory().setUnderlyingDiseaseDetails(underlyingDiseaseDetails);
    }

    @Transient
    public Boolean getMedicalHistoryCompleted() {
        return medicalHistory != null && Boolean.TRUE.equals(medicalHistory.getMedicalHistoryCompleted());
    }

    public void setMedicalHistoryCompleted(Boolean medicalHistoryCompleted) {
        getOrCreateMedicalHistory().setMedicalHistoryCompleted(medicalHistoryCompleted);
    }

    @Transient
    public String getGenderDisplay() {
        if (this.gender == null || this.gender.isBlank()) {
            return "Chưa cập nhật";
        }
        String g = this.gender.trim().toUpperCase(java.util.Locale.ROOT);
        if ("MALE".equals(g) || "NAM".equals(g) || "M".equals(g)) {
            return "Nam";
        }
        if ("FEMALE".equals(g) || "NỮ".equals(g) || "NU".equals(g) || "F".equals(g)) {
            return "Nữ";
        }
        if ("OTHER".equals(g) || "KHÁC".equals(g) || "KHAC".equals(g)) {
            return "Khác";
        }
        return this.gender.trim();
    }
}
