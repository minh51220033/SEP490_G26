package com.cvdcms.entity.enums;

import java.util.Locale;

/**
 * Vai trò chính của tài khoản trên bảng users.primary_role (cv_dcms_v2_compact.sql).
 */
public enum PrimaryRole {
    ADMIN(1L, "ADMIN", "Quản trị hệ thống",
            "Toàn quyền quản trị chuỗi phòng khám"),
    DOCTOR(2L, "BAC_SI", "Bác sĩ nha khoa",
            "Khám, chẩn đoán, điều trị, kê đơn"),
    RECEPTIONIST(3L, "LE_TAN", "Lễ tân",
            "Tiếp đón, xếp hàng, đặt lịch hẹn"),
    ACCOUNTANT(4L, "KE_TOAN", "Thu ngân / Kế toán",
            "Xuất hóa đơn, thu chi, công nợ"),
    PATIENT(5L, "BENH_NHAN", "Bệnh nhân",
            "Người dùng cổng thông tin bệnh nhân"),
    INVENTORY_MANAGER(6L, "QUAN_LY_KHO", "Quản lý Kho",
            "Quản lý kho vật tư y tế");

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
            case "DOCTOR", "BAC_SI" -> DOCTOR;
            case "RECEPTIONIST", "LE_TAN" -> RECEPTIONIST;
            case "ACCOUNTANT", "KE_TOAN" -> ACCOUNTANT;
            case "PATIENT", "BENH_NHAN" -> PATIENT;
            case "QUAN_LY_KHO", "INVENTORY_MANAGER" -> INVENTORY_MANAGER;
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
