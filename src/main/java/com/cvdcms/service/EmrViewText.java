package com.cvdcms.service;

import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Component("emrViewText")
public class EmrViewText {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("ACTIVE", "Đang hoạt động"), Map.entry("INACTIVE", "Ngừng hoạt động"),
            Map.entry("WAITING", "Chờ khám"), Map.entry("IN_EXAM", "Đang khám"),
            Map.entry("WAITING_PARACLINICAL", "Chờ cận lâm sàng"),
            Map.entry("WAITING_RESULT", "Chờ kết quả"),
            Map.entry("IN_TREATMENT", "Đang điều trị"),
            Map.entry("WAITING_PAYMENT", "Chờ thanh toán"),
            Map.entry("PENDING", "Chưa thực hiện"),
            Map.entry("IN_PROGRESS", "Đang thực hiện"),
            Map.entry("PLANNED", "Đã lên kế hoạch"),
            Map.entry("PROPOSED", "Đã đề xuất"),
            Map.entry("ACCEPTED", "Đã chấp nhận"),
            Map.entry("SKIPPED", "Bỏ qua"),
            Map.entry("SENT", "Đã gửi labo"),
            Map.entry("PROCESSING", "Đang xử lý"),
            Map.entry("DELIVERED", "Đã bàn giao"),
            Map.entry("FITTED_SUCCESS", "Đã lắp hoàn tất"),
            Map.entry("RETURNED", "Đã trả lại"),
            Map.entry("COMPLETED", "Đã hoàn thành"), Map.entry("CANCELLED", "Đã hủy"),
            Map.entry("DRAFT", "Bản nháp"), Map.entry("READY_TO_LOCK", "Sẵn sàng khóa"),
            Map.entry("LOCKED", "Đã khóa"), Map.entry("SIGNED", "Đã ký thử"),
            Map.entry("SUPERSEDED", "Đã thay thế"), Map.entry("AMENDMENT_DRAFT", "Bản sửa đổi"),
            Map.entry("MAIN", "Chính"), Map.entry("SECONDARY", "Phụ"),
            Map.entry("DOCTOR", "Bác sĩ"), Map.entry("PATIENT", "Người bệnh"),
            Map.entry("HEALTHY", "Khỏe mạnh"), Map.entry("NORMAL", "Bình thường"),
            Map.entry("MEDIUM", "Trung bình"),
            Map.entry("BEFORE", "Trước điều trị"),
            Map.entry("DURING", "Trong quá trình"),
            Map.entry("AFTER", "Sau điều trị"),
            Map.entry("INTRAORAL", "Trong miệng"),
            Map.entry("EXTRAORAL", "Ngoài mặt / Chân dung"),
            Map.entry("SMILE", "Nụ cười"),
            Map.entry("OCCLUSAL", "Mặt nhai"),
            Map.entry("OTHER", "Phim X-Quang / Panorama / CT"),
            Map.entry("XRAY", "Phim X-Quang / CT"),
            Map.entry("PANORAMIC", "Phim toàn cảnh Panorama"),
            Map.entry("CEPHALOMETRIC", "Phim sọ nghiêng Cephalo"),
            Map.entry("CT_CONEBEAM", "Phim CT ConeBeam 3D"),
            Map.entry("MALE", "Nam"),
            Map.entry("FEMALE", "Nữ"),
            Map.entry("CLINIC_PURCHASE_COMPLETED", "Đã mua đủ tại PK"),
            Map.entry("CLINIC_PURCHASE_PARTIAL", "Đã mua 1 phần"),
            Map.entry("EXTERNAL_PURCHASE", "Tự mua ngoài"),
            Map.entry("DISPENSED", "Đã cấp phát"),
            Map.entry("PRESCRIBED", "Đã kê đơn"));

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String gender(Object value) {
        if (value == null || value.toString().isBlank())
            return "Chưa rõ";
        String norm = value.toString().trim().toUpperCase(java.util.Locale.ROOT);
        if ("MALE".equals(norm) || "M".equals(norm) || "NAM".equals(norm)) return "Nam";
        if ("FEMALE".equals(norm) || "F".equals(norm) || "NỮ".equals(norm) || "NU".equals(norm)) return "Nữ";
        if ("OTHER".equals(norm) || "KHÁC".equals(norm) || "KHAC".equals(norm)) return "Khác";
        return value.toString().trim();
    }

    public String dateTime(Object value) {
        if (value == null || value.toString().isBlank())
            return "";
        if (value instanceof java.time.LocalDateTime ldt) {
            return ldt.format(DATE_TIME);
        }
        String raw = value.toString().trim();
        try {
            return java.time.LocalDateTime.parse(raw).format(DATE_TIME);
        } catch (RuntimeException ex) {
            if (raw.length() >= 16 && raw.charAt(10) == 'T') {
                try {
                    return java.time.LocalDateTime.parse(raw.substring(0, 16)).format(DATE_TIME);
                } catch (RuntimeException ignored) {
                }
            }
            return date(raw);
        }
    }

    public String date(Object value) {
        if (value == null || value.toString().isBlank())
            return "—";
        String raw = value.toString();
        try {
            return LocalDate.parse(raw.substring(0, 10)).format(DATE);
        } catch (RuntimeException ex) {
            return raw;
        }
    }

    public String number(Object value) {
        if (value == null)
            return "";
        if (value instanceof java.math.BigDecimal bd) {
            return bd.compareTo(java.math.BigDecimal.ZERO) == 0
                    ? "0"
                    : bd.stripTrailingZeros().toPlainString();
        }
        String raw = value.toString().trim();
        if (raw.isEmpty())
            return "";
        try {
            java.math.BigDecimal bd = new java.math.BigDecimal(raw);
            return bd.compareTo(java.math.BigDecimal.ZERO) == 0
                    ? "0"
                    : bd.stripTrailingZeros().toPlainString();
        } catch (NumberFormatException ex) {
            return raw;
        }
    }

    public String label(Object value) {
        if (value == null)
            return "—";
        String raw = value.toString();
        return LABELS.getOrDefault(raw, raw.replace('_', ' '));
    }

    public String effective(Map<String, String> fields, String key, Object source) {
        if (fields != null && fields.containsKey(key)) {
            String manual = fields.get(key);
            return manual == null ? "" : manual;
        }
        return source == null ? "" : source.toString();
    }

    public String dayOfWeekVi(Object value) {
        if (value == null) return "";
        java.time.DayOfWeek dow = null;
        if (value instanceof java.time.DayOfWeek d) {
            dow = d;
        } else if (value instanceof java.time.LocalDate ld) {
            dow = ld.getDayOfWeek();
        } else if (value instanceof java.time.LocalDateTime ldt) {
            dow = ldt.getDayOfWeek();
        } else {
            String raw = value.toString().trim().toUpperCase(java.util.Locale.ROOT);
            try {
                dow = java.time.DayOfWeek.valueOf(raw);
            } catch (IllegalArgumentException ignored) {
                try {
                    dow = LocalDate.parse(raw.length() >= 10 ? raw.substring(0, 10) : raw).getDayOfWeek();
                } catch (RuntimeException ignored2) {
                    return value.toString();
                }
            }
        }
        return switch (dow) {
            case MONDAY -> "Thứ Hai";
            case TUESDAY -> "Thứ Ba";
            case WEDNESDAY -> "Thứ Tư";
            case THURSDAY -> "Thứ Năm";
            case FRIDAY -> "Thứ Sáu";
            case SATURDAY -> "Thứ Bảy";
            case SUNDAY -> "Chủ Nhật";
        };
    }

    public String roleLabel(Object rawRole) {
        if (rawRole == null || rawRole.toString().isBlank()) return "Chưa xác định";
        String r = rawRole.toString().trim().toUpperCase(java.util.Locale.ROOT);
        return switch (r) {
            case "ADMIN", "SYSTEM_ADMIN", "ROLE_ADMIN" -> "Quản trị viên";
            case "BRANCH_ADMIN", "ADMIN_CHI_NHANH" -> "Quản trị chi nhánh";
            case "BAC_SI", "DOCTOR", "ROLE_DOCTOR" -> "Bác sĩ";
            case "LE_TAN", "RECEPTIONIST" -> "Lễ tân";
            case "KE_TOAN", "ACCOUNTANT", "THU_NGAN", "CASHIER" -> "Kế toán";
            case "PHU_TA", "ASSISTANT" -> "Phụ tá";
            case "KTV_XQUANG", "XRAY_TECH", "XRAY" -> "KTV X-Quang";
            case "CSKH", "CUSTOMER_CARE" -> "CSKH";
            case "QUAN_LY_KHO", "WAREHOUSE", "INVENTORY" -> "Quản lý kho";
            case "NHAN_SU", "HR" -> "Nhân sự";
            case "BENH_NHAN", "PATIENT", "USER" -> "Bệnh nhân";
            default -> rawRole.toString().trim();
        };
    }

    public String roleLabels(Object rolesObj) {
        if (rolesObj == null) return "Chưa xác định";
        if (rolesObj instanceof java.util.Collection<?> col) {
            if (col.isEmpty()) return "Chưa xác định";
            java.util.List<String> out = new java.util.ArrayList<>();
            for (Object item : col) {
                if (item != null && !item.toString().isBlank()) {
                    out.add(roleLabel(item));
                }
            }
            return out.isEmpty() ? "Chưa xác định" : String.join(", ", out);
        }
        return roleLabel(rolesObj);
    }

    public String relationship(Object value) {
        if (value == null || value.toString().isBlank()) return "—";
        String raw = value.toString().trim();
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
}
