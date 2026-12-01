package com.cvdcms.entity;

import com.cvdcms.entity.enums.AppointmentResourceStatus;
import com.cvdcms.entity.enums.AppointmentSource;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.PreferredSession;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
        name = "appointments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_appt_code", columnNames = "appointment_code")
        },
        indexes = {
                @Index(name = "idx_appt_branch_date", columnList = "branch_id, appointment_date, status"),
                @Index(name = "idx_appt_doctor_date_status_time", columnList = "doctor_id, appointment_date, status, expected_time, expected_end_time"),
                @Index(name = "idx_appt_noshow_scan", columnList = "status, appointment_date, expected_time")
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

    @Column(name = "appointment_code", nullable = false, length = 20, unique = true)
    private String appointmentCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id")
    private StaffProfile doctor;

    @Column(name = "is_doctor_requested", nullable = false)
    private Boolean isDoctorRequested = false;

    @Column(name = "overlap_warning_acknowledged", nullable = false)
    private Boolean overlapWarningAcknowledged = false;

    @Column(name = "overlap_warning_note", length = 500)
    private String overlapWarningNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate appointmentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_session", nullable = false, length = 20)
    private PreferredSession preferredSession = PreferredSession.ANY;

    @Column(name = "expected_time")
    private LocalTime expectedTime;

    @Column(name = "expected_end_time")
    private LocalTime expectedEndTime;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes = 30;

    @Column(name = "initial_symptoms", length = 500)
    private String initialSymptoms;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private AppointmentSource source = AppointmentSource.ONLINE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AppointmentStatus status = AppointmentStatus.PENDING;

    @Column(name = "reschedule_count", nullable = false)
    private Integer rescheduleCount = 0;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Column(name = "cancelled_by")
    private Long cancelledBy;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "preparation_duration_minutes")
    private Integer preparationDurationMinutes;

    @Column(name = "procedure_duration_minutes")
    private Integer procedureDurationMinutes;

    @Column(name = "turnover_duration_minutes")
    private Integer turnoverDurationMinutes;

    @Column(name = "is_room_exclusive_snapshot", nullable = false)
    private Boolean isRoomExclusiveSnapshot = false;

    @Column(name = "doctor_required_in_prep_snapshot", nullable = false)
    private Boolean doctorRequiredInPrepSnapshot = false;

    @Column(name = "doctor_required_in_turnover_snapshot", nullable = false)
    private Boolean doctorRequiredInTurnoverSnapshot = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_resource_id")
    private ClinicResource assignedRoom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chair_resource_id")
    private ClinicResource assignedChair;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_status", length = 30)
    private AppointmentResourceStatus resourceStatus;

    @Column(name = "resource_conflict_note", length = 500)
    private String resourceConflictNote;

    @Column(name = "booking_group_code", length = 40)
    private String bookingGroupCode;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private AppointmentStatus originalStatus;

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
            int dur = (this.durationMinutes != null && this.durationMinutes > 0) ? this.durationMinutes : 30;
            this.expectedEndTime = this.expectedTime.plusMinutes(dur);
        } else {
            this.expectedEndTime = null;
        }
    }
}
