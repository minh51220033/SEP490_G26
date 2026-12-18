package com.cvdcms.controller;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.BranchService;
import com.cvdcms.service.WorkShiftService;
import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// FT33 – Cấu hình ca làm việc (SCR-33.0): CRUD WorkShift theo chi nhánh.
@Controller
public class WorkShiftController {

    private final WorkShiftService workShiftService;
    private final BranchService branchService;
    private final UserRepository userRepository;

    public WorkShiftController(WorkShiftService workShiftService,
                               BranchService branchService,
                               UserRepository userRepository) {
        this.workShiftService = workShiftService;
        this.branchService = branchService;
        this.userRepository = userRepository;
    }

    // ===== HELPERS =====

    private boolean isLoggedIn(HttpSession session) {
        return session.getAttribute("loggedInUser") instanceof User;
    }

    private void requireAdmin(HttpSession session) {
        if (!isLoggedIn(session)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        User user = (User) session.getAttribute("loggedInUser");
        boolean hasPermission = userRepository.hasActivePermission(user.getUserId(), "SCHEDULE_MANAGE")
                || userRepository.hasActivePermission(user.getUserId(), "STAFF_MANAGE");
        if (!hasPermission) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền cấu hình ca làm việc.");
        }
    }

    private List<Branch> getAccessibleBranches(HttpSession session) {
        if (session != null && session.getAttribute("loggedInUser") instanceof User u && u.getUserId() != null) {
            return branchService.getUserAccessibleBranches(u.getUserId());
        }
        return List.of();
    }

    private void requireBranchAccess(HttpSession session, Long branchId) {
        if (!(session.getAttribute("loggedInUser") instanceof User u) || u.getUserId() == null
                || branchId == null || !branchService.canUserAccessBranch(u.getUserId(), branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn chỉ có quyền cấu hình ca làm việc cho các cơ sở trong phạm vi quản lý của mình.");
        }
    }

    private Long resolveSelectedBranch(Long branchId, HttpSession session) {
        List<Branch> branches = getAccessibleBranches(session);
        if (branchId != null && branches.stream().anyMatch(b -> b.getBranchId().equals(branchId))) {
            return branchId;
        }
        Object sb = session.getAttribute("currentBranchId");
        Long sessionBranchId = null;
        if (sb instanceof Long l) sessionBranchId = l;
        else if (sb instanceof String s) {
            try { sessionBranchId = Long.parseLong(s); } catch (NumberFormatException ignored) {}
        }
        if (sessionBranchId != null) {
            Long finalSessionId = sessionBranchId;
            if (branches.stream().anyMatch(b -> b.getBranchId().equals(finalSessionId))) {
                return finalSessionId;
            }
        }
        return branches.isEmpty() ? null : branches.get(0).getBranchId();
    }

    // ===================== GET: Danh sách ca =====================

    @GetMapping("/admin/work-shifts")
    public String listShifts(@RequestParam(required = false) Long branchId,
                             Model model, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);

        Long selectedBranchId = resolveSelectedBranch(branchId, session);
        List<Branch> branches = getAccessibleBranches(session);

        model.addAttribute("branches", branches);
        model.addAttribute("selectedBranchId", selectedBranchId);
        model.addAttribute("currentBranchId", selectedBranchId);
        model.addAttribute("activeMenu", "work-shifts");
        model.addAttribute("roleNames", session.getAttribute("roleNames"));
        model.addAttribute("permissionCodes", session.getAttribute("permissionCodes"));
        model.addAttribute("isAdmin", isAdmin(session));

        if (selectedBranchId != null) {
            Branch selectedBranch = branches.stream()
                    .filter(b -> b.getBranchId().equals(selectedBranchId))
                    .findFirst()
                    .orElseGet(() -> branchService.getBranchById(selectedBranchId));
            model.addAttribute("currentBranch", selectedBranch);
            model.addAttribute("selectedBranch", selectedBranch);
            session.setAttribute("currentBranchId", selectedBranchId);
            var shifts = workShiftService.getShiftsByBranch(selectedBranchId);
            var sessionWindows = workShiftService.getSessionWindowsByBranch(selectedBranchId);
            Map<Long, String> shiftSessionLabels = new LinkedHashMap<>();
            for (var ws : shifts) {
                PreferredSession mapped = workShiftService.resolveSession(ws);
                if (mapped != null) {
                    shiftSessionLabels.put(ws.getShiftId(), switch (mapped) {
                        case MORNING -> "Ca Sáng";
                        case AFTERNOON -> "Ca Chiều";
                        case EVENING -> "Ca Tối";
                        default -> mapped.name();
                    });
                }
            }
            model.addAttribute("selectedBranch", selectedBranch);
            model.addAttribute("shifts", shifts);
            model.addAttribute("sessionWindows", sessionWindows);
            model.addAttribute("shiftSessionLabels", shiftSessionLabels);
        }

        return "shift/list";
    }

    // ===================== POST: Chặn tạo thêm ca (cố định 3 ca Sáng/Chiều/Tối) =====================

