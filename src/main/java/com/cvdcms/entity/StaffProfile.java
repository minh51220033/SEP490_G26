package com.cvdcms.entity;

import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.DoctorServicePermissionStatus;
import com.cvdcms.entity.enums.InsuranceParticipationStatus;
import com.cvdcms.entity.enums.StaffGender;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.entity.vo.StaffTaxInsuranceProfileVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(
        name = "staff_profiles",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_staff_code", columnNames = "staff_code"),
                @UniqueConstraint(name = "uk_staff_user", columnNames = "user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class StaffProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "staff_id")
    private Long staffId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "primary_branch_id", nullable = false)
    private Branch primaryBranch;

    @Column(name = "staff_code", nullable = false, length = 30, unique = true)
    private String staffCode;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", length = 20)
    private StaffGender gender;

    @Column(name = "dob")
    private LocalDate dob;

    @Column(name = "phone_number", length = 25)
    private String phoneNumber;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "position_title", length = 100)
    private String positionTitle;

    @Column(name = "practice_license_no", length = 80)
    private String practiceLicenseNo;

    @Column(name = "base_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseSalary = BigDecimal.ZERO;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tax_insurance_profile_json", columnDefinition = "json")
    private StaffTaxInsuranceProfileVO taxInsuranceProfile;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "employment_profile_json", columnDefinition = "json")
    private StaffEmploymentProfileVO employmentProfile;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private StaffStatus status = StaffStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public StaffTaxInsuranceProfileVO getOrCreateTaxInsuranceProfile() {
        if (this.taxInsuranceProfile == null) {
            this.taxInsuranceProfile = new StaffTaxInsuranceProfileVO();
        }
        return this.taxInsuranceProfile;
    }

    public StaffEmploymentProfileVO getOrCreateEmploymentProfile() {
        if (this.employmentProfile == null) {
            this.employmentProfile = new StaffEmploymentProfileVO();
        }
        return this.employmentProfile;
    }

    // ==================== HELPER METHODS FOR ABSORBED TABLES ====================

    @Transient
    public boolean hasExplicitBranchAssignments() {
        return this.employmentProfile != null
                && this.employmentProfile.getBranchAssignments() != null
                && !this.employmentProfile.getBranchAssignments().isEmpty();
    }

    @Transient
    public Set<Long> getActiveBranchIds(LocalDate referenceDate) {
        LocalDate today = referenceDate != null ? referenceDate : LocalDate.now();
        Set<Long> ids = new LinkedHashSet<>();
        if (hasExplicitBranchAssignments()) {
            for (StaffEmploymentProfileVO.BranchAssignmentVO a : this.employmentProfile.getBranchAssignments()) {
                if (a == null || a.getBranchId() == null) continue;
                if (a.getStatus() != null && a.getStatus() != AssignmentStatus.ACTIVE) continue;
                if (a.getStartDate() != null && a.getStartDate().isAfter(today)) continue;
                if (a.getEndDate() != null && a.getEndDate().isBefore(today)) continue;
                ids.add(a.getBranchId());
            }
            return ids;
        }
        if (this.primaryBranch != null && this.primaryBranch.getBranchId() != null) {
            ids.add(this.primaryBranch.getBranchId());
        }
        return ids;
    }

    @Transient
    public Set<Long> getActiveBranchIds() {
        return getActiveBranchIds(LocalDate.now());
    }

    @Transient
    public List<StaffEmploymentProfileVO.BranchAssignmentVO> getBranchAssignmentsList() {
        if (this.employmentProfile == null || this.employmentProfile.getBranchAssignments() == null) {
            return Collections.emptyList();
        }
        return this.employmentProfile.getBranchAssignments();
    }

    @Transient
    public List<StaffEmploymentProfileVO.ServicePermissionVO> getServicePermissionsList() {
        if (this.employmentProfile == null || this.employmentProfile.getServicePermissions() == null) {
            return Collections.emptyList();
        }
        return this.employmentProfile.getServicePermissions();
    }

    @Transient
    public List<StaffEmploymentProfileVO.ServicePermissionVO> getActiveServicePermissions() {
        return getServicePermissionsList().stream()
                .filter(p -> p != null && (p.getStatus() == null || p.getStatus() == DoctorServicePermissionStatus.ACTIVE))
                .toList();
    }

    // ==================== @Transient DELEGATING ACCESSORS (employment_profile_json) ====================

    @Transient
    public String getIdCardNumber() {
        return employmentProfile != null ? employmentProfile.getIdCardNumber() : null;
    }

    public void setIdCardNumber(String idCardNumber) {
        getOrCreateEmploymentProfile().setIdCardNumber(idCardNumber);
    }

    @Transient
    public String getDepartment() {
        return employmentProfile != null ? employmentProfile.getDepartment() : null;
    }

    public void setDepartment(String department) {
        getOrCreateEmploymentProfile().setDepartment(department);
    }

    @Transient
    public String getSpecialty() {
        return employmentProfile != null ? employmentProfile.getSpecialty() : null;
    }

    public void setSpecialty(String specialty) {
        getOrCreateEmploymentProfile().setSpecialty(specialty);
    }

    @Transient
    public String getMohDoctorCode() {
        return employmentProfile != null ? employmentProfile.getMohDoctorCode() : null;
    }

    public void setMohDoctorCode(String mohDoctorCode) {
        getOrCreateEmploymentProfile().setMohDoctorCode(mohDoctorCode);
    }

    @Transient
    public String getBankAccountNumber() {
        return employmentProfile != null ? employmentProfile.getBankAccountNumber() : null;
    }

    public void setBankAccountNumber(String bankAccountNumber) {
        getOrCreateEmploymentProfile().setBankAccountNumber(bankAccountNumber);
    }

    @Transient
    public String getBankName() {
        return employmentProfile != null ? employmentProfile.getBankName() : null;
    }

    public void setBankName(String bankName) {
        getOrCreateEmploymentProfile().setBankName(bankName);
    }

    @Transient
    public LocalDate getHireDate() {
        return employmentProfile != null ? employmentProfile.getHireDate() : null;
    }

    public void setHireDate(LocalDate hireDate) {
        getOrCreateEmploymentProfile().setHireDate(hireDate);
    }

    // ==================== @Transient DELEGATING ACCESSORS (tax_insurance_profile_json) ====================

    @Transient
    public String getTaxCode() {
        return taxInsuranceProfile != null ? taxInsuranceProfile.getTaxCode() : null;
    }

    public void setTaxCode(String taxCode) {
        getOrCreateTaxInsuranceProfile().setTaxCode(taxCode);
    }

    @Transient
    public Boolean getIsTaxResident() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getIsTaxResident() != null
                ? taxInsuranceProfile.getIsTaxResident()
                : Boolean.TRUE;
    }

    public void setIsTaxResident(Boolean isTaxResident) {
        getOrCreateTaxInsuranceProfile().setIsTaxResident(isTaxResident != null ? isTaxResident : Boolean.TRUE);
    }

    @Transient
    public String getContractType() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getContractType() != null
                ? taxInsuranceProfile.getContractType()
                : "FULL_CONTRACT";
    }

    public void setContractType(String contractType) {
        getOrCreateTaxInsuranceProfile().setContractType(contractType != null ? contractType : "FULL_CONTRACT");
    }

    @Transient
    public Boolean getHasPersonalDeduction() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getHasPersonalDeduction() != null
                ? taxInsuranceProfile.getHasPersonalDeduction()
                : Boolean.TRUE;
    }

    public void setHasPersonalDeduction(Boolean hasPersonalDeduction) {
        getOrCreateTaxInsuranceProfile().setHasPersonalDeduction(hasPersonalDeduction != null ? hasPersonalDeduction : Boolean.TRUE);
    }

    @Transient
    public Integer getDependentCount() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getDependentCount() != null
                ? taxInsuranceProfile.getDependentCount()
                : 0;
    }

    public void setDependentCount(Integer dependentCount) {
        getOrCreateTaxInsuranceProfile().setDependentCount(dependentCount != null ? dependentCount : 0);
    }

    @Transient
    public Boolean getHasTaxCommitment() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getHasTaxCommitment() != null
                ? taxInsuranceProfile.getHasTaxCommitment()
                : Boolean.FALSE;
    }

    public void setHasTaxCommitment(Boolean hasTaxCommitment) {
        getOrCreateTaxInsuranceProfile().setHasTaxCommitment(hasTaxCommitment != null ? hasTaxCommitment : Boolean.FALSE);
    }

    @Transient
    public BigDecimal getAllowanceAmount() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getAllowanceAmount() != null
                ? taxInsuranceProfile.getAllowanceAmount()
                : BigDecimal.ZERO;
    }

    public void setAllowanceAmount(BigDecimal allowanceAmount) {
        getOrCreateTaxInsuranceProfile().setAllowanceAmount(allowanceAmount != null ? allowanceAmount : BigDecimal.ZERO);
    }

    @Transient
    public BigDecimal getInsuranceSalary() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getInsuranceSalary() != null
                ? taxInsuranceProfile.getInsuranceSalary()
                : BigDecimal.ZERO;
    }

    public void setInsuranceSalary(BigDecimal insuranceSalary) {
        getOrCreateTaxInsuranceProfile().setInsuranceSalary(insuranceSalary != null ? insuranceSalary : BigDecimal.ZERO);
    }

    @Transient
    public InsuranceParticipationStatus getInsuranceParticipationStatus() {
        return taxInsuranceProfile != null && taxInsuranceProfile.getInsuranceParticipationStatus() != null
                ? taxInsuranceProfile.getInsuranceParticipationStatus()
                : InsuranceParticipationStatus.UNVERIFIED;
    }

    public void setInsuranceParticipationStatus(InsuranceParticipationStatus status) {
        getOrCreateTaxInsuranceProfile().setInsuranceParticipationStatus(
                status != null ? status : InsuranceParticipationStatus.UNVERIFIED);
    }

    @Transient
    public LocalDate getInsuranceEffectiveFrom() {
        return taxInsuranceProfile != null ? taxInsuranceProfile.getInsuranceEffectiveFrom() : null;
    }

    public void setInsuranceEffectiveFrom(LocalDate from) {
        getOrCreateTaxInsuranceProfile().setInsuranceEffectiveFrom(from);
    }

    @Transient
    public LocalDate getInsuranceEffectiveTo() {
        return taxInsuranceProfile != null ? taxInsuranceProfile.getInsuranceEffectiveTo() : null;
    }

    public void setInsuranceEffectiveTo(LocalDate to) {
        getOrCreateTaxInsuranceProfile().setInsuranceEffectiveTo(to);
    }

    @Transient
    public BigDecimal getInsuranceEmployeeRateOverride() {
        return taxInsuranceProfile != null ? taxInsuranceProfile.getInsuranceEmployeeRateOverride() : null;
    }

    public void setInsuranceEmployeeRateOverride(BigDecimal rate) {
        getOrCreateTaxInsuranceProfile().setInsuranceEmployeeRateOverride(rate);
    }

    @Transient
    public BigDecimal getInsuranceEmployerRateOverride() {
        return taxInsuranceProfile != null ? taxInsuranceProfile.getInsuranceEmployerRateOverride() : null;
    }

    public void setInsuranceEmployerRateOverride(BigDecimal rate) {
        getOrCreateTaxInsuranceProfile().setInsuranceEmployerRateOverride(rate);
    }

    @Transient
    public String getInsuranceExemptionReason() {
        return taxInsuranceProfile != null ? taxInsuranceProfile.getInsuranceExemptionReason() : null;
    }

    public void setInsuranceExemptionReason(String reason) {
        getOrCreateTaxInsuranceProfile().setInsuranceExemptionReason(reason);
    }
}
