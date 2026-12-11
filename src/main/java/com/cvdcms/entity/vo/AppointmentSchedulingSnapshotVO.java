package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.AppointmentResourceStatus;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.entity.enums.ReservationResourceType;
import com.cvdcms.entity.enums.ReservationStatus;
import com.cvdcms.entity.enums.ReservationUsageScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AppointmentSchedulingSnapshotVO {

    @Builder.Default
    private PreferredSession session = PreferredSession.ANY;

    @Builder.Default
    private Integer durationMinutes = 30;

    private Integer prepMinutes;
    private Integer procMinutes;
    private Integer turnoverMinutes;

    @Builder.Default
    private Boolean isDoctorRequested = false;

    @Builder.Default
    private Boolean roomExclusive = false;

    @Builder.Default
    private Boolean doctorRequiredInPrep = false;

    @Builder.Default
    private Boolean doctorRequiredInTurnover = false;

    @Builder.Default
    private Boolean overlapWarning = false;

    private String overlapWarningNote;

    @Builder.Default
    private Integer rescheduleCount = 0;

    private String cancelReason;
    private LocalDateTime cancelledAt;

    private AppointmentResourceStatus resourceStatus;
    private String resourceConflictNote;

    private String requestKey;
    private String internalNote;
    private String guestName;
    private String guestPhone;

    @Builder.Default
    private List<ResourceReservationVO> reservations = new ArrayList<>();

    @JsonIgnore
    public List<ResourceReservationVO> getReservationsSafe() {
        if (this.reservations == null) {
            this.reservations = new ArrayList<>();
        }
        return this.reservations;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ResourceReservationVO {
        private Long reservationId;
        private ReservationResourceType resourceType;
        private Long resourceId;
        private ReservationUsageScope usageScope;
        @Builder.Default
        private Boolean isRoomExclusive = false;
        private LocalDateTime startAt;
        private LocalDateTime endAt;
        @Builder.Default
        private ReservationStatus status = ReservationStatus.RESERVED;
        private String releasedReason;
        private LocalDateTime releasedAt;
    }
}
