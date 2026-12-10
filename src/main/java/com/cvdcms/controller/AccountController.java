package com.cvdcms.controller;

import com.cvdcms.DTO.AccountCreateDTO;
import com.cvdcms.DTO.AccountUpdateDTO;
import com.cvdcms.DTO.RoleUpdateDTO;
import com.cvdcms.entity.User;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.UserType;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.security.RbacCatalog;
import com.cvdcms.security.RbacCatalog.PermissionView;
import com.cvdcms.security.RbacCatalog.RoleView;
import com.cvdcms.service.AccountService;
import com.cvdcms.service.StaffProfileService;
import com.cvdcms.service.StaffProfileService.StaffBranchAssignmentView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/accounts")
public class AccountController {

        private final AccountService accountService;
        private final BranchRepository branchRepository;
        private final StaffProfileRepository staffProfileRepository;
        private final StaffProfileService staffProfileService;
        private final UserRepository userRepository;

        // Đưa thông tin người dùng từ session vào model để layout chung (sidebar,
        // topbar) hiển thị đồng bộ.
        private void addLayoutAttributes(HttpSession session, Model model) {
                if (session == null || model == null)
                        return;
                model.addAttribute("roleNames", session.getAttribute("roleNames"));
                model.addAttribute("permissionCodes", session.getAttribute("permissionCodes"));

                Object user = session.getAttribute("loggedInUser");
                if (user instanceof User u) {
                        model.addAttribute("displayName", u.getUsername());
                }
        }

        public AccountController(
                        AccountService accountService,
                        BranchRepository branchRepository,
                        StaffProfileRepository staffProfileRepository,
                        StaffProfileService staffProfileService,
                        UserRepository userRepository) {
                this.accountService = accountService;
                this.branchRepository = branchRepository;
                this.staffProfileRepository = staffProfileRepository;
                this.staffProfileService = staffProfileService;
                this.userRepository = userRepository;
        }

        // =========================================================
        // 1. DANH SÁCH ACCOUNT
        // =========================================================

