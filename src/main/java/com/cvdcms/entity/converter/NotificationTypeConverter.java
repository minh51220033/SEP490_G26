package com.cvdcms.entity.converter;

import com.cvdcms.entity.enums.NotificationType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;

import java.util.Locale;

/**
 * JPA Converter có cơ chế fallback an toàn cho {@link NotificationType}.
 * Tránh lỗi 500 ({@code IllegalArgumentException: No enum constant}) khi DB chứa
 * giá trị cũ hoặc ngoài danh mục Enum hiện tại (ví dụ: {@code REEXAM_REMINDER}).
 */
@Converter
@Slf4j
public class NotificationTypeConverter implements AttributeConverter<NotificationType, String> {

    @Override
    public String convertToDatabaseColumn(NotificationType attribute) {
        return (attribute != null ? attribute : NotificationType.SYSTEM).name();
    }

    @Override
    public NotificationType convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return NotificationType.SYSTEM;
        }
        String normalized = dbData.trim().toUpperCase(Locale.ROOT);
        try {
            return NotificationType.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            NotificationType fallback = resolveFallback(normalized);
            log.warn("Unknown NotificationType '{}' in database; falling back to {}", dbData, fallback);
            return fallback;
        }
    }

    private NotificationType resolveFallback(String normalized) {
        if (normalized.contains("REEXAM") || normalized.contains("APPOINTMENT")) {
            return NotificationType.APPOINTMENT;
        }
        if (normalized.contains("LAB")) {
            return NotificationType.LAB_RESULT;
        }
        if (normalized.contains("LEAVE")) {
            return NotificationType.LEAVE_APPROVAL;
        }
        if (normalized.contains("PAYROLL") || normalized.contains("SALARY")) {
            return NotificationType.PAYROLL;
        }
        if (normalized.contains("CARE") || normalized.contains("CRM") || normalized.contains("RECALL")) {
            return NotificationType.CUSTOMER_CARE;
        }
        return NotificationType.SYSTEM;
    }
}
