package com.cvdcms.service.impl;

import com.cvdcms.DTO.AccountCreateDTO;
import com.cvdcms.DTO.AccountUpdateDTO;
import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.LeaveRequest;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.LeaveStatus;
import com.cvdcms.entity.enums.PrimaryRole;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.entity.enums.UserType;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.entity.vo.UserAccessControlVO;
import com.cvdcms.repository.AppointmentRepository;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.LeaveRequestRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.repository.VisitRepository;
import com.cvdcms.security.RbacCatalog;
import com.cvdcms.service.AccountService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class AccountServiceImpl implements AccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;

    @Autowired(required = false)
    private StaffShiftRepository staffShiftRepository;

    @Autowired(required = false)
    private AppointmentRepository appointmentRepository;

    @Autowired(required = false)
    private VisitRepository visitRepository;

    @Autowired(required = false)
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    public AccountServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.branchRepository = branchRepository;
        this.staffProfileRepository = staffProfileRepository;
    }

    // =========================================================
    // 1. TÌM KIẾM + LỌC + PHÂN TRANG
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public Page<User> searchAccounts(
            String keyword,
            Integer roleId,
            Boolean active,
            Long branchId,
            UserType userType,
            Pageable pageable) {

        if (keyword == null) {
            keyword = "";
        }
        keyword = keyword.trim();

        return userRepository.searchUsers(
                keyword,
                roleId,
                active,
                branchId,
                userType,
                pageable);
    }

    // =========================================================
    // 2. XEM CHI TIẾT ACCOUNT
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public User getAccountById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException(
                        "Không tìm thấy tài khoản có ID: " + userId));
    }

    // =========================================================
    // 3. TẠO ACCOUNT
    // =========================================================

    @Override
    public User createAccount(AccountCreateDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu tài khoản không hợp lệ.");
        }

        if (dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new IllegalArgumentException("Username không được để trống.");
        }
        String username = dto.getUsername().trim();
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username đã tồn tại.");
        }

        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new IllegalArgumentException("Mật khẩu không được để trống.");
        }
        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        }

        if (dto.getEmail() == null || dto.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email không được để trống.");
        }
        String email = dto.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email đã được sử dụng.");
        }

        if (dto.getPhoneNumber() == null || dto.getPhoneNumber().isBlank()) {
            throw new IllegalArgumentException("Số điện thoại không được để trống.");
        }
        String phoneNumber = dto.getPhoneNumber().trim();
        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalArgumentException("Số điện thoại đã được sử dụng.");
        }

        if (dto.getRoleId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn vai trò.");
        }

        RbacCatalog.RoleDef roleDef = RbacCatalog.findRoleById(dto.getRoleId().longValue());
        if (roleDef == null) {
            throw new IllegalArgumentException("Vai trò không tồn tại.");
        }
        if (!roleDef.isActive()) {
            throw new IllegalArgumentException("Vai trò này đang bị vô hiệu hóa.");
        }

        // Admin tổng chỉ được khởi tạo trực tiếp trong DB; mọi tài khoản ADMIN tạo trên UI là Admin phụ (bắt buộc gắn ít nhất 1 chi nhánh)
        if (isAdminRole(roleDef) && dto.getBranchId() == null) {
            throw new IllegalArgumentException(
                    "Tài khoản Admin phụ (Quản trị cơ sở) bắt buộc phải chọn chi nhánh chính. Admin tổng chỉ được khởi tạo sẵn trong cơ sở dữ liệu.");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setEmail(email);
        user.setPhoneNumber(phoneNumber);
        user.setStatus("ACTIVE");
        RbacCatalog.applyRoleDefToUser(user, roleDef);
        // Áp dụng cơ sở chính và danh sách cơ sở phụ (cho phép chọn nhiều chi nhánh cho cả Admin phụ lẫn nhân sự nội bộ, trừ Bệnh nhân)
        applyBranchScopeToUser(user, !isPatientRole(roleDef), dto.getBranchId(), dto.getManagedBranchIds());

        applyUserPermissionCustomization(
                user,
                roleDef,
                dto.getPermissionIds(),
                Boolean.TRUE.equals(dto.getCustomPermissionsSubmitted()));

        return userRepository.save(user);
    }

    // =========================================================
    // 4. UPDATE ACCOUNT
    // =========================================================

    @Override
    public User updateAccount(Long userId, AccountUpdateDTO dto) {
        User user = getAccountById(userId);

        if (dto.getEmail() != null) {
            String email = dto.getEmail().trim().toLowerCase();
            if (email.isBlank()) {
                throw new IllegalArgumentException("Email không được để trống.");
            }
            userRepository.findByEmail(email)
                    .filter(existing -> !existing.getUserId().equals(userId))
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException("Email đã được tài khoản khác sử dụng.");
                    });
            user.setEmail(email);
        }

        if (dto.getPhoneNumber() != null) {
            String phone = dto.getPhoneNumber().trim();
            if (phone.isBlank()) {
                throw new IllegalArgumentException("Số điện thoại không được để trống.");
            }
            userRepository.findByPhoneNumber(phone)
                    .filter(existing -> !existing.getUserId().equals(userId))
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException("Số điện thoại đã được tài khoản khác sử dụng.");
                    });
            user.setPhoneNumber(phone);
        }

        if (RbacCatalog.isRootAdmin(user)) {
            user.setBranch(null);
            if (user.getAccessControl() != null) {
                user.getAccessControl().setManagedBranchIds(null);
            }
        } else {
            StaffProfile linkedStaff = staffProfileRepository.findByUser_UserId(userId).orElse(null);
            if (linkedStaff != null) {
                // Chi nhánh của nhân sự (bao gồm cả Admin phụ đã có hồ sơ nhân sự) được quản lý tập trung tại Quản lý nhân sự -> Phân công chi nhánh.
                Branch staffPrimary = linkedStaff.getPrimaryBranch() != null
                        ? linkedStaff.getPrimaryBranch()
                        : user.getBranch();
                Set<Long> staffActiveBranchIds = linkedStaff.getActiveBranchIds();
                if (staffPrimary != null) {
                    applyBranchScopeToUser(user, true, staffPrimary.getBranchId(), new ArrayList<>(staffActiveBranchIds));
                }
            } else {
                if (RbacCatalog.isAdmin(user) && dto.getBranchId() == null) {
                    throw new IllegalArgumentException(
                            "Tài khoản Admin phụ (Quản trị cơ sở) bắt buộc phải gắn với ít nhất 1 chi nhánh chính.");
                }
                boolean allowMultiBranch = !isPatientAccount(user);
                applyBranchScopeToUser(user, allowMultiBranch, dto.getBranchId(), dto.getManagedBranchIds());
            }
        }

        final String syncEmail = user.getEmail();
        final String syncPhone = user.getPhoneNumber();
        staffProfileRepository.findByUser_UserId(userId).ifPresent(staff -> {
            staff.setEmail(syncEmail);
            staff.setPhoneNumber(syncPhone);
            staffProfileRepository.save(staff);
        });

        User savedUser = userRepository.save(user);

        if (dto.getRoleId() != null) {
            RbacCatalog.RoleDef currentRole = resolveCurrentRoleDef(savedUser);
            Long dtoRoleIdLong = dto.getRoleId().longValue();
            boolean roleChanged = currentRole == null || !dtoRoleIdLong.equals(currentRole.getId());
            boolean permissionsSubmitted = Boolean.TRUE.equals(dto.getCustomPermissionsSubmitted());

            if (RbacCatalog.isRootAdmin(savedUser)) {
                // Admin tổng gốc ('admin') giữ cố định vai trò và toàn quyền hệ thống
            } else if (RbacCatalog.isAdmin(savedUser) && !roleChanged) {
                if (permissionsSubmitted && currentRole != null) {
                    applyUserPermissionCustomization(savedUser, currentRole, dto.getPermissionIds(), true);
                    savedUser = userRepository.save(savedUser);
                }
            } else if (roleChanged || permissionsSubmitted) {
                changeRole(userId, dto.getRoleId(), dto.getPermissionIds(), permissionsSubmitted);
                savedUser = getAccountById(userId);
            }
        }

        return savedUser;
    }

    // =========================================================
    // 5. ĐỔI ROLE
    // =========================================================

    @Override
    @Transactional
    public void changeRole(Long userId, Integer roleId) {
        changeRole(userId, roleId, null, false);
    }

    @Override
    @Transactional
    public void changeRole(
            Long userId,
            Integer roleId,
            List<Long> permissionIds,
            boolean customPermissionsSubmitted) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Tài khoản không tồn tại."));

        if (roleId == null) {
            throw new IllegalArgumentException("Vui lòng chọn vai trò.");
        }

        RbacCatalog.RoleDef selectedRole = RbacCatalog.findRoleById(roleId.longValue());
        if (selectedRole == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role không tồn tại.");
        }

        if (!selectedRole.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role này hiện không hoạt động.");
        }

        if (RbacCatalog.isRootAdmin(user)) {
            throw new IllegalArgumentException(
                    "Tài khoản Admin tổng ('admin') được cố định, không thể thay đổi vai trò.");
        }

        if (isPatientAccount(user)) {
            throw new IllegalArgumentException(
                    "Tài khoản bệnh nhân được cố định, không thể chuyển đổi sang vai trò nhân sự.");
        }

        if (isPatientRole(selectedRole)) {
            throw new IllegalArgumentException(
                    "Không thể chuyển đổi tài khoản nhân sự sang vai trò Bệnh nhân.");
        }

        StaffProfile staff = staffProfileRepository.findByUser_UserId(userId).orElse(null);

        if (isAdminRole(selectedRole)) {
            boolean hasBranch = user.getBranch() != null
                    || !RbacCatalog.getManagedBranchIds(user).isEmpty()
                    || (staff != null && (staff.getPrimaryBranch() != null || !staff.getActiveBranchIds().isEmpty()));
            if (!hasBranch) {
                throw new IllegalArgumentException(
                        "Tài khoản Admin phụ (Quản trị cơ sở) bắt buộc phải có ít nhất 1 chi nhánh chính. Vui lòng gán chi nhánh trước khi chuyển sang vai trò Quản trị hệ thống.");
            }
        }

        boolean wasDoctor = RbacCatalog.hasRole(user, "DOCTOR", "BAC_SI");
        boolean targetIsDoctor = isDoctorRole(selectedRole);
        if (wasDoctor && !targetIsDoctor && staff != null) {
            validateNoUpcomingDoctorCommitments(staff);
        }

        boolean wasAdmin = RbacCatalog.isAdmin(user);
        boolean targetIsAdmin = isAdminRole(selectedRole);

        RbacCatalog.applyRoleDefToUser(user, selectedRole);
        applyUserPermissionCustomization(user, selectedRole, permissionIds, customPermissionsSubmitted);
        userRepository.save(user);

        if (wasAdmin && !targetIsAdmin) {
            clearBranchManagerAssignmentsForUser(user.getUserId());
        }

        if (staff != null) {
            syncStaffRoleAssignmentHistoryInVo(staff, user, selectedRole);
            staffProfileRepository.save(staff);
            if (!wasAdmin && targetIsAdmin) {
                cancelUpcomingUnattendedShiftsForAdminPromotion(staff);
                cancelPendingLeaveRequestsForAdminPromotion(staff);
            }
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

    private boolean isDoctorRole(RbacCatalog.RoleDef role) {
        return role != null && ("DOCTOR".equalsIgnoreCase(role.getCode())
                || "BAC_SI".equalsIgnoreCase(role.getCode())
                || role.getPrimaryRole() == PrimaryRole.DOCTOR);
    }

    private void validateNoUpcomingDoctorCommitments(StaffProfile staff) {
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
                        "Không thể đổi vai trò của bác sĩ " + staff.getFullName() + " vì đang có "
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
                        "Không thể đổi vai trò của bác sĩ " + staff.getFullName() + " vì đang có "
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
                        "Không thể đổi vai trò của bác sĩ " + staff.getFullName() + " vì đang phụ trách "
                                + activeVisits
                                + " lượt khám đang chờ/đang điều trị chưa hoàn tất. Vui lòng hoàn tất hoặc bàn giao sang bác sĩ khác trước.");
            }
        }
    }

    // =========================================================
    // 6. KHÓA / MỞ KHÓA ACCOUNT
    // =========================================================

    @Override
    public void toggleStatus(Long userId) {
        User user = getAccountById(userId);

        if (RbacCatalog.isRootAdmin(user)) {
            throw new IllegalArgumentException("Không thể khóa tài khoản Quản trị viên gốc của hệ thống.");
        }

        boolean nowActive = !Boolean.TRUE.equals(user.getIsActive());

        if (nowActive) {
            staffProfileRepository.findByUser_UserId(userId).ifPresent(staff -> {
                if (staff.getStatus() == StaffStatus.INACTIVE) {
                    throw new IllegalArgumentException(
                            "Nhân sự " + staff.getStaffCode() + " đang ở trạng thái Đã nghỉ việc. "
                                    + "Vui lòng chuyển trạng thái làm việc sang Đang làm việc tại Quản lý nhân sự trước khi mở khóa tài khoản.");
                }
            });
        }

        user.setStatus(nowActive ? "ACTIVE" : "LOCKED");
        userRepository.save(user);
    }

    // =========================================================
    // HÀM HỖ TRỢ
    // =========================================================

    private void applyBranchScopeToUser(User user, boolean allowMultiBranch, Long primaryBranchId, List<Long> extraManagedBranchIds) {
        Branch primaryBranch = resolveBranch(primaryBranchId);
        if (!allowMultiBranch) {
            user.setBranch(primaryBranch);
            if (user.getAccessControl() != null) {
                user.getAccessControl().setManagedBranchIds(null);
            }
            return;
        }

        // Nếu chi nhánh chính là Toàn hệ thống (null) thì xóa danh sách cơ sở phụ.
        if (primaryBranch == null) {
            user.setBranch(null);
            if (user.getAccessControl() != null) {
                user.getAccessControl().setManagedBranchIds(null);
            }
            return;
        }

        user.setBranch(primaryBranch);
        LinkedHashSet<Long> mergedIds = new LinkedHashSet<>();
        mergedIds.add(primaryBranch.getBranchId());
        if (extraManagedBranchIds != null) {
            for (Long bId : extraManagedBranchIds) {
                if (bId != null && bId > 0 && branchRepository.existsById(bId)) {
                    mergedIds.add(bId);
                }
            }
        }
        UserAccessControlVO ac = user.getOrCreateAccessControl();
        ac.setManagedBranchIds(mergedIds.size() > 1 ? new ArrayList<>(mergedIds) : null);
    }

    private boolean isAdminRole(RbacCatalog.RoleDef role) {
        return role != null && ("ADMIN".equalsIgnoreCase(role.getCode()) || role.getPrimaryRole() == PrimaryRole.ADMIN);
    }

    private boolean isPatientRole(RbacCatalog.RoleDef role) {
        return role != null && ("BENH_NHAN".equalsIgnoreCase(role.getCode())
                || "PATIENT".equalsIgnoreCase(role.getCode())
                || role.getPrimaryRole() == PrimaryRole.PATIENT);
    }

    private RbacCatalog.RoleDef resolveCurrentRoleDef(User user) {
        List<String> codes = RbacCatalog.getEffectiveRoleCodes(user);
        if (codes.isEmpty()) return null;
        return RbacCatalog.findRoleByCode(codes.get(0));
    }

    private boolean isPatientAccount(User user) {
        if (user == null) return false;
        if (staffProfileRepository.existsByUserUserId(user.getUserId())) {
            return false;
        }
        boolean hasPatientProfiles = user.getPatientProfiles() != null && !user.getPatientProfiles().isEmpty();
        return hasPatientProfiles || RbacCatalog.isPatient(user);
    }

    private void applyUserPermissionCustomization(
            User user,
            RbacCatalog.RoleDef roleDef,
            List<Long> permissionIds,
            boolean customPermissionsSubmitted) {
        UserAccessControlVO ac = user.getOrCreateAccessControl();
        Set<String> rolePermCodes = roleDef.getPermissionCodes() == null
                ? Set.of()
                : new LinkedHashSet<>(roleDef.getPermissionCodes());

        if (!customPermissionsSubmitted
                || isPatientRole(roleDef)
                || rolePermCodes.isEmpty()) {
            ac.setCustomPermissionsEnabled(false);
            ac.setGrantedPermissions(new ArrayList<>());
            ac.setRevokedPermissions(new ArrayList<>());
            return;
        }

        Set<Long> requestedIds = permissionIds == null
                ? Set.of()
                : permissionIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());

        Set<String> selectedCodes = new LinkedHashSet<>();
        for (Long pid : requestedIds) {
            RbacCatalog.PermissionDef pDef = RbacCatalog.findPermissionById(pid);
            if (pDef != null && rolePermCodes.contains(pDef.code())) {
                selectedCodes.add(pDef.code());
            }
        }

        Map<String, String> impliedMap = Map.of(
                "APPOINTMENT_MANAGE", "APPOINTMENT_VIEW",
                "MEDICAL_RECORD_EDIT", "MEDICAL_RECORD_VIEW",
                "INVOICE_CREATE", "INVOICE_READ",
                "PAYMENT_COLLECT", "INVOICE_READ",
                "INVENTORY_UPDATE", "INVENTORY_VIEW"
        );
        for (Map.Entry<String, String> entry : impliedMap.entrySet()) {
            if (selectedCodes.contains(entry.getKey())
                    && !selectedCodes.contains(entry.getValue())
                    && rolePermCodes.contains(entry.getValue())) {
                selectedCodes.add(entry.getValue());
            }
        }

        if (selectedCodes.isEmpty()) {
            throw new IllegalArgumentException(
                    "Vui lòng tích chọn ít nhất 1 quyền hạn nghiệp vụ trong tập quyền của vai trò.");
        }

        if (selectedCodes.size() == rolePermCodes.size()) {
            ac.setCustomPermissionsEnabled(false);
            ac.setGrantedPermissions(new ArrayList<>());
            ac.setRevokedPermissions(new ArrayList<>());
        } else {
            ac.setCustomPermissionsEnabled(true);
            ac.setGrantedPermissions(new ArrayList<>(selectedCodes));
            List<String> revoked = rolePermCodes.stream()
                    .filter(c -> !selectedCodes.contains(c))
                    .toList();
            ac.setRevokedPermissions(new ArrayList<>(revoked));
        }
    }

    private void syncPrimaryBranchAssignmentInVo(StaffProfile staff, User user, Branch newBranch) {
        List<StaffEmploymentProfileVO.BranchAssignmentVO> assignments =
                staff.getOrCreateEmploymentProfile().getOrCreateBranchAssignments();

        StaffEmploymentProfileVO.BranchAssignmentVO existingActiveAtTarget = assignments.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE
                        && Objects.equals(a.getBranchId(), newBranch.getBranchId()))
                .findFirst()
                .orElse(null);

        StaffEmploymentProfileVO.BranchAssignmentVO primary = assignments.stream()
                .filter(a -> Boolean.TRUE.equals(a.getIsPrimary()) && a.getStatus() == AssignmentStatus.ACTIVE)
                .findFirst()
                .orElse(null);

        if (existingActiveAtTarget != null) {
            if (!Boolean.TRUE.equals(existingActiveAtTarget.getIsPrimary())) {
                if (primary != null) {
                    primary.setIsPrimary(false);
                }
                existingActiveAtTarget.setIsPrimary(true);
            }
        } else if (primary != null) {
            primary.setBranchId(newBranch.getBranchId());
            primary.setBranchCode(newBranch.getBranchCode());
            primary.setBranchName(newBranch.getBranchName());
        } else {
            RbacCatalog.RoleDef roleDef = resolveCurrentRoleDef(user);
            assignments.add(StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                    .assignmentId(nextAssignmentId(assignments))
                    .branchId(newBranch.getBranchId())
                    .branchCode(newBranch.getBranchCode())
                    .branchName(newBranch.getBranchName())
                    .roleId(roleDef != null ? roleDef.getId() : null)
                    .roleCode(roleDef != null ? roleDef.getCode() : null)
                    .roleDisplayName(roleDef != null ? roleDef.getDisplayName() : null)
                    .isPrimary(true)
                    .startDate(LocalDate.now())
                    .status(AssignmentStatus.ACTIVE)
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        // Đồng bộ danh sách chi nhánh phụ từ user.accessControl.managedBranchIds sang phân công nhân sự
        Set<Long> targetBranchIds = new LinkedHashSet<>(RbacCatalog.getManagedBranchIds(user));
        targetBranchIds.add(newBranch.getBranchId());
        LocalDate today = LocalDate.now();
        RbacCatalog.RoleDef roleDef = resolveCurrentRoleDef(user);

        for (StaffEmploymentProfileVO.BranchAssignmentVO a : assignments) {
            if (a != null
                    && a.getStatus() == AssignmentStatus.ACTIVE
                    && !Boolean.TRUE.equals(a.getIsPrimary())
                    && !targetBranchIds.contains(a.getBranchId())) {
                a.setStatus(AssignmentStatus.ENDED);
                a.setIsPrimary(false);
                if (a.getStartDate() != null && a.getStartDate().isAfter(today)) {
                    a.setEndDate(a.getStartDate());
                } else if (a.getEndDate() == null || a.getEndDate().isAfter(today)) {
                    a.setEndDate(today);
                }
            }
        }

        for (Long extraBranchId : targetBranchIds) {
            if (extraBranchId == null || Objects.equals(extraBranchId, newBranch.getBranchId())) {
                continue;
            }
            boolean alreadyActive = assignments.stream().anyMatch(a -> a != null
                    && a.getStatus() == AssignmentStatus.ACTIVE
                    && Objects.equals(a.getBranchId(), extraBranchId));
            if (alreadyActive) {
                continue;
            }
            branchRepository.findById(extraBranchId)
                    .filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                    .ifPresent(extraBranch -> {
                        if (roleDef != null) {
                            upsertActiveAssignmentInVo(
                                    assignments,
                                    extraBranch.getBranchId(),
                                    extraBranch.getBranchCode(),
                                    extraBranch.getBranchName(),
                                    roleDef,
                                    false,
                                    today);
                        } else {
                            assignments.add(StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                                    .assignmentId(nextAssignmentId(assignments))
                                    .branchId(extraBranch.getBranchId())
                                    .branchCode(extraBranch.getBranchCode())
                                    .branchName(extraBranch.getBranchName())
                                    .isPrimary(false)
                                    .startDate(today)
                                    .status(AssignmentStatus.ACTIVE)
                                    .createdAt(LocalDateTime.now())
                                    .build());
                        }
                    });
        }
    }

    private void syncStaffRoleAssignmentHistoryInVo(StaffProfile staff, User user, RbacCatalog.RoleDef newRole) {
        List<StaffEmploymentProfileVO.BranchAssignmentVO> assignments =
                staff.getOrCreateEmploymentProfile().getOrCreateBranchAssignments();
        LocalDate today = LocalDate.now();

        List<StaffEmploymentProfileVO.BranchAssignmentVO> activeList = assignments.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE)
                .toList();

        if (!activeList.isEmpty()) {
            for (StaffEmploymentProfileVO.BranchAssignmentVO currentAssign : activeList) {
                if (Objects.equals(currentAssign.getRoleId(), newRole.getId())) {
                    continue;
                }
                boolean wasPrimary = Boolean.TRUE.equals(currentAssign.getIsPrimary());
                Long branchId = currentAssign.getBranchId();
                String branchCode = currentAssign.getBranchCode();
                String branchName = currentAssign.getBranchName();

                currentAssign.setStatus(AssignmentStatus.ENDED);
                currentAssign.setIsPrimary(false);
                if (currentAssign.getStartDate() != null && currentAssign.getStartDate().isAfter(today)) {
                    currentAssign.setEndDate(currentAssign.getStartDate());
                } else if (currentAssign.getEndDate() == null || currentAssign.getEndDate().isAfter(today)) {
                    currentAssign.setEndDate(today);
                }

                upsertActiveAssignmentInVo(assignments, branchId, branchCode, branchName, newRole, wasPrimary, today);
            }
        } else if (user.getBranch() != null && Boolean.TRUE.equals(user.getBranch().getIsActive())) {
            Branch b = user.getBranch();
            upsertActiveAssignmentInVo(assignments, b.getBranchId(), b.getBranchCode(), b.getBranchName(), newRole, true, today);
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
                .filter(a -> Objects.equals(a.getBranchId(), branchId)
                        && Objects.equals(a.getRoleId(), newRole.getId())
                        && Objects.equals(a.getStartDate(), today))
                .findFirst()
                .orElse(null);

        if (sameDay != null) {
            sameDay.setStatus(AssignmentStatus.ACTIVE);
            sameDay.setEndDate(null);
            sameDay.setIsPrimary(isPrimary);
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
                    .endDate(null)
                    .status(AssignmentStatus.ACTIVE)
                    .createdAt(LocalDateTime.now())
                    .build());
        }
    }

    private long nextAssignmentId(List<StaffEmploymentProfileVO.BranchAssignmentVO> assignments) {
        return assignments.stream()
                .map(StaffEmploymentProfileVO.BranchAssignmentVO::getAssignmentId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;
    }

    private Branch resolveBranch(Long branchId) {
        if (branchId == null) {
            return null;
        }
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Chi nhánh không tồn tại."));
        if (!Boolean.TRUE.equals(branch.getIsActive())) {
            throw new IllegalArgumentException("Chi nhánh này đang ngừng hoạt động.");
        }
        return branch;
    }
}
