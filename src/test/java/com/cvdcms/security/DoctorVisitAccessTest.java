package com.cvdcms.security;

import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.vo.VisitClinicalExamVO;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.repository.VisitRepository;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DoctorVisitAccessTest {
    private final VisitRepository visits = mock(VisitRepository.class);
    private final StaffProfileRepository staff = mock(StaffProfileRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final com.cvdcms.repository.ExaminationDiagnosisRepository diagnoses = mock(com.cvdcms.repository.ExaminationDiagnosisRepository.class);
    private final DoctorVisitAccess access = new DoctorVisitAccess(visits, staff, users, diagnoses,
            mock(com.cvdcms.service.VisitPrescriptionStore.class),
            mock(com.cvdcms.repository.PerformedServiceRepository.class),
            mock(com.cvdcms.service.PerformedParaclinicalStore.class),
            mock(com.cvdcms.repository.MedicalAttachmentRepository.class),
            mock(com.cvdcms.service.PerformedWorkflowStore.class),
            mock(com.cvdcms.repository.SystemAuditLogRepository.class));

    @Test
    void rejectsAnotherDoctorEvenAtSameBranch() {
        HttpSession session = mock(HttpSession.class);
        User user = new User(); user.setUserId(7L);
        StaffProfile assigned = new StaffProfile(); assigned.setStaffId(10L);
        StaffProfile caller = new StaffProfile(); caller.setStaffId(11L);
        Visit visit = new Visit(); visit.setPrimaryDoctor(assigned);
        when(session.getAttribute("loggedInUser")).thenReturn(user);
        when(visits.findById(5L)).thenReturn(Optional.of(visit));
        when(staff.findByUserUserId(7L)).thenReturn(Optional.of(caller));
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> access.require(session, 5L)).getStatusCode().value());
    }

    @Test
    void permitsAssignedDoctor() {
        HttpSession session = mock(HttpSession.class);
        User user = new User(); user.setUserId(7L);
        StaffProfile assigned = new StaffProfile(); assigned.setStaffId(10L);
        Visit visit = new Visit(); visit.setPrimaryDoctor(assigned);
        when(session.getAttribute("loggedInUser")).thenReturn(user);
        when(visits.findById(5L)).thenReturn(Optional.of(visit));
        when(staff.findByUserUserId(7L)).thenReturn(Optional.of(assigned));
        assertDoesNotThrow(() -> access.require(session, 5L));
    }

    @Test
    void permitsDoctorWithActiveCoverGrant() {
        HttpSession session = mock(HttpSession.class);
        User user = new User(); user.setUserId(7L);
        StaffProfile assigned = new StaffProfile(); assigned.setStaffId(10L);
        StaffProfile caller = new StaffProfile(); caller.setStaffId(11L);
        Visit visit = new Visit(); visit.setPrimaryDoctor(assigned);
        VisitClinicalExamVO.CoverGrantVO grant = new VisitClinicalExamVO.CoverGrantVO();
        grant.setCoveringDoctorId(11L);
        grant.setExpiresAt(LocalDateTime.now().plusHours(2));
        visit.clinicalExamOrCreate().getCoverGrants().add(grant);
        when(session.getAttribute("loggedInUser")).thenReturn(user);
        when(visits.findById(5L)).thenReturn(Optional.of(visit));
        when(staff.findByUserUserId(7L)).thenReturn(Optional.of(caller));
        assertDoesNotThrow(() -> access.require(session, 5L));
    }
}
