package com.cvdcms.service;

import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.SystemAuditLog;
import com.cvdcms.entity.User;
import com.cvdcms.repository.SystemAuditLogRepository;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditService {

    private static final ObjectMapper DEFAULT_MAPPER = createMapper();

    private static ObjectMapper createMapper() {
        SimpleModule timeModule = new SimpleModule();
        timeModule.addSerializer(LocalDateTime.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                gen.writeString(value != null ? value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null);
            }
        });
        timeModule.addDeserializer(LocalDateTime.class, new JsonDeserializer<>() {
            @Override
            public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getValueAsString();
                return (text == null || text.isBlank()) ? null : LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            }
        });
        timeModule.addSerializer(LocalDate.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDate value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                gen.writeString(value != null ? value.format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
            }
        });
        timeModule.addDeserializer(LocalDate.class, new JsonDeserializer<>() {
            @Override
            public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getValueAsString();
                return (text == null || text.isBlank()) ? null : LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE);
            }
        });
        return new ObjectMapper()
                .findAndRegisterModules()
                .registerModule(timeModule)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    private final SystemAuditLogRepository auditLogRepository;

    @Transactional
    public SystemAuditLog log(String entityType,
                              Long entityId,
                              String actionCode,
                              User actor,
                              Branch branch,
                              Object beforeState,
                              Object afterState,
                              Object metadata) {
        SystemAuditLog entry = new SystemAuditLog();
        entry.setEntityTable(entityType);
        entry.setEntityId(entityId != null ? entityId : 0L);
        entry.setAction(actionCode);
        entry.setUser(actor);
        entry.setBranch(branch);
        entry.setOldValuesJson(toJson(beforeState));
        entry.setNewValuesJson(toJson(afterState));
        entry.setMetadataJson(toJson(metadata));
        return auditLogRepository.save(entry);
    }

    public String toJson(Object value) {
        return serialize(value);
    }

    public <T> T fromJson(String json, Class<T> type) {
        return deserialize(json, type);
    }

    public static String serialize(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String str) {
            return str;
        }
        try {
            return DEFAULT_MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    public static <T> T deserialize(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return DEFAULT_MAPPER.readValue(json, type);
        } catch (Exception ex) {
            return null;
        }
    }

    public Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return DEFAULT_MAPPER.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Collections.emptyMap();
        }
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class AppointmentHistoryMeta {
        private Long actorUserId;
        private String oldValue;
        private String newValue;
        private String reason;
    }

    public static SystemAuditLog buildAppointmentHistory(
            Appointment appointment,
            Long actorUserId,
            String action,
            String oldValue,
            String newValue,
            String reason
    ) {
        SystemAuditLog entry = new SystemAuditLog();
        entry.setEntityTable("APPOINTMENT");
        entry.setEntityId(appointment != null && appointment.getAppointmentId() != null ? appointment.getAppointmentId() : 0L);
        entry.setAction(action != null ? action : "UPDATE");
        entry.setBranch(appointment != null ? appointment.getBranch() : null);
        if (actorUserId != null) {
            User actor = new User();
            actor.setUserId(actorUserId);
            // Note: leave transient user null to avoid detached-entity save errors; store actorUserId in metadataJson
        }
        AppointmentHistoryMeta meta = AppointmentHistoryMeta.builder()
                .actorUserId(actorUserId)
                .oldValue(oldValue)
                .newValue(newValue)
                .reason(reason)
                .build();
        entry.setMetadataJson(serialize(meta));
        return entry;
    }

    public static AppointmentHistoryMeta parseAppointmentHistory(SystemAuditLog log) {
        if (log == null) {
            return new AppointmentHistoryMeta();
        }
        AppointmentHistoryMeta meta = deserialize(log.getMetadataJson(), AppointmentHistoryMeta.class);
        return meta != null ? meta : new AppointmentHistoryMeta();
    }
}
