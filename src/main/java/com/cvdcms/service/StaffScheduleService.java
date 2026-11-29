package com.cvdcms.service;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffBranchAssignment;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffSchedule;
import com.cvdcms.entity.WorkShift;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.ScheduleStatus;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffBranchAssignmentRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.StaffScheduleRepository;
import com.cvdcms.repository.AttendanceRecordRepository;
import com.cvdcms.repository.LeaveRequestRepository;
import com.cvdcms.entity.enums.LeaveStatus;
import com.cvdcms.entity.AttendanceRecord;
import com.cvdcms.entity.LeaveRequest;
import java.util.Locale;
import java.util.Optional;
import com.cvdcms.repository.WorkShiftRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// FT33 - Phân ca làm việc theo tuần & chi nhánh (SCR-33.1, SCR-33.3).
@Service
public class StaffScheduleService {

    private final WorkShiftRepository shiftRepository;
    private final StaffScheduleRepository scheduleRepository;
    private final StaffBranchAssignmentRepository assignmentRepository;
    private final StaffProfileRepository staffRepository;
    private final BranchRepository branchRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    @Autowired(required = false)
    private com.cvdcms.repository.AppointmentRepository appointmentRepository;

    @Autowired(required = false)
    private com.cvdcms.repository.DoctorShiftAssignmentRepository doctorShiftAssignmentRepository;

    @Autowired(required = false)
    private DoctorShiftAssignmentService doctorShiftAssignmentService;

    public StaffScheduleService(WorkShiftRepository shiftRepository,
                                StaffScheduleRepository scheduleRepository,
                                StaffBranchAssignmentRepository assignmentRepository,
                                StaffProfileRepository staffRepository,
                                BranchRepository branchRepository,
                                AttendanceRecordRepository attendanceRepository,
                                LeaveRequestRepository leaveRequestRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.shiftRepository = shiftRepository;
        this.scheduleRepository = scheduleRepository;
        this.assignmentRepository = assignmentRepository;
        this.staffRepository = staffRepository;
        this.branchRepository = branchRepository;
        this.attendanceRepository = attendanceRepository;
    }

    // Thứ Hai của tuần chứa ngày được chọn.
    public static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // ===================== CA LÀM VIỆC =====================

    // Chi nhánh chưa có ca nào -> tạo 3 ca chuẩn Sáng / Chiều / Tối.
    @Transactional
    public List<WorkShift> getShifts(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        if (shiftRepository.countByBranchBranchId(branchId) == 0) {
            createShift(branch, "SANG", "Ca sáng", LocalTime.of(8, 0), LocalTime.of(12, 0));
            createShift(branch, "CHIEU", "Ca chiều", LocalTime.of(13, 30), LocalTime.of(17, 30));
            createShift(branch, "TOI", "Ca tối", LocalTime.of(18, 0), LocalTime.of(20, 30));
        }
        return shiftRepository.findByBranchBranchIdAndIsActiveTrueOrderByStartTimeAsc(branchId);
    }

    private void createShift(Branch branch, String code, String name, LocalTime start, LocalTime end) {
        WorkShift s = new WorkShift();
        s.setBranch(branch);
        s.setShiftCode(code);
        s.setShiftName(name);
        s.setStartTime(start);
        s.setEndTime(end);
        s.setIsActive(true);
        shiftRepository.save(s);
    }

    // ===================== SCR-33.1: MA TRẬN TUẦN =====================

