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

import java.util.HashSet;
import java.util.Set;

@Component
public class EmrAccess {
    private final UserRepository users;
    private final StaffProfileRepository staffProfiles;
    private BranchRepository branchRepository;

    @Autowired(required = false)
    public void setBranchRepository(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    public EmrAccess(UserRepository users, StaffProfileRepository staffProfiles) {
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
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản đã bị khóa.");
        }
        boolean admin = RbacCatalog.isAdmin(user);
        boolean systemAdmin = RbacCatalog.isSystemAdmin(user);
        boolean unrestrictedAdmin = RbacCatalog.isUnrestrictedAdmin(user);
        boolean doctor = RbacCatalog.hasRole(user, "BAC_SI", "DOCTOR")
                || RbacCatalog.hasPermission(user, "MEDICAL_RECORD_VIEW");
        if (!unrestrictedAdmin && !doctor) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản không có quyền truy cập module bệnh án điện tử.");
        }
        Set<Long> branchIds = new HashSet<>();
        if (!systemAdmin) {
            StaffProfile profile = staffProfiles != null
                    ? staffProfiles.findByUser_UserId(user.getUserId()).orElse(null)
                    : null;
            if (profile != null && profile.hasExplicitBranchAssignments()) {
                branchIds.addAll(profile.getActiveBranchIds());
            } else {
                if (profile != null) {
                    branchIds.addAll(profile.getActiveBranchIds());
                }
                if (user.getBranch() != null && user.getBranch().getBranchId() != null) {
                    branchIds.add(user.getBranch().getBranchId());
                }
                branchIds.addAll(RbacCatalog.getManagedBranchIds(user));
            }
        }
        if (!systemAdmin && branchIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa được phân chi nhánh hợp lệ.");
        }
        return new Scope(user, admin, doctor, Set.copyOf(branchIds), systemAdmin);
    }

    public void requireBranch(Scope scope, Long branchId) {
        if (scope == null || !scope.permits(branchId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ trong phạm vi được phân công.");
        }
    }

    public record Scope(User user, boolean admin, boolean doctor, Set<Long> branchIds, boolean systemAdmin) {
        public Scope(User user, boolean admin, boolean doctor, Set<Long> branchIds) {
            this(user, admin, doctor, branchIds, admin && (branchIds == null || branchIds.isEmpty()));
        }

        public boolean permits(Long branchId) {
            return systemAdmin || (branchId != null && branchIds != null && branchIds.contains(branchId));
        }
    }
}
