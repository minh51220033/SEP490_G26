package com.cvdcms.entity;

import com.cvdcms.entity.enums.AppointmentResourceStatus;
import com.cvdcms.entity.enums.AppointmentSource;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.entity.vo.AppointmentSchedulingSnapshotVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Entity
@Table(
        name = "appointments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_appts_code", columnNames = "appointment_code")
        },
        indexes = {
                @Index(name = "idx_appts_branch_date_status", columnList = "branch_id, appointment_date, status"),
                @Index(name = "idx_appts_doctor_date", columnList = "doctor_id, appointment_date"),
                @Index(name = "idx_appts_patient", columnList = "patient_id"),
                @Index(name = "idx_appts_room_date", columnList = "room_resource_id, appointment_date")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "appointment_id")
    private Long appointmentId;

    @Column(name = "appointment_code", nullable = false, length = 40, unique = true)
    private String appointmentCode;

    @Column(name = "booking_group_code", length = 40)
    private String bookingGroupCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id")
    private StaffProfile doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_resource_id")
    private ClinicResource assignedRoom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chair_resource_id")
    private ClinicResource assignedChair;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate appointmentDate;

    @Column(name = "expected_time")
    private LocalTime expectedTime;

    @Column(name = "expected_end_time")
    private LocalTime expectedEndTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 40)
    private AppointmentSource source = AppointmentSource.ONLINE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AppointmentStatus status = AppointmentStatus.PENDING;

    @Column(name = "cancelled_by_user_id")
    private Long cancelledBy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "scheduling_snapshot_json", columnDefinition = "JSON")
    private AppointmentSchedulingSnapshotVO schedulingSnapshot;

    @Column(name = "initial_symptoms", columnDefinition = "TEXT")
    private String initialSymptoms;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private AppointmentStatus originalStatus;

    @Transient
    public AppointmentSchedulingSnapshotVO getOrCreateSchedulingSnapshot() {
        if (this.schedulingSnapshot == null) {
            this.schedulingSnapshot = new AppointmentSchedulingSnapshotVO();
        }
        return this.schedulingSnapshot;
    }

    @Transient
    public PreferredSession getPreferredSession() {
        if (this.schedulingSnapshot != null
                && this.schedulingSnapshot.getSession() != null
                && this.schedulingSnapshot.getSession() != PreferredSession.ANY) {
            return this.schedulingSnapshot.getSession();
        }
        if (this.expectedTime != null) {
            int hour = this.expectedTime.getHour();
            if (hour < 12) return PreferredSession.MORNING;
            if (hour < 18) return PreferredSession.AFTERNOON;
            return PreferredSession.EVENING;
        }
        return PreferredSession.ANY;
    }

    public void setPreferredSession(PreferredSession preferredSession) {
        getOrCreateSchedulingSnapshot().setSession(
                preferredSession != null ? preferredSession : PreferredSession.ANY);
    }

    @Transient
    public Integer getDurationMinutes() {
        return this.schedulingSnapshot != null && this.schedulingSnapshot.getDurationMinutes() != null
                ? this.schedulingSnapshot.getDurationMinutes()
                : 30;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        getOrCreateSchedulingSnapshot().setDurationMinutes(
                durationMinutes != null ? durationMinutes : 30);
    }

    @Transient
    public Integer getPreparationDurationMinutes() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getPrepMinutes() : null;
    }

    public void setPreparationDurationMinutes(Integer preparationDurationMinutes) {
        getOrCreateSchedulingSnapshot().setPrepMinutes(preparationDurationMinutes);
    }

    @Transient
    public Integer getProcedureDurationMinutes() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getProcMinutes() : null;
    }

    public void setProcedureDurationMinutes(Integer procedureDurationMinutes) {
        getOrCreateSchedulingSnapshot().setProcMinutes(procedureDurationMinutes);
    }

    @Transient
    public Integer getTurnoverDurationMinutes() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getTurnoverMinutes() : null;
    }

    public void setTurnoverDurationMinutes(Integer turnoverDurationMinutes) {
        getOrCreateSchedulingSnapshot().setTurnoverMinutes(turnoverDurationMinutes);
    }

    @Transient
    public Boolean getIsDoctorRequested() {
        return this.schedulingSnapshot != null && Boolean.TRUE.equals(this.schedulingSnapshot.getIsDoctorRequested());
    }

    public void setIsDoctorRequested(Boolean isDoctorRequested) {
        getOrCreateSchedulingSnapshot().setIsDoctorRequested(Boolean.TRUE.equals(isDoctorRequested));
    }

    @Transient
    public Boolean getIsRoomExclusiveSnapshot() {
        return this.schedulingSnapshot != null && Boolean.TRUE.equals(this.schedulingSnapshot.getRoomExclusive());
    }

    public void setIsRoomExclusiveSnapshot(Boolean isRoomExclusiveSnapshot) {
        getOrCreateSchedulingSnapshot().setRoomExclusive(Boolean.TRUE.equals(isRoomExclusiveSnapshot));
    }

    @Transient
    public Boolean getDoctorRequiredInPrepSnapshot() {
        return this.schedulingSnapshot != null && Boolean.TRUE.equals(this.schedulingSnapshot.getDoctorRequiredInPrep());
    }

    public void setDoctorRequiredInPrepSnapshot(Boolean doctorRequiredInPrepSnapshot) {
        getOrCreateSchedulingSnapshot().setDoctorRequiredInPrep(Boolean.TRUE.equals(doctorRequiredInPrepSnapshot));
    }

    @Transient
    public Boolean getDoctorRequiredInTurnoverSnapshot() {
        return this.schedulingSnapshot != null && Boolean.TRUE.equals(this.schedulingSnapshot.getDoctorRequiredInTurnover());
    }

    public void setDoctorRequiredInTurnoverSnapshot(Boolean doctorRequiredInTurnoverSnapshot) {
        getOrCreateSchedulingSnapshot().setDoctorRequiredInTurnover(Boolean.TRUE.equals(doctorRequiredInTurnoverSnapshot));
    }

    @Transient
    public Boolean getOverlapWarningAcknowledged() {
        return this.schedulingSnapshot != null && Boolean.TRUE.equals(this.schedulingSnapshot.getOverlapWarning());
    }

    public void setOverlapWarningAcknowledged(Boolean overlapWarningAcknowledged) {
        getOrCreateSchedulingSnapshot().setOverlapWarning(Boolean.TRUE.equals(overlapWarningAcknowledged));
    }

    @Transient
    public String getOverlapWarningNote() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getOverlapWarningNote() : null;
    }

    public void setOverlapWarningNote(String overlapWarningNote) {
        getOrCreateSchedulingSnapshot().setOverlapWarningNote(overlapWarningNote);
    }

    @Transient
    public Integer getRescheduleCount() {
        return this.schedulingSnapshot != null && this.schedulingSnapshot.getRescheduleCount() != null
                ? this.schedulingSnapshot.getRescheduleCount()
                : 0;
    }

    public void setRescheduleCount(Integer rescheduleCount) {
        getOrCreateSchedulingSnapshot().setRescheduleCount(rescheduleCount != null ? rescheduleCount : 0);
    }

    @Transient
    public String getCancelReason() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getCancelReason() : null;
    }

    public void setCancelReason(String cancelReason) {
        getOrCreateSchedulingSnapshot().setCancelReason(cancelReason);
    }

    @Transient
    public LocalDateTime getCancelledAt() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getCancelledAt() : null;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        getOrCreateSchedulingSnapshot().setCancelledAt(cancelledAt);
    }

    @Transient
    public AppointmentResourceStatus getResourceStatus() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getResourceStatus() : null;
    }

    public void setResourceStatus(AppointmentResourceStatus resourceStatus) {
        getOrCreateSchedulingSnapshot().setResourceStatus(resourceStatus);
    }

    @Transient
    public String getResourceConflictNote() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getResourceConflictNote() : null;
    }

    public void setResourceConflictNote(String resourceConflictNote) {
        getOrCreateSchedulingSnapshot().setResourceConflictNote(resourceConflictNote);
    }

    @Transient
    public String getRequestKey() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getRequestKey() : null;
    }

    public void setRequestKey(String requestKey) {
        getOrCreateSchedulingSnapshot().setRequestKey(requestKey);
    }

    @Transient
    public String getInternalNote() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getInternalNote() : null;
    }

    public void setInternalNote(String internalNote) {
        getOrCreateSchedulingSnapshot().setInternalNote(internalNote);
    }

    @Transient
    public String getGuestName() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getGuestName() : null;
    }

    public void setGuestName(String guestName) {
        getOrCreateSchedulingSnapshot().setGuestName(guestName);
    }

    @Transient
    public String getGuestPhone() {
        return this.schedulingSnapshot != null ? this.schedulingSnapshot.getGuestPhone() : null;
    }

    public void setGuestPhone(String guestPhone) {
        getOrCreateSchedulingSnapshot().setGuestPhone(guestPhone);
    }

    @Transient
    public List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> getReservations() {
        return getOrCreateSchedulingSnapshot().getReservationsSafe();
    }

    public void setReservations(List<AppointmentSchedulingSnapshotVO.ResourceReservationVO> reservations) {
        getOrCreateSchedulingSnapshot().setReservations(reservations);
    }

    @Transient
    public String getNotes() {
        return null;
    }

    public void setNotes(String notes) {
        // Compatibility no-op for notes
    }

    @PostLoad
    public void postLoad() {
        this.originalStatus = this.status;
    }

    @PostPersist
    public void postPersist() {
        this.originalStatus = this.status;
    }

    @PostUpdate
    public void postUpdate() {
        this.originalStatus = this.status;
    }

    @PrePersist
    public void prePersist() {
        if (this.appointmentCode == null || this.appointmentCode.isEmpty()) {
            this.appointmentCode = "LH" + System.currentTimeMillis();
        }
        syncExpectedEndTime();
        if (this.originalStatus == null) {
            this.originalStatus = this.status;
        }
    }

    @PreUpdate
    public void preUpdate() {
        if (this.originalStatus == AppointmentStatus.PENDING && this.status == AppointmentStatus.CHECKED_IN) {
            throw new IllegalStateException("Vi phạm quy tắc chuyển trạng thái: Không thể chuyển trực tiếp từ PENDING sang CHECKED_IN. Bắt buộc phải qua CONFIRMED.");
        }
        syncExpectedEndTime();
    }

    public void syncExpectedEndTime() {
        if (this.expectedTime != null) {
            Integer durVal = getDurationMinutes();
            int dur = (durVal != null && durVal > 0) ? durVal : 30;
            this.expectedEndTime = this.expectedTime.plusMinutes(dur);
        } else {
            this.expectedEndTime = null;
        }
    }
}
