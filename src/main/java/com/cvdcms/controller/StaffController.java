package com.cvdcms.controller;

import com.cvdcms.DTO.StaffAssignmentDTO;
import com.cvdcms.DTO.StaffFormDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.StaffGender;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.security.RbacCatalog.RoleView;
import com.cvdcms.security.UrlIdCodec;
import com.cvdcms.service.BranchService;
import com.cvdcms.service.StaffProfileService;
import com.cvdcms.service.StaffProfileService.StaffBranchAssignmentView;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// FT41 - Quản lý Hồ sơ nhân viên & Phân công chi nhánh (SCR-41.1, 41.2, 41.3, 41.4).
// Chỉ ADMIN hoặc tài khoản có quyền STAFF_MANAGE được truy cập (UC-03).
@Controller
@RequestMapping("/admin/staffs")
public class StaffController {

    private static final int PAGE_SIZE = 10;

    private final StaffProfileService staffService;
    private final BranchService branchService;
    private final UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UrlIdCodec urlIdCodec;

    private UrlIdCodec idCodec() {
        return urlIdCodec != null ? urlIdCodec : UrlIdCodec.shared();
    }

    public StaffController(StaffProfileService staffService, BranchService branchService,
            UserRepository userRepository) {
        this.staffService = staffService;
        this.branchService = branchService;
        this.userRepository = userRepository;
    }

    // Đưa thông tin người dùng từ session vào model để layout chung (sidebar,
    // topbar) hiển thị đúng.
    private void addLayoutAttributes(HttpSession session, Model model) {
        model.addAttribute("roleNames", session.getAttribute("roleNames"));

        Object user = session.getAttribute("loggedInUser");
        if (user instanceof User u) {
            model.addAttribute("displayName", u.getUsername());
        }
    }

