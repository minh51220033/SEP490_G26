package com.cvdcms.entity;

import com.cvdcms.entity.enums.ShiftCode;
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
        name = "staff_shifts",
        indexes = {
                @Index(name = "idx_shifts_branch_date", columnList = "branch_id, shift_date, shift_code"),
                @Index(name = "idx_shifts_staff_date", columnList = "staff_id, shift_date"),
                @Index(name = "idx_shifts_room", columnList = "room_resource_id"),
                @Index(name = "idx_shifts_chair", columnList = "chair_resource_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class StaffShift {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "shift_id")
    private Long shiftId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_id", nullable = false)
    private StaffProfile staff;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_shift_id")
    private WorkShift workShift;

    @Column(name = "room_resource_id")
    private Long roomResourceId;

    @Column(name = "chair_resource_id")
    private Long chairResourceId;

    @Column(name = "shift_date", nullable = false)
    private LocalDate shiftDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "shift_code", nullable = false, length = 20)
    private ShiftCode shiftCode = ShiftCode.MORNING;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaced_from_staff_id")
    private StaffProfile replacedFromStaff;

    @Column(name = "actual_check_in")
    private LocalDateTime actualCheckIn;

    @Column(name = "actual_check_out")
    private LocalDateTime actualCheckOut;

    @Column(name = "attendance_status", nullable = false, length = 30)
    private String attendanceStatus = "SCHEDULED";

    @Column(name = "status", nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "notes", length = 255)
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