        @GetMapping
        public String listAccounts(

                        @RequestParam(defaultValue = "") String keyword,

                        @RequestParam(required = false) Integer roleId,

                        @RequestParam(required = false) Boolean active,

                        @RequestParam(required = false) Long branchId,

                        @RequestParam(required = false) UserType userType,

                        @RequestParam(defaultValue = "0") int page,

                        @RequestParam(defaultValue = "10") int size,

                        @RequestParam(defaultValue = "createdDate") String sort,

                        @RequestParam(defaultValue = "desc") String direction,

                        HttpSession session,

                        Model model) {

                User loggedInUser = (User) session.getAttribute("loggedInUser");

                // Chưa đăng nhập thì chuyển về trang đăng nhập.
                if (loggedInUser == null) {
                        return "redirect:/login";
                }

                // Chỉ Quản trị viên (ADMIN) được quản lý tài khoản hệ thống.
                requireAdmin(session);

                addLayoutAttributes(session, model);

                boolean rootAdmin = isRootAdmin(loggedInUser);
                boolean sysAdmin = isSystemAdmin(loggedInUser);
                boolean excludeAdminAccounts = !rootAdmin;
                Set<Long> scopedBranchIds = getScopedBranchIds(loggedInUser);
                boolean branchFilterExplicit = (branchId != null);
                if (branchId != null) {
                        if (!sysAdmin && !scopedBranchIds.contains(branchId)) {
                                branchId = null;
                        } else {
                                session.setAttribute("currentBranchId", branchId);
                        }
                }
                if (!sysAdmin && branchId == null && !scopedBranchIds.isEmpty()) {
                        Object sb = session.getAttribute("currentBranchId");
                        if (sb instanceof Long sId && scopedBranchIds.contains(sId)) {
                                branchId = sId;
                        } else {
                                branchId = scopedBranchIds.iterator().next();
                                session.setAttribute("currentBranchId", branchId);
                        }
                }
                if (branchId != null) {
                        Long finalBranchId = branchId;
                        branchRepository.findById(finalBranchId).ifPresent(b -> {
                                model.addAttribute("currentBranchId", b.getBranchId());
                                model.addAttribute("currentBranch", b);
                                model.addAttribute("currentBranchCode", b.getBranchCode());
                                model.addAttribute("currentBranchName", b.getBranchName());
                        });
                }
                model.addAttribute("isRootAdmin", rootAdmin);
                model.addAttribute("isSystemAdmin", sysAdmin);
                model.addAttribute("scopedBranchIds", scopedBranchIds);

                // Không cho page âm
                if (page < 0) {
                        page = 0;
                }

                // Giới hạn size
                if (size != 10 && size != 25 && size != 50 && size != 100) {
                        size = 10;
                }

                // =====================================================
                // WHITELIST SORT
                // =====================================================

                String sortField;

                switch (sort) {
                        case "username":
                                sortField = "username";
                                break;

                        case "email":
                                sortField = "email";
                                break;

                        case "createdDate":
                                sortField = "createdDate";
                                break;

                        case "isActive":
                                sortField = "isActive";
                                break;

                        default:
                                sortField = "createdDate";
                }

                Sort.Direction sortDirection = "asc".equalsIgnoreCase(direction)
                                ? Sort.Direction.ASC
                                : Sort.Direction.DESC;

                Pageable pageable = PageRequest.of(
                                page,
                                size,
                                Sort.by(sortDirection, sortField));

                // =====================================================
                // SEARCH
                // =====================================================

                // Gom toàn bộ chi nhánh đang hoạt động từ Hồ sơ nhân sự (để Admin chi nhánh phụ
                // như Thủ Đức vẫn thấy tài khoản kiêm nhiệm)
                Map<Long, Set<Long>> staffBranchesByUserId = new HashMap<>();
                for (StaffProfile sp : staffProfileRepository.findAll()) {
                        if (sp.getUser() != null && sp.getUser().getUserId() != null) {
                                staffBranchesByUserId.put(sp.getUser().getUserId(), sp.getActiveBranchIds());
                        }
                }

                Page<User> accountPage = userRepository.searchUsersInBranches(
                                keyword,
                                roleId,
                                active,
                                branchId,
                                sysAdmin ? null : scopedBranchIds,
                                userType,
                                excludeAdminAccounts,
                                staffBranchesByUserId,
                                pageable);

                // =====================================================
                // DATA CHO THYMELEAF
                // =====================================================

                int from = accountPage.isEmpty() ? 0 : (accountPage.getNumber() * size + 1);
                int to = accountPage.isEmpty() ? 0
                                : (int) Math.min((long) (accountPage.getNumber() + 1) * size,
                                                accountPage.getTotalElements());
                model.addAttribute("fromItem", from);
                model.addAttribute("toItem", to);
                model.addAttribute("pageSize", size);

                model.addAttribute(
                                "accounts",
                                accountPage.getContent());

                model.addAttribute(
                                "currentPage",
                                accountPage.getNumber());

                model.addAttribute(
                                "totalPages",
                                accountPage.getTotalPages());

                model.addAttribute(
                                "totalItems",
                                accountPage.getTotalElements());

                model.addAttribute(
                                "keyword",
                                keyword);

                model.addAttribute(
                                "selectedRole",
                                roleId);

                model.addAttribute(
                                "selectedActive",
                                active);

                model.addAttribute(
                                "sort",
                                sort);

                model.addAttribute(
                                "direction",
                                direction);

                model.addAttribute(
                                "size",
                                size);

                // Danh sách role (Admin phụ không thấy vai trò Quản trị hệ thống)
                model.addAttribute(
                                "roles",
                                RbacCatalog.getAllSyntheticRoles().stream()
                                                .filter(r -> rootAdmin || !isAdminRoleView(r))
                                                .toList());

                // Bộ lọc chi nhánh / loại tài khoản
                List<com.cvdcms.entity.Branch> allBranches = branchRepository.findAllByOrderByBranchNameAsc();
                Map<Long, String> branchNameById = allBranches.stream()
                                .collect(Collectors.toMap(com.cvdcms.entity.Branch::getBranchId,
                                                b -> b.getBranchName() != null ? b.getBranchName() : "",
                                                (a, b) -> a));
                model.addAttribute("branches", !sysAdmin
                                ? allBranches.stream().filter(b -> scopedBranchIds.contains(b.getBranchId())).toList()
                                : allBranches);
                model.addAttribute("selectedBranch", branchId);
                model.addAttribute("branchFilterActive",
                                branchFilterExplicit && branchId != null && (sysAdmin || scopedBranchIds.size() > 1));
                model.addAttribute("selectedUserType", userType == null ? null : userType.name());

                Map<Long, String> displayBranchNameMap = new HashMap<>();
                Map<Long, Integer> extraBranchesCountMap = new HashMap<>();
                Map<Long, String> extraBranchesTooltipMap = new HashMap<>();
                Map<Long, Boolean> readOnlyAccountMap = new HashMap<>();
                for (User acc : accountPage.getContent()) {
                        java.util.LinkedHashSet<Long> mIds = new java.util.LinkedHashSet<>(
                                        RbacCatalog.getManagedBranchIds(acc));
                        staffProfileRepository.findByUser_UserId(acc.getUserId())
                                        .ifPresent(sp -> mIds.addAll(sp.getActiveBranchIds()));
                        if (acc.getBranch() != null) {
                                displayBranchNameMap.put(acc.getUserId(), acc.getBranch().getBranchName());
                        } else if (!mIds.isEmpty()) {
                                Long firstBranchId = mIds.iterator().next();
                                displayBranchNameMap.put(acc.getUserId(),
                                                branchNameById.getOrDefault(firstBranchId, "Cơ sở #" + firstBranchId));
                        }
                        if (mIds.size() > 1) {
                                extraBranchesCountMap.put(acc.getUserId(), mIds.size() - 1);
                                String names = mIds.stream()
                                                .map(id -> branchNameById.getOrDefault(id, "Cơ sở #" + id))
                                                .collect(Collectors.joining(", "));
                                extraBranchesTooltipMap.put(acc.getUserId(),
                                                "Hoạt động tại " + mIds.size() + " cơ sở: " + names);
                        }
                        if (!managesPrimaryBranch(loggedInUser, acc)) {
                                readOnlyAccountMap.put(acc.getUserId(), true);
                        }
                }
                model.addAttribute("displayBranchNameMap", displayBranchNameMap);
                model.addAttribute("extraBranchesCountMap", extraBranchesCountMap);
                model.addAttribute("extraBranchesTooltipMap", extraBranchesTooltipMap);
                model.addAttribute("readOnlyAccountMap", readOnlyAccountMap);

                // Họ tên hiển thị theo từng tài khoản (nhân sự / bệnh nhân / admin)
                model.addAttribute("displayNames", buildDisplayNames(accountPage.getContent()));

                // Số liệu KPI tổng quan đúng theo chi nhánh / phạm vi tài khoản đang xem
                List<User> scopedAllUsers = userRepository.searchUsersInBranches(
                                "",
                                null,
                                null,
                                branchId,
                                sysAdmin ? null : scopedBranchIds,
                                null,
                                excludeAdminAccounts,
                                staffBranchesByUserId,
                                Pageable.unpaged()).getContent();
                long totalUsers = scopedAllUsers.size();
                long activeUsers = scopedAllUsers.stream().filter(u -> Boolean.TRUE.equals(u.getIsActive())).count();
                long inactiveUsers = totalUsers - activeUsers;
                long staffUsers = scopedAllUsers.stream().filter(u -> u.getUserType() == UserType.STAFF).count();

                model.addAttribute("totalUsersCount", totalUsers);
                model.addAttribute("activeUsersCount", activeUsers);
                model.addAttribute("inactiveUsersCount", inactiveUsers);
                model.addAttribute("staffUsersCount", staffUsers);

                return "account/list";
        }

        // =========================================================
        // 2. FORM CREATE
        // =========================================================

