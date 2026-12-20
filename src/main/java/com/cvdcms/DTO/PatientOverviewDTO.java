package com.cvdcms.DTO;

import com.cvdcms.DTO.PatientDebtSummaryDTO;
import com.cvdcms.entity.PatientProfile;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO tổng hợp thông tin hồ sơ khách hàng theo kiến trúc CV-DCMS.
 */
@Getter
@Setter
@NoArgsConstructor
public class PatientOverviewDTO {
    private Long id;
    private String code;
    private String fullName;
    private LocalDate dob;
    private String gender;
    private String phoneNumber;
    private String address;
    private Long branchId;
    private String branchName;
    private String status;
    private String customerSource;
    private String idCardNumber;
    private String healthInsuranceNumber;
    private String guardianName;
    private String guardianPhone;
    private String guardianRelationship;
    private String avatarUrl;
    private String allergyDetails;
    private String underlyingDiseaseDetails;
    private String cardiovascularDetails;
    private Boolean hasAllergies;
    private Boolean hasUnderlyingDisease;
    private Boolean hasCardiovascularDisease;
    private Boolean medicalHistoryCompleted;
    private String membershipTierName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Chỉ số tài chính (FT21, FT22, FT24)
    private BigDecimal depositBalance = BigDecimal.ZERO;
    private BigDecimal totalBilled = BigDecimal.ZERO;
    private BigDecimal totalPaid = BigDecimal.ZERO;
    private BigDecimal totalDebt = BigDecimal.ZERO;
    private int unpaidInvoicesCount = 0;

    public String getGenderDisplay() {
        if (gender == null || gender.isBlank()) {
            return "Chưa cập nhật";
        }
        String g = gender.trim().toUpperCase(java.util.Locale.ROOT);
        if ("MALE".equals(g) || "NAM".equals(g) || "M".equals(g)) {
            return "Nam";
        }
        if ("FEMALE".equals(g) || "NỮ".equals(g) || "NU".equals(g) || "F".equals(g)) {
            return "Nữ";
        }
        if ("OTHER".equals(g) || "KHÁC".equals(g) || "KHAC".equals(g)) {
            return "Khác";
        }
        return gender.trim();
    }

    public String getStatusDisplay() {
        if (status == null || status.isBlank()) {
            return "Đang hoạt động";
        }
        return switch (status.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "ACTIVE" -> "Đang hoạt động";
            case "INACTIVE" -> "Ngưng hoạt động";
            case "MERGED" -> "Đã gộp hồ sơ";
            case "ARCHIVED" -> "Lưu trữ";
            default -> status.trim();
        };
    }

    public static PatientOverviewDTO from(PatientProfile p, PatientDebtSummaryDTO debt) {
        if (p == null) return null;
        PatientOverviewDTO dto = new PatientOverviewDTO();
        dto.setId(p.getProfileId());
        dto.setCode(p.getPatientCode());
        dto.setFullName(p.getFullName());
        dto.setDob(p.getDob());
        dto.setGender(p.getGender());
        dto.setPhoneNumber(p.getPhoneNumber());
        dto.setAddress(p.getAddress());
        if (p.getPreferredBranch() != null) {
            dto.setBranchId(p.getPreferredBranch().getBranchId());
            dto.setBranchName(p.getPreferredBranch().getBranchName());
        }
        dto.setStatus(p.getStatus());
        dto.setCustomerSource(p.getCustomerSource() != null ? p.getCustomerSource() : "Trực tiếp");
        dto.setIdCardNumber(p.getIdCardNumber());
        dto.setHealthInsuranceNumber(p.getHealthInsuranceNumber());
        dto.setGuardianName(p.getGuardianName());
        dto.setGuardianPhone(p.getGuardianPhone());
        dto.setGuardianRelationship(p.getGuardianRelationship());
        dto.setAvatarUrl(p.getAvatarUrl());
        dto.setAllergyDetails(p.getAllergyDetails());
        dto.setUnderlyingDiseaseDetails(p.getUnderlyingDiseaseDetails());
        dto.setCardiovascularDetails(p.getCardiovascularDetails());
        dto.setHasAllergies(p.getHasAllergies());
        dto.setHasUnderlyingDisease(p.getHasUnderlyingDisease());
        dto.setHasCardiovascularDisease(p.getHasCardiovascularDisease());
        dto.setMedicalHistoryCompleted(p.getMedicalHistoryCompleted());
        if (p.getMembershipTier() != null) {
            dto.setMembershipTierName(p.getMembershipTier().getPromoName());
        }
        dto.setCreatedAt(p.getCreatedAt());
        dto.setUpdatedAt(p.getUpdatedAt());

        if (debt != null) {
            dto.setDepositBalance(debt.getDepositBalance() != null ? debt.getDepositBalance() : BigDecimal.ZERO);
            dto.setTotalBilled(debt.getTotalBilled() != null ? debt.getTotalBilled() : BigDecimal.ZERO);
            dto.setTotalPaid(debt.getTotalPaid() != null ? debt.getTotalPaid() : BigDecimal.ZERO);
            dto.setTotalDebt(debt.getTotalDebt() != null ? debt.getTotalDebt() : BigDecimal.ZERO);
            dto.setUnpaidInvoicesCount(debt.getUnpaidInvoicesCount());
        } else if (p.getDepositBalance() != null) {
            dto.setDepositBalance(p.getDepositBalance());
        }
        return dto;
    }
}

