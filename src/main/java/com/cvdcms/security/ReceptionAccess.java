package com.cvdcms.security;

import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class ReceptionAccess {
    private final UserRepository users;
    private final StaffProfileRepository staffProfiles;

    public ReceptionAccess(UserRepository users, StaffProfileRepository staffProfiles) {
        this.users = users;
        this.staffProfiles = staffProfiles;
    }

    public Scope require(HttpSession session) {
        Object value = session == null ? null : session.getAttribute("loggedInUser");
        if (!(value instanceof User loggedIn) || loggedIn.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        User user = users.findById(loggedIn.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Tài khoản không tồn tại."));
        if (!RbacCatalog.isUserActive(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản không hoạt động.");
        }
        boolean admin = RbacCatalog.isAdmin(user);
        boolean hasPermission = RbacCatalog.hasPermission(user, "APPOINTMENT_MANAGE")
                || RbacCatalog.hasPermission(user, "APPOINTMENT_VIEW")
                || RbacCatalog.hasPermission(user, "RECEPTION_CHECKIN")
                || RbacCatalog.hasPermission(user, "RECEPTION_DISPATCH")
                || RbacCatalog.hasPermission(user, "RECEPTION_MEMBERSHIPS");
        if (!admin && !hasPermission) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản không có quyền tiếp đón & check-in.");
        }
        Set<Long> merged = new LinkedHashSet<>();
        if (!admin && staffProfiles != null) {
            LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
            staffProfiles.findByUser_UserId(user.getUserId())
                    .map(sp -> sp.getActiveBranchIds(today))
                    .ifPresent(merged::addAll);
        }
        if (!admin && user.getBranch() != null && user.getBranch().getBranchId() != null
                && !Boolean.FALSE.equals(user.getBranch().getIsActive())) {
            merged.add(user.getBranch().getBranchId());
        }
        List<Long> branchIds = List.copyOf(merged);
        if (!admin && branchIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản chưa được phân công chi nhánh tiếp đón.");
        }
        boolean canManage = admin || RbacCatalog.hasPermission(user, "APPOINTMENT_MANAGE");
        return new Scope(user, admin, canManage, branchIds);
    }

    public boolean canAssignDoctor(Scope scope) {
        if (scope == null) {
            return false;
        }
        if (scope.admin()) {
            return true;
        }
        User user = scope.user();
        if (user == null || RbacCatalog.hasRole(user, "LE_TAN", "RECEPTIONIST")) {
            return false;
        }
        return RbacCatalog.hasPermission(user, "CLINICAL_DISPATCH");
    }

    public record Scope(User user, boolean admin, boolean canManage, List<Long> branchIds) {
        public Scope(User user, boolean admin, List<Long> branchIds) {
            this(user, admin, admin, branchIds);
        }
        public boolean permits(Long branchId) {
            return admin || (branchId != null && branchIds != null && branchIds.contains(branchId));
        }
    }
}
