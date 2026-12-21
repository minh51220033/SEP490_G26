package com.cvdcms.security;

import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

@Component
public class PatientAccess {
    private final UserRepository users;
    private final StaffProfileRepository staffProfiles;

    @Autowired(required = false)
    public void setBranchRepository(BranchRepository branchRepository) {
        // Không fallback sang toàn bộ chi nhánh active khi nhân viên chưa được phân công.
    }

    public PatientAccess(UserRepository users) {
        this(users, null);
    }

    @Autowired
    public PatientAccess(UserRepository users, StaffProfileRepository staffProfiles) {
        this.users = users;
        this.staffProfiles = staffProfiles;
    }

    public Scope require(HttpSession session) {
        Object value = session == null ? null : session.getAttribute("loggedInUser");
        Long userId = null;
        if (value instanceof User sessionUser) {
            userId = sessionUser.getUserId();
        } else if (value != null && "com.cvdcms.entity.User".equals(value.getClass().getName())) {
            try {
                Object idVal = value.getClass().getMethod("getUserId").invoke(value);
                if (idVal instanceof Long uid) userId = uid;
            } catch (Exception ignored) {}
        }
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        session.setAttribute("loggedInUser", user);
        if (!RbacCatalog.isUserActive(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản không hoạt động.");
        }
        boolean systemAdmin = RbacCatalog.isSystemAdmin(user);
        boolean unrestrictedAdmin = RbacCatalog.isUnrestrictedAdmin(user);
        boolean doctor = RbacCatalog.hasRole(user, "BAC_SI", "DOCTOR");
        boolean hasReceptionPermission = doctor
                || RbacCatalog.hasPermission(user, "APPOINTMENT_MANAGE")
                || RbacCatalog.hasPermission(user, "APPOINTMENT_VIEW")
                || RbacCatalog.hasPermission(user, "RECEPTION_CHECKIN")
                || RbacCatalog.hasPermission(user, "RECEPTION_DISPATCH")
                || RbacCatalog.hasPermission(user, "RECEPTION_MEMBERSHIPS")
                || RbacCatalog.hasPermission(user, "PATIENT_PROFILE_MANAGE")
                || RbacCatalog.hasPermission(user, "CUSTOMER_CARE_MANAGE")
                || RbacCatalog.hasPermission(user, "MEDICAL_RECORD_VIEW");
        if (!unrestrictedAdmin && !hasReceptionPermission) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản của bạn không được cấp quyền truy cập chức năng này.");
        }
        Set<Long> accessibleBranchIds = new HashSet<>();
        if (!systemAdmin) {
            StaffProfile profile = staffProfiles != null
                    ? staffProfiles.findByUser_UserId(user.getUserId()).orElse(null)
                    : null;
            if (profile != null && profile.hasExplicitBranchAssignments()) {
                accessibleBranchIds.addAll(profile.getActiveBranchIds());
            } else {
                if (user.getBranch() != null && user.getBranch().getBranchId() != null
                        && !Boolean.FALSE.equals(user.getBranch().getIsActive())) {
                    accessibleBranchIds.add(user.getBranch().getBranchId());
                }
                accessibleBranchIds.addAll(RbacCatalog.getManagedBranchIds(user));
                if (profile != null) {
                    accessibleBranchIds.addAll(profile.getActiveBranchIds());
                }
            }
        }

        if (!systemAdmin && accessibleBranchIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản của bạn chưa được phân công chi nhánh hoạt động.");
        }

        Long branchId = (!systemAdmin && user.getBranch() != null && !Boolean.FALSE.equals(user.getBranch().getIsActive())
                && accessibleBranchIds.contains(user.getBranch().getBranchId()))
                ? user.getBranch().getBranchId()
                : null;
        if (session != null) {
            Object sBranchId = session.getAttribute("currentBranchId");
            if (sBranchId instanceof Long sId && (systemAdmin || accessibleBranchIds.contains(sId))) {
                branchId = sId;
            }
        }
        if (!systemAdmin && branchId == null && !accessibleBranchIds.isEmpty()) {
            branchId = accessibleBranchIds.iterator().next();
        }
        return new Scope(user, branchId, systemAdmin, Collections.unmodifiableSet(accessibleBranchIds));
    }

    public record Scope(User user, Long branchId, boolean admin, Set<Long> branchIds) {
        public Scope(User user, Long branchId, boolean admin) {
            this(user, branchId, admin, branchId != null ? Set.of(branchId) : Collections.emptySet());
        }

        public boolean permits(Long targetBranchId) {
            if (admin) return true;
            if (targetBranchId == null) return false;
            if (branchId != null && branchId.equals(targetBranchId)) return true;
            return branchIds != null && branchIds.contains(targetBranchId);
        }
    }

    /**
     * Chỉ Admin toàn quyền (không bị thu hồi quyền) hoặc nhân sự được cấp quyền điều phối lâm sàng (CLINICAL_DISPATCH)
     * mới được phép chỉ định/thay đổi bác sĩ thủ công thay cho cơ chế tự động.
     */
    public boolean canAssignDoctor(Scope scope) {
        if (scope == null || scope.user() == null) return false;
        return RbacCatalog.isUnrestrictedAdmin(scope.user())
                || RbacCatalog.hasPermission(scope.user(), "CLINICAL_DISPATCH");
    }
}