        @GetMapping("/create")
        public String showCreateForm(
                        @RequestParam(value = "staffId", required = false) Long staffId,
                        HttpSession session,
                        Model model) {

                requireAdmin(session);

                // Lấy user đang đăng nhập để kiểm tra quyền admin
                User currentUser = (User) session.getAttribute("loggedInUser");
                addLayoutAttributes(session, model);
                boolean rootAdmin = isRootAdmin(currentUser);
                boolean sysAdmin = isSystemAdmin(currentUser);
                Set<Long> scopedBranchIds = getScopedBranchIds(currentUser);
                model.addAttribute("isAdmin", isAdmin(currentUser));
                model.addAttribute("isRootAdmin", rootAdmin);
                model.addAttribute("isSystemAdmin", sysAdmin);
                model.addAttribute("scopedBranchIds", scopedBranchIds);

                AccountCreateDTO dto = new AccountCreateDTO();
                if (!sysAdmin && !scopedBranchIds.isEmpty()) {
                        dto.setBranchId(scopedBranchIds.iterator().next());
                }
                StaffProfile linkedStaff = null;
                if (staffId != null) {
                        linkedStaff = staffProfileRepository.findById(staffId).orElse(null);
                        if (linkedStaff != null) {
                                dto.setEmail(linkedStaff.getEmail());
                                dto.setPhoneNumber(linkedStaff.getPhoneNumber());
                                if (linkedStaff.getStaffCode() != null) {
                                        dto.setUsername(linkedStaff.getStaffCode().toLowerCase());
                                }
                                List<StaffBranchAssignmentView> assignments = staffProfileService
                                                .getAssignments(staffId);
                                StaffBranchAssignmentView primary = assignments.stream()
                                                .filter(a -> Boolean.TRUE.equals(a.getIsPrimary())
                                                                && a.getStatus() == AssignmentStatus.ACTIVE)
                                                .findFirst()
                                                .orElse(null);
                                if (primary != null) {
                                        if (primary.getBranch() != null) {
                                                dto.setBranchId(primary.getBranch().getBranchId());
                                        }
                                        if (primary.getRole() != null && primary.getRole().getRoleId() != null) {
                                                dto.setRoleId(primary.getRole().getRoleId().intValue());
                                        }
                                }
                        }
                }

                model.addAttribute("accountCreateDTO", dto);
                model.addAttribute("linkedStaff", linkedStaff);

                boolean actorIsRoot = isRootAdmin(currentUser);
                model.addAttribute(
                                "roles",
                                RbacCatalog.getAllSyntheticRoles().stream()
                                                .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                                                .filter(r -> actorIsRoot || !isAdminRoleView(r))
                                                .toList());

                model.addAttribute(
                                "branches",
                                !sysAdmin
                                                ? branchRepository.findByIsActiveTrueOrderByBranchNameAsc().stream()
                                                                .filter(b -> scopedBranchIds.contains(b.getBranchId()))
                                                                .toList()
                                                : branchRepository.findByIsActiveTrueOrderByBranchNameAsc());

                return "account/create";
        }

        // =========================================================
        // 3. CREATE
        // =========================================================
        @PostMapping("/create")
        public String createAccount(
                        @ModelAttribute AccountCreateDTO dto,
                        @RequestParam(value = "staffId", required = false) Long staffId,
                        HttpSession session,
                        RedirectAttributes redirectAttributes,
                        Model model) {

                User currentUser = (User) session.getAttribute("loggedInUser");

                if (currentUser == null
                                || !Boolean.TRUE.equals(currentUser.getIsActive())) {
                        return "redirect:/login";
                }

                requireAdmin(session);

                try {
                        // Tìm role được chọn trong form.
                        RoleView selectedRole = RbacCatalog.getAllSyntheticRoles().stream()
                                        .filter(role -> dto.getRoleId() != null
                                                        && role.getRoleId() != null
                                                        && role.getRoleId().longValue() == dto.getRoleId().longValue())
                                        .findFirst()
                                        .orElseThrow(() -> new ResponseStatusException(
                                                        HttpStatus.BAD_REQUEST,
                                                        "Role không tồn tại."));

                        if (Boolean.FALSE.equals(selectedRole.getIsActive())) {
                                throw new IllegalArgumentException("Vai trò '"
                                                + (selectedRole.getDisplayName() != null ? selectedRole.getDisplayName()
                                                                : selectedRole.getRoleName())
                                                + "' đang tạm ngưng hoạt động, không thể gán cho tài khoản mới.");
                        }

                        // Chỉ Quản trị viên gốc ('admin') mới được tạo tài khoản Quản trị hệ thống.
                        if (isAdminRoleView(selectedRole) && !isRootAdmin(currentUser)) {
                                throw new IllegalArgumentException(
                                                "Chỉ Quản trị viên gốc của hệ thống mới có quyền tạo tài khoản Quản trị hệ thống.");
                        }

                        // Chỉ Quản trị viên được tạo tài khoản.
                        requireAdmin(session);

                        boolean sysAdmin = isSystemAdmin(currentUser);
                        Set<Long> scopedBranchIds = getScopedBranchIds(currentUser);
                        if (!sysAdmin) {
                                if (scopedBranchIds.isEmpty()) {
                                        throw new IllegalArgumentException(
                                                        "Tài khoản quản trị của bạn chưa được gán cơ sở trực thuộc.");
                                }
                                if (dto.getBranchId() == null) {
                                        throw new IllegalArgumentException(
                                                        "Admin chi nhánh không thể tạo tài khoản cấp Toàn hệ thống; tài khoản mới phải thuộc cơ sở trực thuộc của bạn.");
                                }
                                if (!scopedBranchIds.contains(dto.getBranchId())) {
                                        throw new IllegalArgumentException(
                                                        "Bạn chỉ được phép tạo tài khoản thuộc các cơ sở bạn quản lý.");
                                }
                                if (dto.getManagedBranchIds() != null) {
                                        for (Long extraId : dto.getManagedBranchIds()) {
                                                if (extraId != null && !scopedBranchIds.contains(extraId)) {
                                                        throw new IllegalArgumentException(
                                                                        "Bạn không thể gán cơ sở nằm ngoài phạm vi quản lý của mình.");
                                                }
                                        }
                                }
                        }

                        User createdUser = accountService.createAccount(dto);

                        // Nếu tạo tài khoản từ hồ sơ nhân sự -> tự động liên kết ngay và quay lại trang
                        // chi tiết nhân sự
                        if (staffId != null) {
                                staffProfileRepository.findById(staffId).ifPresent(staff -> {
                                        staff.setUser(createdUser);
                                        staffProfileRepository.save(staff);
                                });
                                redirectAttributes.addFlashAttribute("successMessage",
                                                "Đã tạo tài khoản thành công và tự động liên kết với hồ sơ nhân sự!");
                                return "redirect:/admin/staffs/" + staffId;
                        }

                        return "redirect:/accounts?success=created";

                } catch (ResponseStatusException e) {
                        throw e;
                } catch (RuntimeException e) {
                        addLayoutAttributes(session, model);
                        model.addAttribute("error", e.getMessage());
                        model.addAttribute("accountCreateDTO", dto);
                        model.addAttribute("linkedStaff",
                                        staffId != null ? staffProfileRepository.findById(staffId).orElse(null) : null);
                        boolean rootAdminErr = isRootAdmin(currentUser);
                        boolean sysAdminErr = isSystemAdmin(currentUser);
                        Set<Long> scopedBranchIdsErr = getScopedBranchIds(currentUser);
                        model.addAttribute("roles", RbacCatalog.getAllSyntheticRoles().stream()
                                        .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                                        .filter(r -> rootAdminErr || !isAdminRoleView(r))
                                        .toList());
                        model.addAttribute("isAdmin", isAdmin(currentUser));
                        model.addAttribute("isRootAdmin", rootAdminErr);
                        model.addAttribute("isSystemAdmin", sysAdminErr);
                        model.addAttribute("scopedBranchIds", scopedBranchIdsErr);
                        model.addAttribute("branches", !sysAdminErr
                                        ? branchRepository.findByIsActiveTrueOrderByBranchNameAsc().stream()
                                                        .filter(b -> scopedBranchIdsErr.contains(b.getBranchId()))
                                                        .toList()
                                        : branchRepository.findByIsActiveTrueOrderByBranchNameAsc());

                        return "account/create";
                }
        }

