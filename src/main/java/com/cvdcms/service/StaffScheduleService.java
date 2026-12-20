package com.cvdcms.service;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.LeaveRequest;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.LeaveStatus;
import com.cvdcms.entity.enums.ScheduleStatus;
import com.cvdcms.entity.enums.ShiftCode;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.repository.AppointmentRepository;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.LeaveRequestRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.security.RbacCatalog;
import com.cvdcms.service.StaffProfileService.StaffBranchAssignmentView;
import com.cvdcms.service.WorkShiftService.WorkShiftView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

// FT33 - Phân ca làm việc theo tuần & chi nhánh (SCR-33.1, SCR-33.3) trên bảng staff_shifts.
@Service
public class StaffScheduleService {

    public record CopyWeekReport(int copied, int skipped, int activeSources, List<String> reasons) {
        public String summaryReasons() {
            if (reasons == null || reasons.isEmpty()) {
                return "";
            }
            return reasons.stream().limit(3).collect(java.util.stream.Collectors.joining("; "));
        }
    }

    public static final class StaffScheduleView {
        private Long scheduleId;
        private StaffProfile staff;
        private Branch branch;
        private LocalDate workDate;
        private WorkShiftView shift;
        private ScheduleStatus status = ScheduleStatus.SCHEDULED;
        private String note;
        private java.time.LocalDateTime createdAt;

