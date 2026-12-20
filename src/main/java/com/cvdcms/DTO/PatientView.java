package com.cvdcms.DTO;

import com.cvdcms.entity.PatientProfile;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PatientView(
        Long id, String code, String fullName, LocalDate dob, String gender,
        String phoneNumber, String address, Long branchId, String branchName,
        String status, String guardianName, String guardianPhone, String guardianRelationship,
        String idCardNumber, String healthInsuranceNumber, String avatarUrl,
        String allergyDetails, String underlyingDiseaseDetails, LocalDateTime createdAt,
        LocalDateTime updatedAt, String customerSource, String paymentStatus
) {
    public PatientView(Long id, String code, String fullName, LocalDate dob, String gender,
                       String phoneNumber, String address, Long branchId, String branchName,
                       String status, String guardianName, String guardianPhone, String guardianRelationship,
                       String idCardNumber, String healthInsuranceNumber, String avatarUrl,
                       String allergyDetails, String underlyingDiseaseDetails, LocalDateTime createdAt,
                       LocalDateTime updatedAt, String customerSource) {
        this(id, code, fullName, dob, gender, phoneNumber, address, branchId, branchName, status,
                guardianName, guardianPhone, guardianRelationship, idCardNumber, healthInsuranceNumber,
                avatarUrl, allergyDetails, underlyingDiseaseDetails, createdAt, updatedAt, customerSource, null);
    }

    public PatientView(Long id, String code, String fullName, LocalDate dob, String gender,
                       String phoneNumber, String address, Long branchId, String branchName,
                       String status, String guardianName, String guardianPhone, String guardianRelationship,
                       String idCardNumber, String healthInsuranceNumber, String avatarUrl,
                       String allergyDetails, String underlyingDiseaseDetails, LocalDateTime createdAt,
                       LocalDateTime updatedAt) {
        this(id, code, fullName, dob, gender, phoneNumber, address, branchId, branchName, status,
                guardianName, guardianPhone, guardianRelationship, idCardNumber, healthInsuranceNumber,
                avatarUrl, allergyDetails, underlyingDiseaseDetails, createdAt, updatedAt, null, null);
    }

    public Integer getBirthYear() {
        return dob != null ? dob.getYear() : null;
    }

    public String getPhone() {
        return phoneNumber;
    }

    public String getPatientToken() {
        return com.cvdcms.security.UrlIdCodec.shared().encodePatient(id);
    }

    public String getGenderShort() {
        if (gender == null) return "?";
        String g = gender.trim().toLowerCase();
        if (g.startsWith("nữ") || g.startsWith("nu") || g.startsWith("f") || g.contains("female")) return "N";
        return "M";
    }

    public String getGenderDisplay() {
        if (gender == null || gender.isBlank()) return "Chưa cập nhật";
        String g = gender.trim().toUpperCase(java.util.Locale.ROOT);
        if ("MALE".equals(g) || "NAM".equals(g) || "M".equals(g)) return "Nam";
        if ("FEMALE".equals(g) || "NỮ".equals(g) || "NU".equals(g) || "F".equals(g)) return "Nữ";
        if ("OTHER".equals(g) || "KHÁC".equals(g) || "KHAC".equals(g)) return "Khác";
        return gender.trim();
    }

    public String getPaymentStatus() {
        return paymentStatus != null && !paymentStatus.isBlank() ? paymentStatus : "Chưa có DV";
    }

    public String getGuardianRelationshipDisplay() {
        if (guardianRelationship == null || guardianRelationship.isBlank()) return "—";
        String raw = guardianRelationship.trim();
        String norm = raw.toUpperCase(java.util.Locale.ROOT);
        return switch (norm) {
            case "CON", "CHILD" -> "Con";
            case "CHA", "FATHER" -> "Cha";
            case "BO", "BỐ" -> "Bố";
            case "ME", "MẸ", "MOTHER" -> "Mẹ";
            case "VO", "VỢ", "WIFE" -> "Vợ";
            case "CHONG", "CHỒNG", "HUSBAND" -> "Chồng";
            case "ANH_CHI_EM", "SIBLING" -> "Anh/Chị/Em";
            case "NGUOI_THAN", "RELATIVE" -> "Người thân";
            case "NGUOI_GIAM_HO", "GUARDIAN" -> "Người giám hộ";
            case "BAN_THAN", "SELF" -> "Bản thân";
            case "KHAC", "KHÁC", "OTHER" -> "Khác";
            default -> raw;
        };
    }

    public String getCustomerSourceDisplay() {
        return formatCustomerSource(customerSource);
    }

    public static String formatCustomerSource(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Vãng lai";
        }
        String trimmed = raw.trim();
        String norm = trimmed.toUpperCase(java.util.Locale.ROOT);
        return switch (norm) {
            case "ONLINE", "BOOKING_ONLINE", "ĐẶT LỊCH ONLINE" -> "Đặt lịch Online";
            case "WEB_PORTAL", "PORTAL", "WEBSITE", "WEB" -> "Website";
            case "FACEBOOK", "FB" -> "Facebook";
            case "GOOGLE", "GG" -> "Google";
            case "REFERRAL", "GIOI_THIEU", "GIỚI THIỆU", "NGƯỜI QUEN GIỚI THIỆU" -> "Giới thiệu";
            case "RECEPTION", "RECEPTIONIST", "TAI_QUAY", "TẠI QUẦY" -> "Tại quầy";
            case "WALK_IN", "WALKIN", "VANG_LAI", "VÃNG LAI" -> "Vãng lai";
            case "ZALO" -> "Zalo";
            case "PHONE", "HOTLINE", "ĐIỆN THOẠI" -> "Điện thoại";
            case "CHATBOT", "AI_CHATBOT" -> "Chatbot";
            default -> trimmed;
        };
    }

    public static PatientView from(PatientProfile profile) {
        return from(profile, null);
    }

    public static PatientView from(PatientProfile profile, String paymentStatus) {
        return new PatientView(
                profile.getProfileId(), profile.getPatientCode(), profile.getFullName(),
                profile.getDob(), profile.getGender(), profile.getPhoneNumber(), profile.getAddress(),
                profile.getPreferredBranch() != null ? profile.getPreferredBranch().getBranchId() : null,
                profile.getPreferredBranch() != null ? profile.getPreferredBranch().getBranchName() : null,
                profile.getStatus(), profile.getGuardianName(), profile.getGuardianPhone(),
                profile.getGuardianRelationship(), profile.getIdCardNumber(),
                profile.getHealthInsuranceNumber(), profile.getAvatarUrl(), profile.getAllergyDetails(),
                profile.getUnderlyingDiseaseDetails(), profile.getCreatedAt(), profile.getUpdatedAt(),
                profile.getCustomerSource(), paymentStatus
        );
    }
}