        // =========================================================
        // 4. DETAIL
        // =========================================================

        @GetMapping("/{id}")
        public String detailAccount(

                        @PathVariable("id") Long id,

                        HttpSession session,

                        Model model) {

                requireAdmin(session);

                User user = accountService.getAccountById(id);
                requireAccountWithinScope(session, user, false);

                addLayoutAttributes(session, model);

                model.addAttribute(
                                "account",
                                user);

                // Tài khoản đang xem có phải chính người đang đăng nhập hoặc tài khoản Quản trị
                // viên không.
                User currentUser = (User) session.getAttribute("loggedInUser");
                boolean isSelf = currentUser != null && id.equals(currentUser.getUserId());
                boolean isTargetAdmin = isAdmin(user);
                model.addAttribute("isSelf", isSelf);
                model.addAttribute("isTargetAdmin", isTargetAdmin);

                // Tài khoản Quản trị viên hoặc Bệnh nhân thì khóa không cho đổi vai trò; Nhân
                // sự nội bộ cho phép đổi vai trò.
                StaffProfile linkedStaff = staffProfileRepository.findByUser_UserId(id).orElse(null);
                boolean hasStaffProfile = linkedStaff != null;
                boolean hasPatientProfile = user.getPatientProfiles() != null && !user.getPatientProfiles().isEmpty();
                boolean isTargetPatient = !hasStaffProfile && (hasPatientProfile
                                || user.getUserType() == UserType.PATIENT
                                || (user.getRoles() != null && user.getRoles().stream()
                                                .anyMatch(r -> r.getRoleName() != null && (r.getRoleName()
                                                                .equalsIgnoreCase("BENH_NHAN")
                                                                || r.getRoleName().equalsIgnoreCase("ROLE_BENH_NHAN")
                                                                || r.getRoleName().equalsIgnoreCase("PATIENT")
                                                                || r.getRoleName().equalsIgnoreCase("ROLE_PATIENT")))));
                boolean roleLocked = isSelf || isTargetAdmin || isTargetPatient;

                String roleLockedReason = null;
                if (isSelf || isTargetAdmin) {
                        roleLockedReason = "Tài khoản Quản trị viên hệ thống được cố định và không thể thay đổi vai trò.";
                } else if (isTargetPatient) {
                        roleLockedReason = "Tài khoản bệnh nhân được cố định, không thể chuyển đổi sang vai trò nhân sự.";
                }

                List<StaffBranchAssignmentView> staffAssignments = linkedStaff != null
                                ? staffProfileService.getAssignments(linkedStaff.getStaffId())
                                : List.of();

                // Tính danh sách quyền hạn thực tế đang áp dụng cho tài khoản (từ Role hoặc đã
                // tùy chỉnh riêng)
                List<PermissionView> rolePermissions = user.getRoles() == null
                                ? List.of()
                                : user.getRoles().stream()
                                                .filter(Objects::nonNull)
                                                .flatMap(r -> r.getPermissions() == null
                                                                ? java.util.stream.Stream.empty()
                                                                : r.getPermissions().stream())
                                                .filter(Objects::nonNull)
                                                .distinct()
                                                .sorted(Comparator
                                                                .comparing((PermissionView p) -> p.getModule() == null
                                                                                ? ""
                                                                                : p.getModule())
                                                                .thenComparing(p -> p.getPermissionCode() == null ? ""
                                                                                : p.getPermissionCode()))
                                                .collect(Collectors.toList());

                Set<Long> customPermIds = user.getCustomPermissions() == null
                                ? Set.of()
                                : user.getCustomPermissions().stream()
                                                .filter(Objects::nonNull)
                                                .map(PermissionView::getPermissionId)
                                                .filter(Objects::nonNull)
                                                .collect(Collectors.toSet());

                List<PermissionView> effectivePermissions = Boolean.TRUE.equals(user.getCustomPermissionsEnabled())
                                ? rolePermissions.stream()
                                                .filter(p -> p.getPermissionId() != null
                                                                && customPermIds.contains(p.getPermissionId()))
                                                .collect(Collectors.toList())
                                : rolePermissions;

                Set<Long> effectivePermissionIds = effectivePermissions.stream()
                                .map(PermissionView::getPermissionId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toSet());

                model.addAttribute("linkedStaff", linkedStaff);
                model.addAttribute("staffAssignments", staffAssignments);

                java.util.LinkedHashSet<Long> allBranchIds = new java.util.LinkedHashSet<>(
                                RbacCatalog.getManagedBranchIds(user));
                if (linkedStaff != null) {
                        allBranchIds.addAll(linkedStaff.getActiveBranchIds());
                }
                Long primaryBId = user.getBranch() != null ? user.getBranch().getBranchId() : null;
                List<com.cvdcms.entity.Branch> extraBranches = allBranchIds.stream()
                                .filter(bId -> primaryBId == null || !primaryBId.equals(bId))
                                .map(bId -> branchRepository.findById(bId).orElse(null))
                                .filter(Objects::nonNull)
                                .toList();
                model.addAttribute("extraBranches", extraBranches);
                model.addAttribute("hasStaffProfile", hasStaffProfile);
                model.addAttribute("hasPatientProfile", hasPatientProfile);
                model.addAttribute("isTargetPatient", isTargetPatient);
                model.addAttribute("roleLocked", roleLocked);
                model.addAttribute("roleLockedReason", roleLockedReason);
                boolean isRootAdmin = RbacCatalog.isRootAdmin(user);
                boolean canManagePrimary = managesPrimaryBranch(currentUser, user);
                model.addAttribute("canManagePrimary", canManagePrimary);
                model.addAttribute("statusLocked", isSelf || isRootAdmin || !canManagePrimary);
                model.addAttribute("rolePermissions", rolePermissions);
                model.addAttribute("effectivePermissions", effectivePermissions);
                model.addAttribute("effectivePermissionIds", effectivePermissionIds);
                model.addAttribute("customPermissionsEnabled", Boolean.TRUE.equals(user.getCustomPermissionsEnabled()));

                boolean actorIsRoot = isRootAdmin(currentUser);
                model.addAttribute(
                                "roles",
                                RbacCatalog.getAllSyntheticRoles().stream()
                                                .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                                                .filter(r -> actorIsRoot || !isAdminRoleView(r))
                                                .toList());

                // Chỉ ADMIN mới được thấy lựa chọn vai trò ADMIN
                model.addAttribute(
                                "isAdmin",
                                isAdmin((User) session.getAttribute("loggedInUser")));

                model.addAttribute(
                                "displayName",
                                buildDisplayNames(List.of(user)).get(user.getUserId()));

                return "account/detail";
        }