    // Chưa đăng nhập -> về trang đăng nhập; không có quyền STAFF_MANAGE -> 403. Trả
    // null nếu hợp lệ.
    private String checkAdmin(HttpSession session) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User sessionUser)) {
            return "redirect:/login";
        }
        if (!userRepository.hasActivePermission(sessionUser.getUserId(), "STAFF_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền quản lý nhân sự.");
        }
        return null;
    }

    private User getSessionUser(HttpSession session) {
        return session != null && session.getAttribute("loggedInUser") instanceof User u ? u : null;
    }

    private boolean isSystemAdmin(HttpSession session) {
        User u = getSessionUser(session);
        if (u == null || u.getUserId() == null)
            return false;
        return userRepository.findById(u.getUserId()).map(com.cvdcms.security.RbacCatalog::isSystemAdmin).orElse(false);
    }

    private boolean isRootAdmin(HttpSession session) {
        User u = getSessionUser(session);
        if (u == null || u.getUserId() == null)
            return false;
        return userRepository.findById(u.getUserId()).map(com.cvdcms.security.RbacCatalog::isRootAdmin).orElse(false);
    }

    private List<Branch> accessibleBranches(HttpSession session) {
        User u = getSessionUser(session);
        if (u == null || u.getUserId() == null) {
            return List.of();
        }
        return branchService.getUserAccessibleBranches(u.getUserId());
    }

    private java.util.Set<Long> managedBranchIds(HttpSession session) {
        return accessibleBranches(session).stream()
                .map(Branch::getBranchId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
    }

    /**
     * Quy tắc "Cơ sở chính chủ quản" (Home Branch):
     * Admin toàn hệ thống nắm toàn quyền; Admin chi nhánh chỉ được sửa hồ sơ gốc / đổi trạng thái làm việc
     * đối với nhân sự có CƠ SỞ CHÍNH thuộc phạm vi quản lý của mình.
     */
    private boolean managesStaffPrimaryBranch(HttpSession session, StaffProfile staff) {
        if (staffService.isRootAdminStaff(staff)) {
            return false;
        }
        if (staffService.isSubAdminStaff(staff)) {
            return isRootAdmin(session);
        }
        if (isSystemAdmin(session) || staff == null) {
            return true;
        }
        java.util.Set<Long> allowedIds = managedBranchIds(session);
        Long primaryBranchId = staff.getPrimaryBranch() != null ? staff.getPrimaryBranch().getBranchId() : null;
        return primaryBranchId != null && allowedIds.contains(primaryBranchId);
    }

    private void requireCanMutateSubAdmin(HttpSession session, StaffProfile staff) {
        if (staffService.isRootAdminStaff(staff)) {
            throw new IllegalArgumentException("Không thể thao tác trên hồ sơ hệ thống của Admin tổng.");
        }
        if (staffService.isSubAdminStaff(staff) && !isRootAdmin(session)) {
            throw new IllegalArgumentException(
                    "Chỉ Admin tổng mới có quyền chỉnh sửa, đổi trạng thái hoặc điều chuyển phân công chi nhánh của Admin phụ.");
        }
    }

    private void requireAssignmentWithinBranchScope(HttpSession session, Long staffId, Long assignmentId, boolean checkCurrentPrimary) {
        if (isSystemAdmin(session)) {
            return;
        }
        java.util.Set<Long> allowedIds = managedBranchIds(session);
        List<StaffBranchAssignmentView> all = staffService.getAssignments(staffId);
        StaffBranchAssignmentView target = all.stream()
                .filter(a -> java.util.Objects.equals(a.getAssignmentId(), assignmentId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công chi nhánh."));
        Long targetBranchId = target.getBranch() != null ? target.getBranch().getBranchId() : null;
        if (targetBranchId == null || !allowedIds.contains(targetBranchId)) {
            throw new IllegalArgumentException(
                    "Bạn không có quyền thao tác trên phân công thuộc cơ sở ngoài phạm vi quản lý của mình.");
        }
        if (checkCurrentPrimary) {
            boolean externalPrimary = all.stream()
                    .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE && Boolean.TRUE.equals(a.getIsPrimary()))
                    .anyMatch(a -> a.getBranch() != null && a.getBranch().getBranchId() != null
                            && !allowedIds.contains(a.getBranch().getBranchId()));
            if (externalPrimary) {
                throw new IllegalArgumentException(
                        "Không thể đổi chi nhánh chính vì nhân sự đang có chi nhánh chính ở cơ sở ngoài phạm vi quản lý của bạn.");
            }
        }
    }

    private void requireStaffWithinBranchScope(HttpSession session, StaffProfile staff) {
        if (staffService.isRootAdminStaff(staff)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ nhân sự.");
        }
        if (staffService.isSubAdminStaff(staff) && !isRootAdmin(session)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chỉ Admin tổng mới có quyền xem hoặc quản lý hồ sơ nhân sự của Admin phụ. Để xem thông tin cá nhân của chính mình, vui lòng vào mục Hồ sơ cá nhân.");
        }
        if (isSystemAdmin(session) || staff == null)
            return;
        User u = getSessionUser(session);
        if (u == null || u.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập hồ sơ nhân sự này.");
        }
        java.util.Set<Long> allowedIds = accessibleBranches(session).stream()
                .map(Branch::getBranchId).collect(java.util.stream.Collectors.toSet());
        boolean inScope = (staff.getPrimaryBranch() != null
                && allowedIds.contains(staff.getPrimaryBranch().getBranchId()))
                || staff.getActiveBranchIds().stream().anyMatch(allowedIds::contains);
        if (!inScope) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Bạn chỉ có quyền quản lý nhân sự thuộc các cơ sở trong phạm vi quản lý của mình.");
        }
    }

    private List<Branch> activeBranches() {
        return branchService.getActiveBranches();
    }

    // ===================== SCR-41.1: DANH SÁCH =====================

    @GetMapping
    public String listStaff(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String specialty,
            @RequestParam(required = false) StaffStatus status,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String positionTitle,
            @RequestParam(required = false) String hasLicense,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false, defaultValue = "staffCode") String sort,
            @RequestParam(required = false, defaultValue = "asc") String direction,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model,
            HttpSession session) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }
        addLayoutAttributes(session, model);

        boolean sysAdmin = isSystemAdmin(session);
        List<Branch> allowedBranches = accessibleBranches(session);
        boolean branchFilterExplicit = (branchId != null);

        if (branchId != null) {
            Long checkId = branchId;
            Branch chosen = allowedBranches.stream().filter(b -> b.getBranchId().equals(checkId)).findFirst()
                    .orElse(null);
            if (chosen != null) {
                model.addAttribute("selectedBranchId", branchId);
        model.addAttribute("branchFilterActive", branchFilterExplicit && branchId != null && (sysAdmin || allowedBranches.size() > 1));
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
        if (!sysAdmin && branchId == null && !allowedBranches.isEmpty()) {
            Object sb = session.getAttribute("currentBranchId");
            if (sb instanceof Long sId && allowedBranches.stream().anyMatch(b -> b.getBranchId().equals(sId))) {
                branchId = sId;
            } else {
                branchId = allowedBranches.get(0).getBranchId();
            }
            Long finalBId = branchId;
            Branch chosen = allowedBranches.stream().filter(b -> b.getBranchId().equals(finalBId)).findFirst()
                    .orElse(null);
            model.addAttribute("selectedBranchId", branchId);
        model.addAttribute("branchFilterActive", branchFilterExplicit && branchId != null && (sysAdmin || allowedBranches.size() > 1));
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

        boolean rootAdmin = isRootAdmin(session);
        List<StaffProfile> all = staffService.searchStaff(
                keyword, specialty, status, branchId, positionTitle, hasLicense, roleId, sort, direction);
        if (!rootAdmin) {
            all = all.stream()
                    .filter(s -> !staffService.isSubAdminStaff(s))
                    .toList();
        }
        if (!sysAdmin) {
            java.util.Set<Long> allowedIds = allowedBranches.stream()
                    .map(Branch::getBranchId).collect(java.util.stream.Collectors.toSet());
            all = all.stream()
                    .filter(s -> (s.getPrimaryBranch() != null
                            && allowedIds.contains(s.getPrimaryBranch().getBranchId()))
                            || s.getActiveBranchIds().stream().anyMatch(allowedIds::contains))
                    .toList();
        }

        int pageSize = (size == 25 || size == 50 || size == 100) ? size : 10;
        int totalPages = Math.max(1, (int) Math.ceil(all.size() / (double) pageSize));
        int currentPage = Math.min(Math.max(page, 0), totalPages - 1);
        int from = currentPage * pageSize;
        int to = Math.min(from + pageSize, all.size());
        List<StaffProfile> pageItems = all.subList(from, to);

        java.util.Map<Long, Boolean> readOnlyStaffMap = new java.util.HashMap<>();
        for (StaffProfile sp : pageItems) {
            if (!managesStaffPrimaryBranch(session, sp)) {
                readOnlyStaffMap.put(sp.getStaffId(), true);
            }
        }
        model.addAttribute("readOnlyStaffMap", readOnlyStaffMap);
        model.addAttribute("staffs", pageItems);
        model.addAttribute("totalItems", all.size());
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("pageSize", pageSize);
        model.addAttribute("fromItem", all.isEmpty() ? 0 : (from + 1));
        model.addAttribute("toItem", to);

        java.util.Map<Long, java.util.List<StaffBranchAssignmentView>> assignmentsByStaff = staffService.getActiveAssignmentsByStaff();
        java.util.Map<Long, String> extraBranchTitles = new java.util.HashMap<>();
        if (assignmentsByStaff != null) {
            assignmentsByStaff.forEach((sId, list) -> {
                if (list != null && list.size() > 1) {
                    String joined = list.subList(1, list.size()).stream()
                            .map(a -> a.getBranch() != null ? a.getBranch().getBranchName() : null)
                            .filter(n -> n != null && !n.isBlank())
                            .collect(java.util.stream.Collectors.joining(", "));
                    if (!joined.isBlank()) {
                        extraBranchTitles.put(sId, "Kiêm nhiệm: " + joined);
                    }
                }
            });
        }
        model.addAttribute("assignmentsByStaff", assignmentsByStaff);
        model.addAttribute("extraBranchTitles", extraBranchTitles);
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedSpecialty", specialty);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedBranchId", branchId);
        model.addAttribute("branchFilterActive", branchFilterExplicit && branchId != null && (sysAdmin || allowedBranches.size() > 1));
        model.addAttribute("selectedPositionTitle", positionTitle);
        model.addAttribute("selectedHasLicense", hasLicense);
        model.addAttribute("selectedRoleId", roleId);
        model.addAttribute("sort", sort);
        model.addAttribute("direction", direction);

        model.addAttribute("specialties", staffService.getSpecialties());
        model.addAttribute("positionTitles", staffService.getPositionTitles());
        model.addAttribute("roles", staffService.getAssignableRoles(rootAdmin));
        model.addAttribute("statuses", StaffStatus.values());
        model.addAttribute("branches", sysAdmin ? branchService.getAllBranches() : allowedBranches);

        // Thống kê KPI tổng quan (Đồng bộ chuẩn /doctor/daily-visits & phạm vi chi nhánh được quản lý)
        List<StaffProfile> allStaffTotal = staffService.searchStaff(null, null, null, sysAdmin ? null : branchId, null,
                null, null, "staffCode", "asc");
        if (!rootAdmin) {
            allStaffTotal = allStaffTotal.stream()
                    .filter(s -> !staffService.isSubAdminStaff(s))
                    .toList();
        }
        if (!sysAdmin) {
            java.util.Set<Long> allowedIds = allowedBranches.stream()
                    .map(Branch::getBranchId).collect(java.util.stream.Collectors.toSet());
            allStaffTotal = allStaffTotal.stream()
                    .filter(s -> (s.getPrimaryBranch() != null
                            && allowedIds.contains(s.getPrimaryBranch().getBranchId()))
                            || s.getActiveBranchIds().stream().anyMatch(allowedIds::contains))
                    .toList();
        }
        long totalStaffCount = allStaffTotal.size();
        long activeStaffCount = allStaffTotal.stream().filter(s -> s.getStatus() == StaffStatus.ACTIVE).count();
        long inactiveStaffCount = totalStaffCount - activeStaffCount;
        long doctorStaffCount = allStaffTotal.stream()
                .filter(s -> (s.getPositionTitle() != null && s.getPositionTitle().toLowerCase().contains("bác sĩ")) ||
                        (s.getSpecialty() != null && !s.getSpecialty().isBlank()))
                .count();

        model.addAttribute("totalStaffCount", totalStaffCount);
        model.addAttribute("activeStaffCount", activeStaffCount);
        model.addAttribute("inactiveStaffCount", inactiveStaffCount);
        model.addAttribute("doctorStaffCount", doctorStaffCount);

        return "staff/list";
    }

    // ===================== SCR-41.2: THÊM MỚI =====================

    @GetMapping("/create")
    public String showCreateForm(
            @RequestParam(value = "userId", required = false) Long userId,
            Model model,
            HttpSession session) {
        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }
        addLayoutAttributes(session, model);
        StaffFormDTO form = new StaffFormDTO();
        if (userId != null) {
            User actor = getSessionUser(session);
            boolean sysAdmin = isSystemAdmin(session);
            userRepository.findById(userId).ifPresent(u -> {
                if (com.cvdcms.security.RbacCatalog.isRootAdmin(u)) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Không thể tạo hồ sơ nhân sự cho tài khoản Admin tổng trên giao diện.");
                }
                if (com.cvdcms.security.RbacCatalog.isAdmin(u) && !isRootAdmin(session)) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Chỉ Admin tổng mới có quyền tạo hồ sơ nhân sự cho Admin phụ.");
                }
                if (!sysAdmin && actor != null && u.getBranch() != null
                        && !branchService.canUserAccessBranch(actor.getUserId(), u.getBranch().getBranchId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Tài khoản này có cơ sở chính thuộc chi nhánh khác. Chỉ Admin cơ sở chính mới có quyền khởi tạo hồ sơ nhân sự.");
                }
                form.setUserId(u.getUserId());
                form.setEmail(u.getEmail());
                form.setPhoneNumber(u.getPhoneNumber());
                if (u.getBranch() != null) {
                    form.setBranchId(u.getBranch().getBranchId());
                }
                if (u.getRoles() != null && !u.getRoles().isEmpty()) {
                    form.setRoleId(u.getRoles().iterator().next().getRoleId());
                }
            });
        }
        fillFormModel(model, form, null, session);
        return "staff/form";
    }

    @PostMapping("/create")
    public String createStaff(
            @ModelAttribute("staffForm") StaffFormDTO form,
            Model model,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }

        try {
            User actor = getSessionUser(session);
            if (!isSystemAdmin(session) && actor != null && form.getBranchId() != null
                    && !branchService.canUserAccessBranch(actor.getUserId(), form.getBranchId())) {
                throw new IllegalArgumentException(
                        "Bạn chỉ được phép tạo nhân sự thuộc các cơ sở trong phạm vi quản lý của mình.");
            }
            if (!isSystemAdmin(session) && actor != null && form.getUserId() != null) {
                userRepository.findById(form.getUserId()).ifPresent(u -> {
                    if (u.getBranch() != null
                            && !branchService.canUserAccessBranch(actor.getUserId(), u.getBranch().getBranchId())) {
                        throw new IllegalArgumentException(
                                "Tài khoản này có cơ sở chính thuộc chi nhánh khác. Chỉ Admin cơ sở chính mới có quyền khởi tạo hồ sơ nhân sự.");
                    }
                });
            }
            StaffProfile saved = staffService.createStaff(form, isRootAdmin(session));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã tạo hồ sơ nhân viên " + saved.getStaffCode() + ".");
            return "redirect:/admin/staffs/" + idCodec().encodeStaff(saved.getStaffId());
        } catch (IllegalArgumentException ex) {
            addLayoutAttributes(session, model);
            fillFormModel(model, form, null, session);
            model.addAttribute("errorMessage", ex.getMessage());
            return "staff/form";
        }
    }

    // ===================== SCR-41.2: CẬP NHẬT =====================

    @GetMapping("/{id}/edit")
    public String showEditForm(
            @PathVariable("id") String idRef,
            Model model,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }

        Long id = idCodec().decodeStaffOrThrow(idRef);
        StaffProfile staff;
        try {
            staff = staffService.getStaffById(id);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/admin/staffs";
        }

        requireStaffWithinBranchScope(session, staff);
        if (!managesStaffPrimaryBranch(session, staff)) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Nhân sự này có cơ sở chính thuộc chi nhánh khác. Chỉ Admin cơ sở chính mới có quyền chỉnh sửa hồ sơ gốc.");
            return "redirect:/admin/staffs/" + idCodec().encodeStaff(id);
        }
        addLayoutAttributes(session, model);
        fillFormModel(model, toForm(staff), staff, session);
        return "staff/form";
    }

    @PostMapping("/{id}/edit")
    public String updateStaff(
            @PathVariable("id") String idRef,
            @ModelAttribute("staffForm") StaffFormDTO form,
            Model model,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }

        Long id = idCodec().decodeStaffOrThrow(idRef);
        try {
            StaffProfile existing = staffService.getStaffById(id);
            requireStaffWithinBranchScope(session, existing);
            if (!managesStaffPrimaryBranch(session, existing)) {
                throw new IllegalArgumentException(
                        "Nhân sự này có cơ sở chính thuộc chi nhánh khác hoặc là Admin phụ. Chỉ Admin tổng / Admin cơ sở chính mới được chỉnh sửa hồ sơ gốc.");
            }
            staffService.updateStaff(id, form, isRootAdmin(session));
            redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật hồ sơ nhân viên.");
            return "redirect:/admin/staffs/" + idCodec().encodeStaff(id);
        } catch (IllegalArgumentException ex) {
            StaffProfile staff;
            try {
                staff = staffService.getStaffById(id);
            } catch (IllegalArgumentException notFound) {
                redirectAttributes.addFlashAttribute("errorMessage", notFound.getMessage());
                return "redirect:/admin/staffs";
            }
            form.setStaffCode(staff.getStaffCode());
            addLayoutAttributes(session, model);
            fillFormModel(model, form, staff, session);
            model.addAttribute("errorMessage", ex.getMessage());
            return "staff/form";
        }
    }

    // ===================== SCR-41.4: CHI TIẾT (kèm SCR-41.3) =====================

    @GetMapping("/{id}")
    public String staffDetail(
            @PathVariable("id") String idRef,
            Model model,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }

        Long id = idCodec().decodeStaffOrThrow(idRef);

        StaffProfile staff;
        try {
            staff = staffService.getStaffById(id);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/admin/staffs";
        }

        requireStaffWithinBranchScope(session, staff);
        addLayoutAttributes(session, model);

        List<StaffBranchAssignmentView> assignments = staffService.getAssignments(id);
        List<StaffBranchAssignmentView> activeAssignments = assignments.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE)
                .toList();
        long activeCount = activeAssignments.size();
        StaffBranchAssignmentView primary = activeAssignments.stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsPrimary()))
                .findFirst().orElse(null);

        RoleView primaryRole = staffService.resolveCurrentStaffRole(staff, activeAssignments);
        StaffAssignmentDTO formDto = new StaffAssignmentDTO();
        if (primaryRole != null) {
            formDto.setRoleId(primaryRole.getRoleId());
        }
        boolean isDoctorStaff = primaryRole != null && "BAC_SI".equalsIgnoreCase(primaryRole.getRoleName());

        model.addAttribute("staff", staff);
        model.addAttribute("assignments", assignments);
        model.addAttribute("activeAssignmentCount", activeCount);
        model.addAttribute("primaryAssignment", primary);
        model.addAttribute("primaryRole", primaryRole);
        model.addAttribute("isDoctorStaff", isDoctorStaff);
        model.addAttribute("assignmentForm", formDto);
        model.addAttribute("branches", accessibleBranches(session));
        model.addAttribute("managedBranchIds", managedBranchIds(session));
        model.addAttribute("isSystemAdmin", isSystemAdmin(session));
        model.addAttribute("isSubAdminStaff", staffService.isSubAdminStaff(staff));
        model.addAttribute("isRootAdminActor", isRootAdmin(session));
        model.addAttribute("canEditPrimaryProfile", managesStaffPrimaryBranch(session, staff));
        model.addAttribute("roles", staffService.getAssignableRoles(isRootAdmin(session)));
        model.addAttribute("statuses", StaffStatus.values());

        return "staff/detail";
    }

    // ===================== TRẠNG THÁI LÀM VIỆC =====================

    @PostMapping("/{id}/status")
    public String changeStatus(
            @PathVariable("id") String idRef,
            @RequestParam StaffStatus status,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }
        Long id = idCodec().decodeStaffOrThrow(idRef);
        StaffProfile existing = staffService.getStaffById(id);
        requireStaffWithinBranchScope(session, existing);
        return handle(id, redirectAttributes, "Đã đổi trạng thái làm việc.",
                () -> {
                    if (!managesStaffPrimaryBranch(session, existing)) {
                        throw new IllegalArgumentException(
                                "Nhân sự này có cơ sở chính thuộc chi nhánh khác. Chỉ Admin cơ sở chính mới có quyền đổi trạng thái làm việc.");
                    }
                    staffService.changeStatus(id, status);
                });
    }

    // ===================== SCR-41.3: PHÂN CÔNG CHI NHÁNH =====================

    @PostMapping("/{id}/assignments")
    public String addAssignment(
            @PathVariable("id") String idRef,
            @ModelAttribute StaffAssignmentDTO assignment,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }
        Long id = idCodec().decodeStaffOrThrow(idRef);
        StaffProfile targetStaff = staffService.getStaffById(id);
        requireStaffWithinBranchScope(session, targetStaff);
        return handle(id, redirectAttributes, "Đã thêm phân công chi nhánh.",
                () -> {
                    requireCanMutateSubAdmin(session, targetStaff);
                    User actor = getSessionUser(session);
                    if (!isSystemAdmin(session) && actor != null && assignment.getBranchId() != null
                            && !branchService.canUserAccessBranch(actor.getUserId(), assignment.getBranchId())) {
                        throw new IllegalArgumentException(
                                "Bạn chỉ được phân công nhân sự vào các cơ sở trong phạm vi quản lý của mình.");
                    }
                    staffService.addAssignment(id, assignment);
                }, "tab-assign");
    }

    @PostMapping("/{id}/assignments/{assignmentId}/edit")
    public String updateAssignment(
            @PathVariable("id") String idRef,
            @PathVariable Long assignmentId,
            @ModelAttribute StaffAssignmentDTO assignment,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }
        Long id = idCodec().decodeStaffOrThrow(idRef);
        StaffProfile targetStaff = staffService.getStaffById(id);
        requireStaffWithinBranchScope(session, targetStaff);
        return handle(id, redirectAttributes, "Đã cập nhật phân công chi nhánh.",
                () -> {
                    requireCanMutateSubAdmin(session, targetStaff);
                    requireAssignmentWithinBranchScope(session, id, assignmentId, false);
                    staffService.updateAssignment(id, assignmentId, assignment);
                }, "tab-assign");
    }

    @PostMapping("/{id}/assignments/{assignmentId}/end")
    public String endAssignment(
            @PathVariable("id") String idRef,
            @PathVariable Long assignmentId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }
        Long id = idCodec().decodeStaffOrThrow(idRef);
        StaffProfile targetStaff = staffService.getStaffById(id);
        requireStaffWithinBranchScope(session, targetStaff);
        return handle(id, redirectAttributes, "Đã kết thúc phân công.",
                () -> {
                    requireCanMutateSubAdmin(session, targetStaff);
                    requireAssignmentWithinBranchScope(session, id, assignmentId, false);
                    staffService.endAssignment(id, assignmentId);
                }, "tab-assign");
    }

    @PostMapping("/{id}/assignments/{assignmentId}/primary")
    public String setPrimary(
            @PathVariable("id") String idRef,
            @PathVariable Long assignmentId,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String redirect = checkAdmin(session);
        if (redirect != null) {
            return redirect;
        }
        Long id = idCodec().decodeStaffOrThrow(idRef);
        StaffProfile targetStaff = staffService.getStaffById(id);
        requireStaffWithinBranchScope(session, targetStaff);
        return handle(id, redirectAttributes, "Đã đặt làm chi nhánh chính.",
                () -> {
                    requireCanMutateSubAdmin(session, targetStaff);
                    requireAssignmentWithinBranchScope(session, id, assignmentId, true);
                    staffService.setPrimaryAssignment(id, assignmentId);
                }, "tab-assign");
    }

    // ===================== HÀM HỖ TRỢ =====================

    // Dữ liệu dùng chung cho form thêm/sửa. staff = null khi thêm mới.
    private void fillFormModel(Model model, StaffFormDTO form, StaffProfile staff, HttpSession session) {
        Long currentUserId = staff != null && staff.getUser() != null ? staff.getUser().getUserId() : null;
        RoleView staffRole = null;
        StaffBranchAssignmentView primaryAssignment = null;
        if (staff != null) {
            List<StaffBranchAssignmentView> activeAssignments = staffService.getAssignments(staff.getStaffId()).stream()
                    .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE)
                    .toList();
            staffRole = staffService.resolveCurrentStaffRole(staff, activeAssignments);
            primaryAssignment = activeAssignments.stream()
                    .filter(a -> Boolean.TRUE.equals(a.getIsPrimary()))
                    .findFirst()
                    .orElse(null);
        }
        Long staffRoleId = staffRole != null ? staffRole.getRoleId() : null;
        boolean isDoctorStaff = staffRole != null && "BAC_SI".equalsIgnoreCase(staffRole.getRoleName());

        boolean actorIsRoot = isRootAdmin(session);
        boolean isSubAdminStaff = staff != null && staffService.isSubAdminStaff(staff);

        model.addAttribute("staffForm", form);
        model.addAttribute("staff", staff);
        model.addAttribute("editMode", staff != null);
        model.addAttribute("staffRole", staffRole);
        model.addAttribute("primaryAssignment", primaryAssignment);
        model.addAttribute("staffRoleId", staffRoleId);
        model.addAttribute("isDoctorStaff", isDoctorStaff);
        model.addAttribute("isSubAdminStaff", isSubAdminStaff);
        model.addAttribute("isRootAdminActor", actorIsRoot);
        model.addAttribute("branches", accessibleBranches(session));
        model.addAttribute("roles", staffService.getAssignableRoles(actorIsRoot));
        model.addAttribute("users", staffService.getLinkableUsers(currentUserId, actorIsRoot));
        model.addAttribute("genders", StaffGender.values());
        model.addAttribute("statuses", StaffStatus.values());
        model.addAttribute("specialtySuggestions", List.of(
                "Răng hàm mặt", "Chỉnh nha", "Implant", "Nội nha", "Nha chu",
                "Phục hình răng", "Nha khoa trẻ em", "Phẫu thuật hàm mặt"));
    }

    private StaffFormDTO toForm(StaffProfile s) {
        StaffFormDTO f = new StaffFormDTO();
        f.setStaffCode(s.getStaffCode());
        f.setFullName(s.getFullName());
        f.setGender(s.getGender());
        f.setDob(s.getDob());
        f.setPhoneNumber(s.getPhoneNumber());
        f.setEmail(s.getEmail());
        f.setIdCardNumber(s.getIdCardNumber());
        f.setDepartment(s.getDepartment());
        f.setPositionTitle(s.getPositionTitle());
        f.setSpecialty(s.getSpecialty());
        f.setPracticeLicenseNo(s.getPracticeLicenseNo());
        f.setMohDoctorCode(s.getMohDoctorCode());
        f.setBaseSalary(s.getBaseSalary() != null ? java.math.BigDecimal.valueOf(s.getBaseSalary().longValue()) : null);
        f.setAllowanceAmount(
                s.getAllowanceAmount() != null ? java.math.BigDecimal.valueOf(s.getAllowanceAmount().longValue())
                        : null);
        f.setBankAccountNumber(s.getBankAccountNumber());
        f.setBankName(s.getBankName());
        f.setHireDate(s.getHireDate());
        f.setStatus(s.getStatus());
        f.setUserId(s.getUser() != null ? s.getUser().getUserId() : null);

        // Nạp vai trò chuyên môn hiện tại vào form để có thể sửa trực tiếp
        List<StaffBranchAssignmentView> activeAssignments = staffService.getAssignments(s.getStaffId()).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE)
                .toList();
        RoleView currentRole = staffService.resolveCurrentStaffRole(s, activeAssignments);
        if (currentRole != null) {
            f.setRoleId(currentRole.getRoleId());
        }
        return f;
    }

    // Chạy thao tác, gắn thông báo thành công/lỗi rồi quay lại trang chi tiết nhân
    // viên.
    private String handle(Long staffId, RedirectAttributes redirectAttributes,
            String successMessage, Runnable action) {
        return handle(staffId, redirectAttributes, successMessage, action, null);
    }

    private String handle(Long staffId, RedirectAttributes redirectAttributes,
            String successMessage, Runnable action, String tab) {
        try {
            action.run();
            redirectAttributes.addFlashAttribute("successMessage", successMessage);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        if (tab != null) {
            redirectAttributes.addFlashAttribute("activeTab", tab);
        }
        return "redirect:/admin/staffs/" + idCodec().encodeStaff(staffId);
    }
}
