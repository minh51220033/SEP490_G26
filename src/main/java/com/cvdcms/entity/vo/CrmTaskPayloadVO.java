package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CrmTaskPayloadVO {

    // --- CustomerCare fields ---
    private String legacyCareTaskType;
    private Long visitId;
    private Long prescriptionId;
    private Long escalatedToDoctorId;
    private String escalatedToDoctorName;
    private LocalDateTime escalatedAt;
    private Long escalatedByUserId;
    private String escalationReason;
    private String doctorResponse;
    private Long leaveRequestId;
    private Long installmentId;
    private String reminderStage;
    private LocalDateTime lastRemindedAt;

    // --- BookingConsultation fields ---
    private String requestKey;
    private String convertRequestKey;
    private String guestName;
    private String guestPhone;
    private Long preferredDoctorId;
    private String preferredDoctorName;
    private Long serviceId;
    private String serviceName;
    private LocalDate preferredDate;
    private String preferredSession;
    private LocalTime preferredTime;
    private Long handledByUserId;
    private String handledByUserName;
    private LocalDateTime claimedAt;
    private LocalDateTime lastContactedAt;
    private LocalDateTime convertedAt;
    private LocalDateTime closedAt;
    private String closeReason;
    private LocalDateTime updatedAt;

    // --- PatientTransfer fields ---
    private Long fromAccountId;
    private String targetEmail;
    private Long targetAccountId;
    private String ownerCodeHash;
    private String targetCodeHash;
    private LocalDateTime expiresAt;
    private Integer attemptCount;
}