    @PostMapping("/admin/work-shifts")
    public String createShift(@RequestParam Long branchId,
                              @RequestParam(required = false) String shiftCode,
                              @RequestParam(required = false) String shiftName,
                              @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime startTime,
                              @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime endTime,
                              RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        ra.addFlashAttribute("errorMessage", "Hệ thống cố định 3 ca làm việc tiêu chuẩn (Sáng, Chiều, Tối). Vui lòng chỉnh sửa giờ hoặc bật/tắt ca hiện có.");
        return "redirect:/admin/work-shifts?branchId=" + branchId;
    }

    // ===================== POST: Cập nhật ca =====================

    @PostMapping("/admin/work-shifts/{id}/update")
    public String updateShift(@PathVariable Long id,
                              @RequestParam Long branchId,
                              @RequestParam String shiftCode,
                              @RequestParam String shiftName,
                              @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime startTime,
                              @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime endTime,
                              RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        try {
            // Khóa cố định mã ca (MORNING / AFTERNOON / EVENING), chỉ cho phép sửa tên & khung giờ
            String lockedCode = workShiftService.getShiftsByBranch(branchId).stream()
                    .filter(s -> id.equals(s.getShiftId()))
                    .map(WorkShiftService.WorkShiftView::getShiftCode)
                    .findFirst()
                    .orElse(shiftCode);
            workShiftService.update(id, lockedCode, shiftName, startTime, endTime);
            ra.addFlashAttribute("successMessage", "Cập nhật ca thành công.");
            ra.addFlashAttribute("highlightId", "shift-" + id);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/work-shifts?branchId=" + branchId;
    }

    // ===================== POST: Bật / Tắt trạng thái ca =====================

    @PostMapping("/admin/work-shifts/{id}/toggle")
    public String toggleShift(@PathVariable Long id,
                              @RequestParam Long branchId,
                              RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        try {
            var s = workShiftService.toggleActive(id);
            ra.addFlashAttribute("successMessage",
                    "Ca '" + s.getShiftName() + "' đã được " +
                    (Boolean.TRUE.equals(s.getIsActive()) ? "bật" : "tắt") + ".");
            ra.addFlashAttribute("highlightId", "shift-" + id);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/work-shifts?branchId=" + branchId;
    }

    // ===================== POST: Chặn xóa ca cố định =====================

    @PostMapping("/admin/work-shifts/{id}/delete")
    public String deleteShift(@PathVariable Long id,
                              @RequestParam Long branchId,
                              RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        ra.addFlashAttribute("errorMessage", "Không thể xóa 3 ca làm việc cố định (Sáng, Chiều, Tối). Vui lòng sử dụng tính năng 'Tắt ca'.");
        return "redirect:/admin/work-shifts?branchId=" + branchId;
    }

    // ===================== POST: Cấu hình Ca khám (Session Windows) =====================

    @PostMapping("/admin/work-shifts/session-windows/{id}/update")
    public String updateSessionWindow(@PathVariable Long id,
                                      @RequestParam Long branchId,
                                      @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime startTime,
                                      @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime endTime,
                                      RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        try {
            workShiftService.updateSessionWindow(id, startTime, endTime);
            ra.addFlashAttribute("successMessage", "Cập nhật khung giờ ca khám và đồng bộ ca làm thành công.");
            ra.addFlashAttribute("highlightId", "window-" + id);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/work-shifts?branchId=" + branchId;
    }

    @PostMapping("/admin/work-shifts/session-windows/{id}/toggle")
    public String toggleSessionWindow(@PathVariable Long id,
                                      @RequestParam Long branchId,
                                      RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        try {
            var w = workShiftService.toggleSessionWindow(id);
            String label = switch (w.getPreferredSession()) {
                case MORNING -> "Ca Sáng";
                case AFTERNOON -> "Ca Chiều";
                case EVENING -> "Ca Tối";
                default -> w.getPreferredSession().name();
            };
            ra.addFlashAttribute("successMessage",
                    label + " đã được " + (Boolean.TRUE.equals(w.getIsActive()) ? "bật nhận lịch hẹn" : "tắt nhận lịch hẹn") + ".");
            ra.addFlashAttribute("highlightId", "window-" + id);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/work-shifts?branchId=" + branchId;
    }

    @PostMapping("/admin/work-shifts/session-windows/sync")
    public String syncSessionWindows(@RequestParam Long branchId,
                                     RedirectAttributes ra, HttpSession session) {
        if (!isLoggedIn(session)) return "redirect:/login";
        requireAdmin(session);
        requireBranchAccess(session, branchId);
        try {
            workShiftService.syncSessionWindowsFromShifts(branchId);
            ra.addFlashAttribute("successMessage", "Đã đồng bộ khung giờ và trạng thái các ca khám theo ca làm việc hiện tại.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/work-shifts?branchId=" + branchId;
    }

    private boolean isAdmin(HttpSession session) {
        if (!(session.getAttribute("loggedInUser") instanceof User u)) return false;
        return userRepository.hasActiveAdminRole(u.getUserId());
    }
}