        // =========================================================
        // 5. FORM EDIT
        // =========================================================

        @GetMapping("/{id}/edit")
        public String showEditForm(
                        @PathVariable("id") Long id,
                        HttpSession session,
                        Model model) {
                requireAdmin(session);
                addLayoutAttributes(session, model);

                User user = accountService.getAccountById(id);
                requireAccountWithinScope(session, user, true);

                AccountUpdateDTO dto = new AccountUpdateDTO();
                dto.setEmail(user.getEmail());
                dto.setPhoneNumber(user.getPhoneNumber());
                dto.setBranchId(user.getBranch() != null ? user.getBranch().getBranchId() : null);
                dto.setManagedBranchIds(new java.util.ArrayList<>(RbacCatalog.getManagedBranchIds(user)));

                RoleView currentRole = (user.getRoles() != null && !user.getRoles().isEmpty())
                                ? user.getRoles().iterator().next()
                                : null;
                if (currentRole != null && currentRole.getRoleId() != null) {
                        dto.setRoleId(currentRole.getRoleId().intValue());
                }

                populateEditViewModel(user, dto, session, model);
                return "account/edit";
        }

        // =========================================================
        // 6. UPDATE
        // =========================================================

        @PostMapping("/{id}/edit")
        public String updateAccount(
                        @PathVariable("id") Long id,
                        @ModelAttribute AccountUpdateDTO dto,
                        HttpSession session,
                        Model model) {

                requireAdmin(session);
                User currentUser = (User) session.getAttribute("loggedInUser");
                User existingTarget = accountService.getAccountById(id);
                requireAccountWithinScope(session, existingTarget, true);

                boolean sysAdmin = isSystemAdmin(currentUser);
                Set<Long> scopedBranchIds = getScopedBranchIds(currentUser);
                if (!sysAdmin) {
                        if (dto.getBranchId() == null || !scopedBranchIds.contains(dto.getBranchId())) {
                                dto.setBranchId(existingTarget.getBranch() != null
                                                ? existingTarget.getBranch().getBranchId()
                                                : (scopedBranchIds.isEmpty() ? null
                                                                : scopedBranchIds.iterator().next()));
                        }
                        if (dto.getManagedBranchIds() != null) {
                                dto.setManagedBranchIds(dto.getManagedBranchIds().stream()
                                                .filter(bId -> bId != null && scopedBranchIds.contains(bId))
                                                .toList());
                        }
                }

                // Không cho phép tự thay đổi tập quyền chi tiết khi tự chỉnh sửa tài khoản của
                // chính mình.
                if (currentUser != null && id.equals(currentUser.getUserId())) {
                        dto.setCustomPermissionsSubmitted(false);
                }

                // Quản trị viên không được tự hạ vai trò của chính mình.
                if (currentUser != null && id.equals(currentUser.getUserId()) && dto.getRoleId() != null) {
                        RbacCatalog.RoleDef selectedRoleDef = RbacCatalog.findRoleById(dto.getRoleId().longValue());
                        if (selectedRoleDef != null) {
                                String rName = selectedRoleDef.getCode();
                                boolean isTargetAdmin = rName != null && (rName.equalsIgnoreCase("ADMIN")
                                                || rName.equalsIgnoreCase("ROLE_ADMIN"));
                                if (!isTargetAdmin) {
                                        User user = accountService.getAccountById(id);
                                        addLayoutAttributes(session, model);
                                        model.addAttribute("error",
                                                        "Bạn không thể tự hạ vai trò Quản trị viên của chính mình.");
                                        populateEditViewModel(user, dto, session, model);
                                        return "account/edit";
                                }
                        }
                }

                try {
                        accountService.updateAccount(id, dto);
                        return "redirect:/accounts/" + id + "?success=updated";
                } catch (RuntimeException e) {
                        User user = accountService.getAccountById(id);
                        addLayoutAttributes(session, model);
                        model.addAttribute("error", e.getMessage());
                        populateEditViewModel(user, dto, session, model);
                        return "account/edit";
                }
        }

