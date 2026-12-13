package com.cvdcms.service;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.WorkShift;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.entity.enums.ShiftCode;
import com.cvdcms.entity.vo.BranchSessionPoliciesVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.repository.WorkShiftRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

// FT33 - Cấu hình ca làm việc (StaffShift canonical catalog) & Ca khám (Appointment Session Windows) - SCR-33.0
@Service
public class WorkShiftService {

    public static final class WorkShiftView {
        private Long shiftId;
        private Branch branch;
        private String shiftCode;
        private String shiftName;
        private LocalTime startTime;
        private LocalTime endTime;
        private Boolean isActive = true;

        public Long getShiftId() { return shiftId; }
        public void setShiftId(Long shiftId) { this.shiftId = shiftId; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public String getShiftCode() { return shiftCode; }
        public void setShiftCode(String shiftCode) { this.shiftCode = shiftCode; }
        public String getShiftName() { return shiftName; }
        public void setShiftName(String shiftName) { this.shiftName = shiftName; }
        public LocalTime getStartTime() { return startTime; }
        public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
        public LocalTime getEndTime() { return endTime; }
        public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
        public Boolean getIsActive() { return isActive; }
        public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    }

    public static final class SessionWindowView {
        private Long windowId;
        private Branch branch;
        private PreferredSession preferredSession;
        private LocalTime startTime;
        private LocalTime endTime;
        private Boolean isActive = true;

        public Long getWindowId() { return windowId; }
        public void setWindowId(Long windowId) { this.windowId = windowId; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public PreferredSession getPreferredSession() { return preferredSession; }
        public void setPreferredSession(PreferredSession preferredSession) { this.preferredSession = preferredSession; }
        public LocalTime getStartTime() { return startTime; }
        public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
        public LocalTime getEndTime() { return endTime; }
        public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
        public Boolean getIsActive() { return isActive; }
        public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    }

    public static final long MIN_SHIFT_MINUTES = 60L;
    public static final long MAX_SHIFT_MINUTES = 720L;          // Điều 105 & 107 BLLĐ: tối đa 12h/ngày gồm cả OT
    public static final long MAX_BOOKING_WINDOW_MINUTES = 360L; // Mỗi buổi khám tối đa 6h
    public static final long MIN_MIDDAY_BREAK_MINUTES = 30L;    // Điều 109 BLLĐ: nghỉ giữa giờ tối thiểu 30 phút

    private static final List<PreferredSession> BOOKABLE_SESSIONS = List.of(
            PreferredSession.MORNING, PreferredSession.AFTERNOON, PreferredSession.EVENING);

    private static final List<ShiftCode> DEFAULT_SHIFT_CODES = List.of(
            ShiftCode.MORNING, ShiftCode.AFTERNOON, ShiftCode.EVENING);

    private final StaffShiftRepository staffShiftRepository;
    private final BranchRepository branchRepository;

    @Autowired(required = false)
    private WorkShiftRepository workShiftRepository;

    public void setWorkShiftRepository(WorkShiftRepository workShiftRepository) {
        this.workShiftRepository = workShiftRepository;
    }

    // In-memory fallback per-branch overrides when WorkShiftRepository is not injected (unit tests)
    private final Map<String, ShiftTemplateOverride> templateOverrides = new ConcurrentHashMap<>();

    private record ShiftTemplateOverride(String shiftName, LocalTime startTime, LocalTime endTime, boolean active) {}

    @Autowired
    public WorkShiftService(StaffShiftRepository staffShiftRepository,
                            BranchRepository branchRepository) {
        this.staffShiftRepository = staffShiftRepository;
        this.branchRepository = branchRepository;
    }

