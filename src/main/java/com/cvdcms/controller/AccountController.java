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
import com.cvdcms.security.UrlIdCodec;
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

        @org.springframework.beans.factory.annotation.Autowired(required = false)
        private UrlIdCodec urlIdCodec;

        private UrlIdCodec idCodec() {
                return urlIdCodec != null ? urlIdCodec : UrlIdCodec.shared();
        }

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
                // như Thủ Đức vẫn thấy tài khoản kiêm nhiệm); bỏ qua hồ sơ hệ thống của Admin tổng ('admin').
                Map<Long, Set<Long>> staffBranchesByUserId = new HashMap<>();
                for (StaffProfile sp : staffProfileRepository.findAll()) {
                        if (sp.getUser() != null && sp.getUser().getUserId() != null
                                        && !RbacCatalog.isRootAdmin(sp.getUser())) {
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
                        if (RbacCatalog.isRootAdmin(acc)) {
                                if (!managesPrimaryBranch(loggedInUser, acc)) {
                                        readOnlyAccountMap.put(acc.getUserId(), true);
                                }
                                continue;
                        }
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
                List<RoleView> availableRoles = RbacCatalog.getAllSyntheticRoles().stream()
                                .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                                .filter(r -> actorIsRoot || !isAdminRoleView(r))
                                .toList();
                model.addAttribute("roles", availableRoles);
                model.addAttribute("rolePermissionGroupsMap", buildCreateRolePermissionGroupsMap(availableRoles, dto.getPermissionIds()));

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

                        // Chỉ Quản trị viên gốc ('admin') mới được tạo tài khoản Quản trị hệ thống (Admin phụ).
                        if (isAdminRoleView(selectedRole) && !isRootAdmin(currentUser)) {
                                throw new IllegalArgumentException(
                                                "Chỉ Quản trị viên gốc của hệ thống mới có quyền tạo tài khoản Quản trị hệ thống (Admin phụ).");
                        }
                        if (isAdminRoleView(selectedRole) && dto.getBranchId() == null) {
                                throw new IllegalArgumentException(
                                                "Tài khoản Admin phụ (Quản trị cơ sở) bắt buộc phải chọn ít nhất 1 chi nhánh chính.");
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
                                        // Đồng bộ lại các chi nhánh đang hoạt động từ hồ sơ nhân sự sang tài khoản mới tạo
                                        java.util.LinkedHashSet<Long> staffBranches = new java.util.LinkedHashSet<>(
                                                        staff.getActiveBranchIds());
                                        if (staff.getPrimaryBranch() != null
                                                        && staff.getPrimaryBranch().getBranchId() != null) {
                                                createdUser.setBranch(staff.getPrimaryBranch());
                                                staffBranches.add(staff.getPrimaryBranch().getBranchId());
                                        }
                                        if (staffBranches.size() > 1) {
                                                createdUser.getOrCreateAccessControl()
                                                                .setManagedBranchIds(new java.util.ArrayList<>(staffBranches));
                                        }
                                        userRepository.save(createdUser);
                                });
                                redirectAttributes.addFlashAttribute("successMessage",
                                                "Đã tạo tài khoản thành công và tự động liên kết với hồ sơ nhân sự!");
                                return "redirect:/admin/staffs/" + idCodec().encodeStaff(staffId);
                        }

                        if (createdUser != null && createdUser.getUserId() != null) {
                                redirectAttributes.addFlashAttribute("highlightId", createdUser.getUserId());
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
                        List<RoleView> availableRolesErr = RbacCatalog.getAllSyntheticRoles().stream()
                                        .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                                        .filter(r -> rootAdminErr || !isAdminRoleView(r))
                                        .toList();
                        model.addAttribute("roles", availableRolesErr);
                        model.addAttribute("rolePermissionGroupsMap", buildCreateRolePermissionGroupsMap(availableRolesErr, dto.getPermissionIds()));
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

        private record SidebarPermGroupSpec(
                        String key,
                        String label,
                        String icon,
                        List<String> codes) {}

        // Đồng bộ 100% thứ tự & phân nhóm 17 mục Sidebar giống trang Vai trò & Phân quyền (/accounts/roles)
        private static final List<SidebarPermGroupSpec> SIDEBAR_PERMISSION_GROUPS = List.of(
                        new SidebarPermGroupSpec("GRP_MENU_ACCOUNTS", "Quản lý tài khoản", "bi-people",
                                        List.of("ACCOUNT_MANAGE", "ROLE_MANAGE", "SYSTEM_BANS")),
                        new SidebarPermGroupSpec("GRP_MENU_HR", "Quản lý nhân sự", "bi-person-badge",
                                        List.of("STAFF_MANAGE", "SCHEDULE_MANAGE", "HR_BRANCH_ATTENDANCE", "HR_LEAVE_APPROVE")),
                        new SidebarPermGroupSpec("GRP_MENU_PATIENT_RECORDS", "Quản lý khách hàng", "bi-person-vcard",
                                        List.of("PATIENT_PROFILE_MANAGE")),
                        new SidebarPermGroupSpec("GRP_MENU_CATALOGS", "Quản lý danh mục", "bi-collection",
                                        List.of("CATALOG_SERVICES", "CATALOG_SERVICE_CATEGORIES", "CATALOG_MEDICATIONS", "CATALOG_ICD10")),
                        new SidebarPermGroupSpec("GRP_MENU_NEWS", "Quản lý tin tức", "bi-file-earmark-richtext",
                                        List.of("CATALOG_NEWS", "NEWS_COMMENTS_MODERATE")),
                        new SidebarPermGroupSpec("GRP_MENU_BRANCH", "Quản lý cơ sở", "bi-buildings",
                                        List.of("BRANCH_MANAGE")),
                        new SidebarPermGroupSpec("GRP_MENU_DAILY_VISITS", "Khám trong ngày", "bi-heart-pulse",
                                        List.of("CLINICAL_DAILY_VISITS", "TREATMENT_PLAN_MANAGE", "PRESCRIPTION_WRITE",
                                                        "CLINICAL_PHOTOS", "CLINICAL_XRAY", "MEDICAL_RECORD_VIEW", "CLINICAL_DISPATCH")),
                        new SidebarPermGroupSpec("GRP_MENU_WORKFLOWS", "Quy trình điều trị", "bi-journal-medical",
                                        List.of("CLINICAL_WORKFLOWS")),
                        new SidebarPermGroupSpec("GRP_MENU_MEMBERSHIPS", "Quản lý thẻ & ưu đãi", "bi-credit-card",
                                        List.of("RECEPTION_MEMBERSHIPS", "CATALOG_MEMBERSHIP_TIERS", "CATALOG_PROMOTIONS")),
                        new SidebarPermGroupSpec("GRP_MENU_AUDIT", "Nhật ký thao tác", "bi-journal-text",
                                        List.of("SYSTEM_AUDIT")),
                        new SidebarPermGroupSpec("GRP_MENU_INVENTORY", "Quản lý kho vật tư", "bi-boxes",
                                        List.of("INVENTORY_STOCK", "INVENTORY_BATCHES", "INVENTORY_RECEIPT", "INVENTORY_ISSUE",
                                                        "INVENTORY_TRANSFER", "INVENTORY_MATERIALS", "INVENTORY_CATEGORIES", "SUPPLIER_MANAGE")),
                        new SidebarPermGroupSpec("GRP_MENU_FINANCE", "Tài chính", "bi-wallet2",
                                        List.of("FINANCE_DASHBOARD", "INVOICE_CREATE", "FINANCE_DEBT", "FINANCE_DEPOSIT",
                                                        "REFUND_MANAGE", "PAYMENT_COLLECT", "FINANCE_EXPENSES", "FINANCE_PAYROLL",
                                                        "FINANCE_PAYROLL_ADVANCES", "FINANCE_COMMISSION_CONFIG", "FINANCE_OWNER_DISTRIBUTIONS")),
                        new SidebarPermGroupSpec("GRP_MENU_RECEPTION", "Tiếp đón bệnh nhân", "bi-person-check",
                                        List.of("APPOINTMENT_MANAGE", "RECEPTION_CHECKIN", "RECEPTION_DISPATCH", "APPOINTMENT_VIEW")),
                        new SidebarPermGroupSpec("GRP_MENU_LABO", "Quản lý labo", "bi-gear-wide-connected",
                                        List.of("CLINICAL_LABO", "LABO_SUPPLIERS", "LABO_PRICING")),
                        new SidebarPermGroupSpec("GRP_MENU_CUSTOMER_CARE", "Chăm sóc khách hàng", "bi-headset",
                                        List.of("CUSTOMER_CARE_MANAGE")),
                        new SidebarPermGroupSpec("GRP_MENU_MY_SCHEDULE", "Chấm công & Ca trực cá nhân", "bi-calendar2-check",
                                        List.of("HR_MY_ATTENDANCE", "SCHEDULE_MY", "HR_LEAVE_REQUESTS")),
                        new SidebarPermGroupSpec("GRP_MENU_REPORTS", "Báo cáo & Thống kê", "bi-graph-up",
                                        List.of("FINANCE_REPORTS", "REPORT_FINANCIAL", "REPORT_DEBTS", "REPORT_OPERATIONAL"))
        );

        public record PermissionGroupItem(
                        Long permissionId,
                        String permissionCode,
                        String title,
                        String detail,
                        boolean inRole,
                        boolean granted) {}

        public record PermissionModuleGroup(
                        String moduleKey,
                        String moduleLabel,
                        String moduleIcon,
                        int grantedCount,
                        int inRoleCount,
                        int totalCount,
                        List<PermissionGroupItem> items) {}

        private Map<Long, List<PermissionModuleGroup>> buildCreateRolePermissionGroupsMap(
                        List<RoleView> roles,
                        List<Long> selectedPermissionIds) {
                Map<Long, List<PermissionModuleGroup>> map = new java.util.LinkedHashMap<>();
                Set<Long> selectedSet = (selectedPermissionIds != null && !selectedPermissionIds.isEmpty())
                                ? new java.util.HashSet<>(selectedPermissionIds)
                                : null;
                for (RoleView rv : roles) {
                        if (rv == null || rv.getRoleId() == null) continue;
                        Set<Long> rvPermIds = rv.getPermissions() == null ? Set.of()
                                        : rv.getPermissions().stream()
                                                        .filter(Objects::nonNull)
                                                        .map(PermissionView::getPermissionId)
                                                        .filter(Objects::nonNull)
                                                        .collect(Collectors.toSet());
                        Set<Long> activeIds = selectedSet != null
                                        ? rvPermIds.stream().filter(selectedSet::contains).collect(Collectors.toSet())
                                        : rvPermIds;
                        map.put(rv.getRoleId(), buildPermissionModuleGroups(rvPermIds, activeIds));
                }
                return map;
        }

        private List<PermissionModuleGroup> buildPermissionModuleGroups(
                        Set<Long> rolePermissionIds,
                        Set<Long> effectivePermissionIds) {
                Map<String, RbacCatalog.PermissionDef> defByCode = new java.util.LinkedHashMap<>();
                for (RbacCatalog.PermissionDef def : RbacCatalog.getAllPermissions()) {
                        if (def.code() != null) {
                                defByCode.put(def.code().trim().toUpperCase(), def);
                        }
                }
                Set<String> placedCodes = new java.util.HashSet<>();
                List<PermissionModuleGroup> groups = new java.util.ArrayList<>();
                for (SidebarPermGroupSpec spec : SIDEBAR_PERMISSION_GROUPS) {
                        List<PermissionGroupItem> items = new java.util.ArrayList<>();
                        for (String code : spec.codes()) {
                                RbacCatalog.PermissionDef def = defByCode.get(code);
                                if (def == null) continue;
                                placedCodes.add(code);
                                items.add(toPermissionGroupItem(def, rolePermissionIds, effectivePermissionIds));
                        }
                        if (items.isEmpty()) continue;
                        int grantedCnt = (int) items.stream().filter(PermissionGroupItem::granted).count();
                        int inRoleCnt = (int) items.stream().filter(PermissionGroupItem::inRole).count();
                        groups.add(new PermissionModuleGroup(
                                        spec.key(), spec.label(), spec.icon(), grantedCnt, inRoleCnt, items.size(), items));
                }
                // Dự phòng nếu catalog có thêm quyền mới chưa xếp vào 17 mục trên
                List<PermissionGroupItem> extraItems = new java.util.ArrayList<>();
                for (Map.Entry<String, RbacCatalog.PermissionDef> e : defByCode.entrySet()) {
                        if (!placedCodes.contains(e.getKey())) {
                                extraItems.add(toPermissionGroupItem(e.getValue(), rolePermissionIds, effectivePermissionIds));
                        }
                }
                if (!extraItems.isEmpty()) {
                        int grantedCnt = (int) extraItems.stream().filter(PermissionGroupItem::granted).count();
                        int inRoleCnt = (int) extraItems.stream().filter(PermissionGroupItem::inRole).count();
                        groups.add(new PermissionModuleGroup(
                                        "GRP_MENU_OTHER", "Quyền khác", "bi-grid", grantedCnt, inRoleCnt, extraItems.size(), extraItems));
                }
                return groups;
        }

        private PermissionGroupItem toPermissionGroupItem(
                        RbacCatalog.PermissionDef def,
                        Set<Long> rolePermissionIds,
                        Set<Long> effectivePermissionIds) {
                String desc = def.description() != null ? def.description() : def.code();
                String title = desc.contains(":") ? desc.substring(0, desc.indexOf(':')).trim() : desc;
                String detail = desc.contains(":") ? desc.substring(desc.indexOf(':') + 1).trim() : def.code();
                boolean inRole = rolePermissionIds != null && rolePermissionIds.contains(def.id());
                boolean granted = effectivePermissionIds != null && effectivePermissionIds.contains(def.id());
                return new PermissionGroupItem(def.id(), def.code(), title, detail, inRole, granted);
        }

        // =========================================================
        // 4. DETAIL
        // =========================================================

        @GetMapping("/{id}")
        public String detailAccount(

                        @PathVariable("id") String idRef,

                        HttpSession session,

                        Model model) {

                requireAdmin(session);
                Long id = idCodec().decodeAccountOrThrow(idRef);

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
                // sự nội bộ cho phép đổi vai trò. Riêng Admin tổng ('admin') luôn ẩn hồ sơ nhân sự trên UI.
                boolean isRootAdmin = RbacCatalog.isRootAdmin(user);
                StaffProfile linkedStaff = isRootAdmin
                                ? null
                                : staffProfileRepository.findByUser_UserId(id).orElse(null);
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
                boolean actorIsRootDetail = isRootAdmin(currentUser);
                boolean roleLocked = isSelf || isRootAdmin || isTargetPatient || (isTargetAdmin && !actorIsRootDetail);

                String roleLockedReason = null;
                if (isRootAdmin) {
                        roleLockedReason = "Tài khoản Admin tổng ('admin') được cố định và không thể thay đổi vai trò.";
                } else if (isSelf) {
                        roleLockedReason = "Bạn không thể tự thay đổi vai trò của chính mình.";
                } else if (isTargetAdmin && !actorIsRootDetail) {
                        roleLockedReason = "Chỉ Admin tổng mới có quyền thay đổi vai trò của Admin phụ.";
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
                model.addAttribute("isRootAdmin", isRootAdmin);
                boolean canManagePrimary = managesPrimaryBranch(currentUser, user);
                model.addAttribute("canManagePrimary", canManagePrimary);
                model.addAttribute("statusLocked", isSelf || isRootAdmin || !canManagePrimary);
                model.addAttribute("rolePermissions", rolePermissions);
                model.addAttribute("effectivePermissions", effectivePermissions);
                model.addAttribute("effectivePermissionIds", effectivePermissionIds);
                model.addAttribute("customPermissionsEnabled", Boolean.TRUE.equals(user.getCustomPermissionsEnabled()));

                Set<Long> rolePermissionIds = rolePermissions.stream()
                                .map(PermissionView::getPermissionId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toSet());
                List<PermissionModuleGroup> permissionModuleGroups = buildPermissionModuleGroups(
                                rolePermissionIds, effectivePermissionIds);
                int totalCatalogPermissions = RbacCatalog.getAllPermissions().size();
                model.addAttribute("permissionModuleGroups", permissionModuleGroups);
                model.addAttribute("totalCatalogPermissions", totalCatalogPermissions);
                model.addAttribute("deniedPermissionsCount",
                                Math.max(0, totalCatalogPermissions - effectivePermissionIds.size()));

                boolean actorIsRoot = isRootAdmin(currentUser);
                List<RoleView> availableRoles = RbacCatalog.getAllSyntheticRoles().stream()
                                .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                                .filter(r -> actorIsRoot || !isAdminRoleView(r))
                                .toList();
                model.addAttribute("roles", availableRoles);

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
                        @PathVariable("id") String idRef,
                        HttpSession session,
                        Model model) {
                requireAdmin(session);
                Long id = idCodec().decodeAccountOrThrow(idRef);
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
                        @PathVariable("id") String idRef,
                        @ModelAttribute AccountUpdateDTO dto,
                        HttpSession session,
                        Model model) {

                requireAdmin(session);
                Long id = idCodec().decodeAccountOrThrow(idRef);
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

                // Quản trị viên không được tự hạ vai trò của chính mình; chỉ Admin tổng mới được đổi vào/ra vai trò Admin phụ.
                if (dto.getRoleId() != null) {
                        RbacCatalog.RoleDef selectedRoleDef = RbacCatalog.findRoleById(dto.getRoleId().longValue());
                        if (selectedRoleDef != null) {
                                String rName = selectedRoleDef.getCode();
                                boolean selectedIsAdmin = rName != null && (rName.equalsIgnoreCase("ADMIN")
                                                || rName.equalsIgnoreCase("ROLE_ADMIN"));
                                if (currentUser != null && id.equals(currentUser.getUserId()) && !selectedIsAdmin) {
                                        User user = accountService.getAccountById(id);
                                        addLayoutAttributes(session, model);
                                        model.addAttribute("error",
                                                        "Bạn không thể tự hạ vai trò Quản trị viên của chính mình.");
                                        populateEditViewModel(user, dto, session, model);
                                        return "account/edit";
                                }
                                boolean targetWasAdmin = RbacCatalog.isAdmin(existingTarget);
                                if ((selectedIsAdmin || targetWasAdmin) && !isRootAdmin(currentUser)) {
                                        User user = accountService.getAccountById(id);
                                        addLayoutAttributes(session, model);
                                        model.addAttribute("error",
                                                        "Chỉ Admin tổng mới có quyền chuyển đổi vào hoặc ra khỏi vai trò Quản trị hệ thống (Admin phụ).");
                                        populateEditViewModel(user, dto, session, model);
                                        return "account/edit";
                                }
                        }
                }

                try {
                        accountService.updateAccount(id, dto);
                        return "redirect:/accounts/" + idCodec().encodeAccount(id) + "?success=updated";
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

                StaffProfile linkedStaff = isRootAdmin
                                ? null
                                : staffProfileRepository.findByUser_UserId(user.getUserId()).orElse(null);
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
                boolean actorIsRoot = isRootAdmin(currentUser);
                boolean roleLocked = isSelf || isRootAdmin || isTargetPatient || (isTargetAdmin && !actorIsRoot);

                String roleLockedReason = null;
                if (isRootAdmin) {
                        roleLockedReason = "Tài khoản Admin tổng ('admin') được cố định và không thể thay đổi vai trò.";
                } else if (isSelf) {
                        roleLockedReason = "Bạn không thể tự thay đổi vai trò của chính mình.";
                } else if (isTargetAdmin && !actorIsRoot) {
                        roleLockedReason = "Chỉ Admin tổng mới có quyền thay đổi vai trò của Admin phụ.";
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
                List<RoleView> allSyntheticRoles = RbacCatalog.getAllSyntheticRoles();
                model.addAttribute("roles", allSyntheticRoles);
                model.addAttribute("rolePermissions", rolePermissions);
                model.addAttribute("effectivePermissions", effectivePermissions);
                model.addAttribute("effectivePermissionIds", effectivePermissionIds);
                model.addAttribute("customPermissionsEnabled", Boolean.TRUE.equals(user.getCustomPermissionsEnabled()));

                Map<Long, List<PermissionModuleGroup>> rolePermissionGroupsMap = new java.util.LinkedHashMap<>();
                for (RoleView rv : allSyntheticRoles) {
                        if (rv == null || rv.getRoleId() == null) continue;
                        Set<Long> rvPermIds = rv.getPermissions() == null ? Set.of()
                                        : rv.getPermissions().stream()
                                                        .filter(Objects::nonNull)
                                                        .map(PermissionView::getPermissionId)
                                                        .filter(Objects::nonNull)
                                                        .collect(Collectors.toSet());
                        boolean isCurrentRole = user.getRoles() != null && user.getRoles().contains(rv);
                        Set<Long> activeIdsForRole = isCurrentRole ? effectivePermissionIds : rvPermIds;
                        rolePermissionGroupsMap.put(rv.getRoleId(),
                                        buildPermissionModuleGroups(rvPermIds, activeIdsForRole));
                }
                model.addAttribute("rolePermissionGroupsMap", rolePermissionGroupsMap);
                model.addAttribute("roleLocked", roleLocked);
                model.addAttribute("roleLockedReason", roleLockedReason);
                model.addAttribute("isSelf", isSelf);
                model.addAttribute("isTargetAdmin", isTargetAdmin);
                model.addAttribute("isRootAdmin", isRootAdmin);
                model.addAttribute("actorIsRoot", actorIsRoot);
                model.addAttribute("isTargetPatient", isTargetPatient);
                model.addAttribute("isSystemAdmin", sysAdmin);
                model.addAttribute("scopedBranchIds", scopedBranchIds);
        }

        // =========================================================
        // 7. CHANGE ROLE
        // =========================================================

        @PostMapping("/{id}/role")
        public String changeRole(
                        @PathVariable("id") String idRef,
                        @ModelAttribute RoleUpdateDTO dto,
                        HttpSession session,
                        RedirectAttributes redirectAttributes) {

                User currentUser = (User) session.getAttribute("loggedInUser");

                if (currentUser == null
                                || !Boolean.TRUE.equals(currentUser.getIsActive())) {
                        return "redirect:/login";
                }

                requireAdmin(session);
                Long id = idCodec().decodeAccountOrThrow(idRef);
                String encodedId = idCodec().encodeAccount(id);
                User targetUserForRole = accountService.getAccountById(id);
                requireAccountWithinScope(session, targetUserForRole, true);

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

                if ((isAdminRole || RbacCatalog.isAdmin(targetUserForRole)) && !isRootAdmin(currentUser)) {
                        redirectAttributes.addFlashAttribute(
                                        "errorMessage",
                                        "Chỉ Admin tổng mới có quyền chuyển đổi vào hoặc ra khỏi vai trò Quản trị hệ thống (Admin phụ).");
                        return "redirect:/accounts/" + encodedId;
                }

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
                        return "redirect:/accounts/" + encodedId;
                }

                try {
                        accountService.changeRole(
                                        id,
                                        dto.getRoleId(),
                                        dto.getPermissionIds(),
                                        Boolean.TRUE.equals(dto.getCustomPermissionsSubmitted()));
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                        return "redirect:/accounts/" + encodedId;
                }

                return "redirect:/accounts/" + encodedId + "?success=role";
        }

        // =========================================================
        // 8. LOCK / UNLOCK
        // =========================================================

        @PostMapping({ "/{id}/toggle-status", "/{id}/status" })
        public String toggleStatus(

                        @PathVariable("id") String idRef,

                        HttpServletRequest request,

                        HttpSession session,

                        RedirectAttributes redirectAttributes) {

                requireAdmin(session);
                Long id = idCodec().decodeAccountOrThrow(idRef);
                String encodedId = idCodec().encodeAccount(id);
                User targetAccount = accountService.getAccountById(id);
                requireAccountWithinScope(session, targetAccount, true);

                // Quản trị viên không được tự khóa tài khoản của chính mình.
                User currentUser = (User) session.getAttribute("loggedInUser");
                if (currentUser != null && id.equals(currentUser.getUserId())) {
                        redirectAttributes.addFlashAttribute(
                                        "errorMessage",
                                        "Bạn không thể tự khóa tài khoản của chính mình.");
                        return "redirect:/accounts/" + encodedId;
                }

                // Theo quy tắc Cơ sở chính chủ quản: chỉ Admin quản lý cơ sở chính (hoặc Admin
                // toàn hệ thống) mới được khóa/mở khóa tài khoản.
                if (!managesPrimaryBranch(currentUser, targetAccount)) {
                        redirectAttributes.addFlashAttribute(
                                        "errorMessage",
                                        "Tài khoản này có cơ sở chính thuộc chi nhánh khác. Chỉ Admin cơ sở chính mới có quyền khóa hoặc mở khóa tài khoản.");
                        String refererBlocked = request.getHeader("Referer");
                        if (refererBlocked != null && refererBlocked.contains("/accounts")
                                        && !refererBlocked.matches(".*/accounts/(?:uid_[^/?#]+|\\d+).*")) {
                                return "redirect:/accounts";
                        }
                        return "redirect:/accounts/" + encodedId;
                }

                try {
                        accountService.toggleStatus(id);
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                        return "redirect:/accounts/" + encodedId;
                }

                String referer = request.getHeader("Referer");
                if (referer != null && referer.contains("/accounts")
                                && !referer.matches(".*/accounts/(?:uid_[^/?#]+|\\d+).*")) {
                        redirectAttributes.addFlashAttribute("highlightId", id);
                        return "redirect:/accounts?success=status";
                }

                return "redirect:/accounts/"
                                + encodedId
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

                java.util.Optional<StaffProfile> linkedStaffOpt = rootAdmin
                                ? java.util.Optional.empty()
                                : staffProfileRepository.findByUserUserId(account.getUserId());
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