        private void populateEditViewModel(User user, AccountUpdateDTO dto, HttpSession session, Model model) {
                User currentUser = (User) session.getAttribute("loggedInUser");
                boolean isSelf = currentUser != null && user.getUserId().equals(currentUser.getUserId());
                boolean isTargetAdmin = isAdmin(user);
                boolean isRootAdmin = RbacCatalog.isRootAdmin(user);
                boolean sysAdmin = isSystemAdmin(currentUser);
                Set<Long> scopedBranchIds = getScopedBranchIds(currentUser);
                Set<Long> selectedManagedBranchIds = dto.getManagedBranchIds() != null
                                ? new java.util.LinkedHashSet<>(dto.getManagedBranchIds())
                                : RbacCatalog.getManagedBranchIds(user);

                StaffProfile linkedStaff = staffProfileRepository.findByUser_UserId(user.getUserId()).orElse(null);
                boolean hasStaffProfile = linkedStaff != null;
                boolean hasPatientProfile = user.getPatientProfiles() != null && !user.getPatientProfiles().isEmpty();
                boolean isTargetPatient = !hasStaffProfile && (hasPatientProfile
                                || user.getUserType() == UserType.PATIENT
                                || (user.getRoles() != null && user.getRoles().stream()
                                                .anyMatch(r -> r.getRoleName() != null && (r.getRoleName()
                                                                .equalsIgnoreCase("BENH_NHAN")
                                                                || r.getRoleName().equalsIgnoreCase("ROLE_BENH_NHAN")
                                                                || r.getRoleName().equalsIgnoreCase("PATIENT")
                                                                || r.getRoleName().equalsIgnoreCase("ROLE_PATIENT")))));
                boolean roleLocked = isSelf || isTargetAdmin || isTargetPatient;

                String roleLockedReason = null;
                if (isSelf || isTargetAdmin) {
                        roleLockedReason = "Tài khoản Quản trị viên hệ thống được cố định và không thể thay đổi vai trò.";
                } else if (isTargetPatient) {
                        roleLockedReason = "Tài khoản bệnh nhân được cố định, không thể chuyển đổi sang vai trò nhân sự.";
                }

                List<PermissionView> rolePermissions = user.getRoles() == null
                                ? List.of()
                                : user.getRoles().stream()
                                                .filter(Objects::nonNull)
                                                .flatMap(r -> r.getPermissions() == null
                                                                ? java.util.stream.Stream.empty()
                                                                : r.getPermissions().stream())
                                                .filter(Objects::nonNull)
                                                .distinct()
                                                .sorted(Comparator
                                                                .comparing((PermissionView p) -> p.getModule() == null
                                                                                ? ""
                                                                                : p.getModule())
                                                                .thenComparing(p -> p.getPermissionCode() == null ? ""
                                                                                : p.getPermissionCode()))
                                                .collect(Collectors.toList());

                Set<Long> customPermIds = user.getCustomPermissions() == null
                                ? Set.of()
                                : user.getCustomPermissions().stream()
                                                .filter(Objects::nonNull)
                                                .map(PermissionView::getPermissionId)
                                                .filter(Objects::nonNull)
                                                .collect(Collectors.toSet());

                List<PermissionView> effectivePermissions = Boolean.TRUE.equals(user.getCustomPermissionsEnabled())
                                ? rolePermissions.stream()
                                                .filter(p -> p.getPermissionId() != null
                                                                && customPermIds.contains(p.getPermissionId()))
                                                .collect(Collectors.toList())
                                : rolePermissions;

                Set<Long> effectivePermissionIds = effectivePermissions.stream()
                                .map(PermissionView::getPermissionId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toSet());

                addBranchLockFlags(user, currentUser, model);
                java.util.LinkedHashSet<Long> editAllBranchIds = new java.util.LinkedHashSet<>(
                                RbacCatalog.getManagedBranchIds(user));
                if (linkedStaff != null) {
                        editAllBranchIds.addAll(linkedStaff.getActiveBranchIds());
                }
                Long editPrimaryBId = user.getBranch() != null ? user.getBranch().getBranchId() : null;
                List<com.cvdcms.entity.Branch> editExtraBranches = editAllBranchIds.stream()
                                .filter(bId -> editPrimaryBId == null || !editPrimaryBId.equals(bId))
                                .map(bId -> branchRepository.findById(bId).orElse(null))
                                .filter(Objects::nonNull)
                                .toList();
                model.addAttribute("extraBranches", editExtraBranches);
                model.addAttribute("account", user);
                model.addAttribute("accountUpdateDTO", dto);
                model.addAttribute("branches", !sysAdmin
                                ? branchRepository.findByIsActiveTrueOrderByBranchNameAsc().stream()
                                                .filter(b -> scopedBranchIds.contains(b.getBranchId()))
                                                .toList()
                                : branchRepository.findByIsActiveTrueOrderByBranchNameAsc());
                model.addAttribute("selectedManagedBranchIds", selectedManagedBranchIds);
                model.addAttribute("roles", RbacCatalog.getAllSyntheticRoles());
                model.addAttribute("rolePermissions", rolePermissions);
                model.addAttribute("effectivePermissions", effectivePermissions);
                model.addAttribute("effectivePermissionIds", effectivePermissionIds);
                model.addAttribute("customPermissionsEnabled", Boolean.TRUE.equals(user.getCustomPermissionsEnabled()));
                model.addAttribute("roleLocked", roleLocked);
                model.addAttribute("roleLockedReason", roleLockedReason);
                model.addAttribute("isSelf", isSelf);
                model.addAttribute("isTargetAdmin", isTargetAdmin);
                model.addAttribute("isRootAdmin", isRootAdmin);
                model.addAttribute("isTargetPatient", isTargetPatient);
                model.addAttribute("isSystemAdmin", sysAdmin);
                model.addAttribute("scopedBranchIds", scopedBranchIds);
        }

        // =========================================================
        // 7. CHANGE ROLE
        // =========================================================

