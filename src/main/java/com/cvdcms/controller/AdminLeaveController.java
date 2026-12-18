package com.cvdcms.controller;

import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.LeaveRequest;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.LeaveStatus;
import com.cvdcms.security.UrlIdCodec;
import com.cvdcms.service.BranchService;
import com.cvdcms.service.LeaveRequestService;
import jakarta.servlet.http.HttpSession;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.*;

// FT42: Quản lý & Phê duyệt Yêu cầu Nghỉ phép / Khóa lịch Bác sĩ (SCR-42.3, SCR-42.4, SCR-42.5)
@Controller
public class AdminLeaveController {

    private final LeaveRequestService leaveService;
    private final BranchService branchService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UrlIdCodec urlIdCodec;

    private UrlIdCodec idCodec() {
        return urlIdCodec != null ? urlIdCodec : UrlIdCodec.shared();
    }

    public AdminLeaveController(LeaveRequestService leaveService, BranchService branchService) {
        this.leaveService = leaveService;
        this.branchService = branchService;
    }

    private User getSessionUser(HttpSession session) {
        if (session != null && session.getAttribute("loggedInUser") instanceof User u) {
            return u;
        }
        return null;
    }

    // =========================================================================
    // SCR-42.3: DANH SÁCH YÊU CẦU NGHỈ PHÉP CHỜ DUYỆT & TỔNG HỢP
    // =========================================================================

