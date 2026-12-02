package com.cvdcms.service;

import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.vo.VisitClinicalExamVO;
import com.cvdcms.repository.ExaminationDiagnosisRepository;
import com.cvdcms.repository.VisitRepository;
import com.cvdcms.service.impl.ClinicalExaminationBootstrapServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClinicalExaminationBootstrapServiceTest {
    @Mock VisitRepository visits;
    @Mock ExaminationDiagnosisRepository diagnoses;
    private ClinicalExaminationBootstrapService service;
    private Visit visit;
    private StaffProfile doctor;

    @BeforeEach
    void setUp() {
        service = new ClinicalExaminationBootstrapServiceImpl(visits, diagnoses);
        PatientProfile patient = new PatientProfile(); patient.setProfileId(9L);
        doctor = new StaffProfile(); doctor.setStaffId(5L);
        visit = new Visit(); visit.setVisitId(7L); visit.setPatientProfile(patient);
        visit.setPrimaryDoctor(doctor); visit.setInitialSymptoms("Đau răng hàm dưới liên tục");
        visit.setStatus(VisitStatus.WAITING);
    }

    @Test
    void createsClinicalExaminationForAssignedVisit() {
        when(visits.lockById(7L)).thenReturn(Optional.of(visit));
        when(visits.saveAndFlush(any(Visit.class))).thenAnswer(call -> call.getArgument(0));

        VisitClinicalExamVO result = service.ensureForAssignedVisit(7L);

        assertTrue(Boolean.TRUE.equals(result.getExamInitialized()));
        assertEquals(doctor.getStaffId(), result.getExamDoctorId());
        assertEquals("Đau răng hàm dưới liên tục", result.getChiefComplaint());
        verify(visits).saveAndFlush(visit);
    }

    @Test
    void returnsExistingExaminationWithoutInsertingAgain() {
        when(visits.lockById(7L)).thenReturn(Optional.of(visit));
        VisitClinicalExamVO existing = visit.clinicalExamOrCreate();
        existing.setExamInitialized(true);

        assertSame(existing, service.ensureForAssignedVisit(7L));
        verify(visits, never()).saveAndFlush(any());
    }

    @Test
    void rejectsUnassignedVisitInsteadOfChoosingAnArbitraryDoctor() {
        when(visits.lockById(7L)).thenReturn(Optional.of(visit));
        visit.setPrimaryDoctor(null);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service.ensureForAssignedVisit(7L));
        assertTrue(error.getMessage().contains("chưa được phân công bác sĩ"));
        verify(visits, never()).saveAndFlush(any());
    }

    @Test
    void transferSynchronizesRecordDoctorWhileWaiting() {
        when(visits.lockById(7L)).thenReturn(Optional.of(visit));
        StaffProfile newDoctor = new StaffProfile(); newDoctor.setStaffId(6L);
        visit.setPrimaryDoctor(newDoctor);
        VisitClinicalExamVO existing = visit.clinicalExamOrCreate();
        existing.setExamInitialized(true);
        existing.setExamDoctorId(doctor.getStaffId());

        service.syncDoctorOnQueueTransfer(7L, newDoctor);

        assertEquals(newDoctor.getStaffId(), existing.getExamDoctorId());
        verify(visits).save(visit);
    }

    @Test
    void removesOnlyEmptyExaminationDuringRevertCheckIn() {
        VisitClinicalExamVO existing = visit.clinicalExamOrCreate();
        existing.setExamInitialized(true);
        existing.setExamDoctorId(doctor.getStaffId());
        existing.setChiefComplaint("Đau răng");
        when(visits.findById(7L)).thenReturn(Optional.of(visit));
        when(diagnoses.countByVisit_VisitId(7L)).thenReturn(0L);

        assertTrue(service.cleanupOnRevertCheckIn(7L));
        assertFalse(Boolean.TRUE.equals(existing.getExamInitialized()));
        assertNull(existing.getExamDoctorId());
        assertNull(existing.getChiefComplaint());
        verify(visits).save(visit);
    }
}