        @PostMapping("/{id}/role")
        public String changeRole(
                        @PathVariable Long id,
                        @ModelAttribute RoleUpdateDTO dto,
                        HttpSession session,
                        RedirectAttributes redirectAttributes) {

                User currentUser = (User) session.getAttribute("loggedInUser");

                if (currentUser == null
                                || !Boolean.TRUE.equals(currentUser.getIsActive())) {
                        return "redirect:/login";
                }

                requireAdmin(session);
                requireAccountWithinScope(session, accountService.getAccountById(id), true);

                RoleView selectedRole = RbacCatalog.getAllSyntheticRoles().stream()
                                .filter(role -> dto.getRoleId() != null
                                                && role.getRoleId() != null
                                                && role.getRoleId().longValue() == dto.getRoleId().longValue())
                                .findFirst()
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.BAD_REQUEST,
                                                "Role không tồn tại."));

                String roleName = selectedRole.getRoleName();

                boolean isAdminRole = roleName != null
                                && (roleName.equalsIgnoreCase("ADMIN")
                                                || roleName.equalsIgnoreCase("ROLE_ADMIN"));

                // Không cho phép tự thay đổi tập quyền chi tiết khi tự chỉnh sửa tài khoản của
                // chính mình.
                if (currentUser != null && id.equals(currentUser.getUserId())) {
                        dto.setCustomPermissionsSubmitted(false);
                }

                // Quản trị viên không được tự hạ vai trò của chính mình.
                if (id.equals(currentUser.getUserId()) && !isAdminRole) {
                        redirectAttributes.addFlashAttribute(
                                        "errorMessage",
                                        "Bạn không thể tự hạ vai trò Quản trị viên của chính mình.");
                        return "redirect:/accounts/" + id;
                }

                try {
                        accountService.changeRole(
                                        id,
                                        dto.getRoleId(),
                                        dto.getPermissionIds(),
                                        Boolean.TRUE.equals(dto.getCustomPermissionsSubmitted()));
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                        return "redirect:/accounts/" + id;
                }

                return "redirect:/accounts/" + id + "?success=role";
        }

        // =========================================================
        // 8. LOCK / UNLOCK
        // =========================================================

        @PostMapping({ "/{id}/toggle-status", "/{id}/status" })
        public String toggleStatus(

                        @PathVariable("id") Long id,

                        HttpServletRequest request,

                        HttpSession session,

                        RedirectAttributes redirectAttributes) {

                requireAdmin(session);
                User targetAccount = accountService.getAccountById(id);
                requireAccountWithinScope(session, targetAccount, true);

                // Quản trị viên không được tự khóa tài khoản của chính mình.
                User currentUser = (User) session.getAttribute("loggedInUser");
                if (currentUser != null && id.equals(currentUser.getUserId())) {
                        redirectAttributes.addFlashAttribute(
                                        "errorMessage",
                                        "Bạn không thể tự khóa tài khoản của chính mình.");
                        return "redirect:/accounts/" + id;
                }

                // Theo quy tắc Cơ sở chính chủ quản: chỉ Admin quản lý cơ sở chính (hoặc Admin
                // toàn hệ thống) mới được khóa/mở khóa tài khoản.
                if (!managesPrimaryBranch(currentUser, targetAccount)) {
                        redirectAttributes.addFlashAttribute(
                                        "errorMessage",
                                        "Tài khoản này có cơ sở chính thuộc chi nhánh khác. Chỉ Admin cơ sở chính mới có quyền khóa hoặc mở khóa tài khoản.");
                        String refererBlocked = request.getHeader("Referer");
                        if (refererBlocked != null && refererBlocked.contains("/accounts")
                                        && !refererBlocked.matches(".*/accounts/\\d+.*")) {
                                return "redirect:/accounts";
                        }
                        return "redirect:/accounts/" + id;
                }

                try {
                        accountService.toggleStatus(id);
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                        return "redirect:/accounts/" + id;
                }

                String referer = request.getHeader("Referer");
                if (referer != null && referer.contains("/accounts") && !referer.matches(".*/accounts/\\d+.*")) {
                        return "redirect:/accounts?success=status";
                }

                return "redirect:/accounts/"
                                + id
                                + "?success=status";
        }

        /**
         * Kiểm tra tài khoản hiện tại có quyền ADMIN hay không (truy vấn DB để tránh
         * LazyInitializationException).
         */
        private boolean isAdmin(User user) {
                if (user == null || user.getUserId() == null) {
                        return false;
                }
                return userRepository.hasActiveAdminRole(user.getUserId());
        }

        private boolean isRootAdmin(User user) {
                if (user == null || user.getUserId() == null) {
                        return false;
                }
                return userRepository.findById(user.getUserId())
                                .map(RbacCatalog::isRootAdmin)
                                .orElse(false);
        }

        private boolean isAdminRoleView(RoleView role) {
                if (role == null || role.getRoleName() == null) {
                        return false;
                }
                return "ADMIN".equalsIgnoreCase(role.getRoleName())
                                || "ROLE_ADMIN".equalsIgnoreCase(role.getRoleName());
        }

        private boolean isSystemAdmin(User user) {
                if (user == null || user.getUserId() == null) {
                        return false;
                }
                return userRepository.findById(user.getUserId())
                                .map(RbacCatalog::isSystemAdmin)
                                .orElse(false);
        }

        /**
         * Quy tắc "Cơ sở chính chủ quản" (Home Branch):
         * Admin toàn hệ thống quản lý mọi tài khoản; Admin chi nhánh chỉ nắm quyền
         * chỉnh sửa / đổi vai trò / khóa
         * đối với tài khoản có CƠ SỞ CHÍNH thuộc phạm vi quản lý của mình (nhân sự kiêm
         * nhiệm từ cơ sở khác chỉ xem).
         */
        private boolean managesPrimaryBranch(User actor, User targetUser) {
                if (actor == null || targetUser == null || isSystemAdmin(actor)) {
                        return true;
                }
                Set<Long> actorBranchIds = getScopedBranchIds(actor);
                if (actorBranchIds.isEmpty()) {
                        return false;
                }
                Long primaryBranchId = null;
                if (targetUser.getUserId() != null) {
                        primaryBranchId = staffProfileRepository.findByUser_UserId(targetUser.getUserId())
                                        .map(sp -> sp.getPrimaryBranch() != null ? sp.getPrimaryBranch().getBranchId()
                                                        : null)
                                        .orElse(null);
                }
                if (primaryBranchId == null && targetUser.getBranch() != null) {
                        primaryBranchId = targetUser.getBranch().getBranchId();
                }
                return primaryBranchId != null && actorBranchIds.contains(primaryBranchId);
        }

        private Set<Long> getScopedBranchIds(User user) {
                if (user == null || user.getUserId() == null) {
                        return Set.of();
                }
                User dbUser = userRepository.findById(user.getUserId()).orElse(null);
                if (dbUser == null || RbacCatalog.isSystemAdmin(dbUser)) {
                        return Set.of();
                }
                return RbacCatalog.getManagedBranchIds(dbUser);
        }

        private void requireAccountWithinScope(HttpSession session, User targetUser, boolean isMutation) {
                User currentUser = session != null ? (User) session.getAttribute("loggedInUser") : null;
                boolean actorIsRoot = isRootAdmin(currentUser);

                // Chỉ Quản trị viên gốc ('admin') mới được xem, chỉnh sửa, phân quyền hoặc khóa
                // tài khoản Quản trị hệ thống (kể cả Admin phụ hay chính mình).
                if (targetUser != null && RbacCatalog.isAdmin(targetUser) && !actorIsRoot) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Chỉ Quản trị viên gốc mới có quyền xem hoặc quản lý tài khoản Quản trị hệ thống. Để sửa thông tin cá nhân của chính mình, vui lòng vào mục Cài đặt tài khoản.");
                }

                if (isSystemAdmin(currentUser)) {
                        return;
                }
                Set<Long> actorBranchIds = getScopedBranchIds(currentUser);
                if (targetUser != null && RbacCatalog.isSystemAdmin(targetUser)) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Admin chi nhánh không có quyền thao tác trên tài khoản Quản trị viên toàn hệ thống.");
                }
                Set<Long> targetBranchIds = new java.util.LinkedHashSet<>(RbacCatalog.getManagedBranchIds(targetUser));
                if (targetUser != null && targetUser.getUserId() != null) {
                        staffProfileRepository.findByUser_UserId(targetUser.getUserId())
                                        .ifPresent(sp -> targetBranchIds.addAll(sp.getActiveBranchIds()));
                }
                boolean hasAnyOverlap = !actorBranchIds.isEmpty()
                                && targetBranchIds.stream().anyMatch(actorBranchIds::contains);
                if (!hasAnyOverlap) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Bạn chỉ có quyền quản lý các tài khoản thuộc các cơ sở trong phạm vi quản lý của mình.");
                }
                // Với thao tác chỉnh sửa / đổi vai trò / phân quyền / khóa: bắt buộc Admin phải
                // quản lý CƠ SỞ CHÍNH của tài khoản.
                if (isMutation && !managesPrimaryBranch(currentUser, targetUser)) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Tài khoản này có cơ sở chính thuộc chi nhánh khác. Chỉ Admin quản lý cơ sở chính (hoặc Admin toàn hệ thống) mới được chỉnh sửa thông tin, đổi vai trò hoặc khóa tài khoản.");
                }
        }

        /**
         * Cho phép ADMIN hoặc tài khoản được cấp quyền ACCOUNT_MANAGE truy cập quản lý
         * tài khoản.
         */
        private void requireAdmin(HttpSession session) {
                User currentUser = session != null ? (User) session.getAttribute("loggedInUser") : null;

                if (currentUser == null || currentUser.getUserId() == null) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Vui lòng đăng nhập.");
                }

                if (!userRepository.hasActivePermission(currentUser.getUserId(), "ACCOUNT_MANAGE")) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Bạn không có quyền quản lý tài khoản hệ thống.");
                }
        }

        /**
         * Xác định họ tên hiển thị cho từng tài khoản:
         * - Có hồ sơ nhân sự -> họ tên nhân sự
         * - Có hồ sơ bệnh nhân -> họ tên bệnh nhân
         * - Vai trò ADMIN -> "Quản trị viên"
         * - Còn lại -> "—"
         */
        private Map<Long, String> buildDisplayNames(List<User> users) {
                Map<Long, String> result = new HashMap<>();

                for (User u : users) {
                        String name = staffProfileRepository
                                        .findByUser_UserId(u.getUserId())
                                        .map(StaffProfile::getFullName)
                                        .filter(n -> n != null && !n.isBlank())
                                        .orElse(null);

                        if (name == null && u.getPatientProfiles() != null
                                        && !u.getPatientProfiles().isEmpty()) {
                                name = u.getPatientProfiles().stream()
                                                .map(PatientProfile::getFullName)
                                                .filter(n -> n != null && !n.isBlank())
                                                .collect(Collectors.joining(", "));
                        }

                        if (name == null || name.isBlank()) {
                                name = isAdmin(u) ? "Quản trị viên" : "—";
                        }

                        result.put(u.getUserId(), name);
                }

                return result;
        }

        /**
         * Cờ khóa ô chọn chi nhánh ở form sửa:
         * - Tài khoản Quản trị viên gốc ('admin'): luôn toàn hệ thống.
         * - Admin chi nhánh đang thao tác: chỉ được giữ chi nhánh trực thuộc của mình.
         * - Tài khoản đã có hồ sơ nhân sự: chi nhánh do phân công chi nhánh (FT41) quản
         * lý.
         * - Tài khoản Quản trị viên phụ (non-root): Admin toàn hệ thống có thể chọn
         * 'Toàn hệ thống' hoặc gán 1 chi nhánh cụ thể.
         */
        private void addBranchLockFlags(User account, User currentUser, Model model) {
                boolean rootAdmin = RbacCatalog.isRootAdmin(account);
                boolean editorIsSystemAdmin = isSystemAdmin(currentUser);
                Set<Long> editorScopedIds = getScopedBranchIds(currentUser);

                java.util.Optional<StaffProfile> linkedStaffOpt = staffProfileRepository
                                .findByUserUserId(account.getUserId());
                boolean linkedStaff = linkedStaffOpt.isPresent();
                Long linkedStaffId = linkedStaff ? linkedStaffOpt.get().getStaffId() : null;

                boolean singleBranchEditor = !editorIsSystemAdmin && editorScopedIds.size() <= 1;
                boolean branchLocked = rootAdmin || linkedStaff || singleBranchEditor;
                String branchLockedReason = rootAdmin
                                ? "Tài khoản Quản trị viên gốc luôn ở cấp Toàn hệ thống."
                                : (singleBranchEditor
                                                ? "Admin chi nhánh chỉ quản lý tài khoản trong phạm vi cơ sở trực thuộc của mình."
                                                : (linkedStaff
                                                                ? "Chi nhánh được quản lý theo phân công công tác trong Hồ sơ nhân sự."
                                                                : null));

                model.addAttribute("branchLocked", branchLocked);
                model.addAttribute("branchLockedReason", branchLockedReason);
                model.addAttribute("linkedStaff", linkedStaff);
                model.addAttribute("linkedStaffId", linkedStaffId);
        }

}
