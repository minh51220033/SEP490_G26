package com.cvdcms.entity.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Locale;

public enum LabExternalStatus {
    SENT,
    PROCESSING,
    RESULT_RECEIVED,
    REJECTED;

    @JsonCreator
    public static LabExternalStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "SENT" -> SENT;
            case "PROCESSING" -> PROCESSING;
            case "RESULT_RECEIVED", "DELIVERED", "FITTED_SUCCESS" -> RESULT_RECEIVED;
            case "REJECTED", "RETURNED" -> REJECTED;
            default -> null;
        };
    }
}
