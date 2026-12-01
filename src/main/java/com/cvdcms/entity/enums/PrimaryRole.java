package com.cvdcms.entity.enums;

import java.util.Locale;

/**
 * Vai trò chính của tài khoản trên bảng users.primary_role (cv_dcms_v2_compact.sql).
 */
public enum PrimaryRole {
    ADMIN(1L, "ADMIN", "Quản trị viên hệ thống",
            "Toàn quyền quản trị hệ thống, tài khoản, nhân sự và đa chi nhánh."),
    BRANCH_MANAGER(2L, "BRANCH_MANAGER", "Quản lý chi nhánh",
            "Quản lý vận hành chi nhánh, nhân sự, kho vật tư và báo cáo cơ sở."),
    DOCTOR(3L, "BAC_SI", "Bác sĩ nha khoa",
            "Khám lâm sàng, chẩn đoán ICD-10, lập phác đồ điều trị, kê đơn thuốc và xem lịch trực."),
    NURSE(4L, "NURSE", "Điều dưỡng / Phụ tá",
            "Hỗ trợ lâm sàng, chuẩn bị phòng khám, vật tư và chăm sóc bệnh nhân."),
    RECEPTIONIST(5L, "LE_TAN", "Lễ tân & Tiếp đón",
            "Tiếp đón bệnh nhân, quản lý lịch hẹn, hồ sơ bệnh nhân, tra cứu hạng thẻ và CSKH."),
    ACCOUNTANT(6L, "KE_TOAN", "Kế toán & Thu ngân",
            "Quản lý hóa đơn viện phí, thu tiền, công nợ bệnh nhân và xử lý hoàn tiền tại chi nhánh."),
    CSKH(7L, "CSKH", "Chăm sóc khách hàng",
            "Quản lý nhắc hẹn sau điều trị, tương tác khách hàng và chương trình thành viên."),
    PATIENT(8L, "BENH_NHAN", "Bệnh nhân",
            "Tài khoản cổng thông tin bệnh nhân (đặt lịch hẹn trực tuyến, tra cứu hồ sơ khám cá nhân).");

    private final long stableId;
    private final String legacyCode;
    private final String displayName;
    private final String description;

    PrimaryRole(long stableId, String legacyCode, String displayName, String description) {
        this.stableId = stableId;
        this.legacyCode = legacyCode;
        this.displayName = displayName;
        this.description = description;
    }

    public long getStableId() {
        return stableId;
    }

    public String getLegacyCode() {
        return legacyCode;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public boolean isStaffRole() {
        return this != PATIENT;
    }

    public boolean matchesCode(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        String norm = normalize(code);
        return this.name().equals(norm) || this.legacyCode.equals(norm);
    }

    public static PrimaryRole fromCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String norm = normalize(code);
        return switch (norm) {
            case "ADMIN" -> ADMIN;
            case "BRANCH_MANAGER", "QUAN_LY_CHI_NHANH", "QUAN_LY_KHO" -> BRANCH_MANAGER;
            case "DOCTOR", "BAC_SI" -> DOCTOR;
            case "NURSE", "DIEU_DUONG", "PHU_TA" -> NURSE;
            case "RECEPTIONIST", "LE_TAN" -> RECEPTIONIST;
            case "ACCOUNTANT", "KE_TOAN" -> ACCOUNTANT;
            case "CSKH", "CUSTOMER_CARE" -> CSKH;
            case "PATIENT", "BENH_NHAN" -> PATIENT;
            default -> null;
        };
    }

    public static PrimaryRole fromStableId(Long id) {
        if (id == null) {
            return null;
        }
        for (PrimaryRole role : values()) {
            if (role.stableId == id) {
                return role;
            }
        }
        return null;
    }

    public static String normalize(String code) {
        if (code == null) {
            return "";
        }
        String norm = code.trim().toUpperCase(Locale.ROOT);
        if (norm.startsWith("ROLE_")) {
            norm = norm.substring(5);
        }
        return norm;
    }
}
