package com.cvdcms.entity.enums;

import java.time.LocalTime;
import java.util.Locale;

public enum ShiftCode {
    MORNING(1L, "Ca sáng", LocalTime.of(8, 0), LocalTime.of(12, 0)),
    AFTERNOON(2L, "Ca chiều", LocalTime.of(13, 30), LocalTime.of(17, 30)),
    EVENING(3L, "Ca tối", LocalTime.of(18, 0), LocalTime.of(20, 30)),
    FULL_DAY(4L, "Ca hành chính", LocalTime.of(8, 0), LocalTime.of(17, 30));

    private final long canonicalId;
    private final String defaultName;
    private final LocalTime defaultStartTime;
    private final LocalTime defaultEndTime;

    ShiftCode(long canonicalId, String defaultName, LocalTime defaultStartTime, LocalTime defaultEndTime) {
        this.canonicalId = canonicalId;
        this.defaultName = defaultName;
        this.defaultStartTime = defaultStartTime;
        this.defaultEndTime = defaultEndTime;
    }

    public long getCanonicalId() {
        return canonicalId;
    }

    public String getDefaultName() {
        return defaultName;
    }

    public LocalTime getDefaultStartTime() {
        return defaultStartTime;
    }

    public LocalTime getDefaultEndTime() {
        return defaultEndTime;
    }

    public static ShiftCode fromLegacyShiftId(Long shiftId) {
        if (shiftId == null) {
            return MORNING;
        }
        long id = shiftId;
        for (ShiftCode code : values()) {
            if (code.canonicalId == id) {
                return code;
            }
        }
        int mod = (int) Math.floorMod(id - 1, 3);
        return switch (mod) {
            case 0 -> MORNING;
            case 1 -> AFTERNOON;
            default -> EVENING;
        };
    }

    public static ShiftCode fromCodeOrName(String rawCode, String rawName, LocalTime startTime, LocalTime endTime) {
        String code = rawCode != null ? rawCode.trim().toUpperCase(Locale.ROOT) : "";
        String name = rawName != null ? rawName.trim().toUpperCase(Locale.ROOT) : "";
        if (code.equals("MORNING") || code.contains("SANG") || code.contains("AM")
                || name.contains("SÁNG") || name.contains("SANG") || name.contains("MORNING")) {
            return MORNING;
        }
        if (code.equals("AFTERNOON") || code.contains("CHIEU") || code.contains("PM")
                || name.contains("CHIỀU") || name.contains("CHIEU") || name.contains("AFTERNOON")) {
            return AFTERNOON;
        }
        if (code.equals("EVENING") || code.contains("TOI") || code.contains("EV")
                || name.contains("TỐI") || name.contains("TOI") || name.contains("EVENING") || name.contains("NIGHT")) {
            return EVENING;
        }
        if (code.equals("FULL_DAY") || code.contains("FULL") || code.contains("ALL") || code.contains("HC")
                || name.contains("CẢ NGÀY") || name.contains("HÀNH CHÍNH")) {
            return FULL_DAY;
        }
        if (startTime != null && endTime != null
                && java.time.Duration.between(startTime, endTime).toMinutes() > 360) {
            return FULL_DAY;
        }
        if (startTime != null) {
            if (startTime.isBefore(LocalTime.NOON)) {
                return MORNING;
            }
            if (startTime.isBefore(LocalTime.of(17, 30))) {
                return AFTERNOON;
            }
            return EVENING;
        }
        return MORNING;
    }
}
