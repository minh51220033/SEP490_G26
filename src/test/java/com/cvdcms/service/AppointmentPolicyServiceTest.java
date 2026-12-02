package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.impl.AppointmentPolicyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AppointmentPolicyServiceTest {
    @Mock AppointmentPolicyRepository appointments;
    @Mock BranchRepository branchRepository;
    @Mock StaffShiftRepository staffShifts;
    @Mock LeaveRequestRepository leaves;
    @Mock StaffProfileRepository staffProfiles;
    @Mock VisitRepository visits;

    AppointmentPolicyService policy;
    Branch branch;
    PatientProfile patient;
    StaffProfile doctor;
    LocalDate date;

    @BeforeEach
    void setUp() {
        policy = new AppointmentPolicyServiceImpl(appointments, branchRepository, staffShifts,
                leaves, staffProfiles, 2, 1);
        org.springframework.test.util.ReflectionTestUtils.setField(policy, "visitRepository", visits);
        date = LocalDate.now(AppointmentPolicyService.CLINIC_ZONE).plusDays(7);
        branch = new Branch();
        branch.setBranchId(1L); branch.setIsActive(true); branch.setWorkingDays("2,3,4,5,6,7,CN");
        branch.setOpeningTime(LocalTime.of(8, 0)); branch.setClosingTime(LocalTime.of(20, 0));
        patient = new PatientProfile(); patient.setProfileId(10L); patient.setStatus("ACTIVE");
        doctor = new StaffProfile(); doctor.setStaffId(20L); doctor.setFullName("Bác sĩ A");
        doctor.setSpecialty("Răng hàm mặt"); doctor.setPositionTitle("Bác sĩ");
        doctor.setStatus(StaffStatus.ACTIVE);
        doctor.setPrimaryBranch(branch);

        StaffShift schedule = new StaffShift();
        schedule.setStaff(doctor); schedule.setBranch(branch);
        schedule.setShiftDate(date);
        schedule.setStartTime(LocalTime.of(8, 0)); schedule.setEndTime(LocalTime.NOON);
        schedule.setStatus("ACTIVE");

        when(staffProfiles.findByStatus(StaffStatus.ACTIVE)).thenReturn(List.of(doctor));
        when(staffShifts.findByBranchAndDateAndStatus(1L, date, "ACTIVE")).thenReturn(List.of(schedule));
        when(leaves.findApprovedOn(1L, date, LeaveStatus.APPROVED)).thenReturn(List.of());
        when(appointments.findOccupyingForPatientDay(anyLong(), anyLong(), any(), anyList()))
                .thenReturn(List.of());
    }

    @Test
    void oneDoctorWithOneBookingMakesTheSessionFull() {
        Appointment existing = appointment(100L, doctor);
        when(appointments.findOccupyingForSession(eq(1L), eq(date),
                eq(PreferredSession.MORNING), anyList()))
                .thenReturn(List.of(existing));

        AppointmentPolicyService.Availability result = policy.availability(branch, date,
                PreferredSession.MORNING, null, AppointmentActorType.PATIENT);

        assertFalse(result.available());
        assertEquals(0, result.remainingBranch());
        assertEquals("Buổi khám đã đầy.", result.reason());
        assertTrue(result.doctors().isEmpty());
    }

    @Test
    void duplicatePatientDayIsRejectedEvenWhenTheSessionHasCapacity() {
        Appointment duplicate = appointment(101L, null);
        when(appointments.findOccupyingForPatientDay(eq(10L), eq(1L), eq(date), anyList()))
                .thenReturn(List.of(duplicate));
        when(appointments.findOccupyingForSession(eq(1L), eq(date),
                eq(PreferredSession.MORNING), anyList()))
                .thenReturn(List.of());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> policy.ensureBookable(branch, patient, date, PreferredSession.MORNING,
                        null, null, AppointmentActorType.PATIENT));
        assertTrue(exception.getReason().contains("đã có lịch"));
    }

    @Test
    void excludedAppointmentDoesNotConsumeCapacityOrCountAsDuplicate() {
        Appointment current = appointment(102L, doctor);
        current.setPatientProfile(patient);
        when(appointments.findOccupyingForPatientDay(eq(10L), eq(1L), eq(date), anyList()))
                .thenReturn(List.of(current));
        when(appointments.findOccupyingForSession(eq(1L), eq(date),
                eq(PreferredSession.MORNING), anyList()))
                .thenReturn(List.of(current));

        assertDoesNotThrow(() -> policy.ensureBookable(branch, patient, date,
                PreferredSession.MORNING, 20L, 102L, AppointmentActorType.PATIENT));
    }

    @Test
    void unavailableDoctorIsRejected() {
        when(appointments.findOccupyingForSession(eq(1L), eq(date),
                eq(PreferredSession.MORNING), anyList()))
                .thenReturn(List.of());
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> policy.ensureBookable(branch, patient, date, PreferredSession.MORNING,
                        999L, null, AppointmentActorType.RECEPTIONIST));
        assertTrue(exception.getReason().contains("không khả dụng"));
    }

    @Test
    void inactiveBranchIsRejectedBeforeCapacityQueries() {
        branch.setIsActive(false);
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> policy.ensureBookable(branch, patient, date, PreferredSession.MORNING,
                        null, null, AppointmentActorType.PATIENT));
        assertEquals("Chi nhánh không hoạt động.", exception.getReason());
    }

    @Test
    void noScheduledDoctorDoesNotFallbackToAssignedOrOtherBranchDoctors() {
        when(staffShifts.findByBranchAndDateAndStatus(1L, date, "ACTIVE")).thenReturn(List.of());
        var result = policy.availability(branch, date, PreferredSession.MORNING, null, AppointmentActorType.PATIENT);
        assertFalse(result.available());
        assertTrue(result.doctors().isEmpty());
        assertThrows(ResponseStatusException.class, () -> policy.ensureBookable(branch, patient, date,
                PreferredSession.MORNING, null, null, AppointmentActorType.PATIENT));
    }

    @Test
    void scheduleForDoctorNotAssignedToBranchIsExcluded() {
        StaffProfile other = new StaffProfile(); other.setStaffId(99L); other.setStatus(StaffStatus.ACTIVE);
        StaffShift schedule = new StaffShift(); schedule.setStaff(other); schedule.setBranch(branch);
        schedule.setShiftDate(date); schedule.setStartTime(LocalTime.of(8, 0)); schedule.setEndTime(LocalTime.NOON);
        schedule.setStatus("ACTIVE");
        when(staffShifts.findByBranchAndDateAndStatus(1L, date, "ACTIVE")).thenReturn(List.of(schedule));
        assertTrue(policy.availability(branch, date, PreferredSession.MORNING, null,
                AppointmentActorType.PATIENT).doctors().isEmpty());
    }

    @Test
    void sameProfileSameSessionBlockedAcrossBranchesAndAllowedDifferentSessionOrFinishedVisit() {
        Branch branch2 = new Branch(); branch2.setBranchId(2L); branch2.setBranchName("Cơ sở Cầu Giấy");
        branch2.setIsActive(true); branch2.setWorkingDays("2,3,4,5,6,7,CN");
        branch2.setOpeningTime(LocalTime.of(8, 0)); branch2.setClosingTime(LocalTime.of(20, 0));

        doctor.getOrCreateEmploymentProfile().setBranchAssignments(new java.util.ArrayList<>(List.of(
                com.cvdcms.entity.vo.StaffEmploymentProfileVO.BranchAssignmentVO.builder()
                        .branchId(2L).status(AssignmentStatus.ACTIVE).build()
        )));
        StaffShift sch2 = new StaffShift(); sch2.setStaff(doctor); sch2.setBranch(branch2);
        sch2.setShiftDate(date); sch2.setStartTime(LocalTime.of(8, 0)); sch2.setEndTime(LocalTime.NOON);
        sch2.setStatus("ACTIVE");
        when(staffShifts.findByBranchAndDateAndStatus(2L, date, "ACTIVE")).thenReturn(List.of(sch2));

        // 1. Đã có lịch MORNING ở CN1 -> đặt thêm MORNING ở CN2 PHẢI bị chặn
        Appointment existingMorning = appointment(500L, doctor);
        existingMorning.setPreferredSession(PreferredSession.MORNING);
        existingMorning.setStatus(AppointmentStatus.CONFIRMED);
        when(appointments.findOccupyingForPatientDayAcrossBranches(eq(10L), eq(date), anyList()))
                .thenReturn(List.of(existingMorning));
        ResponseStatusException crossEx = assertThrows(ResponseStatusException.class, () ->
                policy.ensureBookable(branch2, patient, date, PreferredSession.MORNING, null, null, AppointmentActorType.PATIENT));
        assertTrue(crossEx.getReason().contains("đã có lịch"));

        // 2. Đặt buổi chiều (AFTERNOON) cùng ngày ở CN1 khi lịch sáng chưa hoàn thành -> PHẢI bị chặn (quy tắc cả ngày)
        StaffShift pmSch = new StaffShift(); pmSch.setStaff(doctor); pmSch.setBranch(branch);
        pmSch.setShiftDate(date); pmSch.setStartTime(LocalTime.of(13, 30)); pmSch.setEndTime(LocalTime.of(17, 30));
        pmSch.setStatus("ACTIVE");
        when(staffShifts.findByBranchAndDateAndStatus(1L, date, "ACTIVE")).thenReturn(List.of(pmSch));
        assertThrows(ResponseStatusException.class, () ->
                policy.ensureBookable(branch, patient, date, PreferredSession.AFTERNOON, null, null, AppointmentActorType.PATIENT));

        // 3. Nếu lịch MORNING đang CHECKED_IN và Visit đang IN_EXAM hoặc WAITING_PAYMENT -> CHẶN;
        //    chỉ khi Visit thực sự COMPLETED -> CHO PHÉP đặt lịch tiếp trong cùng ngày
        existingMorning.setStatus(AppointmentStatus.CHECKED_IN);
        Visit inExam = new Visit(); inExam.setVisitId(900L); inExam.setAppointmentId(500L); inExam.setStatus(VisitStatus.IN_EXAM);
        when(visits.findByAppointmentIdIn(List.of(500L))).thenReturn(List.of(inExam));
        assertThrows(ResponseStatusException.class, () ->
                policy.ensureBookable(branch2, patient, date, PreferredSession.MORNING, null, null, AppointmentActorType.PATIENT));

        inExam.setStatus(VisitStatus.WAITING_PAYMENT);
        inExam.setActualEndTime(date.atTime(9, 15));
        assertThrows(ResponseStatusException.class, () ->
                policy.ensureBookable(branch2, patient, date, PreferredSession.MORNING, null, null, AppointmentActorType.PATIENT));

        inExam.setStatus(VisitStatus.COMPLETED);
        when(staffShifts.findByBranchAndDateAndStatus(2L, date, "ACTIVE")).thenReturn(List.of(sch2));
        assertDoesNotThrow(() ->
                policy.ensureBookable(branch2, patient, date, PreferredSession.MORNING, null, null, AppointmentActorType.PATIENT));
    }

    @Test
    void doctorWithSpecialtyOrTitleContainingKhoaRemainsEligibleInAfternoon() {
        doctor.setPositionTitle("Bác sĩ chuyên khoa");
        doctor.setSpecialty("Nội nha & Nha khoa tổng quát");

        StaffShift afternoonSchedule = new StaffShift();
        afternoonSchedule.setStaff(doctor);
        afternoonSchedule.setBranch(branch);
        afternoonSchedule.setShiftDate(date);
        afternoonSchedule.setShiftCode(ShiftCode.AFTERNOON);
        afternoonSchedule.setStartTime(LocalTime.of(13, 30));
        afternoonSchedule.setEndTime(LocalTime.of(17, 30));
        afternoonSchedule.setStatus("ACTIVE");

        when(staffShifts.findByBranchAndDateAndStatus(1L, date, "ACTIVE")).thenReturn(List.of(afternoonSchedule));
        when(appointments.findOccupyingForSession(eq(1L), eq(date), eq(PreferredSession.AFTERNOON), anyList()))
                .thenReturn(List.of());

        var result = policy.availability(branch, date, PreferredSession.AFTERNOON, null,
                AppointmentActorType.RECEPTIONIST);

        assertTrue(result.available());
        assertEquals(1, result.doctors().size());
        assertEquals(20L, result.doctors().get(0).id());
    }

    private Appointment appointment(Long id, StaffProfile assignedDoctor) {
        Appointment appointment = new Appointment();
        appointment.setAppointmentId(id); appointment.setPatientProfile(patient); appointment.setBranch(branch);
        appointment.setAppointmentDate(date); appointment.setPreferredSession(PreferredSession.MORNING);
        appointment.setDoctor(assignedDoctor); appointment.setStatus(AppointmentStatus.CONFIRMED);
        return appointment;
    }
}