        public Long getScheduleId() { return scheduleId; }
        public void setScheduleId(Long scheduleId) { this.scheduleId = scheduleId; }
        public StaffProfile getStaff() { return staff; }
        public void setStaff(StaffProfile staff) { this.staff = staff; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public LocalDate getWorkDate() { return workDate; }
        public void setWorkDate(LocalDate workDate) { this.workDate = workDate; }
        public WorkShiftView getShift() { return shift; }
        public void setShift(WorkShiftView shift) { this.shift = shift; }
        public ScheduleStatus getStatus() { return status; }
        public void setStatus(ScheduleStatus status) { this.status = status; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
        public java.time.LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(java.time.LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    private final StaffShiftRepository staffShiftRepository;
    private final StaffProfileRepository staffRepository;
    private final BranchRepository branchRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    @Autowired(required = false)
    private AppointmentRepository appointmentRepository;

    @Autowired(required = false)
    private DoctorShiftAssignmentService doctorShiftAssignmentService;

    @Autowired(required = false)
    private WorkShiftService workShiftService;

    @Autowired(required = false)
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    public StaffScheduleService(StaffShiftRepository staffShiftRepository,
                                StaffProfileRepository staffRepository,
                                BranchRepository branchRepository,
                                LeaveRequestRepository leaveRequestRepository) {
        this.staffShiftRepository = staffShiftRepository;
        this.staffRepository = staffRepository;
        this.branchRepository = branchRepository;
        this.leaveRequestRepository = leaveRequestRepository;
    }

    public static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // ===================== CA LÀM VIỆC =====================

    @Transactional
    public List<WorkShiftView> getShifts(Long branchId) {
        if (workShiftService != null) {
            return workShiftService.getShiftsByBranch(branchId).stream()
                    .filter(s -> Boolean.TRUE.equals(s.getIsActive()))
                    .toList();
        }
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        return List.of(
                buildShiftView(branch, ShiftCode.MORNING, ShiftCode.MORNING.getDefaultStartTime(), ShiftCode.MORNING.getDefaultEndTime()),
                buildShiftView(branch, ShiftCode.AFTERNOON, ShiftCode.AFTERNOON.getDefaultStartTime(), ShiftCode.AFTERNOON.getDefaultEndTime()),
                buildShiftView(branch, ShiftCode.EVENING, ShiftCode.EVENING.getDefaultStartTime(), ShiftCode.EVENING.getDefaultEndTime())
        );
    }

    // ===================== SCR-33.1: MA TRẬN TUẦN =====================

    @Transactional(readOnly = true)
    public Map<LocalDate, Map<Long, List<StaffScheduleView>>> buildWeekMatrix(Long branchId,
                                                                          LocalDate monday,
                                                                          List<WorkShiftView> shifts) {
        Map<LocalDate, Map<Long, List<StaffScheduleView>>> matrix = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            Map<Long, List<StaffScheduleView>> row = new LinkedHashMap<>();
            for (WorkShiftView sh : shifts) {
                row.put(sh.getShiftId(), new ArrayList<>());
            }
            matrix.put(monday.plusDays(i), row);
        }
        for (StaffShift s : staffShiftRepository.findByBranchAndDateRangeWithDetails(branchId, monday, monday.plusDays(6))) {
            if ("CANCELLED".equalsIgnoreCase(s.getStatus())) {
                continue;
            }
            Map<Long, List<StaffScheduleView>> row = matrix.get(s.getShiftDate());
            if (row == null) {
                continue;
            }
            Long targetShiftKey = null;
            if (s.getWorkShift() != null && row.containsKey(s.getWorkShift().getWorkShiftId())) {
                targetShiftKey = s.getWorkShift().getWorkShiftId();
            } else {
                Long canonicalShiftId = s.getShiftCode() != null ? s.getShiftCode().getCanonicalId() : ShiftCode.MORNING.getCanonicalId();
                if (row.containsKey(canonicalShiftId)) {
                    targetShiftKey = canonicalShiftId;
                } else if (s.getShiftCode() != null) {
                    for (WorkShiftView sh : shifts) {
                        ShiftCode shCode = ShiftCode.fromCodeOrName(sh.getShiftCode(), sh.getShiftName(), sh.getStartTime(), sh.getEndTime());
                        if (shCode == s.getShiftCode() && row.containsKey(sh.getShiftId())) {
                            targetShiftKey = sh.getShiftId();
                            break;
                        }
                    }
                }
            }
            if (targetShiftKey != null) {
                row.get(targetShiftKey).add(toScheduleView(s));
            }
        }
        return matrix;
    }

    @Transactional(readOnly = true)
    public List<StaffBranchAssignmentView> getAssignableStaff(Long branchId) {
        List<StaffBranchAssignmentView> result = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        LocalDate today = LocalDate.now();
        Branch branch = branchRepository.findById(branchId).orElse(null);
        for (StaffProfile staff : staffRepository.findByStatus(StaffStatus.ACTIVE)) {
            if (staff == null || staff.getStaffId() == null) continue;
            if (!staff.getActiveBranchIds(today).contains(branchId)) continue;
            if (RbacCatalog.isAdmin(staff.getUser())) continue;
            if (seen.add(staff.getStaffId())) {
                StaffBranchAssignmentView view = new StaffBranchAssignmentView();
                view.setStaff(staff);
                view.setBranch(branch != null ? branch : staff.getPrimaryBranch());
                view.setStatus(AssignmentStatus.ACTIVE);
                if (staff.getUser() != null && staff.getUser().getPrimaryRole() != null) {
                    RbacCatalog.RoleDef roleDef = RbacCatalog.findRoleById(staff.getUser().getPrimaryRole().getStableId());
                    if (roleDef != null) {
                        view.setRole(RbacCatalog.toSyntheticRole(roleDef));
                    }
                }
                result.add(view);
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
        WorkShiftView shift = resolveShiftTemplate(branch, shiftId);
        assignInternal(branch, staffId, shift, workDate, note);
    }

    private void assignInternal(Branch branch, Long staffId, WorkShiftView shift, LocalDate workDate, String note) {
        if (workDate == null || workDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể xếp ca cho ngày đã qua.");
        }
        Long branchId = branch.getBranchId();
        StaffProfile staff = staffRepository.lockById(staffId)
                .or(() -> staffRepository.findById(staffId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân viên."));

        ShiftCode shiftCode = ShiftCode.fromCodeOrName(shift.getShiftCode(), shift.getShiftName(), shift.getStartTime(), shift.getEndTime());

        if (staff.getStatus() != StaffStatus.ACTIVE) {
            throw new IllegalArgumentException("Nhân viên không ở trạng thái đang làm việc.");
        }
        if (!staff.getActiveBranchIds(workDate).contains(branchId)) {
            throw new IllegalArgumentException("Nhân viên chưa được phân công làm việc tại chi nhánh này.");
        }
        boolean isStaffAdmin = RbacCatalog.isAdmin(staff.getUser());
        if (isStaffAdmin) {
            throw new IllegalArgumentException("Không thể xếp ca làm việc cho nhân sự có vai trò Quản trị hệ thống.");
        }

        boolean isOnApprovedLeave = leaveRequestRepository.findByStaffStaffIdOrderBySubmittedAtDesc(staffId).stream()
                .anyMatch(l -> l.getStatus() == LeaveStatus.APPROVED
                        && l.getStartDate() != null && l.getEndDate() != null
                        && !workDate.isBefore(l.getStartDate()) && !workDate.isAfter(l.getEndDate())
                        && (l.getShiftCode() == null || l.getShiftCode() == shiftCode));
        if (isOnApprovedLeave) {
            throw new IllegalArgumentException(staff.getFullName() + " (" + staff.getStaffCode()
                    + ") đã được phê duyệt nghỉ phép vào ngày " + workDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + ". Không thể phân ca làm việc vào ngày nghỉ phép!");
        }

        LocalTime newStart = shift.getStartTime();
        LocalTime newEnd = shift.getEndTime();
        long newShiftMinutes = (newStart != null && newEnd != null) ? Duration.between(newStart, newEnd).toMinutes() : 0;
        if (newShiftMinutes <= 0 || newShiftMinutes > WorkShiftService.MAX_SHIFT_MINUTES) {
            throw new IllegalArgumentException("Không thể phân ca '" + shift.getShiftName()
                    + "' vì thời lượng vượt quá 12 giờ/ngày theo Điều 105 & 107 Bộ luật Lao động.");
        }

        List<StaffShift> existingShifts = staffShiftRepository
                .findByStaffAndDateAndStatusNot(staffId, workDate, "CANCELLED");

        long existingMinutes = 0;
        for (StaffShift ex : existingShifts) {
            LocalTime exStart = ex.getStartTime();
            LocalTime exEnd = ex.getEndTime();
            if (newStart.isBefore(exEnd) && newEnd.isAfter(exStart)) {
                String timeRange = exStart + " - " + exEnd;
                String exName = ex.getShiftCode() != null ? ex.getShiftCode().getDefaultName() : "Ca trực";
                if (ex.getBranch().getBranchId().equals(branchId)) {
                    throw new IllegalArgumentException("Nhân viên đã được xếp vào \"" + exName
                            + "\" (" + timeRange + ") tại chi nhánh này.");
                } else {
                    throw new IllegalArgumentException("Nhân viên đã có lịch làm việc tại chi nhánh \""
                            + ex.getBranch().getBranchName() + "\" trong ca \"" + exName
                            + "\" (" + timeRange + "). Không thể xếp trùng giờ ở hai chi nhánh.");
                }
            }
            if (exStart != null && exEnd != null && exEnd.isAfter(exStart)) {
                existingMinutes += Duration.between(exStart, exEnd).toMinutes();
            }
        }

        if (existingMinutes + newShiftMinutes > WorkShiftService.MAX_SHIFT_MINUTES) {
            throw new IllegalArgumentException("Theo Điều 107 Bộ luật Lao động, tổng thời giờ làm việc của nhân sự trong ngày "
                    + workDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + " không được vượt quá 12 giờ (kể cả làm thêm giờ).");
        }

        StaffShift ss = new StaffShift();
        ss.setStaff(staff);
        ss.setBranch(branch);
        ss.setShiftDate(workDate);
        ss.setShiftCode(shiftCode);
        ss.setStartTime(newStart);
        ss.setEndTime(newEnd);
        ss.setStatus("ACTIVE");
        ss.setAttendanceStatus("SCHEDULED");
        ss.setNotes(note == null || note.isBlank() ? null : note.trim());
        staffShiftRepository.save(ss);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean remove(Long scheduleId) {
        StaffShift s = staffShiftRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lịch phân ca."));
        if (s.getShiftDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Không thể xóa ca đã qua.");
        }
        Long staffId = s.getStaff() != null ? s.getStaff().getStaffId() : null;
        if (staffId != null) {
            staffRepository.lockById(staffId);
            staffShiftRepository.lockByStaffAndDateAndStatusOrderByIdAsc(staffId, s.getShiftDate(), "ACTIVE");
            s = staffShiftRepository.findById(scheduleId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lịch phân ca."));
        }

        if ("ACTIVE".equalsIgnoreCase(s.getStatus()) && appointmentRepository != null && staffId != null) {
            List<com.cvdcms.entity.Appointment> activeAppts = appointmentRepository.findAffectedAppointments(
                    staffId, s.getShiftDate(), s.getShiftDate(),
                    List.of(com.cvdcms.entity.enums.AppointmentStatus.PENDING,
                            com.cvdcms.entity.enums.AppointmentStatus.CONFIRMED,
                            com.cvdcms.entity.enums.AppointmentStatus.CHECKED_IN));
            if (activeAppts != null && !activeAppts.isEmpty()) {
                Long branchId = s.getBranch() != null ? s.getBranch().getBranchId() : null;
                Long removedId = s.getShiftId();
                List<StaffShift> remainingActive = staffShiftRepository.findByStaffAndDateAndStatus(staffId, s.getShiftDate(), "ACTIVE")
                        .stream()
                        .filter(other -> !Objects.equals(other.getShiftId(), removedId))
                        .filter(other -> branchId == null || (other.getBranch() != null && branchId.equals(other.getBranch().getBranchId())))
                        .toList();
                LocalTime removedStart = s.getStartTime();
                LocalTime removedEnd = s.getEndTime();
                for (com.cvdcms.entity.Appointment app : activeAppts) {
                    if (branchId != null && app.getBranch() != null && !branchId.equals(app.getBranch().getBranchId())) {
                        continue;
                    }
                    LocalTime apptTime = app.getExpectedTime();
                    boolean fallsInRemoved = apptTime == null || removedStart == null || removedEnd == null
                            || (!apptTime.isBefore(removedStart) && apptTime.isBefore(removedEnd));
                    if (!fallsInRemoved) continue;
                    boolean coveredByOther = remainingActive.stream().anyMatch(other ->
                            other.getStartTime() != null && other.getEndTime() != null
                                    && (apptTime == null || (!apptTime.isBefore(other.getStartTime()) && apptTime.isBefore(other.getEndTime()))));
                    if (!coveredByOther) {
                        throw new IllegalStateException(
                                "Không thể xóa ca trực vì bác sĩ vẫn còn lịch hẹn #" + app.getAppointmentCode()
                                        + " trong khung giờ này. Vui lòng đổi bác sĩ hoặc dời lịch hẹn trước.");
                    }
                }
            }
        }

        boolean hadAttendance = s.getActualCheckIn() != null;
        if (s.getRoomResourceId() != null || hadAttendance) {
            s.setStatus("CANCELLED");
            s.setActualCheckIn(null);
            s.setActualCheckOut(null);
            staffShiftRepository.save(s);
        } else {
            staffShiftRepository.delete(s);
        }
        return hadAttendance;
    }

    public int copyWeek(Long branchId, LocalDate fromMonday, LocalDate toMonday) {
        return copyWeekWithReport(branchId, fromMonday, toMonday).copied();
    }

    public CopyWeekReport copyWeekWithReport(Long branchId, LocalDate fromMonday, LocalDate toMonday) {
        int copied = 0;
        int skipped = 0;
        int activeSources = 0;
        Set<String> reasons = new LinkedHashSet<>();
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        List<StaffShift> sourceShifts = staffShiftRepository.findByBranchAndDateRangeWithDetails(
                branchId, fromMonday, fromMonday.plusDays(6));
        LocalDate today = LocalDate.now();
        for (StaffShift src : sourceShifts) {
            if (!"ACTIVE".equalsIgnoreCase(src.getStatus())) {
                continue;
            }
            activeSources++;
            LocalDate target = toMonday.plusDays(ChronoUnit.DAYS.between(fromMonday, src.getShiftDate()));
            if (target.isBefore(today)) {
                skipped++;
                reasons.add("Các ngày đã qua không thể sao chép");
                continue;
            }
            try {
                if (src.getRoomResourceId() != null && doctorShiftAssignmentService != null) {
                    Long targetShiftId = resolveBranchShiftIdForCopy(branch, src);
                    doctorShiftAssignmentService.assignDoctorsToRoomIsolated(
                            branchId,
                            target,
                            targetShiftId,
                            src.getRoomResourceId(),
                            src.getChairResourceId(),
                            List.of(src.getStaff().getStaffId()),
                            null,
                            src.getNotes(),
                            null);
                } else {
                    WorkShiftView shiftView = resolveShiftViewForCopy(branch, src);
                    assignSupportShiftIsolated(branchId, src.getStaff().getStaffId(), shiftView, target, src.getNotes());
                }
                copied++;
            } catch (IllegalArgumentException | IllegalStateException ex) {
                skipped++;
                if (ex.getMessage() != null && !ex.getMessage().isBlank()) {
                    reasons.add(ex.getMessage());
                }
            } catch (org.springframework.web.server.ResponseStatusException ex) {
                skipped++;
                String msg = ex.getReason() != null && !ex.getReason().isBlank() ? ex.getReason() : ex.getMessage();
                if (msg != null && !msg.isBlank()) {
                    reasons.add(msg);
                }
            }
        }
        return new CopyWeekReport(copied, skipped, activeSources, new ArrayList<>(reasons));
    }

    private void assignSupportShiftIsolated(Long branchId, Long staffId, WorkShiftView shiftView, LocalDate target, String note) {
        if (transactionManager == null) {
            Branch managedBranch = branchRepository.findById(branchId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
            assignInternal(managedBranch, staffId, shiftView, target, note);
            return;
        }
        org.springframework.transaction.support.TransactionTemplate tx =
                new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
        tx.executeWithoutResult(status -> {
            Branch managedBranch = branchRepository.findById(branchId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
            assignInternal(managedBranch, staffId, shiftView, target, note);
        });
    }

    private Long resolveBranchShiftIdForCopy(Branch branch, StaffShift src) {
        ShiftCode code = src.getShiftCode() != null ? src.getShiftCode() : ShiftCode.MORNING;
        if (workShiftService != null && branch != null && branch.getBranchId() != null) {
            List<WorkShiftView> branchShifts = workShiftService.getShiftsByBranch(branch.getBranchId());
            if (src.getWorkShift() != null && src.getWorkShift().getWorkShiftId() != null) {
                Long srcWsId = src.getWorkShift().getWorkShiftId();
                for (WorkShiftView ws : branchShifts) {
                    if (Objects.equals(ws.getShiftId(), srcWsId)) {
                        return srcWsId;
                    }
                }
            }
            for (WorkShiftView ws : branchShifts) {
                ShiftCode wsCode = ShiftCode.fromCodeOrName(ws.getShiftCode(), ws.getShiftName(), ws.getStartTime(), ws.getEndTime());
                if (wsCode == code) {
                    return ws.getShiftId();
                }
            }
        }
        return code.getCanonicalId();
    }

    private WorkShiftView resolveShiftViewForCopy(Branch branch, StaffShift src) {
        ShiftCode code = src.getShiftCode() != null ? src.getShiftCode() : ShiftCode.MORNING;
        if (workShiftService != null && branch != null && branch.getBranchId() != null) {
            List<WorkShiftView> branchShifts = workShiftService.getShiftsByBranch(branch.getBranchId());
            if (src.getWorkShift() != null && src.getWorkShift().getWorkShiftId() != null) {
                Long srcWsId = src.getWorkShift().getWorkShiftId();
                for (WorkShiftView ws : branchShifts) {
                    if (Objects.equals(ws.getShiftId(), srcWsId)) {
                        return ws;
                    }
                }
            }
            for (WorkShiftView ws : branchShifts) {
                ShiftCode wsCode = ShiftCode.fromCodeOrName(ws.getShiftCode(), ws.getShiftName(), ws.getStartTime(), ws.getEndTime());
                if (wsCode == code) {
                    return ws;
                }
            }
        }
        LocalTime start = src.getStartTime() != null ? src.getStartTime() : code.getDefaultStartTime();
        LocalTime end = src.getEndTime() != null ? src.getEndTime() : code.getDefaultEndTime();
        if (Duration.between(start, end).toMinutes() <= 0 || Duration.between(start, end).toMinutes() > WorkShiftService.MAX_SHIFT_MINUTES) {
            start = code.getDefaultStartTime();
            end = code.getDefaultEndTime();
        }
        return buildShiftView(branch, code, start, end);
    }

    // ===================== SCR-33.3: LỊCH CÁ NHÂN =====================

    @Transactional(readOnly = true)
    public StaffProfile findStaffByUserId(Long userId) {
        return staffRepository.findByUserUserId(userId).orElse(null);
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<StaffScheduleView>> getMyWeek(Long staffId, LocalDate monday) {
        Map<LocalDate, List<StaffScheduleView>> week = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            week.put(monday.plusDays(i), new ArrayList<>());
        }
        for (StaffShift s : staffShiftRepository.findByStaffAndDateRangeWithDetails(staffId, monday, monday.plusDays(6))) {
            List<StaffScheduleView> dayList = week.get(s.getShiftDate());
            if (dayList != null) {
                dayList.add(toScheduleView(s));
            }
        }
        return week;
    }

    // ===================== API: BÁC SĨ KHẢ DỤNG =====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAvailableDoctors(Long branchId, LocalDate date) {
        Set<Long> doctorIds = new LinkedHashSet<>();
        for (StaffProfile staff : staffRepository.findByStatus(StaffStatus.ACTIVE)) {
            if (staff == null || staff.getStaffId() == null) continue;
            if (!staff.getActiveBranchIds(date).contains(branchId)) continue;
            if (RbacCatalog.hasRole(staff.getUser(), "DOCTOR", "BAC_SI")
                    || (staff.getStaffCode() != null && staff.getStaffCode().toUpperCase(Locale.ROOT).startsWith("BS"))) {
                doctorIds.add(staff.getStaffId());
            }
        }
        List<LeaveRequest> approvedLeaves = leaveRequestRepository.findApprovedOn(branchId, date, LeaveStatus.APPROVED);
        List<Map<String, Object>> result = new ArrayList<>();
        for (StaffShift s : staffShiftRepository.findByBranchAndDateAndStatus(branchId, date, "ACTIVE")) {
            if (s.getStaff() == null || !doctorIds.contains(s.getStaff().getStaffId())) {
                continue;
            }
            ShiftCode shiftCode = s.getShiftCode() != null ? s.getShiftCode() : ShiftCode.MORNING;
            Long canonicalShiftId = shiftCode.getCanonicalId();
            boolean onLeave = approvedLeaves.stream().anyMatch(l ->
                    l.getStaff() != null && s.getStaff().getStaffId().equals(l.getStaff().getStaffId())
                            && (l.getShiftCode() == null || l.getShiftCode() == shiftCode));
            if (onLeave) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("staffId", s.getStaff().getStaffId());
            m.put("staffCode", s.getStaff().getStaffCode());
            m.put("fullName", s.getStaff().getFullName());
            m.put("specialty", s.getStaff().getSpecialty());
            m.put("shiftId", canonicalShiftId);
            m.put("shiftName", s.getShiftCode() != null ? s.getShiftCode().getDefaultName() : "Ca làm việc");
            m.put("startTime", s.getStartTime().toString());
            m.put("endTime", s.getEndTime().toString());
            result.add(m);
        }
        return result;
    }

    // ===================== HELPERS =====================

    private WorkShiftView resolveShiftTemplate(Branch branch, Long shiftId) {
        if (shiftId == null) {
            throw new IllegalArgumentException("Không tìm thấy ca làm việc.");
        }
        if (workShiftService != null) {
            for (WorkShiftView ws : workShiftService.getShiftsByBranch(branch.getBranchId())) {
                if (Objects.equals(ws.getShiftId(), shiftId)) {
                    return ws;
                }
            }
            throw new IllegalArgumentException("Không tìm thấy ca làm việc tại chi nhánh này.");
        }
        for (ShiftCode code : ShiftCode.values()) {
            if (code.getCanonicalId() == shiftId) {
                return buildShiftView(branch, code, code.getDefaultStartTime(), code.getDefaultEndTime());
            }
        }
        throw new IllegalArgumentException("Không tìm thấy ca làm việc.");
    }

    private StaffScheduleView toScheduleView(StaffShift ss) {
        StaffScheduleView sc = new StaffScheduleView();
        sc.setScheduleId(ss.getShiftId());
        sc.setStaff(ss.getStaff());
        sc.setBranch(ss.getBranch());
        sc.setWorkDate(ss.getShiftDate());
        sc.setStatus(parseScheduleStatus(ss.getStatus()));
        sc.setNote(ss.getNotes());
        sc.setCreatedAt(ss.getCreatedAt());
        ShiftCode code = ss.getShiftCode() != null ? ss.getShiftCode() : ShiftCode.MORNING;
        sc.setShift(buildShiftView(ss.getBranch(), code, ss.getStartTime(), ss.getEndTime()));
        return sc;
    }

    private static WorkShiftView buildShiftView(Branch branch, ShiftCode code, LocalTime start, LocalTime end) {
        WorkShiftView ws = new WorkShiftView();
        ws.setShiftId(code.getCanonicalId());
        ws.setBranch(branch);
        ws.setShiftCode(code.name());
        ws.setShiftName(code.getDefaultName());
        ws.setStartTime(start != null ? start : code.getDefaultStartTime());
        ws.setEndTime(end != null ? end : code.getDefaultEndTime());
        ws.setIsActive(true);
        return ws;
    }

    private static ScheduleStatus parseScheduleStatus(String status) {
        if (status == null) return ScheduleStatus.SCHEDULED;
        return switch (status.trim().toUpperCase(Locale.ROOT)) {
            case "ON_LEAVE" -> ScheduleStatus.ON_LEAVE;
            case "CANCELLED" -> ScheduleStatus.CANCELLED;
            default -> ScheduleStatus.SCHEDULED;
        };
    }
}