    // Lấy đủ đúng 3 ca chuẩn (MORNING, AFTERNOON, EVENING) của 1 chi nhánh (tự bù nếu thiếu ca).
    @Transactional
    public List<WorkShiftView> getShiftsByBranch(Long branchId) {
        Branch branch = findBranch(branchId);
        if (workShiftRepository != null) {
            List<WorkShift> all = new ArrayList<>(ensureDefaultShiftsInDb(branch));
            List<WorkShift> missing = new ArrayList<>();
            for (ShiftCode code : DEFAULT_SHIFT_CODES) {
                boolean exists = all.stream()
                        .anyMatch(ws -> ws.getShiftCode() != null && ws.getShiftCode().equalsIgnoreCase(code.name()));
                if (!exists) {
                    WorkShiftView canonical = buildCanonicalWorkShift(branch, code);
                    WorkShift ws = new WorkShift();
                    ws.setBranch(branch);
                    ws.setShiftCode(code.name());
                    ws.setShiftName(canonical.getShiftName());
                    ws.setStartTime(canonical.getStartTime());
                    ws.setEndTime(canonical.getEndTime());
                    ws.setIsActive(Boolean.TRUE.equals(canonical.getIsActive()));
                    missing.add(ws);
                }
            }
            if (!missing.isEmpty()) {
                all.addAll(workShiftRepository.saveAll(missing));
            }
            return all.stream()
                    .filter(ws -> isDefaultShiftCode(ws.getShiftCode()))
                    .map(this::toWorkShiftView)
                    .sorted(Comparator.comparing(WorkShiftView::getStartTime))
                    .toList();
        }
        List<WorkShiftView> result = new ArrayList<>();
        for (ShiftCode code : DEFAULT_SHIFT_CODES) {
            result.add(buildCanonicalWorkShift(branch, code));
        }
        result.sort(Comparator.comparing(WorkShiftView::getStartTime));
        return result;
    }

    private static boolean isDefaultShiftCode(String code) {
        if (code == null) return false;
        String upper = code.trim().toUpperCase(Locale.ROOT);
        return DEFAULT_SHIFT_CODES.stream().anyMatch(c -> c.name().equals(upper));
    }

    // Tạo ca mới (giữ ở tầng Service cho UT; UI/Controller khóa cố định 3 ca Sáng/Chiều/Tối)
    @Transactional
    public WorkShiftView create(Long branchId, String shiftCode, String shiftName, LocalTime startTime, LocalTime endTime) {
        Branch branch = findBranch(branchId);
        String finalCode = shiftCode == null ? "" : shiftCode.trim().toUpperCase(Locale.ROOT);
        String finalName = shiftName == null ? "" : shiftName.trim();
        if (finalCode.isEmpty() || finalName.isEmpty()) {
            throw new IllegalArgumentException("Mã ca và tên ca không được để trống.");
        }
        validateTime(startTime, endTime);
        ShiftCode resolved = ShiftCode.fromCodeOrName(finalCode, finalName, startTime, endTime);
        if (workShiftRepository != null) {
            ensureDefaultShiftsInDb(branch);
            if (workShiftRepository.existsByBranch_BranchIdAndShiftCodeIgnoreCase(branchId, finalCode)) {
                throw new IllegalArgumentException("Mã ca '" + finalCode + "' đã tồn tại tại chi nhánh này.");
            }
            if (workShiftRepository.existsByBranch_BranchIdAndShiftNameIgnoreCase(branchId, finalName)) {
                throw new IllegalArgumentException("Tên ca '" + finalName + "' đã tồn tại tại chi nhánh này.");
            }
            WorkShift ws = new WorkShift();
            ws.setBranch(branch);
            ws.setShiftCode(finalCode);
            ws.setShiftName(finalName);
            ws.setStartTime(startTime);
            ws.setEndTime(endTime);
            ws.setIsActive(true);
            WorkShift saved = workShiftRepository.save(ws);
            syncUpcomingStaffShifts(branchId, resolved, startTime, endTime);
            WorkShiftView view = toWorkShiftView(saved);
            syncSessionWindowForShift(view);
            return view;
        }
        templateOverrides.put(overrideKey(branchId, resolved),
                new ShiftTemplateOverride(finalName, startTime, endTime, true));
        syncUpcomingStaffShifts(branchId, resolved, startTime, endTime);
        WorkShiftView view = buildCanonicalWorkShift(branch, resolved);
        syncSessionWindowForShift(view);
        return view;
    }

