package com.cvdcms.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DoctorShiftReplacementLogView {
    private Long replacementLogId;
    private Long branchId;
    private LocalDate workDate;
    private ShiftRef shift;
    private RoomRef room;
    private StaffRef replacedForStaff;
    private StaffRef replacementStaff;
    private Long originalShiftAssignmentId;
    private Long replacementShiftAssignmentId;
    private Long leaveRequestId;
    private Boolean roomPermissionOverridden;
    private Boolean isEmergency;
    private Integer transferredAppointmentCount;
    private Integer needsReassignmentCount;
    private String replacementReason;
    private UserRef replacedByUser;
    private LocalDateTime replacedAt;

    public record ShiftRef(Long shiftId, String shiftName) {}
    public record RoomRef(Long roomId, String roomCode) {}
    public record StaffRef(Long staffId, String fullName) {}
    public record UserRef(Long userId, String username) {}
}
