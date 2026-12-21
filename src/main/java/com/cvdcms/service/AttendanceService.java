package com.cvdcms.service;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.enums.AttendanceStatus;
import com.cvdcms.entity.enums.ScheduleStatus;
import com.cvdcms.entity.enums.ShiftCode;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.service.StaffScheduleService.StaffScheduleView;
import com.cvdcms.service.WorkShiftService.WorkShiftView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// FT33 - Chấm công: Check-in / Check-out (SCR-33.2) và lịch sử chấm công (SCR-33.4) trên bảng staff_shifts.
@Service
public class AttendanceService {

    public static final class AttendanceRecordView {
        private Long attendanceId;
        private StaffProfile staff;
        private Branch branch;
        private LocalDate workDate;
        private LocalDateTime checkInAt;
        private LocalDateTime checkOutAt;
        private String checkInIp;
        private String checkOutIp;
        private Integer workedMinutes;
        private AttendanceStatus status = AttendanceStatus.ON_TIME;
        private Boolean isValidNetwork = true;
        private String notes;

        public Long getAttendanceId() { return attendanceId; }
        public void setAttendanceId(Long attendanceId) { this.attendanceId = attendanceId; }
        public StaffProfile getStaff() { return staff; }
        public void setStaff(StaffProfile staff) { this.staff = staff; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public LocalDate getWorkDate() { return workDate; }
        public void setWorkDate(LocalDate workDate) { this.workDate = workDate; }
        public LocalDateTime getCheckInAt() { return checkInAt; }
        public void setCheckInAt(LocalDateTime checkInAt) { this.checkInAt = checkInAt; }
        public LocalDateTime getCheckOutAt() { return checkOutAt; }
        public void setCheckOutAt(LocalDateTime checkOutAt) { this.checkOutAt = checkOutAt; }
        public String getCheckInIp() { return checkInIp; }
        public void setCheckInIp(String checkInIp) { this.checkInIp = checkInIp; }
        public String getCheckOutIp() { return checkOutIp; }
        public void setCheckOutIp(String checkOutIp) { this.checkOutIp = checkOutIp; }
        public Integer getWorkedMinutes() { return workedMinutes; }
        public void setWorkedMinutes(Integer workedMinutes) { this.workedMinutes = workedMinutes; }
        public AttendanceStatus getStatus() { return status; }
        public void setStatus(AttendanceStatus status) { this.status = status; }
        public Boolean getIsValidNetwork() { return isValidNetwork; }
        public void setIsValidNetwork(Boolean isValidNetwork) { this.isValidNetwork = isValidNetwork; }
        public String getNotes() { return notes; }
        public void setNotes(String notes) { this.notes = notes; }
    }

    private static final int GRACE_MINUTES = 15;

    private final StaffShiftRepository staffShiftRepository;
    private final StaffProfileRepository staffRepository;

    public AttendanceService(StaffShiftRepository staffShiftRepository,
                             StaffProfileRepository staffRepository) {
        this.staffShiftRepository = staffShiftRepository;
        this.staffRepository = staffRepository;
    }

    @Transactional(readOnly = true)
    public StaffProfile findStaffByUserId(Long userId) {
        return staffRepository.findByUserUserId(userId).orElse(null);
    }

