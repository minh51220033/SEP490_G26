package com.cvdcms.controller;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.service.AttendanceService;
import com.cvdcms.service.AttendanceService.AttendanceRecordView;
import com.cvdcms.service.BranchService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;

// FT33 - Chấm công: SCR-33.2 (Check-in/Check-out), SCR-33.4 (Lịch sử cá nhân & toàn chi nhánh).
@Controller
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final BranchService branchService;
    private final com.cvdcms.repository.UserRepository userRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.StaffScheduleService scheduleService;

    public AttendanceController(AttendanceService attendanceService, BranchService branchService,
            com.cvdcms.repository.UserRepository userRepository) {
        this.attendanceService = attendanceService;
        this.branchService = branchService;
        this.userRepository = userRepository;
    }

    public void setScheduleService(com.cvdcms.service.StaffScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    private void addLayoutAttributes(HttpSession session, Model model) {
        model.addAttribute("roleNames", session.getAttribute("roleNames"));
        if (session.getAttribute("loggedInUser") instanceof User u) {
            model.addAttribute("displayName", u.getUsername());
        }
    }

    private void requireAdmin(HttpSession session) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User user)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        if (!userRepository.hasActivePermission(user.getUserId(), "HR_BRANCH_ATTENDANCE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem chấm công toàn chi nhánh.");
        }
    }

    // Lấy IP mạng của thiết bị; tự động ánh xạ IP card Wi-Fi thật khi demo trên
    // localhost.
    private String clientIp(HttpServletRequest request) {
        return AttendanceService.resolveClientIp(request);
    }

    private void addMonthAttributes(Model model, YearMonth month) {
        model.addAttribute("month", month);
        model.addAttribute("prevMonth", month.minusMonths(1));
        model.addAttribute("nextMonth", month.plusMonths(1));
        model.addAttribute("currentMonth", YearMonth.now());
        model.addAttribute("today", LocalDate.now());
    }

    private boolean isPureAdmin(HttpSession session) {
        Object roleNamesObj = session.getAttribute("roleNames");
        boolean isAdmin = roleNamesObj instanceof Collection<?> c
                && c.stream().anyMatch(r -> "ADMIN".equalsIgnoreCase(String.valueOf(r))
                        || "ROLE_ADMIN".equalsIgnoreCase(String.valueOf(r)));
        boolean isStaffRole = roleNamesObj instanceof Collection<?> c
                && c.stream().anyMatch(r -> "BAC_SI".equalsIgnoreCase(String.valueOf(r))
                        || "LE_TAN".equalsIgnoreCase(String.valueOf(r))
                        || "KE_TOAN".equalsIgnoreCase(String.valueOf(r))
                        || "QUAN_LY_KHO".equalsIgnoreCase(String.valueOf(r))
                        || "QUAN_LY_kHO".equalsIgnoreCase(String.valueOf(r)));
        return isAdmin && !isStaffRole;
    }

    // ===================== SCR-33.2 + SCR-33.4 (CÁ NHÂN) =====================

    @GetMapping("/attendance/my")
    public String myAttendance(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            Model model, HttpSession session, HttpServletRequest request) {
        if (!(session.getAttribute("loggedInUser") instanceof User user)) {
            return "redirect:/login";
        }
        if (isPureAdmin(session)) {
            return "redirect:/admin/attendance";
        }
        if (!userRepository.hasActiveAdminRole(user.getUserId())
                && !userRepository.hasActivePermission(user.getUserId(), "HR_MY_ATTENDANCE")
                && !userRepository.hasActivePermission(user.getUserId(), "SCHEDULE_MY")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập chấm công cá nhân.");
        }
        addLayoutAttributes(session, model);

        YearMonth selected = month != null ? month : YearMonth.now();
        addMonthAttributes(model, selected);
        model.addAttribute("clientIp", clientIp(request));

        LocalDate monday = com.cvdcms.service.StaffScheduleService.mondayOf(week != null ? week : LocalDate.now());
        model.addAttribute("monday", monday);
        model.addAttribute("prevWeek", monday.minusWeeks(1));
        model.addAttribute("nextWeek", monday.plusWeeks(1));
        model.addAttribute("today", LocalDate.now());

        StaffProfile staff = attendanceService.findStaffByUserId(user.getUserId());
        model.addAttribute("staff", staff);
        if (staff != null) {
            LocalDate today = LocalDate.now();
            AttendanceRecordView todayRecord = attendanceService.findRecord(staff.getStaffId(), today);
            var todayShifts = attendanceService.getTodayShifts(staff.getStaffId(), today);
            model.addAttribute("todayShifts", todayShifts);
            model.addAttribute("todayRecord", todayRecord);

            List<AttendanceRecordView> history = attendanceService.getMyHistory(staff.getStaffId(), selected);
            model.addAttribute("history", history);
            model.addAttribute("summary", attendanceService.summarize(history));
            model.addAttribute("shiftLabelsByDate",
                    attendanceService.getShiftLabelsByDate(staff.getStaffId(), selected));

            if (scheduleService != null) {
                model.addAttribute("myWeek", scheduleService.getMyWeek(staff.getStaffId(), monday));
            }

            // Đồng bộ tên cơ sở hiển thị trên Topbar theo ca trực hôm nay hoặc lịch sử chấm
            // công gần nhất
            String activeBranchName = null;
            if (!todayShifts.isEmpty() && todayShifts.get(0).getBranch() != null) {
                activeBranchName = todayShifts.get(0).getBranch().getBranchName();
            } else if (!history.isEmpty() && history.get(0).getBranch() != null) {
                activeBranchName = history.get(0).getBranch().getBranchName();
            }
            if (activeBranchName != null && !activeBranchName.isBlank()) {
                session.setAttribute("currentBranchName", activeBranchName);
                model.addAttribute("currentBranchName", activeBranchName);
            }
        }
        return "attendance/my";
    }

    @PostMapping("/attendance/check-in")
    public String checkIn(RedirectAttributes ra, HttpSession session, HttpServletRequest request) {
        if (!(session.getAttribute("loggedInUser") instanceof User user)) {
            return "redirect:/login";
        }
        if (isPureAdmin(session)) {
            ra.addFlashAttribute("errorMessage", "Tài khoản Quản trị hệ thống không thực hiện chấm công cá nhân.");
            return "redirect:/admin/attendance";
        }
        if (!userRepository.hasActiveAdminRole(user.getUserId())
                && !userRepository.hasActivePermission(user.getUserId(), "HR_MY_ATTENDANCE")
                && !userRepository.hasActivePermission(user.getUserId(), "SCHEDULE_MY")) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền thực hiện chấm công cá nhân.");
            return "redirect:/home";
        }
        try {
            AttendanceRecordView r = attendanceService.checkIn(user.getUserId(), clientIp(request));
            ra.addFlashAttribute("successMessage", r.getStatus().name().equals("LATE")
                    ? "Check-in thành công (đi muộn so với giờ bắt đầu ca)."
                    : "Check-in thành công. Chúc bạn một ngày làm việc tốt!");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/attendance/my";
    }

    @PostMapping("/attendance/check-out")
    public String checkOut(RedirectAttributes ra, HttpSession session, HttpServletRequest request) {
        if (!(session.getAttribute("loggedInUser") instanceof User user)) {
            return "redirect:/login";
        }
        if (isPureAdmin(session)) {
            ra.addFlashAttribute("errorMessage", "Tài khoản Quản trị hệ thống không thực hiện chấm công cá nhân.");
            return "redirect:/admin/attendance";
        }
        if (!userRepository.hasActiveAdminRole(user.getUserId())
                && !userRepository.hasActivePermission(user.getUserId(), "HR_MY_ATTENDANCE")
                && !userRepository.hasActivePermission(user.getUserId(), "SCHEDULE_MY")) {
            ra.addFlashAttribute("errorMessage", "Bạn không có quyền thực hiện chấm công cá nhân.");
            return "redirect:/home";
        }
        try {
            attendanceService.checkOut(user.getUserId(), clientIp(request));
            ra.addFlashAttribute("successMessage", "Check-out thành công. Hẹn gặp lại bạn!");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/attendance/my";
    }

    // ===================== SCR-33.4 (TOÀN CHI NHÁNH - ADMIN) =====================

    @GetMapping("/admin/attendance")
    public String branchAttendance(@RequestParam(required = false) Long branchId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) String keyword,
            Model model, HttpSession session) {
        if (!(session.getAttribute("loggedInUser") instanceof User sessionUser)) {
            return "redirect:/login";
        }
        requireAdmin(session);
        addLayoutAttributes(session, model);

        YearMonth selected = month != null ? month : YearMonth.now();
        addMonthAttributes(model, selected);

        boolean sysAdmin = Boolean.TRUE.equals(model.getAttribute("isSystemAdmin"));
        List<Branch> branches = branchService.getUserAccessibleBranches(sessionUser.getUserId());
        model.addAttribute("branches", branches);
        model.addAttribute("keyword", keyword != null ? keyword.trim() : "");

        if (branchId != null) {
            Long checkId = branchId;
            Branch chosen = branches.stream().filter(b -> b.getBranchId().equals(checkId)).findFirst().orElse(null);
            if (chosen != null) {
                model.addAttribute("selectedBranchId", branchId);
                model.addAttribute("currentBranchId", branchId);
                model.addAttribute("currentBranch", chosen);
                model.addAttribute("selectedBranch", chosen);
                model.addAttribute("currentBranchCode", chosen.getBranchCode());
                model.addAttribute("currentBranchName", chosen.getBranchName());
                session.setAttribute("currentBranchId", branchId);
            } else {
                branchId = null;
            }
        }
        if (!sysAdmin && branchId == null && !branches.isEmpty()) {
            Object sb = session.getAttribute("currentBranchId");
            if (sb instanceof Long sId && branches.stream().anyMatch(b -> b.getBranchId().equals(sId))) {
                branchId = sId;
            } else {
                branchId = branches.get(0).getBranchId();
            }
            Long finalBId = branchId;
            Branch chosen = branches.stream().filter(b -> b.getBranchId().equals(finalBId)).findFirst().orElse(null);
            model.addAttribute("selectedBranchId", branchId);
            model.addAttribute("currentBranchId", branchId);
            model.addAttribute("currentBranch", chosen);
            model.addAttribute("selectedBranch", chosen);
            model.addAttribute("currentBranchCode", chosen != null ? chosen.getBranchCode() : null);
            model.addAttribute("currentBranchName", chosen != null ? chosen.getBranchName() : null);
            session.setAttribute("currentBranchId", branchId);
        } else if (sysAdmin && branchId == null) {
            model.addAttribute("selectedBranchId", null);
            model.addAttribute("currentBranchId", null);
            model.addAttribute("currentBranch", null);
            model.addAttribute("selectedBranch", null);
            model.addAttribute("currentBranchCode", null);
            model.addAttribute("currentBranchName", null);
        }

        List<AttendanceRecordView> records = attendanceService.getBranchHistory(branchId, selected);
        model.addAttribute("records", records);
        model.addAttribute("summary", attendanceService.summarize(records));
        model.addAttribute("staffSummary", attendanceService.summarizeByStaff(branchId, selected, records));
        return "attendance/branch";
    }
}
