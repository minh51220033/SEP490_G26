package com.cvdcms.controller;

import com.cvdcms.DTO.DoctorShiftReplacementLogView;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.ChairStatus;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.entity.enums.DoctorShiftAssignmentRole;
import com.cvdcms.entity.enums.DoctorShiftAssignmentStatus;
import com.cvdcms.entity.enums.RoomStatus;
import com.cvdcms.entity.enums.ScheduleStatus;
import com.cvdcms.entity.enums.ShiftCode;
import com.cvdcms.repository.ClinicResourceRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.service.BranchService;
import com.cvdcms.service.DoctorShiftAssignmentService;
import com.cvdcms.service.StaffScheduleService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

// FT33 - Phân ca làm việc: SCR-33.1 (bảng phân ca tuần - ADMIN), SCR-33.3 (lịch cá nhân - mọi nhân viên).
@Controller
public class StaffScheduleController {

    private final StaffScheduleService scheduleService;
    private final BranchService branchService;
    private final com.cvdcms.repository.UserRepository userRepository;
    private final StaffShiftRepository staffShiftRepository;

    @Autowired(required = false)
    private DoctorShiftAssignmentService doctorShiftAssignmentService;

    @Autowired(required = false)
    private ClinicResourceRepository clinicResourceRepository;

    @Autowired(required = false)
    private com.cvdcms.service.ResourceAssignmentAdminService resourceAssignmentAdminService;

    public StaffScheduleController(StaffScheduleService scheduleService, BranchService branchService, com.cvdcms.repository.UserRepository userRepository, StaffShiftRepository staffShiftRepository) {
        this.scheduleService = scheduleService;
        this.branchService = branchService;
        this.userRepository = userRepository;
        this.staffShiftRepository = staffShiftRepository;
    }

    private void addLayoutAttributes(HttpSession session, Model model) {
        model.addAttribute("roleNames", session.getAttribute("roleNames"));
        if (session.getAttribute("loggedInUser") instanceof User u) {
            model.addAttribute("displayName", u.getUsername());
        }
    }

    private boolean isLoggedIn(HttpSession session) {
        return session.getAttribute("loggedInUser") instanceof User;
    }