    // Ma trận: ngày -> (shiftId -> danh sách lịch).
    @Transactional(readOnly = true)
    public Map<LocalDate, Map<Long, List<StaffSchedule>>> buildWeekMatrix(Long branchId,
                                                                        LocalDate monday,
                                                                        List<WorkShift> shifts) {
        Map<LocalDate, Map<Long, List<StaffSchedule>>> matrix = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            Map<Long, List<StaffSchedule>> row = new LinkedHashMap<>();
            for (WorkShift sh : shifts) {
                row.put(sh.getShiftId(), new ArrayList<>());
            }
            matrix.put(monday.plusDays(i), row);
        }
        for (StaffSchedule s : scheduleRepository.findByBranchAndRange(branchId, monday, monday.plusDays(6))) {
            if (s.getStatus() == ScheduleStatus.CANCELLED) {
                continue;
            }
            Map<Long, List<StaffSchedule>> row = matrix.get(s.getWorkDate());
            if (row != null && row.containsKey(s.getShift().getShiftId())) {
                row.get(s.getShift().getShiftId()).add(s);
            }
        }
        return matrix;
    }

    // Nhân sự đang được phân công đang hiệu lực tại chi nhánh (để chọn xếp ca).
    @Transactional(readOnly = true)
    public List<StaffBranchAssignment> getAssignableStaff(Long branchId) {
        List<StaffBranchAssignment> result = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        LocalDate today = LocalDate.now();
        for (StaffBranchAssignment a : assignmentRepository.findByBranchAndStatus(branchId, AssignmentStatus.ACTIVE)) {
            boolean notExpired = (a.getStartDate() == null || !a.getStartDate().isAfter(today))
                    && (a.getEndDate() == null || !a.getEndDate().isBefore(today));
            boolean isOperationalRole = a.getRole() != null
                    && !"ADMIN".equalsIgnoreCase(a.getRole().getRoleName())
                    && !"ROLE_ADMIN".equalsIgnoreCase(a.getRole().getRoleName());
            if (notExpired && isOperationalRole && a.getStaff().getStatus() == StaffStatus.ACTIVE && seen.add(a.getStaff().getStaffId())) {
                result.add(a);
            }
        }
        return result;
    }

    // ===================== XẾP / HỦY CA =====================

    @Transactional
    public void assign(Long branchId, Long staffId, Long shiftId, LocalDate workDate, String note) {
        if (workDate == null || workDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể xếp ca cho ngày đã qua.");
        }
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        StaffProfile staff = staffRepository.lockById(staffId)
                .or(() -> staffRepository.findById(staffId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân viên."));
        WorkShift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca làm việc."));

        if (shift.getBranch() != null && !shift.getBranch().getBranchId().equals(branchId)) {
            throw new IllegalArgumentException("Ca làm việc không thuộc chi nhánh đã chọn.");
        }
        if (staff.getStatus() != StaffStatus.ACTIVE) {
            throw new IllegalArgumentException("Nhân viên không ở trạng thái đang làm việc.");
        }
        if (!assignmentRepository.hasActiveAssignment(staffId, branchId, AssignmentStatus.ACTIVE)) {
            throw new IllegalArgumentException("Nhân viên chưa được phân công làm việc tại chi nhánh này.");
        }
        boolean isStaffAdmin = assignmentRepository.findByStaffStaffIdAndStatus(staffId, AssignmentStatus.ACTIVE)
                .stream()
                .anyMatch(a -> a.getRole() != null && ("ADMIN".equalsIgnoreCase(a.getRole().getRoleName()) || "ROLE_ADMIN".equalsIgnoreCase(a.getRole().getRoleName())));
        if (isStaffAdmin) {
            throw new IllegalArgumentException("Không thể xếp ca làm việc cho nhân sự có vai trò Quản trị hệ thống.");
        }
        // FT42: Chặn phân ca nếu nhân sự/bác sĩ đã được phê duyệt nghỉ phép
        boolean isOnApprovedLeave = leaveRequestRepository.existsOverlapping(
                staffId, workDate, workDate, shiftId, List.of(LeaveStatus.APPROVED)
        );
        if (isOnApprovedLeave) {
            throw new IllegalArgumentException(staff.getFullName() + " (" + staff.getStaffCode()
                    + ") đã được phê duyệt nghỉ phép vào ngày " + workDate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + ". Không thể phân ca làm việc vào ngày nghỉ phép!");
        }

        // Chống xếp trùng giờ & kiểm tra giới hạn 12h/ngày theo Điều 105 & 107 Bộ luật Lao động.
        LocalTime newStart = shift.getStartTime();
        LocalTime newEnd = shift.getEndTime();
        long newShiftMinutes = (newStart != null && newEnd != null) ? Duration.between(newStart, newEnd).toMinutes() : 0;
        if (newShiftMinutes <= 0 || newShiftMinutes > WorkShiftService.MAX_SHIFT_MINUTES) {
            throw new IllegalArgumentException("Không thể phân ca '" + shift.getShiftName()
                    + "' vì thời lượng vượt quá 12 giờ/ngày theo Điều 105 & 107 Bộ luật Lao động.");
        }

        List<StaffSchedule> existingSchedules = scheduleRepository
                .findByStaffStaffIdAndWorkDateAndStatusNot(staffId, workDate, ScheduleStatus.CANCELLED);

        long existingMinutes = 0;
        for (StaffSchedule ex : existingSchedules) {
            WorkShift exShift = ex.getShift();
            LocalTime exStart = exShift.getStartTime();
            LocalTime exEnd = exShift.getEndTime();

            // Hai khoảng thời gian [start, end] giao nhau khi: newStart < exEnd && newEnd > exStart
            if (newStart.isBefore(exEnd) && newEnd.isAfter(exStart)) {
                String timeRange = exStart + " - " + exEnd;
                if (ex.getBranch().getBranchId().equals(branchId)) {
                    throw new IllegalArgumentException("Nhân viên đã được xếp vào \"" + exShift.getShiftName()
                            + "\" (" + timeRange + ") tại chi nhánh này.");
                } else {
                    throw new IllegalArgumentException("Nhân viên đã có lịch làm việc tại chi nhánh \""
                            + ex.getBranch().getBranchName() + "\" trong ca \"" + exShift.getShiftName()
                            + "\" (" + timeRange + "). Không thể xếp trùng giờ ở hai chi nhánh.");
                }
            }
            if (exStart != null && exEnd != null && exEnd.isAfter(exStart)) {
                existingMinutes += Duration.between(exStart, exEnd).toMinutes();
            }
        }

        if (existingMinutes + newShiftMinutes > WorkShiftService.MAX_SHIFT_MINUTES) {
            throw new IllegalArgumentException("Theo Điều 107 Bộ luật Lao động, tổng thời giờ làm việc của nhân sự trong ngày "
                    + workDate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + " không được vượt quá 12 giờ (kể cả làm thêm giờ).");
        }

        StaffSchedule s = new StaffSchedule();
        s.setStaff(staff);
        s.setBranch(branch);
        s.setShift(shift);
        s.setWorkDate(workDate);
        s.setStatus(ScheduleStatus.SCHEDULED);
        s.setNote(note == null || note.isBlank() ? null : note.trim());
        scheduleRepository.save(s);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean remove(Long scheduleId) {
        StaffSchedule s = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lịch phân ca."));
        if (s.getWorkDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể xóa ca đã qua.");
        }
        Long staffId = s.getStaff() != null ? s.getStaff().getStaffId() : null;
        if (staffId != null) {
            // Global lock hierarchy: StaffProfile -> StaffSchedule -> Appointment
            staffRepository.lockById(staffId);
            scheduleRepository.lockDoctorSchedulesForDate(staffId, s.getWorkDate(), ScheduleStatus.SCHEDULED);
            s = scheduleRepository.findById(scheduleId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lịch phân ca."));
        }

        if (s.getStatus() == ScheduleStatus.SCHEDULED && appointmentRepository != null && staffId != null) {
            List<com.cvdcms.entity.Appointment> activeAppts = appointmentRepository.findAffectedAppointments(
                    staffId, s.getWorkDate(), s.getWorkDate(),
                    List.of(com.cvdcms.entity.enums.AppointmentStatus.PENDING,
                            com.cvdcms.entity.enums.AppointmentStatus.CONFIRMED,
                            com.cvdcms.entity.enums.AppointmentStatus.CHECKED_IN));
            if (activeAppts != null && !activeAppts.isEmpty()) {
                Long branchId = s.getBranch() != null ? s.getBranch().getBranchId() : null;
                Long removedScheduleId = s.getScheduleId();
                List<StaffSchedule> remainingScheduled = scheduleRepository.findDoctorSchedulesForDate(
                                staffId, s.getWorkDate(), ScheduleStatus.SCHEDULED).stream()
                        .filter(other -> !other.getScheduleId().equals(removedScheduleId))
                        .filter(other -> branchId == null || (other.getBranch() != null && branchId.equals(other.getBranch().getBranchId())))
                        .toList();
                LocalTime removedStart = s.getShift() != null ? s.getShift().getStartTime() : null;
                LocalTime removedEnd = s.getShift() != null ? s.getShift().getEndTime() : null;
                for (com.cvdcms.entity.Appointment app : activeAppts) {
                    if (branchId != null && app.getBranch() != null && !branchId.equals(app.getBranch().getBranchId())) {
                        continue;
                    }
                    LocalTime apptTime = app.getExpectedTime();
                    boolean fallsInRemoved = apptTime == null || removedStart == null || removedEnd == null
                            || (!apptTime.isBefore(removedStart) && apptTime.isBefore(removedEnd));
                    if (!fallsInRemoved) {
                        continue;
                    }
                    boolean coveredByOther = remainingScheduled.stream().anyMatch(other -> {
                        WorkShift sh = other.getShift();
                        if (sh == null || sh.getStartTime() == null || sh.getEndTime() == null) return false;
                        return apptTime == null || (!apptTime.isBefore(sh.getStartTime()) && apptTime.isBefore(sh.getEndTime()));
                    });
                    if (!coveredByOther) {
                        throw new IllegalStateException(
                                "Không thể xóa ca trực vì bác sĩ vẫn còn lịch hẹn #" + app.getAppointmentCode()
                                        + " trong khung giờ này. Vui lòng đổi bác sĩ hoặc dời lịch hẹn trước.");
                    }
                }
            }
        }

        Long currentScheduleId = s.getScheduleId();
        boolean hasOtherActiveShiftOnDay = staffId != null && scheduleRepository
                .findByStaffStaffIdAndWorkDateAndStatusNot(staffId, s.getWorkDate(), ScheduleStatus.CANCELLED)
                .stream()
                .anyMatch(other -> other.getScheduleId() != null
                        && !other.getScheduleId().equals(currentScheduleId)
                        && other.getStatus() == ScheduleStatus.SCHEDULED);
        boolean removedAttendance = false;
        // Chỉ tự động xóa bản ghi chấm công trong ngày khi nhân viên không còn ca trực nào khác trong ngày đó
        if (!hasOtherActiveShiftOnDay && staffId != null) {
            Optional<AttendanceRecord> attendanceOpt = attendanceRepository.findByStaffStaffIdAndWorkDate(
                    staffId, s.getWorkDate());
            if (attendanceOpt.isPresent()) {
                attendanceRepository.delete(attendanceOpt.get());
                removedAttendance = true;
            }
        }

        boolean hasShiftRoomHistory = false;
        if (doctorShiftAssignmentRepository != null) {
            List<com.cvdcms.entity.DoctorShiftAssignment> linkedAssignments = doctorShiftAssignmentRepository
                    .findByStaffSchedule_ScheduleIdAndStatusInOrderByShiftAssignmentIdAsc(
                            s.getScheduleId(),
                            List.of(com.cvdcms.entity.enums.DoctorShiftAssignmentStatus.values()));
            if (!linkedAssignments.isEmpty()) {
                hasShiftRoomHistory = true;
                for (com.cvdcms.entity.DoctorShiftAssignment dsa : linkedAssignments) {
                    if (dsa.getStatus() == com.cvdcms.entity.enums.DoctorShiftAssignmentStatus.ACTIVE) {
                        dsa.setStatus(com.cvdcms.entity.enums.DoctorShiftAssignmentStatus.CANCELLED);
                        dsa.syncActiveSlotKey();
                        doctorShiftAssignmentRepository.save(dsa);
                    }
                }
            }
        }

        if (hasShiftRoomHistory) {
            s.setStatus(ScheduleStatus.CANCELLED);
            scheduleRepository.save(s);
        } else {
            scheduleRepository.delete(s);
        }
        return removedAttendance;
    }

    // Sao chép lịch tuần trước sang tuần đang xem; bỏ qua ca trùng và nhân viên không còn hiệu lực.
    @Transactional
    public int copyWeek(Long branchId, LocalDate fromMonday, LocalDate toMonday) {
        int copied = 0;
        Set<Long> doctorShiftScheduleIds = new java.util.HashSet<>();
        if (doctorShiftAssignmentRepository != null && doctorShiftAssignmentService != null) {
            for (com.cvdcms.entity.DoctorShiftAssignment src : doctorShiftAssignmentRepository
                    .findByBranchAndDateRangeWithDetails(branchId, fromMonday, fromMonday.plusDays(6))) {
                if (src.getStaffSchedule() != null && src.getStaffSchedule().getScheduleId() != null) {
                    doctorShiftScheduleIds.add(src.getStaffSchedule().getScheduleId());
                }
                if (src.getStatus() != com.cvdcms.entity.enums.DoctorShiftAssignmentStatus.ACTIVE) {
                    continue;
                }
                LocalDate target = toMonday.plusDays(java.time.temporal.ChronoUnit.DAYS.between(fromMonday, src.getWorkDate()));
                if (target.isBefore(LocalDate.now())) {
                    continue;
                }
                try {
                    doctorShiftAssignmentService.assignDoctorsToRoomIsolated(
                            branchId,
                            target,
                            src.getShift().getShiftId(),
                            src.getRoom().getRoomId(),
                            src.getChair() != null ? src.getChair().getChairId() : null,
                            List.of(src.getStaff().getStaffId()),
                            null,
                            src.getNote(),
                            null);
                    copied++;
                } catch (IllegalArgumentException | IllegalStateException ignored) {
                    // Trùng ca, hết quyền phòng hoặc nghỉ phép -> bỏ qua
                }
            }
        }
        for (StaffSchedule src : scheduleRepository.findByBranchAndRange(branchId, fromMonday, fromMonday.plusDays(6))) {
            if (src.getStatus() != ScheduleStatus.SCHEDULED) {
                continue;
            }
            if (src.getScheduleId() != null && doctorShiftScheduleIds.contains(src.getScheduleId())) {
                continue;
            }
            LocalDate target = toMonday.plusDays(java.time.temporal.ChronoUnit.DAYS.between(fromMonday, src.getWorkDate()));
            if (target.isBefore(LocalDate.now())) {
                continue;
            }
            try {
                assign(branchId, src.getStaff().getStaffId(), src.getShift().getShiftId(), target, src.getNote());
                copied++;
            } catch (IllegalArgumentException | IllegalStateException ignored) {
                // Trùng ca hoặc nhân viên không còn phù hợp -> bỏ qua.
            }
        }
        return copied;
    }

    // ===================== SCR-33.3: LỊCH CÁ NHÂN =====================

    @Transactional(readOnly = true)
    public StaffProfile findStaffByUserId(Long userId) {
        return staffRepository.findByUserUserId(userId).orElse(null);
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<StaffSchedule>> getMyWeek(Long staffId, LocalDate monday) {
        Map<LocalDate, List<StaffSchedule>> week = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            week.put(monday.plusDays(i), new ArrayList<>());
        }
        for (StaffSchedule s : scheduleRepository.findByStaffAndRange(staffId, monday, monday.plusDays(6))) {
            week.get(s.getWorkDate()).add(s);
        }
        return week;
    }

    // ===================== API: BÁC SĨ KHẢ DỤNG =====================

    // Bác sĩ có ca SCHEDULED tại chi nhánh trong ngày (bàn giao cho luồng đặt lịch).
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAvailableDoctors(Long branchId, LocalDate date) {
        Set<Long> doctorIds = new LinkedHashSet<>();
        for (StaffBranchAssignment a : assignmentRepository.findByBranchAndStatus(branchId, AssignmentStatus.ACTIVE)) {
            if (a.getStartDate() != null && a.getStartDate().isAfter(date)) continue;
            if (a.getEndDate() != null && a.getEndDate().isBefore(date)) continue;
            if (a.getStaff() == null || a.getStaff().getStatus() != StaffStatus.ACTIVE) continue;
            if (a.getRole() != null && Boolean.TRUE.equals(a.getRole().getIsActive()) && a.getRole().getRoleName() != null) {
                String rUpper = a.getRole().getRoleName().trim().toUpperCase(Locale.ROOT);
                if (rUpper.contains("BAC_SI") || rUpper.contains("DOCTOR") || rUpper.contains("BÁC SĨ")) {
                    doctorIds.add(a.getStaff().getStaffId());
                }
            }
        }
        List<LeaveRequest> approvedLeaves = leaveRequestRepository.findApprovedOn(branchId, date, LeaveStatus.APPROVED);
        List<Map<String, Object>> result = new ArrayList<>();
        for (StaffSchedule s : scheduleRepository.findByBranchAndDateAndStatus(branchId, date, ScheduleStatus.SCHEDULED)) {
            if (s.getStaff() == null || !doctorIds.contains(s.getStaff().getStaffId())) {
                continue;
            }
            WorkShift shift = s.getShift();
            if (shift == null || !Boolean.TRUE.equals(shift.getIsActive())) {
                continue;
            }
            boolean onLeave = approvedLeaves.stream().anyMatch(l ->
                    l.getStaff() != null && s.getStaff().getStaffId().equals(l.getStaff().getStaffId())
                            && (l.getShift() == null || l.getShift().getShiftId().equals(shift.getShiftId())));
            if (onLeave) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("staffId", s.getStaff().getStaffId());
            m.put("staffCode", s.getStaff().getStaffCode());
            m.put("fullName", s.getStaff().getFullName());
            m.put("specialty", s.getStaff().getSpecialty());
            m.put("shiftId", shift.getShiftId());
            m.put("shiftName", shift.getShiftName());
            m.put("startTime", shift.getStartTime().toString());
            m.put("endTime", shift.getEndTime().toString());
            result.add(m);
        }
        return result;
    }
}