    // Cập nhật ca chuẩn
    @Transactional
    public WorkShiftView update(Long shiftId, String shiftCode, String shiftName, LocalTime startTime, LocalTime endTime) {
        String finalCode = shiftCode == null ? "" : shiftCode.trim().toUpperCase(Locale.ROOT);
        String finalName = shiftName == null ? "" : shiftName.trim();
        if (finalCode.isEmpty() || finalName.isEmpty()) {
            throw new IllegalArgumentException("Mã ca và tên ca không được để trống.");
        }
        validateTime(startTime, endTime);
        if (workShiftRepository != null) {
            WorkShift ws = workShiftRepository.findByIdWithBranch(shiftId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca làm việc #" + shiftId));
            Long branchId = ws.getBranch().getBranchId();
            if (workShiftRepository.existsByBranch_BranchIdAndShiftCodeIgnoreCaseAndWorkShiftIdNot(branchId, finalCode, shiftId)) {
                throw new IllegalArgumentException("Mã ca '" + finalCode + "' đã tồn tại tại chi nhánh này.");
            }
            if (workShiftRepository.existsByBranch_BranchIdAndShiftNameIgnoreCaseAndWorkShiftIdNot(branchId, finalName, shiftId)) {
                throw new IllegalArgumentException("Tên ca '" + finalName + "' đã tồn tại tại chi nhánh này.");
            }
            ws.setShiftCode(finalCode);
            ws.setShiftName(finalName);
            ws.setStartTime(startTime);
            ws.setEndTime(endTime);
            WorkShift saved = workShiftRepository.save(ws);
            ShiftCode resolved = ShiftCode.fromCodeOrName(finalCode, finalName, startTime, endTime);
            syncUpcomingStaffShifts(branchId, resolved, startTime, endTime);
            WorkShiftView view = toWorkShiftView(saved);
            syncSessionWindowForShift(view);
            return view;
        }
        ShiftCode resolved = ShiftCode.fromLegacyShiftId(shiftId);
        List<Branch> branches = branchRepository.findAll();
        Branch targetBranch = branches.isEmpty() ? null : branches.get(0);
        if (targetBranch != null) {
            templateOverrides.put(overrideKey(targetBranch.getBranchId(), resolved),
                    new ShiftTemplateOverride(finalName, startTime, endTime, true));
            syncUpcomingStaffShifts(targetBranch.getBranchId(), resolved, startTime, endTime);
            WorkShiftView view = buildCanonicalWorkShift(targetBranch, resolved);
            syncSessionWindowForShift(view);
            return view;
        }
        WorkShiftView fallback = new WorkShiftView();
        fallback.setShiftId(resolved.getCanonicalId());
        fallback.setShiftCode(resolved.name());
        fallback.setShiftName(finalName);
        fallback.setStartTime(startTime);
        fallback.setEndTime(endTime);
        fallback.setIsActive(true);
        return fallback;
    }

    // Bật / Tắt trạng thái ca chuẩn
    @Transactional
    public WorkShiftView toggleActive(Long shiftId) {
        if (workShiftRepository != null) {
            WorkShift ws = workShiftRepository.findByIdWithBranch(shiftId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca làm việc #" + shiftId));
            WorkShiftView current = toWorkShiftView(ws);
            boolean nextActive = !Boolean.TRUE.equals(ws.getIsActive());
            if (nextActive && isOverLaborLimitShift(current)) {
                throw new IllegalArgumentException("Không thể bật ca '" + current.getShiftName()
                        + "' vì thời lượng vượt quá 12 giờ/ngày theo Điều 105 & 107 Bộ luật Lao động.");
            }
            ws.setIsActive(nextActive);
            WorkShift saved = workShiftRepository.save(ws);
            WorkShiftView updated = toWorkShiftView(saved);
            syncSessionWindowForShift(updated);
            return updated;
        }
        ShiftCode resolved = ShiftCode.fromLegacyShiftId(shiftId);
        List<Branch> branches = branchRepository.findAll();
        Branch targetBranch = branches.isEmpty() ? null : branches.get(0);
        Long branchId = targetBranch != null ? targetBranch.getBranchId() : 0L;
        WorkShiftView current = targetBranch != null ? buildCanonicalWorkShift(targetBranch, resolved) : buildDetachedWorkShift(resolved);
        boolean nextActive = !Boolean.TRUE.equals(current.getIsActive());
        if (nextActive && isOverLaborLimitShift(current)) {
            throw new IllegalArgumentException("Không thể bật ca '" + current.getShiftName()
                    + "' vì thời lượng vượt quá 12 giờ/ngày theo Điều 105 & 107 Bộ luật Lao động.");
        }
        templateOverrides.put(overrideKey(branchId, resolved),
                new ShiftTemplateOverride(current.getShiftName(), current.getStartTime(), current.getEndTime(), nextActive));
        current.setIsActive(nextActive);
        syncSessionWindowForShift(current);
        return current;
    }

    // Xóa ca (giữ ở tầng Service cho UT; UI/Controller chặn xóa 3 ca cố định)
    @Transactional
    public void delete(Long shiftId) {
        if (workShiftRepository != null) {
            WorkShift ws = workShiftRepository.findByIdWithBranch(shiftId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca làm việc #" + shiftId));
            WorkShiftView view = toWorkShiftView(ws);
            Branch branch = ws.getBranch();
            PreferredSession session = resolveSession(view);
            workShiftRepository.delete(ws);
            if (branch != null && session != null) {
                syncSingleSessionFromBranchShifts(branch, session, true);
                branchRepository.save(branch);
            }
            return;
        }
        ShiftCode resolved = ShiftCode.fromLegacyShiftId(shiftId);
        templateOverrides.keySet().removeIf(k -> k.endsWith(":" + resolved.name()));
    }

    // ===================== QUẢN LÝ CẤU HÌNH CA KHÁM (APPOINTMENT SESSION WINDOWS) =====================

    @Transactional
    public List<SessionWindowView> getSessionWindowsByBranch(Long branchId) {
        Branch branch = findBranch(branchId);
        List<BranchSessionPoliciesVO.SessionWindowVO> windows = branch.getSessionPoliciesSafe().getWindowsSafe();
        boolean changed = false;
        for (PreferredSession session : BOOKABLE_SESSIONS) {
            boolean exists = windows.stream().anyMatch(w -> w != null && w.getPreferredSession() == session);
            if (!exists) {
                windows.add(buildDefaultWindowVO(branch, session));
                changed = true;
            }
        }
        if (changed) {
            branchRepository.save(branch);
        }
        return windows.stream()
                .filter(w -> w != null && BOOKABLE_SESSIONS.contains(w.getPreferredSession()))
                .sorted(Comparator.comparingInt(w -> BOOKABLE_SESSIONS.indexOf(w.getPreferredSession())))
                .map(w -> toWindowView(branch, w))
                .collect(Collectors.toList());
    }

    @Transactional
    public SessionWindowView updateSessionWindow(Long windowId, LocalTime startTime, LocalTime endTime) {
        BranchWindowMatch match = findSessionWindowVO(windowId);
        Branch branch = match.branch();
        BranchSessionPoliciesVO.SessionWindowVO window = match.window();
        PreferredSession session = window.getPreferredSession();

        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Giờ kết thúc ca khám phải sau giờ bắt đầu.");
        }
        long mins = Duration.between(startTime, endTime).toMinutes();
        if (mins < MIN_SHIFT_MINUTES || mins > MAX_BOOKING_WINDOW_MINUTES) {
            throw new IllegalArgumentException("Thời lượng mỗi ca khám phải từ 1 giờ (60 phút) đến tối đa 6 giờ (360 phút).");
        }
        if (branch.getOpeningTime() != null && startTime.isBefore(branch.getOpeningTime())) {
            throw new IllegalArgumentException("Giờ bắt đầu ca khám (" + formatTime(startTime)
                    + ") không được sớm hơn giờ mở cửa chi nhánh (" + formatTime(branch.getOpeningTime()) + ").");
        }
        if (branch.getClosingTime() != null && endTime.isAfter(branch.getClosingTime())) {
            throw new IllegalArgumentException("Giờ kết thúc ca khám (" + formatTime(endTime)
                    + ") không được muộn hơn giờ đóng cửa chi nhánh (" + formatTime(branch.getClosingTime()) + ").");
        }

        List<BranchSessionPoliciesVO.SessionWindowVO> others = branch.getSessionPoliciesSafe().getWindowsSafe().stream()
                .filter(w -> w != null && !Objects.equals(resolveWindowId(branch, w), windowId))
                .toList();

        for (BranchSessionPoliciesVO.SessionWindowVO other : others) {
            if (other.getStartTime() == null || other.getEndTime() == null) continue;
            if (startTime.isBefore(other.getEndTime()) && endTime.isAfter(other.getStartTime())) {
                throw new IllegalArgumentException("Khung giờ " + formatTime(startTime) + " – " + formatTime(endTime)
                        + " bị chồng lấn với " + sessionLabel(other.getPreferredSession())
                        + " (" + formatTime(other.getStartTime()) + " – " + formatTime(other.getEndTime()) + ").");
            }
            if (session == PreferredSession.MORNING && other.getPreferredSession() == PreferredSession.AFTERNOON) {
                if (endTime.isAfter(other.getStartTime())) {
                    throw new IllegalArgumentException("Ca Sáng phải kết thúc trước giờ bắt đầu Ca Chiều.");
                }
                if (Duration.between(endTime, other.getStartTime()).toMinutes() < MIN_MIDDAY_BREAK_MINUTES) {
                    throw new IllegalArgumentException("Theo Điều 109 Bộ luật Lao động, cần bố trí khoảng nghỉ trưa tối thiểu 30 phút giữa Ca Sáng và Ca Chiều.");
                }
            } else if (session == PreferredSession.AFTERNOON && other.getPreferredSession() == PreferredSession.MORNING) {
                if (startTime.isBefore(other.getEndTime())) {
                    throw new IllegalArgumentException("Ca Chiều phải bắt đầu sau giờ kết thúc Ca Sáng.");
                }
                if (Duration.between(other.getEndTime(), startTime).toMinutes() < MIN_MIDDAY_BREAK_MINUTES) {
                    throw new IllegalArgumentException("Theo Điều 109 Bộ luật Lao động, cần bố trí khoảng nghỉ trưa tối thiểu 30 phút giữa Ca Sáng và Ca Chiều.");
                }
            } else if (session == PreferredSession.AFTERNOON && other.getPreferredSession() == PreferredSession.EVENING) {
                if (endTime.isAfter(other.getStartTime())) {
                    throw new IllegalArgumentException("Ca Chiều phải kết thúc trước hoặc đúng giờ bắt đầu Ca Tối.");
                }
            } else if (session == PreferredSession.EVENING && (other.getPreferredSession() == PreferredSession.MORNING
                    || other.getPreferredSession() == PreferredSession.AFTERNOON)) {
                if (startTime.isBefore(other.getEndTime())) {
                    throw new IllegalArgumentException("Ca Tối phải bắt đầu sau giờ kết thúc của " + sessionLabel(other.getPreferredSession()) + ".");
                }
            } else if (session == PreferredSession.MORNING && other.getPreferredSession() == PreferredSession.EVENING) {
                if (endTime.isAfter(other.getStartTime())) {
                    throw new IllegalArgumentException("Ca Sáng phải kết thúc trước giờ bắt đầu Ca Tối.");
                }
            }
        }

        window.setStartTime(startTime);
        window.setEndTime(endTime);
        branchRepository.save(branch);

        ShiftCode mappedCode = toShiftCode(session);
        if (mappedCode != null) {
            templateOverrides.put(overrideKey(branch.getBranchId(), mappedCode),
                    new ShiftTemplateOverride(mappedCode.getDefaultName(), startTime, endTime, Boolean.TRUE.equals(window.getIsActive())));
            syncUpcomingStaffShifts(branch.getBranchId(), mappedCode, startTime, endTime);
        }
        return toWindowView(branch, window);
    }

    @Transactional
    public SessionWindowView toggleSessionWindow(Long windowId) {
        BranchWindowMatch match = findSessionWindowVO(windowId);
        Branch branch = match.branch();
        BranchSessionPoliciesVO.SessionWindowVO window = match.window();
        window.setIsActive(!Boolean.TRUE.equals(window.getIsActive()));
        branchRepository.save(branch);
        return toWindowView(branch, window);
    }

    @Transactional
    public void syncSessionWindowsFromShifts(Long branchId) {
        Branch branch = findBranch(branchId);
        for (PreferredSession session : BOOKABLE_SESSIONS) {
            syncSingleSessionFromBranchShifts(branch, session, true);
        }
        branchRepository.save(branch);
    }

    // Xác định phiên khám (Sáng/Chiều/Tối) tương ứng với ca làm việc; trả null nếu là ca hành chính/trực nội bộ.
    public PreferredSession resolveSession(WorkShiftView shift) {
        if (shift == null || shift.getStartTime() == null || shift.getEndTime() == null) {
            return null;
        }
        long mins = Duration.between(shift.getStartTime(), shift.getEndTime()).toMinutes();
        if (mins <= 0 || mins > MAX_BOOKING_WINDOW_MINUTES) {
            return null;
        }
        String code = shift.getShiftCode() != null ? shift.getShiftCode().toUpperCase(Locale.ROOT) : "";
        String name = shift.getShiftName() != null ? shift.getShiftName().toUpperCase(Locale.ROOT) : "";
        if (code.contains("ALL") || code.contains("FULL") || code.contains("DEMO") || code.contains("SEED")
                || code.contains("HC") || code.contains("HANH_CHINH")
                || name.contains("CẢ NGÀY") || name.contains("CA NGAY")
                || name.contains("HÀNH CHÍNH") || name.contains("HANH CHINH")) {
            return null;
        }
        if (code.contains("AM") || code.contains("SANG") || code.equals("MORNING")
                || name.contains("SÁNG") || name.contains("SANG") || name.contains("MORNING")) {
            return PreferredSession.MORNING;
        }
        if (code.contains("PM") || code.contains("CHIEU") || code.equals("AFTERNOON")
                || name.contains("CHIỀU") || name.contains("CHIEU") || name.contains("AFTERNOON")) {
            return PreferredSession.AFTERNOON;
        }
        if (code.contains("EV") || code.contains("TOI") || code.equals("EVENING")
                || name.contains("TỐI") || name.contains("TOI") || name.contains("EVENING") || name.contains("NIGHT")) {
            return PreferredSession.EVENING;
        }
        LocalTime start = shift.getStartTime();
        if (start.isBefore(LocalTime.NOON)) {
            return PreferredSession.MORNING;
        }
        if (start.isBefore(LocalTime.of(17, 30))) {
            return PreferredSession.AFTERNOON;
        }
        return PreferredSession.EVENING;
    }

    // ===== PRIVATE HELPERS =====

    private void syncUpcomingStaffShifts(Long branchId, ShiftCode shiftCode, LocalTime startTime, LocalTime endTime) {
        if (staffShiftRepository == null || branchId == null || shiftCode == null) {
            return;
        }
        List<StaffShift> upcoming = staffShiftRepository.findUpcomingByBranchAndShiftCode(
                branchId, shiftCode, LocalDate.now(), "ACTIVE");
        for (StaffShift ss : upcoming) {
            ss.setStartTime(startTime);
            ss.setEndTime(endTime);
        }
        if (!upcoming.isEmpty()) {
            staffShiftRepository.saveAll(upcoming);
        }
    }

    private WorkShiftView buildCanonicalWorkShift(Branch branch, ShiftCode code) {
        WorkShiftView ws = new WorkShiftView();
        ws.setShiftId(code.getCanonicalId());
        ws.setBranch(branch);
        ws.setShiftCode(code.name());

        ShiftTemplateOverride override = templateOverrides.get(overrideKey(branch.getBranchId(), code));
        if (override != null) {
            ws.setShiftName(override.shiftName());
            ws.setStartTime(override.startTime());
            ws.setEndTime(override.endTime());
            ws.setIsActive(override.active());
            return ws;
        }

        PreferredSession session = toPreferredSession(code);
        if (session != null && branch != null) {
            Optional<BranchSessionPoliciesVO.SessionWindowVO> win = branch.getSessionPoliciesSafe().getWindowsSafe().stream()
                    .filter(w -> w != null && w.getPreferredSession() == session)
                    .findFirst();
            if (win.isPresent() && win.get().getStartTime() != null && win.get().getEndTime() != null) {
                ws.setShiftName(code.getDefaultName() + " (" + formatTime(win.get().getStartTime()) + " - " + formatTime(win.get().getEndTime()) + ")");
                ws.setStartTime(win.get().getStartTime());
                ws.setEndTime(win.get().getEndTime());
                ws.setIsActive(Boolean.TRUE.equals(win.get().getIsActive()));
                return ws;
            }
        }

        ws.setShiftName(code.getDefaultName() + " (" + formatTime(code.getDefaultStartTime()) + " - " + formatTime(code.getDefaultEndTime()) + ")");
        ws.setStartTime(code.getDefaultStartTime());
        ws.setEndTime(code.getDefaultEndTime());
        ws.setIsActive(true);
        return ws;
    }

    private WorkShiftView buildDetachedWorkShift(ShiftCode code) {
        WorkShiftView ws = new WorkShiftView();
        ws.setShiftId(code.getCanonicalId());
        ws.setShiftCode(code.name());
        ws.setShiftName(code.getDefaultName());
        ws.setStartTime(code.getDefaultStartTime());
        ws.setEndTime(code.getDefaultEndTime());
        ws.setIsActive(true);
        return ws;
    }

    private static String overrideKey(Long branchId, ShiftCode code) {
        return branchId + ":" + code.name();
    }

    private static PreferredSession toPreferredSession(ShiftCode code) {
        if (code == null) return null;
        return switch (code) {
            case MORNING -> PreferredSession.MORNING;
            case AFTERNOON -> PreferredSession.AFTERNOON;
            case EVENING -> PreferredSession.EVENING;
            case FULL_DAY -> null;
        };
    }

    private static ShiftCode toShiftCode(PreferredSession session) {
        if (session == null) return null;
        return switch (session) {
            case MORNING -> ShiftCode.MORNING;
            case AFTERNOON -> ShiftCode.AFTERNOON;
            case EVENING -> ShiftCode.EVENING;
            default -> null;
        };
    }

    private record BranchWindowMatch(Branch branch, BranchSessionPoliciesVO.SessionWindowVO window) {}

    private void syncSessionWindowForShift(WorkShiftView shift) {
        if (shift == null || shift.getBranch() == null) {
            return;
        }
        PreferredSession session = resolveSession(shift);
        if (session == null) {
            return;
        }
        syncSingleSessionFromBranchShifts(shift.getBranch(), session, false);
        branchRepository.save(shift.getBranch());
    }

    private List<WorkShift> ensureDefaultShiftsInDb(Branch branch) {
        if (workShiftRepository == null || branch == null || branch.getBranchId() == null) {
            return List.of();
        }
        List<WorkShift> existing = workShiftRepository.findByBranchIdWithBranchOrderByStartTimeAsc(branch.getBranchId());
        if (existing != null && !existing.isEmpty()) {
            return existing;
        }
        List<WorkShift> defaults = new ArrayList<>();
        for (ShiftCode code : DEFAULT_SHIFT_CODES) {
            WorkShiftView canonical = buildCanonicalWorkShift(branch, code);
            WorkShift ws = new WorkShift();
            ws.setBranch(branch);
            ws.setShiftCode(code.name());
            ws.setShiftName(canonical.getShiftName());
            ws.setStartTime(canonical.getStartTime());
            ws.setEndTime(canonical.getEndTime());
            ws.setIsActive(Boolean.TRUE.equals(canonical.getIsActive()));
            defaults.add(ws);
        }
        return workShiftRepository.saveAll(defaults);
    }

    private WorkShiftView toWorkShiftView(WorkShift entity) {
        WorkShiftView ws = new WorkShiftView();
        ws.setShiftId(entity.getWorkShiftId());
        ws.setBranch(entity.getBranch());
        ws.setShiftCode(entity.getShiftCode());
        ws.setShiftName(entity.getShiftName());
        ws.setStartTime(entity.getStartTime());
        ws.setEndTime(entity.getEndTime());
        ws.setIsActive(entity.getIsActive());
        return ws;
    }

    private void syncSingleSessionFromBranchShifts(Branch branch, PreferredSession session, boolean deactivateIfMissing) {
        ShiftCode code = toShiftCode(session);
        WorkShiftView chosen = null;
        if (workShiftRepository != null && branch != null && branch.getBranchId() != null) {
            List<WorkShift> dbShifts = workShiftRepository.findByBranchIdWithBranchOrderByStartTimeAsc(branch.getBranchId());
            if (dbShifts != null && !dbShifts.isEmpty()) {
                chosen = dbShifts.stream()
                        .filter(ws -> Boolean.TRUE.equals(ws.getIsActive()))
                        .map(this::toWorkShiftView)
                        .filter(v -> resolveSession(v) == session)
                        .findFirst()
                        .orElse(null);
            }
        }
        if (chosen == null && workShiftRepository == null && code != null) {
            chosen = buildCanonicalWorkShift(branch, code);
        }

        List<BranchSessionPoliciesVO.SessionWindowVO> windows = branch.getSessionPoliciesSafe().getWindowsSafe();
        BranchSessionPoliciesVO.SessionWindowVO window = windows.stream()
                .filter(w -> w != null && w.getPreferredSession() == session)
                .findFirst()
                .orElseGet(() -> {
                    BranchSessionPoliciesVO.SessionWindowVO created = buildDefaultWindowVO(branch, session);
                    windows.add(created);
                    return created;
                });

        if (chosen != null) {
            LocalTime[] bounded = clampToBranchHours(branch, chosen.getStartTime(), chosen.getEndTime());
            if (bounded != null) {
                window.setStartTime(bounded[0]);
                window.setEndTime(bounded[1]);
                window.setIsActive(Boolean.TRUE.equals(chosen.getIsActive()));
                return;
            }
        }

        if (deactivateIfMissing || window.getWindowId() != null) {
            window.setIsActive(false);
        }
    }

    private BranchSessionPoliciesVO.SessionWindowVO buildDefaultWindowVO(Branch branch, PreferredSession session) {
        LocalTime start;
        LocalTime end;
        boolean active = true;
        switch (session) {
            case MORNING -> {
                start = LocalTime.of(8, 0);
                end = LocalTime.of(12, 0);
            }
            case AFTERNOON -> {
                start = LocalTime.of(13, 30);
                end = LocalTime.of(17, 30);
            }
            case EVENING -> {
                start = LocalTime.of(18, 0);
                LocalTime defaultEveningEnd = LocalTime.of(20, 30);
                if (branch.getClosingTime() != null && branch.getClosingTime().isBefore(defaultEveningEnd)) {
                    end = branch.getClosingTime();
                } else {
                    end = defaultEveningEnd;
                }
            }
            default -> {
                start = LocalTime.of(8, 0);
                end = LocalTime.of(12, 0);
                active = false;
            }
        }
        LocalTime[] bounded = clampToBranchHours(branch, start, end);
        BranchSessionPoliciesVO.SessionWindowVO w = new BranchSessionPoliciesVO.SessionWindowVO();
        w.setWindowId(computeWindowId(branch.getBranchId(), session));
        w.setPreferredSession(session);
        if (bounded != null) {
            w.setStartTime(bounded[0]);
            w.setEndTime(bounded[1]);
            w.setIsActive(active);
        } else {
            w.setStartTime(start);
            w.setEndTime(end.isAfter(start) ? end : LocalTime.of(20, 0));
            w.setIsActive(false);
        }
        return w;
    }

    private SessionWindowView toWindowView(Branch branch, BranchSessionPoliciesVO.SessionWindowVO vo) {
        SessionWindowView w = new SessionWindowView();
        w.setWindowId(resolveWindowId(branch, vo));
        w.setBranch(branch);
        w.setPreferredSession(vo.getPreferredSession());
        w.setStartTime(vo.getStartTime());
        w.setEndTime(vo.getEndTime());
        w.setIsActive(Boolean.TRUE.equals(vo.getIsActive()));
        return w;
    }

    private static Long computeWindowId(Long branchId, PreferredSession session) {
        long bId = branchId != null ? branchId : 0L;
        int idx = session != null ? BOOKABLE_SESSIONS.indexOf(session) + 1 : 0;
        return bId * 10L + Math.max(idx, 1);
    }

    private static Long resolveWindowId(Branch branch, BranchSessionPoliciesVO.SessionWindowVO vo) {
        if (vo.getWindowId() != null) {
            return vo.getWindowId();
        }
        return computeWindowId(branch != null ? branch.getBranchId() : null, vo.getPreferredSession());
    }

    private BranchWindowMatch findSessionWindowVO(Long windowId) {
        if (windowId == null) {
            throw new IllegalArgumentException("Không tìm thấy cấu hình ca khám.");
        }
        for (Branch branch : branchRepository.findAll()) {
            for (BranchSessionPoliciesVO.SessionWindowVO vo : branch.getSessionPoliciesSafe().getWindowsSafe()) {
                if (vo != null && Objects.equals(resolveWindowId(branch, vo), windowId)) {
                    return new BranchWindowMatch(branch, vo);
                }
            }
        }
        throw new IllegalArgumentException("Không tìm thấy cấu hình ca khám #" + windowId);
    }

    private LocalTime[] clampToBranchHours(Branch branch, LocalTime rawStart, LocalTime rawEnd) {
        if (rawStart == null || rawEnd == null || !rawEnd.isAfter(rawStart)) {
            return null;
        }
        LocalTime start = rawStart;
        LocalTime end = rawEnd;
        if (branch.getOpeningTime() != null && branch.getOpeningTime().isAfter(start)) {
            start = branch.getOpeningTime();
        }
        if (branch.getClosingTime() != null && branch.getClosingTime().isBefore(end)) {
            end = branch.getClosingTime();
        }
        if (!start.isBefore(end)) {
            return null;
        }
        return new LocalTime[]{start, end};
    }

    private boolean isOverLaborLimitShift(WorkShiftView shift) {
        if (shift == null || shift.getStartTime() == null || shift.getEndTime() == null) {
            return false;
        }
        long mins = Duration.between(shift.getStartTime(), shift.getEndTime()).toMinutes();
        return mins > MAX_SHIFT_MINUTES;
    }

    private Branch findBranch(Long branchId) {
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh #" + branchId));
    }

    private void validateTime(LocalTime start, LocalTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        }
        long mins = Duration.between(start, end).toMinutes();
        if (mins < MIN_SHIFT_MINUTES) {
            throw new IllegalArgumentException("Thời lượng ca làm việc tối thiểu phải từ 1 giờ (60 phút) trở lên.");
        }
        if (mins > MAX_SHIFT_MINUTES) {
            throw new IllegalArgumentException("Theo Điều 105 & 107 Bộ luật Lao động, một ca làm việc không được kéo dài quá 12 giờ/ngày (không tạo ca 24/24).");
        }
    }

    private String sessionLabel(PreferredSession session) {
        if (session == null) return "";
        return switch (session) {
            case MORNING -> "Ca Sáng";
            case AFTERNOON -> "Ca Chiều";
            case EVENING -> "Ca Tối";
            default -> session.name();
        };
    }

    private String formatTime(LocalTime time) {
        return time == null ? "--:--" : String.format("%02d:%02d", time.getHour(), time.getMinute());
    }
}
