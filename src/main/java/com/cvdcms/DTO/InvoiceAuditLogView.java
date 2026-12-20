package com.cvdcms.DTO;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.Invoice;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.SystemAuditLog;
import com.cvdcms.entity.User;
import com.cvdcms.service.AuditService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceAuditLogView {
    public static final String ENTITY_TABLE = "INVOICE";

    private Long logId;
    private Long invoiceId;
    private String actionType;
    private BigDecimal oldTotalAmount;
    private BigDecimal newTotalAmount;
    private BigDecimal oldDiscountAmount;
    private BigDecimal newDiscountAmount;
    private BigDecimal oldPaidAmount;
    private BigDecimal newPaidAmount;
    private String reason;
    private String details;
    private StaffProfile performedBy;
    private LocalDateTime performedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditMeta {
        private BigDecimal oldTotalAmount;
        private BigDecimal newTotalAmount;
        private BigDecimal oldDiscountAmount;
        private BigDecimal newDiscountAmount;
        private BigDecimal oldPaidAmount;
        private BigDecimal newPaidAmount;
        private String reason;
        private String details;
        private Long performedByStaffId;
        private String performedByName;
    }

    public static SystemAuditLog toAuditLog(
            Invoice invoice,
            String actionType,
            BigDecimal oldTotalAmount,
            BigDecimal newTotalAmount,
            BigDecimal oldDiscountAmount,
            BigDecimal newDiscountAmount,
            BigDecimal oldPaidAmount,
            BigDecimal newPaidAmount,
            String reason,
            String details,
            StaffProfile performedBy
    ) {
        SystemAuditLog entry = new SystemAuditLog();
        entry.setEntityTable(ENTITY_TABLE);
        entry.setEntityId(invoice != null && invoice.getInvoiceId() != null ? invoice.getInvoiceId() : 0L);
        entry.setAction(actionType);
        Branch branch = invoice != null ? invoice.getBranch() : null;
        entry.setBranch(branch);
        User user = performedBy != null ? performedBy.getUser() : null;
        entry.setUser(user);
        AuditMeta meta = AuditMeta.builder()
                .oldTotalAmount(oldTotalAmount)
                .newTotalAmount(newTotalAmount)
                .oldDiscountAmount(oldDiscountAmount)
                .newDiscountAmount(newDiscountAmount)
                .oldPaidAmount(oldPaidAmount)
                .newPaidAmount(newPaidAmount)
                .reason(reason)
                .details(details)
                .performedByStaffId(performedBy != null ? performedBy.getStaffId() : null)
                .performedByName(performedBy != null ? performedBy.getFullName() : null)
                .build();
        entry.setMetadataJson(AuditService.serialize(meta));
        return entry;
    }

    public static InvoiceAuditLogView fromAuditLog(SystemAuditLog log, StaffProfile resolvedStaff) {
        AuditMeta meta = log != null ? AuditService.deserialize(log.getMetadataJson(), AuditMeta.class) : null;
        StaffProfile staff = resolvedStaff;
        if (staff == null && meta != null && meta.getPerformedByName() != null) {
            staff = new StaffProfile();
            staff.setStaffId(meta.getPerformedByStaffId());
            staff.setFullName(meta.getPerformedByName());
        } else if (staff == null && log != null && log.getUser() != null) {
            staff = new StaffProfile();
            staff.setFullName(log.getUser().getUsername());
        }
        return InvoiceAuditLogView.builder()
                .logId(log != null ? log.getLogId() : null)
                .invoiceId(log != null ? log.getEntityId() : null)
                .actionType(log != null ? log.getAction() : null)
                .oldTotalAmount(meta != null ? meta.getOldTotalAmount() : null)
                .newTotalAmount(meta != null ? meta.getNewTotalAmount() : null)
                .oldDiscountAmount(meta != null ? meta.getOldDiscountAmount() : null)
                .newDiscountAmount(meta != null ? meta.getNewDiscountAmount() : null)
                .oldPaidAmount(meta != null ? meta.getOldPaidAmount() : null)
                .newPaidAmount(meta != null ? meta.getNewPaidAmount() : null)
                .reason(meta != null ? meta.getReason() : null)
                .details(formatDetailsForDisplay(meta != null ? meta.getDetails() : null))
                .performedBy(staff)
                .performedAt(log != null ? log.getCreatedAt() : null)
                .build();
    }

    public String getActionTypeLabel() {
        if (actionType == null || actionType.isBlank()) {
            return "Cập nhật";
        }
        return switch (actionType.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "CREATE" -> "Lập hóa đơn";
            case "PAYMENT" -> "Thanh toán";
            case "REFUND" -> "Hoàn tiền";
            case "ADJUST" -> "Điều chỉnh";
            case "CANCEL" -> "Hủy hóa đơn";
            case "PROMOTION_REVOKE" -> "Thu hồi ưu đãi";
            case "VOUCHER_REVOKE" -> "Thu hồi voucher";
            default -> actionType;
        };
    }

    private static String formatDetailsForDisplay(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String text = raw
                .replace("BANK_TRANSFER", "Chuyển khoản ngân hàng")
                .replace("DEPOSIT_WALLET", "Ví tạm ứng")
                .replace("POS_CARD", "Thẻ POS")
                .replace("VIETQR", "Chuyển khoản VietQR")
                .replace("CASH", "Tiền mặt")
                .replace("Loại: SERVICE", "Loại: Dịch vụ")
                .replace("Loại: MEDICINE", "Loại: Thuốc")
                .replace("Loại: MIXED", "Loại: Dịch vụ & Thuốc");
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(?<![,\\d])(\\d{4,})(?:\\.0+)?\\s*đ").matcher(text);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            try {
                long val = Long.parseLong(matcher.group(1));
                matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(
                        String.format(java.util.Locale.US, "%,d đ", val)));
            } catch (NumberFormatException ignored) {
                matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(matcher.group(0)));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