    private void requireAdmin(HttpSession session) {
        if (!isLoggedIn(session)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        User user = (User) session.getAttribute("loggedInUser");
        if (!userRepository.hasActivePermission(user.getUserId(), "SCHEDULE_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xếp lịch làm việc.");
        }
    }

    private void requireBranchAccess(HttpSession session, Long branchId) {
        if (branchId == null) return;
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null || user.getUserId() == null
                || !branchService.canUserAccessBranch(user.getUserId(), branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền thao tác lịch trực của cơ sở này.");
        }
    }

    // ===================== SCR-33.1: BẢNG PHÂN CA TUẦN =====================

    @GetMapping("/admin/schedules")
    public String weeklySchedule(@RequestParam(required = false) Long branchId,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate filterDate,
                                 @RequestParam(required = false) Long filterShiftId,
                                 @RequestParam(required = false) Long filterRoomId,
                                 @RequestParam(required = false) Long filterStaffId,
                                 @RequestParam(required = false, defaultValue = "ALL") String filterStatus,
                                 @RequestParam(required = false, defaultValue = "ALL") String viewType,
                                 Model model, HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        addLayoutAttributes(session, model);

        User currentUser = (User) session.getAttribute("loggedInUser");
        boolean isAdminUser = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        model.addAttribute("isAdminUser", isAdminUser);

        List<Branch> branches = currentUser != null && currentUser.getUserId() != null
                ? branchService.getUserAccessibleBranches(currentUser.getUserId())
                : branchService.getActiveBranches();
        model.addAttribute("branches", branches);

        LocalDate monday = StaffScheduleService.mondayOf(week != null ? week : LocalDate.now());
        model.addAttribute("monday", monday);
        model.addAttribute("prevWeek", monday.minusWeeks(1));
        model.addAttribute("nextWeek", monday.plusWeeks(1));
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("filterDate", filterDate);
        model.addAttribute("filterShiftId", filterShiftId);
        model.addAttribute("filterRoomId", filterRoomId);
        model.addAttribute("filterStaffId", filterStaffId);
        model.addAttribute("filterStatus", filterStatus);
        model.addAttribute("viewType", viewType);

        // Đảm bảo branchId hợp lệ thuộc danh sách chi nhánh đang hoạt động; không cho phép Toàn hệ thống
        if (branchId != null) {
            Long targetBranchId = branchId;
            if (branches.stream().noneMatch(b -> b.getBranchId().equals(targetBranchId))) {
                branchId = null;
            }
        }
        if (branchId == null) {
            Object sb = session.getAttribute("currentBranchId");
            if (sb instanceof Long l && branches.stream().anyMatch(b -> b.getBranchId().equals(l))) {
                branchId = l;
            } else if (sb instanceof String s && !s.isBlank()) {
                try {
                    Long l = Long.parseLong(s);
                    if (branches.stream().anyMatch(b -> b.getBranchId().equals(l))) {
                        branchId = l;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        if (branchId == null && !branches.isEmpty()) {
            branchId = branches.get(0).getBranchId();
        }
        model.addAttribute("selectedBranchId", branchId);
        model.addAttribute("currentBranchId", branchId);
        model.addAttribute("activeMenu", "schedules");

        if (branchId != null) {
            Long finalId = branchId;
            Branch currentBranch = branches.stream().filter(b -> b.getBranchId().equals(finalId)).findFirst().orElse(null);
            model.addAttribute("currentBranch", currentBranch);
            model.addAttribute("selectedBranch", currentBranch);
            session.setAttribute("currentBranchId", branchId);

            var shifts = scheduleService.getShifts(branchId);
            var matrix = scheduleService.buildWeekMatrix(branchId, monday, shifts);
            model.addAttribute("shifts", shifts);
            model.addAttribute("matrix", matrix);
            var assignableStaff = scheduleService.getAssignableStaff(branchId);
            model.addAttribute("assignableStaff", assignableStaff);
            var assignableSupportStaff = assignableStaff.stream()
                    .filter(a -> a.getRole() == null || !isDoctorRoleName(a.getRole().getRoleName()))
                    .toList();
            model.addAttribute("assignableSupportStaff", assignableSupportStaff);

            List<LocalDate> weekDays = new ArrayList<>(matrix.keySet());
            model.addAttribute("weekDays", weekDays);
            List<LocalDate> displayedDays = (filterDate != null && weekDays.contains(filterDate))
                    ? List.of(filterDate) : weekDays;
            var displayedShifts = (filterShiftId != null)
                    ? shifts.stream().filter(sh -> filterShiftId.equals(sh.getShiftId())).toList()
                    : shifts;
            model.addAttribute("displayedDays", displayedDays);
            model.addAttribute("displayedShifts", displayedShifts);

            List<ClinicResource> activeRooms = clinicResourceRepository != null
                    ? clinicResourceRepository.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                            branchId, ClinicResourceType.ROOM, RoomStatus.ACTIVE.name())
                    : List.of();
            model.addAttribute("activeRooms", activeRooms);
            Map<Long, ClinicResource> roomByIdMap = new LinkedHashMap<>();
            for (ClinicResource rm : activeRooms) {
                roomByIdMap.put(rm.getRoomId(), rm);
            }
            model.addAttribute("roomByIdMap", roomByIdMap);

            Map<Long, Long> activeChairCountByRoom = new LinkedHashMap<>();
            Map<Long, List<Map<String, Object>>> chairsByRoomMap = new LinkedHashMap<>();
            if (clinicResourceRepository != null) {
                for (ClinicResource ch : clinicResourceRepository.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                        branchId, ClinicResourceType.DENTAL_CHAIR)) {
                    if (ch.getRoom() == null || ch.getRoom().getRoomId() == null) continue;
                    Long rid = ch.getRoom().getRoomId();
                    ChairStatus chairStatus = ch.getChairStatus();
                    boolean isAvail = chairStatus == ChairStatus.AVAILABLE
                            || chairStatus == ChairStatus.IN_USE
                            || chairStatus == ChairStatus.TURNOVER;
                    if (isAvail) {
                        activeChairCountByRoom.merge(rid, 1L, Long::sum);
                    }
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("chairId", ch.getChairId());
                    item.put("chairCode", ch.getChairCode());
                    item.put("chairName", ch.getChairName());
                    item.put("status", chairStatus != null ? chairStatus.name() : "AVAILABLE");
                    item.put("operational", isAvail);
                    chairsByRoomMap.computeIfAbsent(rid, k -> new ArrayList<>()).add(item);
                }
            }
            model.addAttribute("activeChairCountByRoom", activeChairCountByRoom);
            String roomChairsJson = "{}";
            try {
                roomChairsJson = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(chairsByRoomMap);
            } catch (Exception ignored) {}
            model.addAttribute("roomChairsJson", roomChairsJson);

            List<StaffProfile> branchDoctors = doctorShiftAssignmentService != null
                    ? doctorShiftAssignmentService.findBranchDoctors(branchId)
                    : List.of();
            model.addAttribute("branchDoctors", branchDoctors);
            Set<Long> doctorStaffIds = new HashSet<>();
            for (StaffProfile d : branchDoctors) {
                doctorStaffIds.add(d.getStaffId());
            }

            Map<Long, List<Map<String, Object>>> roomDoctorsMap = new LinkedHashMap<>();
            Map<Long, Set<Long>> roomDoctorIdsSeen = new LinkedHashMap<>();
            for (ClinicResource rm : activeRooms) {
                roomDoctorsMap.put(rm.getRoomId(), new ArrayList<>());
                roomDoctorIdsSeen.put(rm.getRoomId(), new LinkedHashSet<>());
            }
            // Chỉ nạp danh sách bác sĩ đã được cấp quyền phân công phòng trong Hồ sơ nhân sự -> tab Phòng & Dịch vụ chuyên môn
            if (resourceAssignmentAdminService != null) {
                for (var ra : resourceAssignmentAdminService.getActiveRoomAssignments(branchId, null)) {
                    if (ra.getStaff() == null || ra.getStaff().getStaffId() == null
                            || ra.getRoom() == null || ra.getRoom().getRoomId() == null) continue;
                    Long rid = ra.getRoom().getRoomId();
                    Long sid = ra.getStaff().getStaffId();
                    if (!doctorStaffIds.contains(sid) || !roomDoctorIdsSeen.containsKey(rid)) continue;
                    if (roomDoctorIdsSeen.get(rid).add(sid)) {
                        Map<String, Object> entry = new LinkedHashMap<>();
                        entry.put("staffId", sid);
                        entry.put("effectiveFrom", ra.getEffectiveFrom() != null ? ra.getEffectiveFrom().toString() : null);
                        entry.put("effectiveTo", ra.getEffectiveTo() != null ? ra.getEffectiveTo().toString() : null);
                        roomDoctorsMap.get(rid).add(entry);
                    }
                }
            }
            String roomDoctorsJson = "{}";
            try {
                roomDoctorsJson = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(roomDoctorsMap);
            } catch (Exception ignored) {}
            model.addAttribute("roomDoctorsJson", roomDoctorsJson);

            // Cấu trúc Chi nhánh -> Ngày -> Ca -> Phòng -> Danh sách bác sĩ
            var weekDoctorAssignments = Optional.ofNullable(doctorShiftAssignmentService)
                    .map(svc -> svc.findWeekAssignments(finalId, monday, monday.plusDays(6)))
                    .orElseGet(List::of);

            Set<Long> roomAssignedScheduleIds = new HashSet<>();
            Set<String> activeDoctorRoomSlots = new HashSet<>();
            Map<LocalDate, Map<Long, Map<Long, List<Object>>>> doctorRoomMatrix = new LinkedHashMap<>();
            Map<LocalDate, Map<Long, List<ClinicResource>>> emptyRoomsMatrix = new LinkedHashMap<>();

            for (LocalDate d : displayedDays) {
                Map<Long, Map<Long, List<Object>>> shiftMap = new LinkedHashMap<>();
                Map<Long, List<ClinicResource>> emptyShiftMap = new LinkedHashMap<>();
                for (var sh : displayedShifts) {
                    Map<Long, List<Object>> roomMap = new LinkedHashMap<>();
                    for (ClinicResource rm : activeRooms) {
                        if (filterRoomId != null && !filterRoomId.equals(rm.getRoomId())) {
                            continue;
                        }
                        roomMap.put(rm.getRoomId(), new ArrayList<>());
                    }
                    shiftMap.put(sh.getShiftId(), roomMap);
                    emptyShiftMap.put(sh.getShiftId(), new ArrayList<>());
                }
                doctorRoomMatrix.put(d, shiftMap);
                emptyRoomsMatrix.put(d, emptyShiftMap);
            }

            for (var dsa : weekDoctorAssignments) {
                if (dsa.getStaffSchedule() != null) {
                    roomAssignedScheduleIds.add(dsa.getStaffSchedule().getScheduleId());
                }
                Map<Long, Map<Long, List<Object>>> shiftMap = doctorRoomMatrix.get(dsa.getWorkDate());
                if (shiftMap == null) continue;
                Long matchedShiftId = dsa.getShift() != null ? dsa.getShift().getShiftId() : null;
                Map<Long, List<Object>> roomMap = matchedShiftId != null ? shiftMap.get(matchedShiftId) : null;
                if (roomMap == null && dsa.getShift() != null) {
                    // Khớp dự phòng theo giờ ca hoặc ShiftCode cho ca tùy chỉnh / chi nhánh khác CN-Q1
                    LocalTime dsaStart = dsa.getShift().getStartTime();
                    LocalTime dsaEnd = dsa.getShift().getEndTime();
                    ShiftCode dsaCode = ShiftCode.fromCodeOrName(
                            dsa.getShift().getShiftCode(), dsa.getShift().getShiftName(), dsaStart, dsaEnd);
                    for (var sh : displayedShifts) {
                        if (dsaStart != null && dsaEnd != null
                                && dsaStart.equals(sh.getStartTime()) && dsaEnd.equals(sh.getEndTime())) {
                            matchedShiftId = sh.getShiftId();
                            roomMap = shiftMap.get(matchedShiftId);
                            break;
                        }
                    }
                    if (roomMap == null) {
                        for (var sh : displayedShifts) {
                            ShiftCode shCode = ShiftCode.fromCodeOrName(
                                    sh.getShiftCode(), sh.getShiftName(), sh.getStartTime(), sh.getEndTime());
                            if (shCode == dsaCode && shiftMap.containsKey(sh.getShiftId())) {
                                matchedShiftId = sh.getShiftId();
                                roomMap = shiftMap.get(matchedShiftId);
                                break;
                            }
                        }
                    }
                }
                if (roomMap == null) continue;
                if (filterRoomId != null && !filterRoomId.equals(dsa.getRoom().getRoomId())) continue;
                if (filterStaffId != null && !filterStaffId.equals(dsa.getStaff().getStaffId())) continue;
                if (!matchesStatusFilter(dsa.getStatus(), filterStatus)) continue;
                roomMap.computeIfAbsent(dsa.getRoom().getRoomId(), k -> new ArrayList<>()).add(dsa);
                if (dsa.getStatus() == DoctorShiftAssignmentStatus.ACTIVE) {
                    activeDoctorRoomSlots.add(dsa.getWorkDate() + "|" + matchedShiftId + "|" + dsa.getRoom().getRoomId());
                }
            }

            // Chỉ giữ card phòng nếu: có bác sĩ trong ca đó HOẶC đang lọc phòng cụ thể HOẶC lọc EMPTY_ROOM;
            // đồng thời gom danh sách phòng chưa có bác sĩ ACTIVE vào emptyRoomsMatrix để hiển thị cảnh báo gọn.
            for (LocalDate d : displayedDays) {
                for (var sh : displayedShifts) {
                    Map<Long, List<Object>> roomMap = doctorRoomMatrix.get(d).get(sh.getShiftId());
                    List<ClinicResource> emptyRooms = emptyRoomsMatrix.get(d).get(sh.getShiftId());
                    Iterator<Map.Entry<Long, List<Object>>> it = roomMap.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<Long, List<Object>> e = it.next();
                        List<Object> list = e.getValue();
                        boolean hasAnyActiveDoctor = activeDoctorRoomSlots.contains(d + "|" + sh.getShiftId() + "|" + e.getKey());
                        if (!hasAnyActiveDoctor) {
                            activeRooms.stream().filter(r -> Objects.equals(r.getRoomId(), e.getKey())).findFirst()
                                    .ifPresent(emptyRooms::add);
                        }
                        boolean showEmptyExplicit = "EMPTY_ROOM".equalsIgnoreCase(filterStatus) || filterRoomId != null;
                        if (list.isEmpty() && !showEmptyExplicit) {
                            it.remove();
                        } else if ("EMPTY_ROOM".equalsIgnoreCase(filterStatus) && hasAnyActiveDoctor) {
                            it.remove();
                        }
                    }
                }
            }

            // Nhân sự hỗ trợ ca (Lễ tân / Kế toán / Kho / Điều dưỡng... & lịch trực cũ chưa gắn phòng)
            Map<LocalDate, Map<Long, List<Object>>> supportMatrix = new LinkedHashMap<>();
            for (LocalDate d : displayedDays) {
                Map<Long, List<Object>> shMap = new LinkedHashMap<>();
                for (var sh : displayedShifts) {
                    var rawList = matrix.getOrDefault(d, Map.of()).getOrDefault(sh.getShiftId(), List.of());
                    List<Object> filtered = new ArrayList<>();
                    for (var sc : rawList) {
                        if (sc.getStatus() == ScheduleStatus.CANCELLED) {
                            continue;
                        }
                        if (roomAssignedScheduleIds.contains(sc.getScheduleId())) {
                            continue;
                        }
                        if (filterStaffId != null && (sc.getStaff() == null || !filterStaffId.equals(sc.getStaff().getStaffId()))) {
                            continue;
                        }
                        if ("ON_LEAVE".equalsIgnoreCase(filterStatus) && sc.getStatus() != ScheduleStatus.ON_LEAVE) {
                            continue;
                        }
                        if ("ACTIVE".equalsIgnoreCase(filterStatus) && sc.getStatus() != ScheduleStatus.SCHEDULED) {
                            continue;
                        }
                        if ("REPLACED".equalsIgnoreCase(filterStatus) || "EMPTY_ROOM".equalsIgnoreCase(filterStatus)) {
                            continue;
                        }
                        filtered.add(sc);
                    }
                    shMap.put(sh.getShiftId(), filtered);
                }
                supportMatrix.put(d, shMap);
            }

            model.addAttribute("doctorRoomMatrix", doctorRoomMatrix);
            model.addAttribute("emptyRoomsMatrix", emptyRoomsMatrix);
            model.addAttribute("supportMatrix", supportMatrix);
            model.addAttribute("doctorStaffIds", doctorStaffIds);
            model.addAttribute("replacementLogs", doctorShiftAssignmentService != null
                    ? doctorShiftAssignmentService.findReplacementLogs(branchId, monday, monday.plusDays(6))
                    : List.<DoctorShiftReplacementLogView>of());

            // Danh sách nhân viên đã chấm công hôm nay tại chi nhánh (staffId -> giờ check-in HH:mm)
            java.util.Map<Long, String> checkedInStaffTimesToday = new java.util.HashMap<>();
            LocalDate today = LocalDate.now();
            for (StaffShift a : staffShiftRepository.findByBranchAndDateAndStatus(branchId, today, "ACTIVE")) {
                if (a.getActualCheckIn() != null && a.getStaff() != null && a.getStaff().getStaffId() != null) {
                    checkedInStaffTimesToday.put(a.getStaff().getStaffId(),
                            a.getActualCheckIn().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
                }
            }
            model.addAttribute("checkedInStaffTimesToday", checkedInStaffTimesToday);
        }
        return "schedule/weekly";
    }

    private static boolean isDoctorRoleName(String roleName) {
        if (roleName == null) return false;
        String r = roleName.trim().toUpperCase(Locale.ROOT);
        return r.contains("BAC_SI") || r.contains("DOCTOR") || r.contains("BÁC SĨ");
    }

    private static boolean matchesStatusFilter(DoctorShiftAssignmentStatus status, String filterStatus) {
        if (filterStatus == null || "ALL".equalsIgnoreCase(filterStatus) || "EMPTY_ROOM".equalsIgnoreCase(filterStatus)) {
            // Mặc định ẩn bác sĩ đã bị thay thế (REPLACED) và đã gỡ khỏi phòng (CANCELLED)
            return status != DoctorShiftAssignmentStatus.REPLACED
                    && status != DoctorShiftAssignmentStatus.CANCELLED;
        }
        return status != null && status.name().equalsIgnoreCase(filterStatus.trim());
    }

    @PostMapping("/admin/schedules/assign")
    public String assign(@RequestParam Long branchId,
                         @RequestParam Long staffId,
                         @RequestParam Long shiftId,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate workDate,
                         @RequestParam(required = false) String note,
                         RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        try {
            boolean isDoctorInBranch = scheduleService.getAssignableStaff(branchId).stream()
                    .anyMatch(a -> a.getStaff() != null && Objects.equals(staffId, a.getStaff().getStaffId())
                            && a.getRole() != null && isDoctorRoleName(a.getRole().getRoleName()));
            if (isDoctorInBranch) {
                throw new IllegalArgumentException("Bác sĩ phải được phân công trực theo phòng qua nút '+ Phòng/BS'.");
            }
            scheduleService.assign(branchId, staffId, shiftId, workDate, note);
            ra.addFlashAttribute("successMessage", "Đã xếp ca làm việc.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return redirectWeek(branchId, workDate);
    }

    @PostMapping("/admin/schedules/{id}/delete")
    public String delete(@PathVariable Long id,
                         @RequestParam Long branchId,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
                         RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        try {
            boolean hadAttendance = scheduleService.remove(id);
            if (hadAttendance) {
                ra.addFlashAttribute("successMessage", "Đã gỡ nhân viên khỏi ca trực và tự động hủy lượt chấm công nhầm hôm nay.");
            } else {
                ra.addFlashAttribute("successMessage", "Đã gỡ nhân viên khỏi ca trực.");
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return redirectWeek(branchId, week);
    }

    @PostMapping("/admin/schedules/copy-week")
    public String copyWeek(@RequestParam Long branchId,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
                           RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        LocalDate monday = StaffScheduleService.mondayOf(week);
        try {
            StaffScheduleService.CopyWeekReport report = scheduleService.copyWeekWithReport(branchId, monday.minusWeeks(1), monday);
            if (report.copied() > 0) {
                if (report.skipped() > 0 && !report.summaryReasons().isBlank()) {
                    ra.addFlashAttribute("successMessage",
                            "Đã sao chép " + report.copied() + " ca từ tuần trước (bỏ qua " + report.skipped() + " ca: " + report.summaryReasons() + ").");
                } else {
                    ra.addFlashAttribute("successMessage", "Đã sao chép " + report.copied() + " ca từ tuần trước.");
                }
            } else if (report.activeSources() == 0) {
                ra.addFlashAttribute("errorMessage", "Tuần trước không có ca nào để sao chép.");
            } else if (!report.summaryReasons().isBlank()) {
                ra.addFlashAttribute("errorMessage", "Không thể sao chép ca nào từ tuần trước (" + report.summaryReasons() + ").");
            } else {
                ra.addFlashAttribute("errorMessage", "Tuần trước không có ca nào để sao chép (hoặc đã được xếp đủ).");
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return redirectWeek(branchId, monday);
    }

    // ===================== PHÂN CÔNG & THAY THẾ BÁC SĨ THEO PHÒNG / CA =====================

    @PostMapping("/admin/schedules/doctor-shifts/assign")
    public String assignDoctorsToRoom(
            @RequestParam Long branchId,
            @RequestParam Long shiftId,
            @RequestParam Long roomId,
            @RequestParam(required = false) Long chairId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate workDate,
            @RequestParam(name = "staffIds", required = false) List<Long> staffIds,
            @RequestParam(required = false) DoctorShiftAssignmentRole role,
            @RequestParam(required = false) String note,
            RedirectAttributes ra,
            HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        User user = (User) session.getAttribute("loggedInUser");
        try {
            if (doctorShiftAssignmentService == null) {
                throw new IllegalStateException("Dịch vụ phân công bác sĩ theo phòng chưa sẵn sàng.");
            }
            var created = doctorShiftAssignmentService.assignDoctorsToRoom(
                    branchId, workDate, shiftId, roomId, chairId, staffIds, role, note, user != null ? user.getUserId() : null);
            ra.addFlashAttribute("successMessage", "Đã phân công " + created.size() + " bác sĩ vào phòng trực.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ResponseStatusException ex) {
            ra.addFlashAttribute("errorMessage",
                    ex.getReason() != null && !ex.getReason().isBlank() ? ex.getReason() : ex.getMessage());
        }
        return redirectWeek(branchId, workDate);
    }

    @PostMapping("/admin/schedules/doctor-shifts/{id}/remove")
    public String removeDoctorFromRoom(
            @PathVariable Long id,
            @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            RedirectAttributes ra,
            HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        User user = (User) session.getAttribute("loggedInUser");
        try {
            doctorShiftAssignmentService.removeDoctorFromRoom(id, user != null ? user.getUserId() : null);
            ra.addFlashAttribute("successMessage", "Đã gỡ bác sĩ khỏi phòng trực trong ca.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ResponseStatusException ex) {
            ra.addFlashAttribute("errorMessage",
                    ex.getReason() != null && !ex.getReason().isBlank() ? ex.getReason() : ex.getMessage());
        }
        return redirectWeek(branchId, week);
    }

    @PostMapping("/admin/schedules/doctor-shifts/{id}/move-room")
    public String moveDoctorToRoom(
            @PathVariable Long id,
            @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            @RequestParam Long targetRoomId,
            RedirectAttributes ra,
            HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        User user = (User) session.getAttribute("loggedInUser");
        try {
            doctorShiftAssignmentService.moveDoctorToRoom(id, targetRoomId, user != null ? user.getUserId() : null);
            ra.addFlashAttribute("successMessage", "Đã chuyển bác sĩ sang phòng trực mới.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ResponseStatusException ex) {
            ra.addFlashAttribute("errorMessage",
                    ex.getReason() != null && !ex.getReason().isBlank() ? ex.getReason() : ex.getMessage());
        }
        return redirectWeek(branchId, week);
    }

    @GetMapping("/admin/schedules/doctor-shifts/{id}/replacement-preview")
    @ResponseBody
    public ResponseEntity<DoctorShiftAssignmentService.ReplacementPreview> previewReplacement(
            @PathVariable Long id,
            HttpSession session) {
        if (!isLoggedIn(session)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        requireAdmin(session);
        return ResponseEntity.ok(doctorShiftAssignmentService.previewReplacement(id));
    }

    @PostMapping("/admin/schedules/doctor-shifts/{id}/replace")
    public String replaceDoctorInShift(
            @PathVariable Long id,
            @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            @RequestParam Long replacementStaffId,
            @RequestParam(required = false, defaultValue = "false") boolean overrideRoomPermission,
            @RequestParam(required = false) String replacementReason,
            RedirectAttributes ra,
            HttpSession session) {
        if (!isLoggedIn(session)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        User user = (User) session.getAttribute("loggedInUser");
        try {
            DoctorShiftAssignmentService.ReplacementResult res = doctorShiftAssignmentService.replaceDoctorInShift(
                    id, replacementStaffId, overrideRoomPermission, replacementReason != null ? replacementReason : "",
                    user != null ? user.getUserId() : null);
            String msg = "Đã thay thế bác sĩ trực. Chuyển giao: " + res.transferredAppointments()
                    + " lịch hẹn; Cần điều phối riêng (NEEDS_REASSIGNMENT): " + res.needsReassignmentAppointments() + " lịch hẹn.";
            ra.addFlashAttribute("successMessage", msg);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ResponseStatusException ex) {
            ra.addFlashAttribute("errorMessage",
                    ex.getReason() != null && !ex.getReason().isBlank() ? ex.getReason() : ex.getMessage());
        }
        return redirectWeek(branchId, week);
    }

    private String redirectWeek(Long branchId, LocalDate anyDayInWeek) {
        return "redirect:/admin/schedules?branchId=" + branchId
                + "&week=" + StaffScheduleService.mondayOf(anyDayInWeek);
    }

    // ===================== SCR-33.3: LỊCH LÀM VIỆC CÁ NHÂN =====================

    @GetMapping("/schedules/my")
    public String mySchedule(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
                             Model model, HttpSession session) {
        if (!(session.getAttribute("loggedInUser") instanceof User user)) {
            return "redirect:/login";
        }
        Object roleNamesObj = session.getAttribute("roleNames");
        boolean isAdmin = roleNamesObj instanceof Collection<?> c
                && c.stream().anyMatch(r -> "ADMIN".equalsIgnoreCase(String.valueOf(r)) || "ROLE_ADMIN".equalsIgnoreCase(String.valueOf(r)));
        boolean isStaffRole = roleNamesObj instanceof Collection<?> c
                && c.stream().anyMatch(r -> "BAC_SI".equalsIgnoreCase(String.valueOf(r))
                        || "LE_TAN".equalsIgnoreCase(String.valueOf(r))
                        || "KE_TOAN".equalsIgnoreCase(String.valueOf(r))
                        || "QUAN_LY_KHO".equalsIgnoreCase(String.valueOf(r))
                        || "QUAN_LY_kHO".equalsIgnoreCase(String.valueOf(r)));
        if (isAdmin && !isStaffRole) {
            return "redirect:/admin/schedules";
        }
        if (!isAdmin && !userRepository.hasActivePermission(user.getUserId(), "SCHEDULE_MY")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem lịch trực cá nhân.");
        }
        if (week != null) {
            return "redirect:/attendance/my?week=" + week;
        }
        return "redirect:/attendance/my";
    }

    // ===================== API: BÁC SĨ KHẢ DỤNG THEO NGÀY =====================

    @GetMapping("/api/schedules/available-doctors")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> availableDoctors(
            @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpSession session) {
        if (!isLoggedIn(session)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(scheduleService.getAvailableDoctors(branchId, date));
    }
}