    @GetMapping("/admin/leave-requests")
    public String adminLeaveList(@RequestParam(required = false) Long branchId,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) Long staffId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String keyword,
            Model model,
            HttpSession session) {
        User user = getSessionUser(session);
        if (user == null) {
            return "redirect:/login";
        }

        model.addAttribute("activeMenu", "admin-leaves");

        // Danh mục lọc theo đúng phạm vi cơ sở người dùng được phép quản lý
        boolean sysAdmin = Boolean.TRUE.equals(model.getAttribute("isSystemAdmin"));
        List<Branch> branches = branchService.getUserAccessibleBranches(user.getUserId());
        model.addAttribute("branches", branches);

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

        // Danh sách đơn xin nghỉ theo bộ lọc & phạm vi cơ sở được phép quản lý
        Set<Long> allowedBranchIds = branches.stream()
                .map(Branch::getBranchId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());

        List<LeaveRequest> requests = leaveService.filterAdminLeaveRequests(
                branchId, status, staffId, startDate, endDate, keyword);
        if (!sysAdmin) {
            requests = requests.stream()
                    .filter(r -> r.getBranch() != null && allowedBranchIds.contains(r.getBranch().getBranchId()))
                    .toList();
        }
        model.addAttribute("requests", requests);

        // Số liệu tổng hợp (Badge counter) đúng theo phạm vi chi nhánh người dùng được quản lý
        Map<String, Long> summary;
        if (sysAdmin) {
            summary = leaveService.getAdminSummaryCounts();
        } else {
            List<LeaveRequest> scopedAll = leaveService.filterAdminLeaveRequests(
                    null, null, null, null, null, null).stream()
                    .filter(r -> r.getBranch() != null && allowedBranchIds.contains(r.getBranch().getBranchId()))
                    .toList();
            summary = new LinkedHashMap<>();
            summary.put("total", (long) scopedAll.size());
            summary.put("pending", scopedAll.stream().filter(r -> r.getStatus() == LeaveStatus.PENDING).count());
            summary.put("approved", scopedAll.stream().filter(r -> r.getStatus() == LeaveStatus.APPROVED).count());
            summary.put("rejected", scopedAll.stream().filter(r -> r.getStatus() == LeaveStatus.REJECTED).count());
        }
        model.addAttribute("summary", summary);

        List<StaffProfile> doctors = leaveService.getAllDoctors();
        if (!sysAdmin) {
            doctors = doctors.stream()
                    .filter(d -> d.getActiveBranchIds().stream().anyMatch(allowedBranchIds::contains))
                    .toList();
        }
        model.addAttribute("doctors", doctors);

        model.addAttribute("statuses", LeaveStatus.values());

        // Giữ lại tham số lọc
        model.addAttribute("selectedBranchId", branchId);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedStaffId", staffId);
        model.addAttribute("selectedStartDate", startDate);
        model.addAttribute("selectedEndDate", endDate);
        model.addAttribute("selectedKeyword", keyword);

        return "leave/admin_list";
    }

    // =========================================================================
    // SCR-42.4: PHÊ DUYỆT ĐƠN NGHỈ PHÉP & TỰ ĐỘNG KHÓA LỊCH
    // =========================================================================

    @PostMapping("/admin/leave-requests/{id}/approve")
    public String approveLeaveRequest(@PathVariable("id") String idRef,
            @RequestParam(required = false) String reviewNote,
            RedirectAttributes ra,
            HttpSession session) {
        User user = getSessionUser(session);
        if (user == null) {
            return "redirect:/login";
        }

        Long leaveId = idCodec().decodeLeaveOrThrow(idRef);

        try {
            LeaveRequest target = leaveService.getLeaveRequestById(leaveId);
            if (target != null && target.getBranch() != null
                    && !branchService.canUserAccessBranch(user.getUserId(), target.getBranch().getBranchId())) {
                throw new IllegalArgumentException("Bạn không có quyền phê duyệt đơn nghỉ phép thuộc cơ sở ngoài phạm vi quản lý.");
            }
            int cancelledAppointments = leaveService.approveLeaveRequest(leaveId, user.getUserId(), reviewNote);
            String successMsg = "Đã phê duyệt đơn nghỉ phép #" + leaveId
                    + " thành công! Lịch làm việc của Bác sĩ đã chuyển sang trạng thái Nghỉ phép.";
            if (cancelledAppointments > 0) {
                successMsg += " Hệ thống đã tự động hủy " + cancelledAppointments
                        + " lịch hẹn bị ảnh hưởng, gửi thông báo cho bệnh nhân và báo lễ tân dời lịch.";
            }
            ra.addFlashAttribute("successMessage", successMsg);
            ra.addFlashAttribute("highlightId", leaveId);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }

        return "redirect:/admin/leave-requests";
    }

    // =========================================================================
    // SCR-42.4: TỪ CHỐI ĐƠN NGHỈ PHÉP
    // =========================================================================

    @PostMapping("/admin/leave-requests/{id}/reject")
    public String rejectLeaveRequest(@PathVariable("id") String idRef,
            @RequestParam(required = false) String reviewNote,
            RedirectAttributes ra,
            HttpSession session) {
        User user = getSessionUser(session);
        if (user == null) {
            return "redirect:/login";
        }

        Long leaveId = idCodec().decodeLeaveOrThrow(idRef);

        try {
            LeaveRequest target = leaveService.getLeaveRequestById(leaveId);
            if (target != null && target.getBranch() != null
                    && !branchService.canUserAccessBranch(user.getUserId(), target.getBranch().getBranchId())) {
                throw new IllegalArgumentException("Bạn không có quyền từ chối đơn nghỉ phép thuộc cơ sở ngoài phạm vi quản lý.");
            }
            leaveService.rejectLeaveRequest(leaveId, user.getUserId(), reviewNote);
            ra.addFlashAttribute("successMessage", "Đã từ chối đơn nghỉ phép #" + leaveId + ".");
            ra.addFlashAttribute("highlightId", leaveId);
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }

        return "redirect:/admin/leave-requests";
    }

    // =========================================================================
    // SCR-42.5: API DANH SÁCH LỊCH HẸN BỆNH NHÂN BỊ ẢNH HƯỞNG
    // =========================================================================

    @GetMapping("/admin/leave-requests/{id}/affected-appointments")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getAffectedAppointments(@PathVariable("id") String idRef,
            HttpSession session) {
        User user = getSessionUser(session);
        if (user == null) {
            return ResponseEntity.status(401).build();
        }

        Long leaveId = idCodec().decodeLeaveOrThrow(idRef);

        LeaveRequest target = leaveService.getLeaveRequestById(leaveId);
        if (target != null && target.getBranch() != null
                && !branchService.canUserAccessBranch(user.getUserId(), target.getBranch().getBranchId())) {
            return ResponseEntity.status(403).build();
        }

        List<Appointment> list;
        try {
            list = leaveService.getAffectedAppointments(leaveId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
        List<Map<String, Object>> response = new ArrayList<>();
        for (Appointment a : list) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("appointmentId", a.getAppointmentId());
            map.put("appointmentCode", a.getAppointmentCode());
            map.put("patientName", a.getPatientProfile() != null ? a.getPatientProfile().getFullName() : "N/A");
            map.put("patientCode", a.getPatientProfile() != null ? a.getPatientProfile().getPatientCode() : "");
            map.put("phoneNumber", a.getPatientProfile() != null ? a.getPatientProfile().getPhoneNumber() : "");
            map.put("appointmentDate", a.getAppointmentDate() != null ? a.getAppointmentDate().toString() : "");
            map.put("expectedTime", a.getExpectedTime() != null ? a.getExpectedTime().toString() : "Chưa xác định");
            map.put("serviceName", a.getService() != null ? a.getService().getServiceName() : "Khám tổng quát");
            map.put("branchName", a.getBranch() != null ? a.getBranch().getBranchName() : "");
            map.put("status", a.getStatus() != null ? a.getStatus().name() : "");
            response.add(map);
        }

        return ResponseEntity.ok(response);
    }
}
