package com.cvdcms.security;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.PrimaryRole;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReceptionAccessTest {
    @Mock UserRepository users;
    @Mock StaffProfileRepository staffProfiles;
    @Mock HttpSession session;

    @Test
    void receptionistCanOnlyUseCurrentlyAssignedBranches() {
        User user = receptionist();
        when(session.getAttribute("loggedInUser")).thenReturn(user);
        when(users.findById(9L)).thenReturn(Optional.of(user));
        when(staffProfiles.findByUser_UserId(9L)).thenReturn(Optional.of(staffProfileWithBranches(1L, 2L)));
        var scope = new ReceptionAccess(users, staffProfiles).require(session);
        assertFalse(scope.admin());
        assertTrue(scope.permits(1L));
        assertTrue(scope.permits(2L));
        assertFalse(scope.permits(3L));
        assertFalse(scope.permits(null));
    }

    @Test
    void receptionistWithoutAssignmentIsDenied() {
        User user = receptionist();
        when(session.getAttribute("loggedInUser")).thenReturn(user);
        when(users.findById(9L)).thenReturn(Optional.of(user));
        when(staffProfiles.findByUser_UserId(9L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> new ReceptionAccess(users, staffProfiles).require(session));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void receptionistWithInactiveHomeBranchAndNoAssignmentIsDenied403() {
        User user = receptionist();
        Branch inactiveBranch = new Branch();
        inactiveBranch.setBranchId(5L);
        inactiveBranch.setIsActive(false);
        user.setBranch(inactiveBranch);

        when(session.getAttribute("loggedInUser")).thenReturn(user);
        when(users.findById(9L)).thenReturn(Optional.of(user));
        when(staffProfiles.findByUser_UserId(9L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> new ReceptionAccess(users, staffProfiles).require(session));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void activeAdminPermitsAllBranchesEvenWithoutBranchAssignments() {
        User admin = new User();
        admin.setUserId(1L);
        admin.setStatus("ACTIVE");
        admin.setIsActive(true);
        admin.setPrimaryRole(PrimaryRole.ADMIN);

        when(session.getAttribute("loggedInUser")).thenReturn(admin);
        when(users.findById(1L)).thenReturn(Optional.of(admin));

        var scope = new ReceptionAccess(users, staffProfiles).require(session);
        assertTrue(scope.admin());
        assertTrue(scope.canManage());
        assertTrue(scope.permits(1L));
        assertTrue(scope.permits(99L));
        verifyNoInteractions(staffProfiles);
    }

    @Test
    void inactiveAdminOrMissingPermissionOrMissingSessionIsRejected() {
        ResponseStatusException unauth = assertThrows(ResponseStatusException.class,
                () -> new ReceptionAccess(users, staffProfiles).require(session));
        assertEquals(HttpStatus.UNAUTHORIZED, unauth.getStatusCode());

        User disabledAdmin = new User();
        disabledAdmin.setUserId(2L);
        disabledAdmin.setStatus("INACTIVE");
        disabledAdmin.setIsActive(false);
        disabledAdmin.setPrimaryRole(PrimaryRole.ADMIN);

        when(session.getAttribute("loggedInUser")).thenReturn(disabledAdmin);
        when(users.findById(2L)).thenReturn(Optional.of(disabledAdmin));
        ResponseStatusException locked = assertThrows(ResponseStatusException.class,
                () -> new ReceptionAccess(users, staffProfiles).require(session));
        assertEquals(HttpStatus.FORBIDDEN, locked.getStatusCode());

        User staffNoPerm = new User();
        staffNoPerm.setUserId(9L);
        staffNoPerm.setStatus("ACTIVE");
        staffNoPerm.setIsActive(true);
        staffNoPerm.setPrimaryRole(PrimaryRole.ACCOUNTANT);
        when(session.getAttribute("loggedInUser")).thenReturn(staffNoPerm);
        when(users.findById(9L)).thenReturn(Optional.of(staffNoPerm));
        ResponseStatusException noPerm = assertThrows(ResponseStatusException.class,
                () -> new ReceptionAccess(users, staffProfiles).require(session));
        assertEquals(HttpStatus.FORBIDDEN, noPerm.getStatusCode());
    }

    @Test
    void canAssignDoctorAllowsAdminAndClinicalDispatchNonReceptionistButBlocksLeTan() {
        ReceptionAccess access = new ReceptionAccess(users, staffProfiles);

        User adminUser = new User();
        adminUser.setUserId(1L);
        adminUser.setStatus("ACTIVE");
        adminUser.setIsActive(true);
        adminUser.setPrimaryRole(PrimaryRole.ADMIN);
        assertTrue(access.canAssignDoctor(new ReceptionAccess.Scope(adminUser, true, List.of())));

        User adminWithLeTan = receptionist();
        adminWithLeTan.getOrCreateAccessControl().getOrCreateExtraRoles().add("ADMIN");
        assertTrue(access.canAssignDoctor(new ReceptionAccess.Scope(adminWithLeTan, true, List.of())));

        User leTan = receptionist();
        assertFalse(access.canAssignDoctor(new ReceptionAccess.Scope(leTan, false, List.of(1L))));

        User doctorUser = new User();
        doctorUser.setUserId(12L);
        doctorUser.setStatus("ACTIVE");
        doctorUser.setIsActive(true);
        doctorUser.setPrimaryRole(PrimaryRole.DOCTOR);
        doctorUser.getOrCreateAccessControl().getOrCreateGrantedPermissions().add("CLINICAL_DISPATCH");
        assertTrue(access.canAssignDoctor(new ReceptionAccess.Scope(doctorUser, false, List.of(1L))));

        assertFalse(access.canAssignDoctor(null));
        assertFalse(access.canAssignDoctor(new ReceptionAccess.Scope(null, false, List.of(1L))));
    }

    private User receptionist() {
        User user = new User();
        user.setUserId(9L);
        user.setStatus("ACTIVE");
        user.setIsActive(true);
        user.setPrimaryRole(PrimaryRole.RECEPTIONIST);
        return user;
    }

    private StaffProfile staffProfileWithBranches(Long... branchIds) {
        StaffProfile sp = new StaffProfile();
        StaffEmploymentProfileVO vo = new StaffEmploymentProfileVO();
        List<StaffEmploymentProfileVO.BranchAssignmentVO> list = new java.util.ArrayList<>();
        for (Long bid : branchIds) {
            StaffEmploymentProfileVO.BranchAssignmentVO a = new StaffEmploymentProfileVO.BranchAssignmentVO();
            a.setBranchId(bid);
            a.setStatus(AssignmentStatus.ACTIVE);
            list.add(a);
        }
        vo.setBranchAssignments(list);
        sp.setEmploymentProfile(vo);
        return sp;
    }
}