    // Các ca ACTIVE của nhân viên trong ngày (đã sắp theo giờ bắt đầu).
    @Transactional(readOnly = true)
    public List<StaffScheduleView> getTodayShifts(Long staffId, LocalDate date) {
        List<StaffShift> shifts = staffShiftRepository.findByStaffAndDateAndStatus(staffId, date, "ACTIVE");
        List<StaffScheduleView> result = new ArrayList<>();
        for (StaffShift s : shifts) {
            result.add(toScheduleView(s));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public AttendanceRecordView findRecord(Long staffId, LocalDate date) {
        List<StaffShift> dayShifts = staffShiftRepository.findByStaffAndDateRangeWithDetails(staffId, date, date);
        return aggregateDayToAttendanceRecord(dayShifts);
    }

    // ===================== SCR-33.2: CHECK-IN / CHECK-OUT =====================

    @Transactional
    public AttendanceRecordView checkIn(Long userId, String clientIp) {
        StaffProfile staff = requireStaff(userId);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        List<StaffShift> shifts = staffShiftRepository.findByStaffAndDateAndStatus(staff.getStaffId(), today, "ACTIVE");
        if (shifts.isEmpty()) {
            throw new IllegalArgumentException("Hôm nay bạn chưa được xếp ca làm việc nên không thể check-in.");
        }

        boolean hasOpenCheckIn = shifts.stream()
                .anyMatch(s -> s.getActualCheckIn() != null && s.getActualCheckOut() == null);
        if (hasOpenCheckIn) {
            throw new IllegalArgumentException("Bạn đang trong ca làm việc. Vui lòng check-out ca hiện tại trước khi check-in ca mới.");
        }

        LocalTime currentTime = now.toLocalTime();
        StaffShift target = findCheckInTarget(shifts, currentTime, clientIp);
        if (target == null) {
            boolean allDone = shifts.stream().allMatch(s -> s.getActualCheckOut() != null);
            if (allDone) {
                throw new IllegalArgumentException("Bạn đã hoàn thành tất cả các ca làm việc được phân công hôm nay rồi.");
            }
            StaffShift lastShift = shifts.get(shifts.size() - 1);
            throw new IllegalArgumentException("Ca làm việc hôm nay ("
                    + shiftDisplayName(lastShift) + ": "
                    + lastShift.getStartTime() + " - "
                    + lastShift.getEndTime()
                    + ") đã kết thúc nên không thể check-in.");
        }

        Branch branch = target.getBranch();
        if (Boolean.FALSE.equals(branch.getIsActive())) {
            throw new IllegalArgumentException("Chi nhánh \"" + branch.getBranchName()
                    + "\" hiện đang ngừng hoạt động. Không thể thực hiện chấm công tại đây.");
        }
        requireValidNetwork(branch, clientIp);

        boolean isReCheckIn = target.getActualCheckIn() != null;
        if (!isReCheckIn) {
            target.setActualCheckIn(now);
        }
        target.setActualCheckOut(null);

        LocalTime checkInTime = target.getActualCheckIn().toLocalTime();
        LocalTime lateAfter = target.getStartTime().plusMinutes(GRACE_MINUTES);
        if (checkInTime.isAfter(lateAfter)) {
            target.setAttendanceStatus(AttendanceStatus.LATE.name());
        } else {
            target.setAttendanceStatus(AttendanceStatus.ON_TIME.name());
        }

        String shiftLog = (isReCheckIn ? "Vào lại " : "Vào ")
                + shiftDisplayName(target) + " (IP:" + normalizeIp(clientIp) + ")";
        target.setNotes(appendNote(target.getNotes(), shiftLog));

        staffShiftRepository.save(target);
        return aggregateDayToAttendanceRecord(staffShiftRepository.findByStaffAndDateRangeWithDetails(staff.getStaffId(), today, today));
    }

    private StaffShift findCheckInTarget(List<StaffShift> shifts, LocalTime currentTime, String clientIp) {
        // 1. Ưu tiên ca chưa check-in đang trong khung giờ vào ca (từ trước giờ bắt đầu 60 phút đến hết ca)
        for (StaffShift s : shifts) {
            if (s.getActualCheckIn() == null && isWithinCheckInWindow(currentTime, s)
                    && isAllowedIp(s.getBranch().getAllowedIpRange(), clientIp)) {
                return s;
            }
        }
        for (StaffShift s : shifts) {
            if (s.getActualCheckIn() == null && isWithinCheckInWindow(currentTime, s)) {
                return s;
            }
        }

        // 2. Cho phép check-in lại ca đã lỡ check-out khi ca đó vẫn chưa kết thúc
        StaffShift reCheckInMatchIp = shifts.stream()
                .filter(s -> s.getActualCheckIn() != null && s.getActualCheckOut() != null
                        && s.getEndTime() != null && !currentTime.isAfter(s.getEndTime())
                        && isAllowedIp(s.getBranch().getAllowedIpRange(), clientIp))
                .max(Comparator.comparing(StaffShift::getActualCheckOut))
                .orElse(null);
        if (reCheckInMatchIp != null) {
            return reCheckInMatchIp;
        }
        StaffShift reCheckInAny = shifts.stream()
                .filter(s -> s.getActualCheckIn() != null && s.getActualCheckOut() != null
                        && s.getEndTime() != null && !currentTime.isAfter(s.getEndTime()))
                .max(Comparator.comparing(StaffShift::getActualCheckOut))
                .orElse(null);
        if (reCheckInAny != null) {
            return reCheckInAny;
        }

        // 3. Fallback: ca chưa check-in sắp tới trong ngày (check-in sớm hơn 60 phút)
        for (StaffShift s : shifts) {
            if (s.getActualCheckIn() == null && s.getEndTime() != null && !currentTime.isAfter(s.getEndTime())
                    && isAllowedIp(s.getBranch().getAllowedIpRange(), clientIp)) {
                return s;
            }
        }
        for (StaffShift s : shifts) {
            if (s.getActualCheckIn() == null && s.getEndTime() != null && !currentTime.isAfter(s.getEndTime())) {
                return s;
            }
        }
        return null;
    }

    private static boolean isWithinCheckInWindow(LocalTime currentTime, StaffShift s) {
        if (s.getEndTime() == null || currentTime.isAfter(s.getEndTime())) {
            return false;
        }
        if (s.getStartTime() == null) {
            return true;
        }
        int startMinutes = s.getStartTime().toSecondOfDay() / 60;
        int nowMinutes = currentTime.toSecondOfDay() / 60;
        return nowMinutes >= Math.max(0, startMinutes - 60);
    }

    @Transactional
    public AttendanceRecordView checkOut(Long userId, String clientIp) {
        StaffProfile staff = requireStaff(userId);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        List<StaffShift> shifts = staffShiftRepository.findByStaffAndDateRangeWithDetails(staff.getStaffId(), today, today);
        StaffShift openShift = shifts.stream()
                .filter(s -> s.getActualCheckIn() != null && s.getActualCheckOut() == null)
                .findFirst()
                .orElse(null);

        if (openShift == null) {
            boolean anyCheckedIn = shifts.stream().anyMatch(s -> s.getActualCheckIn() != null);
            if (!anyCheckedIn) {
                throw new IllegalArgumentException("Bạn chưa check-in hôm nay nên không thể check-out.");
            }
            throw new IllegalArgumentException("Bạn đã check-out ca làm việc này rồi.");
        }

        requireValidNetwork(openShift.getBranch(), clientIp);

        LocalTime shiftEnd = openShift.getEndTime();
        LocalDateTime effectiveEndTime = now;
        if (shiftEnd != null) {
            LocalDateTime shiftEndDateTime = LocalDateTime.of(today, shiftEnd);
            if (openShift.getStartTime() != null && shiftEnd.isBefore(openShift.getStartTime())) {
                shiftEndDateTime = shiftEndDateTime.plusDays(1);
            }
            if (now.isAfter(shiftEndDateTime.plusMinutes(30))) {
                effectiveEndTime = shiftEndDateTime;
                openShift.setNotes(appendNote(openShift.getNotes(), "Tự động chốt theo giờ ca (" + shiftEnd + ")"));
            }
        }

        openShift.setActualCheckOut(effectiveEndTime);
        if (!AttendanceStatus.LATE.name().equals(openShift.getAttendanceStatus()) && shiftEnd != null) {
            if (now.toLocalTime().isBefore(shiftEnd.minusMinutes(GRACE_MINUTES))) {
                openShift.setAttendanceStatus(AttendanceStatus.EARLY_LEAVE.name());
            }
        }

        staffShiftRepository.save(openShift);
        return aggregateDayToAttendanceRecord(staffShiftRepository.findByStaffAndDateRangeWithDetails(staff.getStaffId(), today, today));
    }

    private StaffProfile requireStaff(Long userId) {
        StaffProfile staff = findStaffByUserId(userId);
        if (staff == null) {
            throw new IllegalArgumentException("Tài khoản của bạn chưa liên kết hồ sơ nhân viên.");
        }
        if (staff.getStatus() != StaffStatus.ACTIVE) {
            throw new IllegalArgumentException("Hồ sơ nhân viên không ở trạng thái đang làm việc.");
        }
        return staff;
    }

    // ===================== KIỂM TRA MẠNG WIFI / DẢI IP CHI NHÁNH =====================

    private void requireValidNetwork(Branch branch, String clientIp) {
        if (!isAllowedIp(branch.getAllowedIpRange(), clientIp)) {
            throw new IllegalArgumentException("Bạn không kết nối mạng Wifi của chi nhánh \""
                    + branch.getBranchName() + "\" (IP hiện tại: " + normalizeIp(clientIp)
                    + "). Vui lòng kết nối đúng Wifi phòng khám để chấm công.");
        }
    }

    public static boolean isAllowedIp(String allowedRange, String clientIp) {
        if (allowedRange == null || allowedRange.isBlank()) {
            return true;
        }
        String ip = normalizeIp(clientIp);
        for (String raw : allowedRange.split("[,;]")) {
            String entry = raw.trim();
            if (entry.isEmpty()) continue;
            if (entry.contains("/")) {
                if (matchesCidr(entry, ip)) return true;
            } else if (entry.contains("*")) {
                String regex = entry.replace(".", "\\.").replace("*", ".*");
                if (ip.matches(regex)) return true;
            } else if (entry.equals(ip)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeIp(String ip) {
        if (ip == null) return "";
        String v = ip.trim();
        if (v.equals("::1") || v.equals("0:0:0:0:0:0:0:1")) return "127.0.0.1";
        if (v.startsWith("::ffff:")) return v.substring(7);
        return v;
    }

    public static String getLocalPhysicalIp() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface.isLoopback() || !iface.isUp()) continue;
                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "127.0.0.1";
    }

    public static String resolveClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        String ip = (xForwardedFor != null && !xForwardedFor.isBlank())
                ? xForwardedFor.split(",")[0].trim()
                : request.getRemoteAddr();
        String normalized = normalizeIp(ip);
        if ("127.0.0.1".equals(normalized)) {
            String physicalIp = getLocalPhysicalIp();
            if (physicalIp != null && !physicalIp.isBlank() && !"127.0.0.1".equals(physicalIp)) {
                return physicalIp;
            }
        }
        return normalized;
    }

    private static boolean matchesCidr(String cidr, String ip) {
        try {
            String[] parts = cidr.split("/");
            int prefix = Integer.parseInt(parts[1].trim());
            long network = ipv4ToLong(parts[0].trim());
            long address = ipv4ToLong(ip);
            if (prefix < 0 || prefix > 32) return false;
            long mask = prefix == 0 ? 0 : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
            return (network & mask) == (address & mask);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static long ipv4ToLong(String ip) {
        String[] p = ip.split("\\.");
        if (p.length != 4) throw new IllegalArgumentException("IPv4 không hợp lệ");
        long result = 0;
        for (String part : p) {
            int n = Integer.parseInt(part);
            if (n < 0 || n > 255) throw new IllegalArgumentException("IPv4 không hợp lệ");
            result = (result << 8) | n;
        }
        return result;
    }

    // ===================== SCR-33.4: LỊCH SỬ & THỐNG KÊ =====================

    @Transactional(readOnly = true)
    public List<AttendanceRecordView> getMyHistory(Long staffId, YearMonth month) {
        List<StaffShift> shifts = staffShiftRepository.findByStaffAndDateRangeWithDetails(
                staffId, month.atDay(1), month.atEndOfMonth());
        return aggregateShiftsToRecords(shifts);
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, String> getShiftLabelsByDate(Long staffId, YearMonth month) {
        Map<LocalDate, String> map = new LinkedHashMap<>();
        List<StaffShift> shifts = staffShiftRepository.findByStaffAndDateRangeWithDetails(
                staffId, month.atDay(1), month.atEndOfMonth());
        DateTimeFormatter tf = DateTimeFormatter.ofPattern("HH:mm");
        for (StaffShift s : shifts) {
            if ("CANCELLED".equalsIgnoreCase(s.getStatus())) continue;
            String label = shiftDisplayName(s) + " ("
                    + s.getStartTime().format(tf) + " - "
                    + s.getEndTime().format(tf) + ")";
            map.merge(s.getShiftDate(), label, (oldVal, newVal) -> oldVal + ", " + newVal);
        }
        return map;
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecordView> getBranchHistory(Long branchId, YearMonth month) {
        List<StaffShift> shifts = (branchId == null)
                ? staffShiftRepository.findAllByDateRangeWithDetails(month.atDay(1), month.atEndOfMonth())
                : staffShiftRepository.findByBranchAndDateRangeWithDetails(branchId, month.atDay(1), month.atEndOfMonth());
        return aggregateShiftsToRecords(shifts);
    }

    @Transactional(readOnly = true)
    public long countActualWorkDays(Long staffId, LocalDate from, LocalDate to) {
        return staffShiftRepository.findByStaffAndDateRangeWithDetails(staffId, from, to).stream()
                .filter(s -> s.getActualCheckIn() != null)
                .map(StaffShift::getShiftDate)
                .distinct()
                .count();
    }

    public Map<String, Long> summarize(List<AttendanceRecordView> records) {
        long workDays = 0, onTime = 0, late = 0, early = 0, minutes = 0;
        for (AttendanceRecordView a : records) {
            if (a.getCheckInAt() != null) workDays++;
            if (a.getStatus() == AttendanceStatus.ON_TIME) onTime++;
            else if (a.getStatus() == AttendanceStatus.LATE) late++;
            else if (a.getStatus() == AttendanceStatus.EARLY_LEAVE) early++;
            if (a.getWorkedMinutes() != null) minutes += a.getWorkedMinutes();
        }
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("totalRecords", (long) (records != null ? records.size() : 0));
        m.put("workDays", workDays);
        m.put("onTime", onTime);
        m.put("late", late);
        m.put("earlyLeave", early);
        m.put("workedMinutes", minutes);
        return m;
    }

    public List<Map<String, Object>> summarizeByStaff(List<AttendanceRecordView> records) {
        return summarizeByStaff(null, null, records);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> summarizeByStaff(Long branchId, YearMonth month, List<AttendanceRecordView> records) {
        Map<Long, StaffProfile> staffMap = new LinkedHashMap<>();
        Map<Long, List<AttendanceRecordView>> groupedRecords = new LinkedHashMap<>();
        Map<Long, Set<LocalDate>> scheduledDatesByStaff = new LinkedHashMap<>();

        if (month != null) {
            List<StaffShift> shifts = (branchId != null)
                    ? staffShiftRepository.findByBranchAndDateRangeWithDetails(branchId, month.atDay(1), month.atEndOfMonth())
                    : staffShiftRepository.findAllByDateRangeWithDetails(month.atDay(1), month.atEndOfMonth());
            for (StaffShift sc : shifts) {
                if ("CANCELLED".equalsIgnoreCase(sc.getStatus()) || sc.getStaff() == null) continue;
                Long sid = sc.getStaff().getStaffId();
                staffMap.putIfAbsent(sid, sc.getStaff());
                groupedRecords.computeIfAbsent(sid, k -> new ArrayList<>());
                scheduledDatesByStaff.computeIfAbsent(sid, k -> new HashSet<>()).add(sc.getShiftDate());
            }
        }

        for (AttendanceRecordView a : records) {
            if (a.getStaff() == null) continue;
            Long sid = a.getStaff().getStaffId();
            staffMap.putIfAbsent(sid, a.getStaff());
            groupedRecords.computeIfAbsent(sid, k -> new ArrayList<>()).add(a);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Long, StaffProfile> entry : staffMap.entrySet()) {
            Long sid = entry.getKey();
            StaffProfile staff = entry.getValue();
            List<AttendanceRecordView> list = groupedRecords.getOrDefault(sid, List.of());
            Map<String, Long> s = summarize(list);
            long scheduledDays = scheduledDatesByStaff.containsKey(sid)
                    ? scheduledDatesByStaff.get(sid).size()
                    : s.getOrDefault("workDays", 0L);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("staffId", sid);
            row.put("fullName", staff.getFullName());
            row.put("staffCode", staff.getStaffCode());
            row.put("scheduledDays", scheduledDays);
            row.putAll(s);
            result.add(row);
        }
        result.sort((x, y) -> String.valueOf(x.get("fullName")).compareToIgnoreCase(String.valueOf(y.get("fullName"))));
        return result;
    }

    // ===================== VIEW MAPPING HELPERS =====================

    private List<AttendanceRecordView> aggregateShiftsToRecords(List<StaffShift> shifts) {
        Map<String, List<StaffShift>> byStaffDate = new LinkedHashMap<>();
        for (StaffShift s : shifts) {
            if (s.getStaff() == null || s.getShiftDate() == null) continue;
            if (s.getActualCheckIn() == null && !isRecordedAttendanceStatus(s.getAttendanceStatus())) continue;
            String key = s.getStaff().getStaffId() + "#" + s.getShiftDate();
            byStaffDate.computeIfAbsent(key, k -> new ArrayList<>()).add(s);
        }
        List<AttendanceRecordView> records = new ArrayList<>();
        for (List<StaffShift> group : byStaffDate.values()) {
            AttendanceRecordView rec = aggregateDayToAttendanceRecord(group);
            if (rec != null) {
                records.add(rec);
            }
        }
        records.sort(Comparator.comparing(AttendanceRecordView::getWorkDate).reversed());
        return records;
    }

    private AttendanceRecordView aggregateDayToAttendanceRecord(List<StaffShift> dayShifts) {
        if (dayShifts == null || dayShifts.isEmpty()) return null;
        List<StaffShift> attended = dayShifts.stream()
                .filter(s -> s.getActualCheckIn() != null || isRecordedAttendanceStatus(s.getAttendanceStatus()))
                .toList();
        if (attended.isEmpty()) return null;

        StaffShift first = attended.get(0);
        StaffShift latest = attended.get(attended.size() - 1);

        AttendanceRecordView rec = new AttendanceRecordView();
        rec.setAttendanceId(first.getShiftId());
        rec.setStaff(first.getStaff());
        rec.setBranch(latest.getBranch());
        rec.setWorkDate(first.getShiftDate());
        rec.setIsValidNetwork(true);

        LocalDateTime latestIn = null;
        LocalDateTime latestOut = null;
        boolean hasOpen = false;
        int totalMinutes = 0;
        AttendanceStatus aggStatus = AttendanceStatus.ON_TIME;
        StringBuilder notes = new StringBuilder();

        for (StaffShift s : attended) {
            if (s.getActualCheckIn() != null) {
                if (latestIn == null || s.getActualCheckIn().isAfter(latestIn)) {
                    latestIn = s.getActualCheckIn();
                }
                if (s.getActualCheckOut() == null) {
                    hasOpen = true;
                } else {
                    if (latestOut == null || s.getActualCheckOut().isAfter(latestOut)) {
                        latestOut = s.getActualCheckOut();
                    }
                    totalMinutes += (int) Math.max(0, Duration.between(s.getActualCheckIn(), s.getActualCheckOut()).toMinutes());
                }
            }
            AttendanceStatus st = parseAttendanceStatus(s.getAttendanceStatus());
            if (st == AttendanceStatus.LATE) {
                aggStatus = AttendanceStatus.LATE;
            } else if (st == AttendanceStatus.EARLY_LEAVE && aggStatus != AttendanceStatus.LATE) {
                aggStatus = AttendanceStatus.EARLY_LEAVE;
            } else if (st == AttendanceStatus.ON_LEAVE && latestIn == null) {
                aggStatus = AttendanceStatus.ON_LEAVE;
            } else if (st == AttendanceStatus.ABSENT && latestIn == null) {
                aggStatus = AttendanceStatus.ABSENT;
            }
            if (s.getNotes() != null && !s.getNotes().isBlank()) {
                if (!notes.isEmpty()) notes.append(" | ");
                notes.append(s.getNotes());
            }
        }

        rec.setCheckInAt(latestIn);
        rec.setCheckOutAt(hasOpen ? null : latestOut);
        rec.setWorkedMinutes(totalMinutes);
        rec.setStatus(aggStatus);
        rec.setNotes(notes.isEmpty() ? null : notes.toString());
        return rec;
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

        WorkShiftView ws = new WorkShiftView();
        ShiftCode code = ss.getShiftCode() != null ? ss.getShiftCode() : ShiftCode.MORNING;
        ws.setShiftId(code.getCanonicalId());
        ws.setBranch(ss.getBranch());
        ws.setShiftCode(code.name());
        ws.setShiftName(code.getDefaultName());
        ws.setStartTime(ss.getStartTime());
        ws.setEndTime(ss.getEndTime());
        ws.setIsActive(true);
        sc.setShift(ws);
        return sc;
    }

    private static boolean isRecordedAttendanceStatus(String status) {
        if (status == null) return false;
        return switch (status.toUpperCase()) {
            case "ON_TIME", "LATE", "EARLY_LEAVE", "ABSENT", "ON_LEAVE" -> true;
            default -> false;
        };
    }

    private static AttendanceStatus parseAttendanceStatus(String status) {
        if (status == null) return AttendanceStatus.ON_TIME;
        try {
            return AttendanceStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return AttendanceStatus.ON_TIME;
        }
    }

    private static ScheduleStatus parseScheduleStatus(String status) {
        if (status == null) return ScheduleStatus.SCHEDULED;
        return switch (status.trim().toUpperCase()) {
            case "ON_LEAVE" -> ScheduleStatus.ON_LEAVE;
            case "CANCELLED" -> ScheduleStatus.CANCELLED;
            default -> ScheduleStatus.SCHEDULED;
        };
    }

    private static String shiftDisplayName(StaffShift s) {
        return s.getShiftCode() != null ? s.getShiftCode().getDefaultName() : "Ca làm việc";
    }

    private static String appendNote(String existing, String addition) {
        String combined = (existing == null || existing.isBlank())
                ? addition
                : (existing.contains(addition) ? existing : existing + " | " + addition);
        return combined.length() > 255 ? combined.substring(0, 255) : combined;
    }
}
