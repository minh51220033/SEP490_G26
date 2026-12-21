package com.cvdcms.service;

import com.cvdcms.DTO.LinkableUserDTO;
import com.cvdcms.DTO.StaffAssignmentDTO;
import com.cvdcms.DTO.StaffFormDTO;
import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.LeaveRequest;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.LeaveStatus;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.entity.enums.UserType;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.repository.AppointmentRepository;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.LeaveRequestRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.repository.VisitRepository;
import com.cvdcms.security.RbacCatalog;
import com.cvdcms.security.RbacCatalog.RoleView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Nghiệp vụ Quản lý hồ sơ nhân viên & Phân công chi nhánh - FT41 (UC-03).
@Service
public class StaffProfileService {

    public static final class StaffBranchAssignmentView {
        private Long assignmentId;
        private StaffProfile staff;
        private Branch branch;
        private RoleView role;
        private Boolean isPrimary = false;
        private LocalDate startDate;
        private LocalDate endDate;
        private AssignmentStatus status = AssignmentStatus.ACTIVE;
        private LocalDateTime createdAt;

        public Long getAssignmentId() { return assignmentId; }
        public void setAssignmentId(Long assignmentId) { this.assignmentId = assignmentId; }
        public StaffProfile getStaff() { return staff; }
        public void setStaff(StaffProfile staff) { this.staff = staff; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public RoleView getRole() { return role; }
        public void setRole(RoleView role) { this.role = role; }
        public Boolean getIsPrimary() { return isPrimary; }
        public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }
        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
        public AssignmentStatus getStatus() { return status; }
        public void setStatus(AssignmentStatus status) { this.status = status; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    private static final String ROLE_DOCTOR = "BAC_SI";
    private static final String ROLE_PATIENT = "BENH_NHAN";
    private static final String ROLE_ADMIN = "ADMIN";

    private static final Pattern PHONE_PATTERN = Pattern.compile("^(\\+84|0)[0-9]{9,10}$");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("^([0-9]{9}|[0-9]{12})$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final StaffProfileRepository staffRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    @Autowired(required = false)
    private StaffShiftRepository staffShiftRepository;

    @Autowired(required = false)
    private AppointmentRepository appointmentRepository;

    @Autowired(required = false)
    private VisitRepository visitRepository;

    @Autowired(required = false)
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    public StaffProfileService(
            StaffProfileRepository staffRepository,
            BranchRepository branchRepository,
            UserRepository userRepository) {
        this.staffRepository = staffRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
    }

    // ===================== TRA CỨU (SCR-41.1, 41.4) =====================

    @Transactional(readOnly = true)
    public List<StaffProfile> searchStaff(String keyword, String specialty, StaffStatus status, Long branchId) {
        return searchStaff(keyword, specialty, status, branchId, null, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<StaffProfile> searchStaff(
            String keyword,
            String specialty,
            StaffStatus status,
            Long branchId,
            String positionTitle,
            String hasLicense,
            Long roleId,
            String sort,
            String direction) {

        String kw = trimToNull(keyword);
        String kwLower = kw == null ? null : kw.toLowerCase(Locale.ROOT);
        String spec = trimToNull(specialty);
        String pos = trimToNull(positionTitle);

        List<StaffProfile> result = new ArrayList<>();
        for (StaffProfile s : staffRepository.findAllByOrderByStaffCodeAsc()) {
            // Chỉ ẩn tài khoản Admin tổng ('admin') khỏi danh sách nhân sự; Admin phụ (Quản trị cơ sở) hiển thị bình thường
            if (isRootAdminStaff(s)) {
                continue;
            }

            if (kwLower != null && !matchesKeyword(s, kwLower)) {
                continue;
            }
            if (spec != null && !spec.equalsIgnoreCase(s.getSpecialty())) {
                continue;
            }
            if (pos != null && !pos.equalsIgnoreCase(s.getPositionTitle())) {
                continue;
            }
            if (status != null && s.getStatus() != status) {
                continue;
            }
            if (branchId != null && !s.getActiveBranchIds().contains(branchId)) {
                continue;
            }
            if (roleId != null && !staffHasActiveRole(s, roleId)) {
                continue;
            }
            if ("YES".equalsIgnoreCase(hasLicense)
                    && (s.getPracticeLicenseNo() == null || s.getPracticeLicenseNo().isBlank())) {
                continue;
            }
            if ("NO".equalsIgnoreCase(hasLicense)
                    && (s.getPracticeLicenseNo() != null && !s.getPracticeLicenseNo().isBlank())) {
                continue;
            }
            result.add(s);
        }

        if ("fullName".equalsIgnoreCase(sort)) {
            result.sort((a, b) -> {
                String nameA = a.getFullName() != null ? a.getFullName() : "";
                String nameB = b.getFullName() != null ? b.getFullName() : "";
                return "desc".equalsIgnoreCase(direction) ? nameB.compareToIgnoreCase(nameA)
                        : nameA.compareToIgnoreCase(nameB);
            });
        } else if ("createdAt".equalsIgnoreCase(sort)) {
            result.sort((a, b) -> {
                LocalDateTime tA = a.getCreatedAt() != null ? a.getCreatedAt() : LocalDateTime.MIN;
                LocalDateTime tB = b.getCreatedAt() != null ? b.getCreatedAt() : LocalDateTime.MIN;
                return "desc".equalsIgnoreCase(direction) ? tB.compareTo(tA) : tA.compareTo(tB);
            });
        } else if ("positionTitle".equalsIgnoreCase(sort)) {
            result.sort((a, b) -> {
                String pA = a.getPositionTitle() != null ? a.getPositionTitle() : "";
                String pB = b.getPositionTitle() != null ? b.getPositionTitle() : "";
                return "desc".equalsIgnoreCase(direction) ? pB.compareToIgnoreCase(pA) : pA.compareToIgnoreCase(pB);
            });
        } else {
            result.sort((a, b) -> {
                String cA = a.getStaffCode() != null ? a.getStaffCode() : "";
                String cB = b.getStaffCode() != null ? b.getStaffCode() : "";
                return "desc".equalsIgnoreCase(direction) ? cB.compareToIgnoreCase(cA) : cA.compareToIgnoreCase(cB);
            });
        }

        return result;
    }

    private boolean staffHasActiveRole(StaffProfile staff, Long roleId) {
        if (staff == null || roleId == null) return false;
        RbacCatalog.RoleDef targetRole = RbacCatalog.findRoleById(roleId);
        boolean inAssignments = staff.getBranchAssignmentsList().stream()
                .filter(a -> a != null && (a.getStatus() == null || a.getStatus() == AssignmentStatus.ACTIVE))
                .anyMatch(a -> Objects.equals(a.getRoleId(), roleId)
                        || (targetRole != null && a.getRoleCode() != null && targetRole.getCode().equalsIgnoreCase(a.getRoleCode())));
        if (inAssignments) return true;
        return targetRole != null && staff.getUser() != null && RbacCatalog.hasRole(staff.getUser(), targetRole.getCode());
    }

    private boolean matchesKeyword(StaffProfile s, String kwLower) {
        return contains(s.getStaffCode(), kwLower)
                || contains(s.getFullName(), kwLower)
                || contains(s.getIdCardNumber(), kwLower)
                || contains(s.getPhoneNumber(), kwLower)
                || contains(s.getEmail(), kwLower);
    }

    private boolean contains(String value, String kwLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(kwLower);
    }

    @Transactional(readOnly = true)
    public StaffProfile getStaffById(Long staffId) {
        return staffRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ nhân viên."));
    }

    @Transactional(readOnly = true)
    public List<String> getSpecialties() {
        return staffRepository.findDistinctSpecialties();
    }

    @Transactional(readOnly = true)
    public List<String> getPositionTitles() {
        return staffRepository.findDistinctPositionTitles();
    }

    @Transactional(readOnly = true)
    public Map<Long, List<StaffBranchAssignmentView>> getActiveAssignmentsByStaff() {
        Map<Long, Branch> branchMap = branchRepository.findAll().stream()
                .collect(Collectors.toMap(Branch::getBranchId, b -> b, (a, b) -> a));
        Map<Long, List<StaffBranchAssignmentView>> map = new LinkedHashMap<>();
        for (StaffProfile s : staffRepository.findAll()) {
            if (isRootAdminStaff(s)) {
                continue;
            }
            List<StaffBranchAssignmentView> list = buildAssignments(s, branchMap, true);
            if (!list.isEmpty()) {
                list.sort((x, y) -> Boolean.compare(Boolean.TRUE.equals(y.getIsPrimary()),
                        Boolean.TRUE.equals(x.getIsPrimary())));
                map.put(s.getStaffId(), list);
            }
        }
        return map;
    }

    @Transactional(readOnly = true)
    public List<StaffBranchAssignmentView> getAssignments(Long staffId) {
        StaffProfile staff = getStaffById(staffId);
        Map<Long, Branch> branchMap = branchRepository.findAll().stream()
                .collect(Collectors.toMap(Branch::getBranchId, b -> b, (a, b) -> a));
        List<StaffBranchAssignmentView> list = buildAssignments(staff, branchMap, false);
        list.sort(Comparator
                .comparing((StaffBranchAssignmentView a) -> a.getStatus() == AssignmentStatus.ACTIVE ? 0 : 1)
                .thenComparing(a -> Boolean.TRUE.equals(a.getIsPrimary()) ? 0 : 1)
                .thenComparing(a -> a.getEndDate() != null ? a.getEndDate() : (a.getStartDate() != null ? a.getStartDate() : LocalDate.MIN),
                        Comparator.reverseOrder())
                .thenComparing(a -> a.getAssignmentId() != null ? a.getAssignmentId() : 0L, Comparator.reverseOrder()));
        return list;
    }

    @Transactional(readOnly = true)
    public List<StaffBranchAssignmentView> getActiveStaffByBranch(Long branchId) {
        if (branchId == null) return List.of();
        Map<Long, Branch> branchMap = branchRepository.findAll().stream()
                .collect(Collectors.toMap(Branch::getBranchId, b -> b, (a, b) -> a));
        List<StaffBranchAssignmentView> result = new ArrayList<>();
        for (StaffProfile s : staffRepository.findAll()) {
            if (isRootAdminStaff(s)) {
                continue;
            }
            for (StaffBranchAssignmentView a : buildAssignments(s, branchMap, true)) {
                if (a.getBranch() != null && branchId.equals(a.getBranch().getBranchId())) {
                    result.add(a);
                }
            }
        }
        return result;
    }

    private List<StaffBranchAssignmentView> buildAssignments(
            StaffProfile staff, Map<Long, Branch> branchMap, boolean activeOnly) {
        List<StaffBranchAssignmentView> list = new ArrayList<>();
        for (StaffEmploymentProfileVO.BranchAssignmentVO vo : staff.getBranchAssignmentsList()) {
            if (vo == null) continue;
            AssignmentStatus st = vo.getStatus() != null ? vo.getStatus() : AssignmentStatus.ACTIVE;
            if (activeOnly && st != AssignmentStatus.ACTIVE) continue;
            list.add(toTransientAssignment(staff, vo, branchMap));
        }
        if (list.isEmpty() && staff.getPrimaryBranch() != null) {
            StaffBranchAssignmentView fallback = new StaffBranchAssignmentView();
            fallback.setAssignmentId(1L);
            fallback.setStaff(staff);
            fallback.setBranch(staff.getPrimaryBranch());
            if (staff.getUser() != null) {
                List<String> codes = RbacCatalog.getEffectiveRoleCodes(staff.getUser());
                if (!codes.isEmpty()) {
                    RbacCatalog.RoleDef rDef = RbacCatalog.findRoleByCode(codes.get(0));
                    if (rDef != null) fallback.setRole(RbacCatalog.toSyntheticRole(rDef));
                }
            }
            fallback.setIsPrimary(true);
            fallback.setStartDate(staff.getHireDate() != null ? staff.getHireDate() : LocalDate.now());
            fallback.setStatus(AssignmentStatus.ACTIVE);
            list.add(fallback);
        }
        return list;
    }

    private StaffBranchAssignmentView toTransientAssignment(
            StaffProfile staff,
            StaffEmploymentProfileVO.BranchAssignmentVO vo,
            Map<Long, Branch> branchMap) {
        StaffBranchAssignmentView a = new StaffBranchAssignmentView();
        a.setAssignmentId(vo.getAssignmentId());
        a.setStaff(staff);
        if (vo.getBranchId() != null) {
            Branch b = branchMap != null ? branchMap.get(vo.getBranchId())
                    : branchRepository.findById(vo.getBranchId()).orElse(null);
            a.setBranch(b);
        }
        RbacCatalog.RoleDef rDef = vo.getRoleId() != null
                ? RbacCatalog.findRoleById(vo.getRoleId())
                : RbacCatalog.findRoleByCode(vo.getRoleCode());
        if (rDef != null) {
            a.setRole(RbacCatalog.toSyntheticRole(rDef));
        }
        a.setIsPrimary(Boolean.TRUE.equals(vo.getIsPrimary()));
        a.setStartDate(vo.getStartDate());
        a.setEndDate(vo.getEndDate());
        a.setStatus(vo.getStatus() != null ? vo.getStatus() : AssignmentStatus.ACTIVE);
        a.setCreatedAt(vo.getCreatedAt());
        return a;
    }

    // ===================== DỮ LIỆU CHO FORM =====================

    @Transactional(readOnly = true)
    public List<RoleView> getAssignableRoles() {
        return getAssignableRoles(false);
    }

    @Transactional(readOnly = true)
    public List<RoleView> getAssignableRoles(boolean includeAdminRole) {
        List<RoleView> roles = new ArrayList<>();
        for (RbacCatalog.RoleDef r : RbacCatalog.getAllRoles()) {
            if (!r.isActive() || isPatientRoleName(r.getCode())) {
                continue;
            }
            if (!includeAdminRole && isAdminRoleName(r.getCode())) {
                continue;
            }
            roles.add(RbacCatalog.toSyntheticRole(r));
        }
        return roles;
    }

    public boolean isRootAdminStaff(StaffProfile staff) {
        return staff != null && staff.getUser() != null && RbacCatalog.isRootAdmin(staff.getUser());
    }

    public boolean isSubAdminStaff(StaffProfile staff) {
        if (staff == null) return false;
        if (staff.getUser() != null) {
            return RbacCatalog.isAdmin(staff.getUser()) && !RbacCatalog.isRootAdmin(staff.getUser());
        }
        return staff.getBranchAssignmentsList().stream()
                .anyMatch(a -> a != null && (a.getStatus() == null || a.getStatus() == AssignmentStatus.ACTIVE)
                        && isAdminRoleName(a.getRoleCode()));
    }

    private boolean isPatientRoleName(String roleName) {
        if (roleName == null) return true;
        String name = roleName.trim();
        return ROLE_PATIENT.equalsIgnoreCase(name)
                || "ROLE_BENH_NHAN".equalsIgnoreCase(name)
                || "PATIENT".equalsIgnoreCase(name)
                || "ROLE_PATIENT".equalsIgnoreCase(name);
    }

    private boolean isAdminRoleName(String roleName) {
        if (roleName == null) return false;
        String name = roleName.trim();
        return ROLE_ADMIN.equalsIgnoreCase(name) || "ROLE_ADMIN".equalsIgnoreCase(name);
    }

    @Transactional(readOnly = true)
    public RoleView resolveCurrentStaffRole(StaffProfile staff, List<StaffBranchAssignmentView> activeAssignments) {
        if (activeAssignments != null && !activeAssignments.isEmpty()) {
            RoleView primaryActive = activeAssignments.stream()
                    .filter(a -> Boolean.TRUE.equals(a.getIsPrimary()) && a.getRole() != null)
                    .map(StaffBranchAssignmentView::getRole)
                    .findFirst()
                    .orElse(null);
            if (primaryActive != null) return primaryActive;
            RoleView anyActive = activeAssignments.stream()
                    .map(StaffBranchAssignmentView::getRole)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
            if (anyActive != null) return anyActive;
        }
        if (staff != null && staff.getUser() != null) {
            for (String code : RbacCatalog.getEffectiveRoleCodes(staff.getUser())) {
                if (!isPatientRoleName(code)) {
                    RbacCatalog.RoleDef rDef = RbacCatalog.findRoleByCode(code);
                    if (rDef != null) return RbacCatalog.toSyntheticRole(rDef);
                }
            }
        }
        if (staff != null) {
            for (StaffEmploymentProfileVO.BranchAssignmentVO vo : staff.getBranchAssignmentsList()) {
                if (vo != null && vo.getRoleCode() != null && !isPatientRoleName(vo.getRoleCode())) {
                    RbacCatalog.RoleDef rDef = RbacCatalog.findRoleByCode(vo.getRoleCode());
                    if (rDef != null) return RbacCatalog.toSyntheticRole(rDef);
                }
            }
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<LinkableUserDTO> getLinkableUsers(Long currentUserId) {
        return getLinkableUsers(currentUserId, false);
    }

    @Transactional(readOnly = true)
    public List<LinkableUserDTO> getLinkableUsers(Long currentUserId, boolean includeSubAdminUsers) {
        Set<Long> linked = new HashSet<>();
        for (StaffProfile s : staffRepository.findAll()) {
            if (s.getUser() != null) {
                linked.add(s.getUser().getUserId());
            }
        }

        List<LinkableUserDTO> users = new ArrayList<>();
        for (User u : userRepository.findAll()) {
            if (RbacCatalog.isRootAdmin(u)) {
                continue;
            }
            boolean isCurrent = currentUserId != null && currentUserId.equals(u.getUserId());
            if (linked.contains(u.getUserId()) && !isCurrent) {
                continue;
            }
            if (!isCurrent && u.getPatientProfiles() != null && !u.getPatientProfiles().isEmpty()) {
                continue;
            }
            List<String> roleCodes = RbacCatalog.getEffectiveRoleCodes(u);
            boolean hasStaffRole = roleCodes.stream()
                    .anyMatch(c -> !isPatientRoleName(c) && (includeSubAdminUsers || !isAdminRoleName(c)));
            if (hasStaffRole || isCurrent) {
                Set<RoleView> syntheticRoles = RbacCatalog.toSyntheticRoles(u);
                String roleIds = syntheticRoles.stream()
                        .map(r -> String.valueOf(r.getRoleId()))
                        .collect(Collectors.joining(","));
                String roleNames = syntheticRoles.stream()
                        .map(RoleView::getRoleName)
                        .collect(Collectors.joining(","));
                String roleDisplayNames = syntheticRoles.stream()
                        .map(r -> r.getDisplayName() != null ? r.getDisplayName() : r.getRoleName())
                        .collect(Collectors.joining(", "));

                String display = u.getUsername() + " (" + u.getEmail() + ")"
                        + (roleDisplayNames.isBlank() ? "" : " - " + roleDisplayNames);
                users.add(new LinkableUserDTO(u.getUserId(), u.getUsername(), u.getEmail(), roleIds, roleNames, display));
            }
        }
        return users;
    }

    private boolean isPureAdminUser(User user) {
        if (user == null) return false;
        List<String> codes = RbacCatalog.getEffectiveRoleCodes(user);
        return !codes.isEmpty() && codes.stream()
                .allMatch(c -> ROLE_ADMIN.equalsIgnoreCase(c) || "ROLE_ADMIN".equalsIgnoreCase(c));
    }

    // ===================== THÊM / SỬA HỒ SƠ (SCR-41.2) =====================

    @Transactional
    public StaffProfile createStaff(StaffFormDTO dto) {
        return createStaff(dto, false);
    }

    @Transactional
    public StaffProfile createStaff(StaffFormDTO dto, boolean actorIsRootAdmin) {
        validateProfile(dto, null);

        Branch branch = branchRepository.findById(requireId(dto.getBranchId(), "Chi nhánh chính"))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        RbacCatalog.RoleDef roleDef = findRoleDef(requireId(dto.getRoleId(), "Vai trò"));
        RoleView role = RbacCatalog.toSyntheticRole(roleDef);

        if (isPatientRoleName(roleDef.getCode())) {
            throw new IllegalArgumentException("Không thể tạo hồ sơ nhân viên cho vai trò Bệnh nhân.");
        }
        if (isAdminRoleName(roleDef.getCode()) && !actorIsRootAdmin) {
            throw new IllegalArgumentException("Chỉ Admin tổng mới có quyền tạo hồ sơ nhân sự với vai trò Quản trị hệ thống (Admin phụ).");
        }

        boolean isDoctor = ROLE_DOCTOR.equalsIgnoreCase(roleDef.getCode()) || "DOCTOR".equalsIgnoreCase(roleDef.getCode());
        if (isDoctor && trimToNull(dto.getPracticeLicenseNo()) == null) {
            throw new IllegalArgumentException("Bác sĩ bắt buộc phải có số chứng chỉ hành nghề (CCHN).");
        }

        StaffProfile staff = new StaffProfile();
        staff.setPrimaryBranch(branch);

        String code = trimToNull(dto.getStaffCode());
        if (code == null) {
            code = generateStaffCode(role);
        } else {
            code = code.toUpperCase(Locale.ROOT);
            if (staffRepository.existsByStaffCode(code)) {
                throw new IllegalArgumentException("Mã nhân viên '" + code + "' đã tồn tại.");
            }
        }
        staff.setStaffCode(code);

        applyProfile(staff, dto, isDoctor);

        User user = resolveLinkedUser(dto.getUserId(), null, role);
        syncContactBetweenStaffAndUser(staff, user);
        staff.setUser(user);

        // Phân công chi nhánh chính và các chi nhánh phụ (nếu tài khoản đã có) lưu vào employment_profile_json.
        LocalDate initialStartDate = dto.getHireDate() != null ? dto.getHireDate() : LocalDate.now();
        List<StaffEmploymentProfileVO.BranchAssignmentVO> assignments =
                staff.getOrCreateEmploymentProfile().getOrCreateBranchAssignments();
        assignments.add(StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                .assignmentId(1L)
                .branchId(branch.getBranchId())
                .branchCode(branch.getBranchCode())
                .branchName(branch.getBranchName())
                .roleId(roleDef.getId())
                .roleCode(roleDef.getCode())
                .roleDisplayName(roleDef.getDisplayName())
                .isPrimary(true)
                .startDate(initialStartDate)
                .status(AssignmentStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build());

        if (user != null) {
            for (Long extraBranchId : RbacCatalog.getManagedBranchIds(user)) {
                if (extraBranchId == null || Objects.equals(extraBranchId, branch.getBranchId())) {
                    continue;
                }
                branchRepository.findById(extraBranchId)
                        .filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                        .ifPresent(extraBranch -> assignments.add(
                                StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                                        .assignmentId(nextAssignmentId(assignments))
                                        .branchId(extraBranch.getBranchId())
                                        .branchCode(extraBranch.getBranchCode())
                                        .branchName(extraBranch.getBranchName())
                                        .roleId(roleDef.getId())
                                        .roleCode(roleDef.getCode())
                                        .roleDisplayName(roleDef.getDisplayName())
                                        .isPrimary(false)
                                        .startDate(initialStartDate)
                                        .status(AssignmentStatus.ACTIVE)
                                        .createdAt(LocalDateTime.now())
                                        .build()));
            }
        }

        StaffProfile saved = staffRepository.save(staff);

        if (user != null) {
            syncUserStatusWithStaff(user, saved.getStatus());
            syncUserWithStaff(user, branch, roleDef);
            syncUserManagedBranchesFromStaff(saved);
        }
        return saved;
    }

    @Transactional
    public StaffProfile updateStaff(Long staffId, StaffFormDTO dto) {
        return updateStaff(staffId, dto, false);
    }

    @Transactional
    public StaffProfile updateStaff(Long staffId, StaffFormDTO dto, boolean actorIsRootAdmin) {
        StaffProfile staff = getStaffById(staffId);
        if (isRootAdminStaff(staff)) {
            throw new IllegalArgumentException("Không thể chỉnh sửa hồ sơ hệ thống của Admin tổng tại đây.");
        }
        validateProfile(dto, staff);

        List<StaffEmploymentProfileVO.BranchAssignmentVO> allVos =
                staff.getOrCreateEmploymentProfile().getOrCreateBranchAssignments();
        List<StaffBranchAssignmentView> activeAssignments = buildAssignments(staff, null, true);
        RoleView currentRole = resolveCurrentStaffRole(staff, activeAssignments);
        boolean wasAdmin = isSubAdminStaff(staff) || (currentRole != null && isAdminRoleName(currentRole.getRoleName()));

        if (wasAdmin && !actorIsRootAdmin) {
            throw new IllegalArgumentException("Chỉ Admin tổng mới có quyền chỉnh sửa hồ sơ nhân sự của Admin phụ.");
        }

        RbacCatalog.RoleDef selectedRoleDef = null;
        if (dto.getRoleId() != null) {
            selectedRoleDef = findRoleDef(dto.getRoleId());
            if (isPatientRoleName(selectedRoleDef.getCode())) {
                throw new IllegalArgumentException("Không thể gán vai trò Bệnh nhân cho hồ sơ nhân sự.");
            }
            boolean targetIsAdmin = isAdminRoleName(selectedRoleDef.getCode());
            if ((wasAdmin || targetIsAdmin) && !actorIsRootAdmin) {
                throw new IllegalArgumentException(
                        "Chỉ Admin tổng mới có quyền chuyển đổi vào hoặc ra khỏi vai trò Quản trị hệ thống (Admin phụ).");
            }
        }

        boolean wasDoctor = currentRole != null && (ROLE_DOCTOR.equalsIgnoreCase(currentRole.getRoleName())
                || "DOCTOR".equalsIgnoreCase(currentRole.getRoleName()));

        RoleView fixedRole = selectedRoleDef != null
                ? RbacCatalog.toSyntheticRole(selectedRoleDef)
                : currentRole;
        boolean isDoctor = fixedRole != null && (ROLE_DOCTOR.equalsIgnoreCase(fixedRole.getRoleName())
                || "DOCTOR".equalsIgnoreCase(fixedRole.getRoleName()));

        if (wasDoctor && !isDoctor) {
            validateNoUpcomingDoctorCommitments(staff, "đổi vai trò");
        }
        if (wasDoctor && dto.getStatus() == StaffStatus.INACTIVE) {
            validateNoUpcomingDoctorCommitments(staff, "chuyển trạng thái nghỉ việc");
        }

        if (isDoctor && trimToNull(dto.getPracticeLicenseNo()) == null) {
            throw new IllegalArgumentException("Bác sĩ bắt buộc phải có số chứng chỉ hành nghề (CCHN).");
        }

        applyProfile(staff, dto, isDoctor);

        boolean roleActuallyChanged = selectedRoleDef != null
                && (currentRole == null || !Objects.equals(currentRole.getRoleId(), selectedRoleDef.getId()));
        if (selectedRoleDef != null && roleActuallyChanged) {
            syncStaffRoleAssignmentHistoryInVo(allVos, staff.getPrimaryBranch(), selectedRoleDef);
        }

        User previousUser = staff.getUser();
        User user = resolveLinkedUser(dto.getUserId(), staff, fixedRole);

        if (previousUser != null && (user == null || !previousUser.getUserId().equals(user.getUserId()))) {
            // Không xóa chi nhánh của tài khoản Admin phụ khi gỡ liên kết để tránh leo thang thành Admin toàn hệ thống
            if (!RbacCatalog.isAdmin(previousUser)) {
                previousUser.setBranch(null);
                userRepository.save(previousUser);
            }
        }

        syncContactBetweenStaffAndUser(staff, user);
        staff.setUser(user);
        StaffProfile saved = staffRepository.save(staff);

        boolean promotedToAdmin = !wasAdmin && selectedRoleDef != null && isAdminRoleName(selectedRoleDef.getCode());
        boolean demotedFromAdmin = wasAdmin && selectedRoleDef != null && !isAdminRoleName(selectedRoleDef.getCode());
        if (promotedToAdmin) {
            cancelUpcomingUnattendedShiftsForAdminPromotion(saved);
            cancelPendingLeaveRequestsForAdminPromotion(saved);
        }
        if (demotedFromAdmin) {
            if (user != null && user.getUserId() != null) {
                clearBranchManagerAssignmentsForUser(user.getUserId());
            }
            if (previousUser != null && previousUser.getUserId() != null
                    && (user == null || !previousUser.getUserId().equals(user.getUserId()))) {
                clearBranchManagerAssignmentsForUser(previousUser.getUserId());
            }
        }

        if (user != null) {
            if (roleActuallyChanged && user.getAccessControl() != null) {
                user.getAccessControl().setCustomPermissionsEnabled(false);
                user.getAccessControl().setGrantedPermissions(null);
                user.getAccessControl().setRevokedPermissions(null);
            }
            syncUserStatusWithStaff(user, saved.getStatus());
            Branch primaryBranch = saved.getPrimaryBranch();
            RbacCatalog.RoleDef primaryRoleDef = selectedRoleDef != null
                    ? selectedRoleDef
                    : (fixedRole != null ? RbacCatalog.findRoleByCode(fixedRole.getRoleName()) : null);
            syncUserWithStaff(user, primaryBranch, primaryRoleDef);
            syncUserManagedBranchesFromStaff(saved);
        }
        return saved;
    }

    @Transactional
    public void changeStatus(Long staffId, StaffStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Trạng thái không hợp lệ.");
        }
        StaffProfile staff = getStaffById(staffId);
        if (isRootAdminStaff(staff)) {
            throw new IllegalArgumentException("Không thể thay đổi trạng thái hồ sơ hệ thống của Admin tổng.");
        }
        if (status == StaffStatus.INACTIVE) {
            List<StaffBranchAssignmentView> activeAssignments = buildAssignments(staff, null, true);
            RoleView currentRole = resolveCurrentStaffRole(staff, activeAssignments);
            boolean isDoc = currentRole != null && (ROLE_DOCTOR.equalsIgnoreCase(currentRole.getRoleName())
                    || "DOCTOR".equalsIgnoreCase(currentRole.getRoleName()));
            if (isDoc) {
                validateNoUpcomingDoctorCommitments(staff, "chuyển trạng thái nghỉ việc");
            }
        }
        staff.setStatus(status);
        staffRepository.save(staff);

        if (staff.getUser() != null) {
            syncUserStatusWithStaff(staff.getUser(), status);
            userRepository.save(staff.getUser());
        }
    }

    private void syncStaffRoleAssignmentHistoryInVo(
            List<StaffEmploymentProfileVO.BranchAssignmentVO> assignments,
            Branch primaryBranch,
            RbacCatalog.RoleDef newRole) {
        LocalDate today = LocalDate.now();
        List<StaffEmploymentProfileVO.BranchAssignmentVO> activeList = assignments.stream()
                .filter(a -> a != null && a.getStatus() == AssignmentStatus.ACTIVE)
                .toList();

        if (!activeList.isEmpty()) {
            for (StaffEmploymentProfileVO.BranchAssignmentVO currentAssign : activeList) {
                if (Objects.equals(currentAssign.getRoleId(), newRole.getId())) {
                    continue;
                }
                boolean wasPrimary = Boolean.TRUE.equals(currentAssign.getIsPrimary());
                Long bId = currentAssign.getBranchId();
                String bCode = currentAssign.getBranchCode();
                String bName = currentAssign.getBranchName();

                currentAssign.setStatus(AssignmentStatus.ENDED);
                currentAssign.setIsPrimary(false);
                if (currentAssign.getStartDate() != null && currentAssign.getStartDate().isAfter(today)) {
                    currentAssign.setEndDate(currentAssign.getStartDate());
                } else if (currentAssign.getEndDate() == null || currentAssign.getEndDate().isAfter(today)) {
                    currentAssign.setEndDate(today);
                }

                upsertActiveAssignmentInVo(assignments, bId, bCode, bName, newRole, wasPrimary, today);
            }
        } else if (primaryBranch != null) {
            upsertActiveAssignmentInVo(assignments, primaryBranch.getBranchId(),
                    primaryBranch.getBranchCode(), primaryBranch.getBranchName(), newRole, true, today);
        }
    }

    private void upsertActiveAssignmentInVo(
            List<StaffEmploymentProfileVO.BranchAssignmentVO> assignments,
            Long branchId,
            String branchCode,
            String branchName,
            RbacCatalog.RoleDef newRole,
            boolean isPrimary,
            LocalDate today) {
        StaffEmploymentProfileVO.BranchAssignmentVO sameDay = assignments.stream()
                .filter(a -> a != null
                        && Objects.equals(a.getBranchId(), branchId)
                        && Objects.equals(a.getRoleId(), newRole.getId())
                        && Objects.equals(a.getStartDate(), today))
                .findFirst()
                .orElse(null);
        if (sameDay != null) {
            sameDay.setStatus(AssignmentStatus.ACTIVE);
            sameDay.setIsPrimary(isPrimary);
            sameDay.setEndDate(null);
            sameDay.setRoleCode(newRole.getCode());
            sameDay.setRoleDisplayName(newRole.getDisplayName());
        } else {
            assignments.add(StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                    .assignmentId(nextAssignmentId(assignments))
                    .branchId(branchId)
                    .branchCode(branchCode)
                    .branchName(branchName)
                    .roleId(newRole.getId())
                    .roleCode(newRole.getCode())
                    .roleDisplayName(newRole.getDisplayName())
                    .isPrimary(isPrimary)
                    .startDate(today)
                    .status(AssignmentStatus.ACTIVE)
                    .createdAt(LocalDateTime.now())
                    .build());
        }
    }

    private void clearBranchManagerAssignmentsForUser(Long userId) {
        if (userId == null) {
            return;
        }
        for (Branch b : branchRepository.findAll()) {
            if (b != null && b.getSessionPolicies() != null
                    && Objects.equals(userId, b.getSessionPolicies().getManagerUserId())) {
                b.setManagerUser(null);
                b.getSessionPolicies().setManagerUserId(null);
                branchRepository.save(b);
            }
        }
    }

    private void cancelPendingLeaveRequestsForAdminPromotion(StaffProfile staff) {
        if (staff == null || staff.getStaffId() == null || leaveRequestRepository == null) {
            return;
        }
        List<LeaveRequest> pending = leaveRequestRepository
                .findByStaffStaffIdOrderBySubmittedAtDesc(staff.getStaffId()).stream()
                .filter(l -> l != null && l.getStatus() == LeaveStatus.PENDING)
                .toList();
        if (pending.isEmpty()) {
            return;
        }
        for (LeaveRequest lr : pending) {
            lr.setStatus(LeaveStatus.CANCELLED);
            lr.setReviewNote("Tự động hủy do chuyển sang vai trò Quản trị cơ sở");
        }
        leaveRequestRepository.saveAll(pending);
    }

    private void cancelUpcomingUnattendedShiftsForAdminPromotion(StaffProfile staff) {
        if (staff == null || staff.getStaffId() == null || staffShiftRepository == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        List<StaffShift> toCancel = new ArrayList<>();
        for (StaffShift s : staffShiftRepository.findByStaffAndDateRangeWithDetails(
                staff.getStaffId(), today, today.plusYears(2))) {
            if (s == null || !"ACTIVE".equalsIgnoreCase(s.getStatus())) {
                continue;
            }
            if (s.getActualCheckIn() != null || s.getActualCheckOut() != null) {
                continue;
            }
            String att = s.getAttendanceStatus();
            if ("CHECKED_IN".equalsIgnoreCase(att) || "COMPLETED".equalsIgnoreCase(att)
                    || "PRESENT".equalsIgnoreCase(att) || "LATE".equalsIgnoreCase(att)) {
                continue;
            }
            boolean isUpcoming = s.getShiftDate() != null && (s.getShiftDate().isAfter(today)
                    || (s.getShiftDate().equals(today) && (s.getEndTime() == null || s.getEndTime().isAfter(now))));
            if (!isUpcoming) {
                continue;
            }
            s.setStatus("CANCELLED");
            String reason = "Tự động hủy do chuyển sang vai trò Quản trị cơ sở";
            String existing = s.getNotes();
            String combined = (existing == null || existing.isBlank()) ? reason : (existing + " | " + reason);
            s.setNotes(combined.length() > 255 ? combined.substring(0, 255) : combined);
            toCancel.add(s);
        }
        if (!toCancel.isEmpty()) {
            staffShiftRepository.saveAll(toCancel);
        }
    }

    private void validateNoUpcomingDoctorCommitments(StaffProfile staff, String actionLabel) {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        if (staffShiftRepository != null) {
            long upcomingRoomShifts = staffShiftRepository
                    .findByStaffAndDateRangeWithDetails(staff.getStaffId(), today, today.plusYears(2)).stream()
                    .filter(s -> s != null && "ACTIVE".equalsIgnoreCase(s.getStatus()) && s.getRoomResourceId() != null)
                    .filter(s -> s.getShiftDate() != null && (s.getShiftDate().isAfter(today)
                            || (s.getShiftDate().equals(today) && (s.getEndTime() == null || s.getEndTime().isAfter(now)))))
                    .count();
            if (upcomingRoomShifts > 0) {
                throw new IllegalArgumentException(
                        "Không thể " + actionLabel + " của bác sĩ " + staff.getFullName() + " vì đang có "
                                + upcomingRoomShifts
                                + " ca trực phòng khám sắp tới. Vui lòng gỡ hoặc thay thế bác sĩ trên Bảng phân ca trước.");
            }
        }

        if (appointmentRepository != null) {
            List<Appointment> activeAppts = appointmentRepository.findAffectedAppointments(
                    staff.getStaffId(),
                    today,
                    today.plusYears(2),
                    List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN));
            if (!activeAppts.isEmpty()) {
                throw new IllegalArgumentException(
                        "Không thể " + actionLabel + " của bác sĩ " + staff.getFullName() + " vì đang có "
                                + activeAppts.size()
                                + " lịch hẹn khám chưa hoàn tất. Vui lòng điều chuyển bác sĩ phụ trách các lịch hẹn này trước.");
            }
        }

        if (visitRepository != null) {
            long activeVisits = visitRepository.countByPrimaryDoctor_StaffIdAndStatusIn(
                    staff.getStaffId(),
                    List.of(
                            VisitStatus.WAITING,
                            VisitStatus.IN_EXAM,
                            VisitStatus.WAITING_PARACLINICAL,
                            VisitStatus.WAITING_RESULT,
                            VisitStatus.IN_TREATMENT
                    ));
            if (activeVisits > 0) {
                throw new IllegalArgumentException(
                        "Không thể " + actionLabel + " của bác sĩ " + staff.getFullName() + " vì đang phụ trách "
                                + activeVisits
                                + " lượt khám đang chờ/đang điều trị chưa hoàn tất. Vui lòng hoàn tất hoặc bàn giao sang bác sĩ khác trước.");
            }
        }
    }

    // ===================== PHÂN CÔNG CHI NHÁNH (SCR-41.3) =====================

    @Transactional
    public StaffBranchAssignmentView addAssignment(Long staffId, StaffAssignmentDTO dto) {
        StaffProfile staff = getStaffById(staffId);
        if (isRootAdminStaff(staff)) {
            throw new IllegalArgumentException("Không thể phân công chi nhánh cho tài khoản Admin tổng.");
        }

        Branch branch = branchRepository.findById(requireId(dto.getBranchId(), "Chi nhánh"))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));

        List<StaffEmploymentProfileVO.BranchAssignmentVO> allVos =
                staff.getOrCreateEmploymentProfile().getOrCreateBranchAssignments();
        List<StaffBranchAssignmentView> active = buildAssignments(staff, null, true);

        RoleView role = resolveCurrentStaffRole(staff, active);
        RbacCatalog.RoleDef roleDef = role != null
                ? RbacCatalog.findRoleByCode(role.getRoleName())
                : findRoleDef(requireId(dto.getRoleId(), "Vai trò"));

        if (roleDef == null || isPatientRoleName(roleDef.getCode())) {
            throw new IllegalArgumentException(
                    "Không thể phân công vai trò Bệnh nhân cho nhân sự chi nhánh.");
        }

        LocalDate start = dto.getStartDate() != null ? dto.getStartDate() : LocalDate.now();
        LocalDate end = dto.getEndDate();
        if (end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.");
        }

        boolean dupActive = allVos.stream().anyMatch(a -> a != null
                && a.getStatus() == AssignmentStatus.ACTIVE
                && Objects.equals(a.getBranchId(), branch.getBranchId())
                && Objects.equals(a.getRoleId(), roleDef.getId()));
        if (dupActive) {
            throw new IllegalArgumentException("Nhân viên đã được phân công vai trò này tại chi nhánh này.");
        }

        if ((ROLE_DOCTOR.equalsIgnoreCase(roleDef.getCode()) || "DOCTOR".equalsIgnoreCase(roleDef.getCode()))
                && trimToNull(staff.getPracticeLicenseNo()) == null) {
            throw new IllegalArgumentException(
                    "Cần cập nhật số chứng chỉ hành nghề (CCHN) trong hồ sơ trước khi phân công vai trò Bác sĩ.");
        }

        boolean hasPrimary = allVos.stream()
                .anyMatch(a -> a != null && a.getStatus() == AssignmentStatus.ACTIVE && Boolean.TRUE.equals(a.getIsPrimary()));
        boolean makePrimary = Boolean.TRUE.equals(dto.getIsPrimary()) || !hasPrimary;

        if (makePrimary) {
            for (StaffEmploymentProfileVO.BranchAssignmentVO a : allVos) {
                if (a != null && a.getStatus() == AssignmentStatus.ACTIVE && Boolean.TRUE.equals(a.getIsPrimary())) {
                    a.setIsPrimary(false);
                }
            }
            staff.setPrimaryBranch(branch);
        }

        AssignmentStatus computedStatus = (end != null && end.isBefore(LocalDate.now()))
                ? AssignmentStatus.ENDED
                : AssignmentStatus.ACTIVE;

        StaffEmploymentProfileVO.BranchAssignmentVO target = allVos.stream()
                .filter(a -> a != null
                        && Objects.equals(a.getBranchId(), branch.getBranchId())
                        && Objects.equals(a.getRoleId(), roleDef.getId())
                        && Objects.equals(a.getStartDate(), start))
                .findFirst()
                .orElse(null);

        if (target == null) {
            target = StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                    .assignmentId(nextAssignmentId(allVos))
                    .branchId(branch.getBranchId())
                    .branchCode(branch.getBranchCode())
                    .branchName(branch.getBranchName())
                    .roleId(roleDef.getId())
                    .roleCode(roleDef.getCode())
                    .roleDisplayName(roleDef.getDisplayName())
                    .createdAt(LocalDateTime.now())
                    .build();
            allVos.add(target);
        }
        target.setIsPrimary(makePrimary);
        target.setStartDate(start);
        target.setEndDate(end);
        target.setStatus(computedStatus);

        staffRepository.save(staff);

        if (staff.getUser() != null) {
            syncUserWithStaff(staff.getUser(), makePrimary ? branch : null, roleDef);
            syncUserManagedBranchesFromStaff(staff);
        }
        return toTransientAssignment(staff, target, null);
    }

    @Transactional
    public void endAssignment(Long staffId, Long assignmentId) {
        StaffProfile staff = getStaffById(staffId);
        if (isRootAdminStaff(staff)) {
            throw new IllegalArgumentException("Không thể thao tác phân công trên tài khoản Admin tổng.");
        }
        StaffEmploymentProfileVO.BranchAssignmentVO vo = findAssignmentVo(staff, assignmentId);
        if (vo.getStatus() == AssignmentStatus.ENDED) {
            throw new IllegalArgumentException("Phân công này đã kết thúc.");
        }

        if (isSubAdminStaff(staff)) {
            long remainingActive = staff.getBranchAssignmentsList().stream()
                    .filter(a -> a != null && !Objects.equals(a.getAssignmentId(), assignmentId)
                            && a.getStatus() == AssignmentStatus.ACTIVE)
                    .count();
            if (remainingActive == 0) {
                throw new IllegalArgumentException(
                        "Admin phụ (Quản trị cơ sở) bắt buộc phải có ít nhất 1 chi nhánh công tác đang hiệu lực. Hãy thêm chi nhánh mới trước khi kết thúc phân công này.");
            }
        }

        validateNoUpcomingBranchCommitments(staff, vo.getBranchId(), vo.getBranchName());

        boolean wasPrimary = Boolean.TRUE.equals(vo.getIsPrimary());
        vo.setStatus(AssignmentStatus.ENDED);
        vo.setIsPrimary(false);
        LocalDate today = LocalDate.now();
        if (vo.getEndDate() == null || vo.getEndDate().isAfter(today)) {
            vo.setEndDate(today);
        }

        if (wasPrimary) {
            reassignNextPrimaryOrClearBranch(staff);
        }
        staffRepository.save(staff);
        syncUserManagedBranchesFromStaff(staff);
    }

    private void validateNoUpcomingBranchCommitments(StaffProfile staff, Long branchId, String branchName) {
        if (staff == null || staff.getStaffId() == null || branchId == null) {
            return;
        }
        String label = (branchName != null && !branchName.isBlank()) ? branchName : ("chi nhánh #" + branchId);
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        if (staffShiftRepository != null) {
            long upcomingShifts = staffShiftRepository
                    .findByBranchAndDateRangeWithDetails(branchId, today, today.plusYears(2)).stream()
                    .filter(s -> s != null && "ACTIVE".equalsIgnoreCase(s.getStatus()))
                    .filter(s -> s.getStaff() != null && Objects.equals(staff.getStaffId(), s.getStaff().getStaffId()))
                    .filter(s -> s.getShiftDate() != null && (s.getShiftDate().isAfter(today)
                            || (s.getShiftDate().equals(today) && (s.getEndTime() == null || s.getEndTime().isAfter(now)))))
                    .count();
            if (upcomingShifts > 0) {
                throw new IllegalArgumentException(
                        "Không thể kết thúc phân công tại " + label + " vì nhân sự đang có "
                                + upcomingShifts
                                + " ca trực sắp tới tại cơ sở này. Vui lòng gỡ hoặc thay thế trên Bảng phân ca trước.");
            }
        }

        if (appointmentRepository != null) {
            long activeAppts = appointmentRepository.findAffectedAppointments(
                            staff.getStaffId(),
                            today,
                            today.plusYears(2),
                            List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN))
                    .stream()
                    .filter(a -> a.getBranch() != null && Objects.equals(branchId, a.getBranch().getBranchId()))
                    .count();
            if (activeAppts > 0) {
                throw new IllegalArgumentException(
                        "Không thể kết thúc phân công tại " + label + " vì bác sĩ đang có "
                                + activeAppts
                                + " lịch hẹn khám chưa hoàn tất tại cơ sở này. Vui lòng điều chuyển bác sĩ trước.");
            }
        }

        if (visitRepository != null) {
            int activeVisits = visitRepository.findActiveExamsForDoctorAtBranch(
                    branchId,
                    staff.getStaffId(),
                    List.of(
                            VisitStatus.WAITING,
                            VisitStatus.IN_EXAM,
                            VisitStatus.WAITING_PARACLINICAL,
                            VisitStatus.WAITING_RESULT,
                            VisitStatus.IN_TREATMENT
                    )).size();
            if (activeVisits > 0) {
                throw new IllegalArgumentException(
                        "Không thể kết thúc phân công tại " + label + " vì bác sĩ đang phụ trách "
                                + activeVisits
                                + " lượt khám đang mở tại cơ sở này. Vui lòng hoàn tất hoặc bàn giao trước.");
            }
        }
    }

    @Transactional
    public StaffBranchAssignmentView updateAssignment(Long staffId, Long assignmentId, StaffAssignmentDTO dto) {
        StaffProfile staff = getStaffById(staffId);
        StaffEmploymentProfileVO.BranchAssignmentVO vo = findAssignmentVo(staff, assignmentId);

        LocalDate start = dto.getStartDate() != null ? dto.getStartDate() : vo.getStartDate();
        LocalDate end = dto.getEndDate();
        if (start != null && end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.");
        }

        vo.setStartDate(start);
        vo.setEndDate(end);

        LocalDate today = LocalDate.now();
        boolean wasPrimary = Boolean.TRUE.equals(vo.getIsPrimary());
        if (end != null && end.isBefore(today)) {
            if (isSubAdminStaff(staff)) {
                long remainingActive = staff.getBranchAssignmentsList().stream()
                        .filter(a -> a != null && !Objects.equals(a.getAssignmentId(), assignmentId)
                                && a.getStatus() == AssignmentStatus.ACTIVE)
                        .count();
                if (remainingActive == 0) {
                    throw new IllegalArgumentException(
                            "Admin phụ (Quản trị cơ sở) bắt buộc phải có ít nhất 1 chi nhánh công tác đang hiệu lực.");
                }
            }
            vo.setStatus(AssignmentStatus.ENDED);
            vo.setIsPrimary(false);
            if (wasPrimary) {
                reassignNextPrimaryOrClearBranch(staff);
            }
        } else {
            vo.setStatus(AssignmentStatus.ACTIVE);
            if (Boolean.TRUE.equals(dto.getIsPrimary())) {
                vo.setIsPrimary(true);
                for (StaffEmploymentProfileVO.BranchAssignmentVO a : staff.getBranchAssignmentsList()) {
                    if (a != null && !Objects.equals(a.getAssignmentId(), assignmentId)
                            && a.getStatus() == AssignmentStatus.ACTIVE && Boolean.TRUE.equals(a.getIsPrimary())) {
                        a.setIsPrimary(false);
                    }
                }
                if (vo.getBranchId() != null) {
                    branchRepository.findById(vo.getBranchId()).ifPresent(b -> {
                        staff.setPrimaryBranch(b);
                        if (staff.getUser() != null) {
                            syncUserWithStaff(staff.getUser(), b, null);
                        }
                    });
                }
            }
        }

        staffRepository.save(staff);
        syncUserManagedBranchesFromStaff(staff);
        return toTransientAssignment(staff, vo, null);
    }

    @Transactional
    public void setPrimaryAssignment(Long staffId, Long assignmentId) {
        StaffProfile staff = getStaffById(staffId);
        StaffEmploymentProfileVO.BranchAssignmentVO target = findAssignmentVo(staff, assignmentId);
        if (target.getStatus() != AssignmentStatus.ACTIVE) {
            throw new IllegalArgumentException("Chỉ có thể đặt chi nhánh chính cho phân công đang hiệu lực.");
        }

        for (StaffEmploymentProfileVO.BranchAssignmentVO a : staff.getBranchAssignmentsList()) {
            if (a != null && a.getStatus() == AssignmentStatus.ACTIVE) {
                a.setIsPrimary(Objects.equals(a.getAssignmentId(), assignmentId));
            }
        }
        if (target.getBranchId() != null) {
            branchRepository.findById(target.getBranchId()).ifPresent(b -> {
                staff.setPrimaryBranch(b);
                if (staff.getUser() != null) {
                    syncUserWithStaff(staff.getUser(), b, null);
                }
            });
        }
        staffRepository.save(staff);
        syncUserManagedBranchesFromStaff(staff);
    }

    // ===================== HÀM HỖ TRỢ =====================

    private StaffEmploymentProfileVO.BranchAssignmentVO findAssignmentVo(StaffProfile staff, Long assignmentId) {
        return staff.getBranchAssignmentsList().stream()
                .filter(a -> a != null && Objects.equals(a.getAssignmentId(), assignmentId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phân công."));
    }

    private long nextAssignmentId(List<StaffEmploymentProfileVO.BranchAssignmentVO> list) {
        return list.stream()
                .map(StaffEmploymentProfileVO.BranchAssignmentVO::getAssignmentId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;
    }

    private RbacCatalog.RoleDef findRoleDef(Long roleId) {
        RbacCatalog.RoleDef def = RbacCatalog.findRoleById(roleId);
        if (def == null) {
            throw new IllegalArgumentException("Vai trò không tồn tại.");
        }
        return def;
    }

    private User resolveLinkedUser(Long userId, StaffProfile current, RoleView expectedRole) {
        if (userId == null) {
            return null;
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản liên kết không tồn tại."));

        staffRepository.findByUserUserId(userId).ifPresent(other -> {
            if (current == null || !other.getStaffId().equals(current.getStaffId())) {
                throw new IllegalArgumentException(
                        "Tài khoản '" + user.getUsername() + "' đã được gắn với hồ sơ nhân viên " + other.getStaffCode()
                                + ".");
            }
        });

        if (RbacCatalog.isRootAdmin(user)) {
            throw new IllegalArgumentException("Tài khoản Admin tổng ('" + user.getUsername()
                    + "') không thuộc đối tượng liên kết trên giao diện hồ sơ nhân sự.");
        }

        boolean isCurrentLinked = current != null && current.getUser() != null
                && userId.equals(current.getUser().getUserId());

        if (!isCurrentLinked && user.getPatientProfiles() != null && !user.getPatientProfiles().isEmpty()) {
            throw new IllegalArgumentException(
                    "Tài khoản '" + user.getUsername() + "' đã có hồ sơ bệnh nhân nên không thể gắn cho nhân sự.");
        }

        if (!isCurrentLinked && expectedRole != null && !RbacCatalog.hasRole(user, expectedRole.getRoleName())) {
            throw new IllegalArgumentException(
                    "Vai trò của tài khoản '" + user.getUsername()
                            + "' không khớp với vai trò chuyên môn của hồ sơ nhân sự.");
        }

        return user;
    }

    private void syncContactBetweenStaffAndUser(StaffProfile staff, User user) {
        if (user == null) return;

        if (staff.getEmail() == null) {
            staff.setEmail(user.getEmail());
        } else {
            String normalizedEmail = staff.getEmail().trim().toLowerCase(Locale.ROOT);
            staff.setEmail(normalizedEmail);
            userRepository.findByEmail(normalizedEmail)
                    .filter(existing -> !existing.getUserId().equals(user.getUserId()))
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException(
                                "Email '" + normalizedEmail + "' đã được sử dụng bởi tài khoản khác.");
                    });
            user.setEmail(normalizedEmail);
        }

        if (staff.getPhoneNumber() == null) {
            staff.setPhoneNumber(user.getPhoneNumber());
        } else {
            String normalizedPhone = staff.getPhoneNumber().trim();
            staff.setPhoneNumber(normalizedPhone);
            userRepository.findByPhoneNumber(normalizedPhone)
                    .filter(existing -> !existing.getUserId().equals(user.getUserId()))
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException(
                                "Số điện thoại '" + normalizedPhone + "' đã được sử dụng bởi tài khoản khác.");
                    });
            user.setPhoneNumber(normalizedPhone);
        }
    }

    private void syncUserStatusWithStaff(User user, StaffStatus status) {
        if (user == null || status == null) return;
        if (status == StaffStatus.INACTIVE) {
            user.setStatus("LOCKED");
        } else if (status == StaffStatus.ACTIVE) {
            user.setStatus("ACTIVE");
        }
    }

    private void reassignNextPrimaryOrClearBranch(StaffProfile staff) {
        StaffEmploymentProfileVO.BranchAssignmentVO next = staff.getBranchAssignmentsList().stream()
                .filter(a -> a != null && a.getStatus() == AssignmentStatus.ACTIVE)
                .min(Comparator.comparing(a -> a.getStartDate() != null ? a.getStartDate() : LocalDate.MAX))
                .orElse(null);

        if (next != null) {
            next.setIsPrimary(true);
            if (next.getBranchId() != null) {
                branchRepository.findById(next.getBranchId()).ifPresent(b -> {
                    staff.setPrimaryBranch(b);
                    if (staff.getUser() != null) {
                        syncUserWithStaff(staff.getUser(), b, null);
                    }
                });
            }
        } else if (staff.getUser() != null) {
            User user = staff.getUser();
            user.setBranch(null);
            userRepository.save(user);
        }
    }

    private void syncUserWithStaff(User user, Branch primaryBranch, RbacCatalog.RoleDef roleDef) {
        if (primaryBranch != null) {
            user.setBranch(primaryBranch);
        }
        if (roleDef != null) {
            RbacCatalog.applyRoleDefToUser(user, roleDef);
        } else if (user.getUserType() == UserType.PATIENT) {
            user.setUserType(UserType.STAFF);
        }
        userRepository.save(user);
    }

    private void syncUserManagedBranchesFromStaff(StaffProfile staff) {
        if (staff == null || staff.getUser() == null) {
            return;
        }
        User user = staff.getUser();
        if (RbacCatalog.isRootAdmin(user)) {
            return;
        }
        LinkedHashSet<Long> activeBranchIds = new LinkedHashSet<>();
        if (staff.hasExplicitBranchAssignments()) {
            for (StaffEmploymentProfileVO.BranchAssignmentVO a : staff.getBranchAssignmentsList()) {
                if (a != null && (a.getStatus() == null || a.getStatus() == AssignmentStatus.ACTIVE)
                        && a.getBranchId() != null) {
                    activeBranchIds.add(a.getBranchId());
                }
            }
        } else if (staff.getPrimaryBranch() != null && staff.getPrimaryBranch().getBranchId() != null) {
            activeBranchIds.add(staff.getPrimaryBranch().getBranchId());
        }
        user.getOrCreateAccessControl().setManagedBranchIds(
                activeBranchIds.size() > 1 ? new ArrayList<>(activeBranchIds) : null);
        userRepository.save(user);
    }

    private String generateStaffCode(RoleView role) {
        String prefix = role != null && ROLE_DOCTOR.equalsIgnoreCase(role.getRoleName()) ? "BS" : "NV";
        long n = staffRepository.count() + 1;
        String code;
        do {
            code = prefix + String.format("%04d", n++);
        } while (staffRepository.existsByStaffCode(code));
        return code;
    }

    private void validateProfile(StaffFormDTO dto, StaffProfile current) {
        if (trimToNull(dto.getFullName()) == null) {
            throw new IllegalArgumentException("Họ tên không được để trống.");
        }

        String phone = trimToNull(dto.getPhoneNumber());
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            throw new IllegalArgumentException("Số điện thoại không hợp lệ (10-11 số, ví dụ 0901234567).");
        }

        String email = trimToNull(dto.getEmail());
        if (email != null && !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Email không hợp lệ.");
        }

        String idCard = trimToNull(dto.getIdCardNumber());
        if (idCard != null) {
            if (!ID_CARD_PATTERN.matcher(idCard).matches()) {
                throw new IllegalArgumentException("CCCD/CMND phải gồm 9 hoặc 12 chữ số.");
            }
            staffRepository.findByIdCardNumber(idCard).ifPresent(other -> {
                if (current == null || !other.getStaffId().equals(current.getStaffId())) {
                    throw new IllegalArgumentException(
                            "CCCD '" + idCard + "' đã thuộc hồ sơ " + other.getStaffCode() + ".");
                }
            });
        }

        String license = trimToNull(dto.getPracticeLicenseNo());
        if (license != null) {
            staffRepository.findByPracticeLicenseNo(license).ifPresent(other -> {
                if (current == null || !other.getStaffId().equals(current.getStaffId())) {
                    throw new IllegalArgumentException(
                            "Số CCHN '" + license + "' đã thuộc hồ sơ " + other.getStaffCode() + ".");
                }
            });
        }

        if (dto.getDob() != null) {
            if (!dto.getDob().isBefore(LocalDate.now())) {
                throw new IllegalArgumentException("Ngày sinh phải nằm trong quá khứ.");
            }
            long age = java.time.temporal.ChronoUnit.YEARS.between(dto.getDob(), LocalDate.now());
            if (age < 18) {
                throw new IllegalArgumentException(
                        "Nhân sự phải đủ từ 18 tuổi trở lên (ngày sinh hiện tại: " + age + " tuổi).");
            }
            if (age > 100) {
                throw new IllegalArgumentException("Ngày sinh không hợp lệ (tuổi không được vượt quá 100 tuổi).");
            }
        }

        checkNotNegative(dto.getBaseSalary(), "Lương cơ bản");
        checkNotNegative(dto.getAllowanceAmount(), "Phụ cấp");
    }

    private void checkNotNegative(BigDecimal value, String label) {
        if (value != null && value.signum() < 0) {
            throw new IllegalArgumentException(label + " không được âm.");
        }
    }

    private void applyProfile(StaffProfile staff, StaffFormDTO dto, boolean isDoctor) {
        staff.setFullName(dto.getFullName().trim());
        staff.setGender(dto.getGender());
        staff.setDob(dto.getDob());
        staff.setPhoneNumber(trimToNull(dto.getPhoneNumber()));
        staff.setEmail(trimToNull(dto.getEmail()));
        staff.setIdCardNumber(trimToNull(dto.getIdCardNumber()));
        staff.setDepartment(trimToNull(dto.getDepartment()));
        staff.setPositionTitle(trimToNull(dto.getPositionTitle()));
        staff.setSpecialty(isDoctor ? trimToNull(dto.getSpecialty()) : null);
        staff.setPracticeLicenseNo(isDoctor ? trimToNull(dto.getPracticeLicenseNo()) : null);
        staff.setMohDoctorCode(isDoctor ? trimToNull(dto.getMohDoctorCode()) : null);
        staff.setBaseSalary(dto.getBaseSalary() != null ? dto.getBaseSalary() : BigDecimal.ZERO);
        staff.setAllowanceAmount(dto.getAllowanceAmount() != null ? dto.getAllowanceAmount() : BigDecimal.ZERO);
        staff.setBankAccountNumber(trimToNull(dto.getBankAccountNumber()));
        staff.setBankName(trimToNull(dto.getBankName()));
        staff.setHireDate(dto.getHireDate());
        staff.setStatus(dto.getStatus() != null ? dto.getStatus() : StaffStatus.ACTIVE);
    }

    private Long requireId(Long id, String label) {
        if (id == null) {
            throw new IllegalArgumentException(label + " không được để trống.");
        }
        return id;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
