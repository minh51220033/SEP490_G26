package com.cvdcms.util;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tiện ích nén/giải nén siêu nhẹ metadata phiếu nhập/xuất kho vào cột {@code stock_movements.notes} (tối đa 255 ký tự)
 * mà vẫn tương thích ngược với chuỗi ghi chú thuần.
 */
public final class StockMovementNoteCodec {

    private static final String PREFIX = "META|";

    private StockMovementNoteCodec() {
    }

    public static String encodeReceiptMeta(String supplierInvoiceNo, String attachmentUrl, String userNote) {
        StringBuilder sb = new StringBuilder(PREFIX);
        // Ưu tiên giữ nguyên toàn vẹn inv và att (chứng từ hóa đơn); chỉ cắt gọn note nếu vượt 255 ký tự (DDL VARCHAR(255))
        appendField(sb, "inv", supplierInvoiceNo);
        appendField(sb, "att", attachmentUrl);
        if (userNote != null && !userNote.isBlank()) {
            String sanitized = userNote.trim().replace("|", "/").replace("\n", " ").replace("\r", " ");
            int sepLen = (sb.length() > PREFIX.length() ? 1 : 0) + "note=".length();
            int remaining = 255 - sb.length() - sepLen;
            if (remaining > 0) {
                if (sb.length() > PREFIX.length()) {
                    sb.append('|');
                }
                sb.append("note=").append(sanitized.length() <= remaining ? sanitized : sanitized.substring(0, remaining));
            }
        }
        if (sb.length() == PREFIX.length()) {
            return null;
        }
        return truncate(sb.toString(), 255);
    }

    public static String encodeIssueMeta(String issueReason, String prescriptionCode, String voucherNote, String itemNote) {
        StringBuilder sb = new StringBuilder(PREFIX);
        appendField(sb, "rsn", issueReason);
        appendField(sb, "rx", prescriptionCode);
        appendField(sb, "note", voucherNote);
        appendField(sb, "inote", itemNote);
        if (sb.length() == PREFIX.length()) {
            return null;
        }
        return truncate(sb.toString(), 255);
    }

    public static Map<String, String> decode(String rawNotes) {
        Map<String, String> map = new LinkedHashMap<>();
        if (rawNotes == null || rawNotes.isBlank()) {
            return map;
        }
        if (!rawNotes.startsWith(PREFIX)) {
            map.put("note", rawNotes);
            return map;
        }
        String body = rawNotes.substring(PREFIX.length());
        String[] parts = body.split("\\|");
        for (String part : parts) {
            int eq = part.indexOf('=');
            if (eq > 0) {
                String key = part.substring(0, eq).trim();
                String val = part.substring(eq + 1).trim();
                if (!val.isEmpty()) {
                    map.put(key, val);
                }
            }
        }
        return map;
    }

    private static void appendField(StringBuilder sb, String key, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        String sanitized = value.trim().replace("|", "/").replace("\n", " ").replace("\r", " ");
        if (sb.length() > PREFIX.length()) {
            sb.append('|');
        }
        sb.append(key).append('=').append(sanitized);
    }

    private static String truncate(String s, int maxLen) {
        if (s == null || s.length() <= maxLen) {
            return s;
        }
        return s.substring(0, maxLen);
    }
}
