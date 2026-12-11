package com.cvdcms.bookingaudit;

import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AppointmentSource;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.ChairStatus;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.entity.enums.DoctorServicePermissionStatus;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.entity.enums.RoomStatus;
import com.cvdcms.entity.vo.BranchSessionPoliciesVO;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.repository.AppointmentRepository;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicResourceRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.ServiceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.AppointmentConflictDetectionService;
import com.cvdcms.service.AppointmentPolicyService;
import com.cvdcms.service.PortalAppointmentService;
import com.cvdcms.service.ReceptionAppointmentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PHASE 2 — Fast 3-Role Booking Consistency MySQL 8.0 Integration Test Matrix (T01–T15).
 * Compares PATIENT (bk_patient_a), LE_TAN (bk_recep_b1_a), and ADMIN (bk_admin)
 * against real MySQL 8.0 (127.0.0.1:3307/cv_dcms_booking_e2e_test).
 */
@SpringBootTest
@ActiveProfiles("booking-e2e-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FastBookingRoleConsistencyMySqlIT {

    private static final Long BRANCH_1_LEGACY = 1L;
    private static final Long BRANCH_2_RESOURCE_ENGINE = 2L;
    private static final Long SVC_30M = 1L;
    private static final Long SVC_60M = 2L;
    private static final Long SVC_INACTIVE = 5L;
    private static final Long SVC_PRODUCT = 6L;
    private static final Long DOCTOR_ON_LEAVE_B1 = 5L;
    private static final Long STAFF_DOC_B2 = 8L;

    @Autowired private WebApplicationContext webContext;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PortalAppointmentService portalAppointmentService;
    @Autowired private ReceptionAppointmentService receptionAppointmentService;
    @Autowired private AppointmentPolicyService appointmentPolicyService;
    @Autowired private AppointmentConflictDetectionService conflictDetectionService;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private ClinicResourceRepository clinicResourceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PatientProfileRepository patientProfileRepository;
    @Autowired private StaffProfileRepository staffProfileRepository;
    @Autowired private ServiceRepository serviceRepository;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private MockMvc mockMvc;

    private LocalDate today;
    private LocalDate tomorrow;
    private User patientUserA;
    private User recepUserB1;
    private User adminUser;
    private User readonlyUserB1;
    private Long profileIdA;
    private Long profileIdB;
    private Long profileIdC;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webContext).build();
        today = LocalDate.now(AppointmentPolicyService.CLINIC_ZONE);
        tomorrow = today.plusDays(1);

        patientUserA = userRepository.findByUsername("bk_patient_a")
                .orElseThrow(() -> new IllegalStateException("Missing seeded user bk_patient_a"));
        recepUserB1 = userRepository.findByUsername("bk_recep_b1_a")
                .orElseThrow(() -> new IllegalStateException("Missing seeded user bk_recep_b1_a"));
        adminUser = userRepository.findByUsername("bk_admin")
                .orElseThrow(() -> new IllegalStateException("Missing seeded user bk_admin"));
        readonlyUserB1 = userRepository.findByUsername("bk_readonly_b1")
                .orElseThrow(() -> new IllegalStateException("Missing seeded user bk_readonly_b1"));

        List<PatientProfile> patientAProfiles = patientProfileRepository
                .findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(patientUserA.getUserId());
        assertFalse(patientAProfiles.isEmpty(), "Seeded bk_patient_a must own at least one active PatientProfile");
        profileIdA = patientAProfiles.get(0).getProfileId();

        List<PatientProfile> otherActiveProfiles = patientProfileRepository.findAll().stream()
                .filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus()))
                .filter(p -> !p.getProfileId().equals(profileIdA))
                .filter(p -> p.getUser() == null || !patientUserA.getUserId().equals(p.getUser().getUserId()))
                .toList();
        assertTrue(otherActiveProfiles.size() >= 2, "Need at least 2 other seeded active patient profiles");
        profileIdB = otherActiveProfiles.get(0).getProfileId();
        profileIdC = otherActiveProfiles.get(1).getProfileId();
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.execute("DELETE FROM queue_tickets WHERE ticket_id > 2");
        jdbcTemplate.execute("DELETE FROM visits WHERE visit_id > 2");
        jdbcTemplate.execute("DELETE FROM crm_tasks");
        jdbcTemplate.execute("DELETE FROM audit_logs");
        jdbcTemplate.execute("DELETE FROM system_notifications");
        jdbcTemplate.execute("DELETE FROM appointments WHERE appointment_id > 6");
    }

    private MockHttpSession sessionFor(User user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);
        return session;
    }

    private Long findActiveDoctorForBranch(Long branchId, LocalDate date, PreferredSession session) {
        Branch branch = branchRepository.findById(branchId).orElseThrow();
        var avail = appointmentPolicyService.availability(branch, date, session, null,
                com.cvdcms.entity.enums.AppointmentActorType.RECEPTIONIST);
        assertFalse(avail.doctors().isEmpty(), "Expected at least one active doctor on branch " + branchId + " at " + date);
        return avail.doctors().get(0).id();
    }

    private BranchSessionPoliciesVO setBranchDateCapacity(Long branchId, LocalDate date, PreferredSession session,
                                                          int branchCap, int doctorCap) {
        Branch branch = branchRepository.findById(branchId).orElseThrow();
        BranchSessionPoliciesVO originalSnapshot = copyPolicies(branch.getSessionPoliciesSafe());
        BranchSessionPoliciesVO updated = copyPolicies(branch.getSessionPoliciesSafe());
        updated.getDatePoliciesSafe().removeIf(p -> date.equals(p.getAppointmentDate()) && p.getPreferredSession() == session);
        updated.getDatePoliciesSafe().add(BranchSessionPoliciesVO.SessionPolicyVO.builder()
                .policyId(99001L)
                .appointmentDate(date)
                .preferredSession(session)
                .branchCapacity(branchCap)
                .doctorCapacity(doctorCap)
                .build());
        branch.setSessionPolicies(updated);
        branchRepository.saveAndFlush(branch);
        return originalSnapshot;
    }

    private void restoreBranchPolicies(Long branchId, BranchSessionPoliciesVO original) {
        Branch branch = branchRepository.findById(branchId).orElseThrow();
        branch.setSessionPolicies(original);
        branchRepository.saveAndFlush(branch);
    }

    private BranchSessionPoliciesVO copyPolicies(BranchSessionPoliciesVO src) {
        BranchSessionPoliciesVO copy = new BranchSessionPoliciesVO();
        if (src == null) return copy;
        copy.setOpeningTime(src.getOpeningTime());
        copy.setClosingTime(src.getClosingTime());
        copy.setWorkingDays(src.getWorkingDays());
        copy.setResourceEngineEnabled(src.getResourceEngineEnabled());
        copy.setWindows(new ArrayList<>(src.getWindowsSafe()));
        copy.setDatePolicies(new ArrayList<>(src.getDatePoliciesSafe()));
        return copy;
    }

    private StaffEmploymentProfileVO grantStaffServicePermission(Long staffId, Long branchId, Long serviceId) {
        StaffProfile staff = staffProfileRepository.findById(staffId).orElseThrow();
        StaffEmploymentProfileVO orig;
        try {
            String json = objectMapper.writeValueAsString(
                    staff.getEmploymentProfile() != null ? staff.getEmploymentProfile() : new StaffEmploymentProfileVO());
            orig = objectMapper.readValue(json, StaffEmploymentProfileVO.class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to clone StaffEmploymentProfileVO", e);
        }
        StaffEmploymentProfileVO updated;
        try {
            String json = objectMapper.writeValueAsString(orig);
            updated = objectMapper.readValue(json, StaffEmploymentProfileVO.class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to copy StaffEmploymentProfileVO", e);
        }
        updated.getOrCreateServicePermissions().add(StaffEmploymentProfileVO.ServicePermissionVO.builder()
                .permissionId(990001L + serviceId)
                .serviceId(serviceId)
                .branchId(branchId)
                .status(DoctorServicePermissionStatus.ACTIVE)
                .build());
        staff.setEmploymentProfile(updated);
        staffProfileRepository.saveAndFlush(staff);
        return orig;
    }

    private void restoreStaffEmploymentProfile(Long staffId, StaffEmploymentProfileVO orig) {
        StaffProfile staff = staffProfileRepository.findById(staffId).orElseThrow();
        staff.setEmploymentProfile(orig);
        staffProfileRepository.saveAndFlush(staff);
    }

    // =========================================================================
    // T01: Patient valid self-booking (Portal + DB check)
    // =========================================================================
    @Test
    @DisplayName("T01: Patient valid self-booking persists PENDING, ONLINE, duration & auto-assigned doctor")
    void t01_patientValidSelfBooking_portalAndDbCheck() {
        MockHttpSession patientSession = sessionFor(patientUserA);
        String reqKey = UUID.randomUUID().toString();

        var view = portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Khám tổng quát định kỳ", reqKey, LocalTime.of(9, 0), false
        ));

        assertNotNull(view.id());
        assertEquals(AppointmentStatus.PENDING, view.status());
        assertEquals(30, view.durationMinutes());
        assertEquals(LocalTime.of(9, 0), view.expectedTime());

        Appointment saved = appointmentRepository.findById(view.id()).orElseThrow();
        assertEquals(AppointmentStatus.PENDING, saved.getStatus());
        assertEquals(AppointmentSource.ONLINE, saved.getSource());
        assertEquals(30, saved.getDurationMinutes());
        assertEquals(LocalTime.of(9, 0), saved.getExpectedTime());
        assertEquals(LocalTime.of(9, 30), saved.getExpectedEndTime());
        assertNotNull(saved.getDoctor(), "Portal booking with expectedTime must auto-assign a doctor");
        assertFalse(Boolean.TRUE.equals(saved.getIsDoctorRequested()));
    }

    // =========================================================================
    // T02: Receptionist (LE_TAN) valid booking on behalf
    // =========================================================================
    @Test
    @DisplayName("T02: Receptionist valid booking persists CONFIRMED/RECEPTIONIST, auto-assigns doctor on legacy, hides internalNote from patient")
    void t02_receptionistValidBookingOnBehalf_autoAssignDurationAndInternalNotePrivacy() {
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession patientSession = sessionFor(patientUserA);
        String secretInternalNote = "NOI_BO_KHONG_DUOC_LO_CHO_BN";

        var view = receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Đau răng hàm dưới", LocalTime.of(9, 0),
                null, null, null, null, false, secretInternalNote
        ));

        assertNotNull(view.id());
        assertEquals(AppointmentStatus.CONFIRMED, view.status());
        assertEquals(AppointmentSource.RECEPTIONIST, view.source());
        assertEquals(30, view.durationMinutes());

        Appointment saved = appointmentRepository.findById(view.id()).orElseThrow();
        assertEquals(AppointmentStatus.CONFIRMED, saved.getStatus());
        assertEquals(AppointmentSource.RECEPTIONIST, saved.getSource());
        assertEquals(30, saved.getDurationMinutes());
        assertEquals(LocalTime.of(9, 30), saved.getExpectedEndTime());
        assertNotNull(saved.getDoctor(), "ROLE-HIGH-02: Legacy Receptionist create with doctorId=null & expectedTime!=null must auto-assign doctor");
        assertFalse(Boolean.TRUE.equals(saved.getIsDoctorRequested()));

        var portalDetail = portalAppointmentService.detail(patientSession, view.id());
        String exposedSymptoms = portalDetail.appointment().symptoms() != null ? portalDetail.appointment().symptoms() : "";
        assertFalse(exposedSymptoms.contains(secretInternalNote),
                "ROLE-CRIT-01: Internal staff note must NEVER be exposed in Patient Portal symptoms");
        assertFalse(exposedSymptoms.contains("[Ghi chú:"),
                "ROLE-CRIT-01: Internal note tag '[Ghi chú:' must NEVER leak to Patient Portal");
    }

    // =========================================================================
    // T03: Admin (ADMIN) valid booking on behalf (Branch 1 Legacy & Branch 2 RE)
    // =========================================================================
    @Test
    @DisplayName("T03: Admin valid booking succeeds on both Branch 1 (Legacy) and Branch 2 (Resource Engine)")
    void t03_adminValidBookingOnBehalf_branch1LegacyAndBranch2ResourceEngine() {
        MockHttpSession adminSession = sessionFor(adminUser);

        var b1View = receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Admin đặt lịch CN1", LocalTime.of(9, 0)
        ));
        Appointment b1Appt = appointmentRepository.findById(b1View.id()).orElseThrow();
        assertEquals(AppointmentStatus.CONFIRMED, b1Appt.getStatus());
        assertEquals(AppointmentSource.RECEPTIONIST, b1Appt.getSource());
        assertEquals(BRANCH_1_LEGACY, b1Appt.getBranch().getBranchId());
        assertEquals(LocalTime.of(9, 30), b1Appt.getExpectedEndTime());

        StaffEmploymentProfileVO origStaff8 = grantStaffServicePermission(STAFF_DOC_B2, BRANCH_2_RESOURCE_ENGINE, SVC_30M);
        try {
            var b2View = receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                    BRANCH_2_RESOURCE_ENGINE, profileIdB, tomorrow, PreferredSession.MORNING,
                    null, SVC_30M, "Admin đặt lịch CN2 Resource Engine", LocalTime.of(9, 0)
            ));
            Appointment b2Appt = appointmentRepository.findById(b2View.id()).orElseThrow();
            assertEquals(AppointmentStatus.CONFIRMED, b2Appt.getStatus());
            assertEquals(AppointmentSource.RECEPTIONIST, b2Appt.getSource());
            assertEquals(BRANCH_2_RESOURCE_ENGINE, b2Appt.getBranch().getBranchId());
            assertNotNull(b2Appt.getDoctor());
            assertNotNull(b2Appt.getAssignedRoom(), "Resource Engine booking must reserve a room");
            assertNotNull(b2Appt.getAssignedChair(), "Resource Engine booking must reserve a chair");
            assertFalse(b2Appt.getReservations().isEmpty(), "Resource Engine booking must persist reservations in schedulingSnapshot");
        } finally {
            restoreStaffEmploymentProfile(STAFF_DOC_B2, origStaff8);
        }
    }

    // =========================================================================
    // T04: 3-role parity under identical business conditions
    // =========================================================================
    @Test
    @DisplayName("T04: 3-role parity for 60m duration, expectedEndTime, auto-assign, and Resource Engine slots()")
    void t04_threeRoleParity_identicalBusinessConditions() {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession adminSession = sessionFor(adminUser);

        var pView = portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                null, SVC_60M, "60m parity patient", UUID.randomUUID().toString(), LocalTime.of(8, 0), false
        ));
        var rView = receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                null, SVC_60M, "60m parity recep", LocalTime.of(9, 0)
        ));
        var aView = receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                BRANCH_1_LEGACY, profileIdC, tomorrow, PreferredSession.MORNING,
                null, SVC_60M, "60m parity admin", LocalTime.of(10, 0)
        ));

        Appointment pAppt = appointmentRepository.findById(pView.id()).orElseThrow();
        Appointment rAppt = appointmentRepository.findById(rView.id()).orElseThrow();
        Appointment aAppt = appointmentRepository.findById(aView.id()).orElseThrow();

        assertEquals(60, pAppt.getDurationMinutes());
        assertEquals(60, rAppt.getDurationMinutes());
        assertEquals(60, aAppt.getDurationMinutes());

        assertEquals(LocalTime.of(9, 0), pAppt.getExpectedEndTime());
        assertEquals(LocalTime.of(10, 0), rAppt.getExpectedEndTime());
        assertEquals(LocalTime.of(11, 0), aAppt.getExpectedEndTime());

        assertNotNull(pAppt.getDoctor());
        assertNotNull(rAppt.getDoctor(), "LE_TAN legacy booking must auto-assign doctor like Patient");
        assertNotNull(aAppt.getDoctor(), "ADMIN legacy booking must auto-assign doctor like Patient");

        // Resource Engine Branch 2 slots() parity between Portal and Reception (ROLE-HIGH-03)
        List<LocalTime> portalReSlots = portalAppointmentService.slots(
                patientSession, BRANCH_2_RESOURCE_ENGINE, tomorrow, PreferredSession.MORNING, null, SVC_30M, null
        ).stream().map(PortalAppointmentService.SlotOption::time).toList();
        List<LocalTime> adminReSlots = receptionAppointmentService.slots(
                adminSession, BRANCH_2_RESOURCE_ENGINE, tomorrow, PreferredSession.MORNING, null, SVC_30M, null
        ).stream().map(ReceptionAppointmentService.SlotOption::time).toList();
        assertEquals(portalReSlots, adminReSlots,
                "ROLE-HIGH-03: ReceptionAppointmentService.slots() must apply ResourceAvailabilityService filter identically to Portal");
    }

    // =========================================================================
    // T05: Doctor on approved leave (bk_doc_b1_leave, staff 5 on TODAY+1) rejected for ALL 3 roles
    // =========================================================================
    @Test
    @DisplayName("T05: Doctor on approved leave (staff 5 on TODAY+1) is rejected for PATIENT, LE_TAN, and ADMIN")
    void t05_doctorOnApprovedLeave_rejectedForAllThreeRoles() {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession adminSession = sessionFor(adminUser);

        ResponseStatusException pEx = assertThrows(ResponseStatusException.class, () ->
                portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                        profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                        DOCTOR_ON_LEAVE_B1, SVC_30M, "Book leave doctor", UUID.randomUUID().toString(), LocalTime.of(9, 0), false
                )));
        assertTrue(pEx.getStatusCode().is4xxClientError());

        ResponseStatusException rEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                        DOCTOR_ON_LEAVE_B1, SVC_30M, "Recep leave doctor", LocalTime.of(9, 0)
                )));
        assertTrue(rEx.getStatusCode().is4xxClientError());

        ResponseStatusException aEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdC, tomorrow, PreferredSession.MORNING,
                        DOCTOR_ON_LEAVE_B1, SVC_30M, "Admin leave doctor", LocalTime.of(9, 0)
                )));
        assertEquals(HttpStatus.CONFLICT, aEx.getStatusCode(),
                "ADMIN must also be blocked from booking a doctor on approved leave");
    }

    // =========================================================================
    // T06: Doctor/branch at full capacity (branchCap=1, doctorCap=1) rejected for ALL 3 roles
    // =========================================================================
    @Test
    @DisplayName("T06: Full capacity (branchCap=1, doctorCap=1) rejected for PATIENT, LE_TAN, and ADMIN")
    void t06_fullCapacity_rejectedForAllThreeRolesIncludingAdmin() {
        BranchSessionPoliciesVO original = setBranchDateCapacity(BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING, 1, 1);
        try {
            MockHttpSession patientSession = sessionFor(patientUserA);
            MockHttpSession recepSession = sessionFor(recepUserB1);
            MockHttpSession adminSession = sessionFor(adminUser);

            // Fill the single available slot (1/1)
            receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                    BRANCH_1_LEGACY, profileIdC, tomorrow, PreferredSession.MORNING,
                    null, SVC_30M, "Fill capacity 1/1", LocalTime.of(8, 30)
            ));

            ResponseStatusException pEx = assertThrows(ResponseStatusException.class, () ->
                    portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                            profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "Over cap patient", UUID.randomUUID().toString(), LocalTime.of(9, 30), false
                    )));
            assertEquals(HttpStatus.CONFLICT, pEx.getStatusCode());

            ResponseStatusException rEx = assertThrows(ResponseStatusException.class, () ->
                    receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                            BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "Over cap recep", LocalTime.of(9, 30)
                    )));
            assertEquals(HttpStatus.CONFLICT, rEx.getStatusCode());

            ResponseStatusException aEx = assertThrows(ResponseStatusException.class, () ->
                    receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                            BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "Over cap admin", LocalTime.of(9, 30)
                    )));
            assertEquals(HttpStatus.CONFLICT, aEx.getStatusCode(),
                    "ADMIN must NOT bypass branch/doctor session capacity limits");
        } finally {
            restoreBranchPolicies(BRANCH_1_LEGACY, original);
        }
    }

    // =========================================================================
    // T07: Resource unavailable / inactive room or chair (Branch 2 Resource Engine)
    // =========================================================================
    @Test
    @DisplayName("T07: Unavailable/inactive rooms & chairs on Branch 2 (RE) rejected for ALL 3 roles")
    void t07_resourceUnavailable_branch2ResourceEngine_rejectedForAllThreeRoles() {
        List<ClinicResource> b2Rooms = clinicResourceRepository
                .findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(BRANCH_2_RESOURCE_ENGINE, ClinicResourceType.ROOM);
        List<ClinicResource> b2Chairs = clinicResourceRepository
                .findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(BRANCH_2_RESOURCE_ENGINE, ClinicResourceType.DENTAL_CHAIR);
        assertFalse(b2Rooms.isEmpty(), "Branch 2 must have seeded rooms");

        Map<Long, RoomStatus> origRoomStatuses = new HashMap<>();
        Map<Long, ChairStatus> origChairStatuses = new HashMap<>();
        try {
            for (ClinicResource r : b2Rooms) {
                origRoomStatuses.put(r.getResourceId(), r.getRoomStatus());
                r.setRoomStatus(RoomStatus.INACTIVE);
                clinicResourceRepository.saveAndFlush(r);
            }
            for (ClinicResource c : b2Chairs) {
                origChairStatuses.put(c.getResourceId(), c.getChairStatus());
                c.setChairStatus(ChairStatus.MAINTENANCE);
                clinicResourceRepository.saveAndFlush(c);
            }

            MockHttpSession patientSession = sessionFor(patientUserA);
            MockHttpSession adminSession = sessionFor(adminUser);

            // Patient on Branch 2 RE -> rejected (409)
            ResponseStatusException pEx = assertThrows(ResponseStatusException.class, () ->
                    portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                            profileIdA, BRANCH_2_RESOURCE_ENGINE, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "No room patient", UUID.randomUUID().toString(), LocalTime.of(9, 0), false
                    )));
            assertEquals(HttpStatus.CONFLICT, pEx.getStatusCode());

            // Admin on Branch 2 RE -> rejected (409)
            ResponseStatusException aEx = assertThrows(ResponseStatusException.class, () ->
                    receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                            BRANCH_2_RESOURCE_ENGINE, profileIdB, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "No room admin", LocalTime.of(9, 0)
                    )));
            assertEquals(HttpStatus.CONFLICT, aEx.getStatusCode());

            // Receptionist on Branch 2 (either 403 branch scope or 409 resource unavailable if B2 recep exists)
            User recepB2 = userRepository.findByUsername("bk_recep_b2_a").orElse(recepUserB1);
            MockHttpSession recepSession = sessionFor(recepB2);
            ResponseStatusException rEx = assertThrows(ResponseStatusException.class, () ->
                    receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                            BRANCH_2_RESOURCE_ENGINE, profileIdC, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "No room recep", LocalTime.of(9, 0)
                    )));
            assertTrue(rEx.getStatusCode().is4xxClientError());
        } finally {
            for (ClinicResource r : b2Rooms) {
                ClinicResource managed = clinicResourceRepository.findById(r.getResourceId()).orElseThrow();
                managed.setRoomStatus(origRoomStatuses.get(r.getResourceId()));
                clinicResourceRepository.saveAndFlush(managed);
            }
            for (ClinicResource c : b2Chairs) {
                ClinicResource managed = clinicResourceRepository.findById(c.getResourceId()).orElseThrow();
                managed.setChairStatus(origChairStatuses.get(c.getResourceId()));
                clinicResourceRepository.saveAndFlush(managed);
            }
        }
    }

    // =========================================================================
    // T08: Out-of-hours / past date rejected for ALL 3 roles (including ADMIN)
    // =========================================================================
    @Test
    @DisplayName("T08: Past date and out-of-hours time rejected for PATIENT, LE_TAN, and ADMIN")
    void t08_outOfHoursAndPastDate_rejectedForAllThreeRolesIncludingAdmin() {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession adminSession = sessionFor(adminUser);
        LocalDate yesterday = today.minusDays(1);

        // Past date
        assertThrows(ResponseStatusException.class, () ->
                portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                        profileIdA, BRANCH_1_LEGACY, yesterday, PreferredSession.MORNING,
                        null, SVC_30M, "Past patient", UUID.randomUUID().toString(), LocalTime.of(9, 0), false
                )));
        assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdB, yesterday, PreferredSession.MORNING,
                        null, SVC_30M, "Past recep", LocalTime.of(9, 0)
                )));
        assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdC, yesterday, PreferredSession.MORNING,
                        null, SVC_30M, "Past admin", LocalTime.of(9, 0)
                )));

        // Out-of-hours (23:00 inside MORNING session)
        assertThrows(ResponseStatusException.class, () ->
                portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                        profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "OOH patient", UUID.randomUUID().toString(), LocalTime.of(23, 0), false
                )));
        assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "OOH recep", LocalTime.of(23, 0)
                )));
        assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdC, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "OOH admin", LocalTime.of(23, 0)
                )));
    }

    // =========================================================================
    // T09: Inactive service (SVC-INACT, id=5) AND ServiceType.PRODUCT (SVC-PROD, id=6)
    // =========================================================================
    @Test
    @DisplayName("T09: Inactive service (id=5) and PRODUCT service (id=6) rejected for ALL 3 roles")
    void t09_inactiveServiceAndProductService_rejectedForAllThreeRoles() {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession adminSession = sessionFor(adminUser);

        for (Long badServiceId : List.of(SVC_INACTIVE, SVC_PRODUCT)) {
            ResponseStatusException pEx = assertThrows(ResponseStatusException.class, () ->
                    portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                            profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                            null, badServiceId, "Bad svc patient", UUID.randomUUID().toString(), LocalTime.of(9, 0), false
                    )), "Patient must reject serviceId=" + badServiceId);
            assertEquals(HttpStatus.BAD_REQUEST, pEx.getStatusCode());

            ResponseStatusException rEx = assertThrows(ResponseStatusException.class, () ->
                    receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                            BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                            null, badServiceId, "Bad svc recep", LocalTime.of(9, 0)
                    )), "LE_TAN must reject serviceId=" + badServiceId);
            assertEquals(HttpStatus.BAD_REQUEST, rEx.getStatusCode());

            ResponseStatusException aEx = assertThrows(ResponseStatusException.class, () ->
                    receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                            BRANCH_1_LEGACY, profileIdC, tomorrow, PreferredSession.MORNING,
                            null, badServiceId, "Bad svc admin", LocalTime.of(9, 0)
                    )), "ADMIN must reject serviceId=" + badServiceId);
            assertEquals(HttpStatus.BAD_REQUEST, aEx.getStatusCode());
        }
    }

    // =========================================================================
    // T10: Missing required fields / invalid durationMinutes override
    // =========================================================================
    @Test
    @DisplayName("T10: Missing required fields and invalid/overridden durationMinutes rejected cleanly for ALL 3 roles")
    void t10_missingRequiredFieldsAndInvalidDurationOverride_rejectedCleanlyForAllThreeRoles() throws Exception {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession adminSession = sessionFor(adminUser);

        // Missing required fields via REST API -> 400 BAD_REQUEST for all 3 roles
        mockMvc.perform(post("/portal/appointments/api")
                        .session(patientSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"profileId\":null,\"branchId\":null,\"date\":null,\"session\":null,\"requestKey\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/reception/appointments/api")
                        .session(recepSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":null,\"profileId\":null,\"date\":null}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/reception/appointments/api")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":null,\"profileId\":null,\"date\":null}"))
                .andExpect(status().isBadRequest());

        // Out-of-bounds durationMinutes override (10m < 15m) -> 400 BAD_REQUEST
        ResponseStatusException lowDurEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "Low duration", LocalTime.of(9, 0),
                        null, null, null, null, false, null,
                        null, null, null, null, null, null, false, 10
                )));
        assertEquals(HttpStatus.BAD_REQUEST, lowDurEx.getStatusCode());

        // ROLE-HIGH-02: When serviceId != null (SVC_30M = 30m), client durationMinutes override (90m) must NOT override service duration
        var created = receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Duration override probe", LocalTime.of(9, 0),
                null, null, null, null, false, null,
                null, null, null, null, null, null, false, 90
        ));
        assertEquals(30, created.durationMinutes(),
                "ROLE-HIGH-02: When serviceId is specified, persisted duration must match service duration (30m), not client override (90m)");
    }

    // =========================================================================
    // T11: Duplicate/overlapping appointment rejected + COMPLETED does not falsely conflict
    // =========================================================================
    @Test
    @DisplayName("T11: Duplicate same-day appointment rejected for ALL 3 roles; COMPLETED does NOT falsely conflict")
    void t11_duplicateAppointmentRejectedForAllRoles_andCompletedDoesNotConflict() {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession adminSession = sessionFor(adminUser);

        var first = portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "First booking", UUID.randomUUID().toString(), LocalTime.of(9, 0), false
        ));

        // Duplicate for same patient -> 409 for all 3 roles
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () ->
                portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                        profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "Dup patient", UUID.randomUUID().toString(), LocalTime.of(10, 0), false
                ))).getStatusCode());

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "Dup recep", LocalTime.of(10, 0)
                ))).getStatusCode());

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "Dup admin", LocalTime.of(10, 0)
                ))).getStatusCode());

        // Mark first appointment COMPLETED -> must NOT cause false conflict
        jdbcTemplate.update("UPDATE appointments SET status = 'COMPLETED' WHERE appointment_id = ?", first.id());

        var second = receptionAppointmentService.create(adminSession, new ReceptionAppointmentService.CreateRequest(
                BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "After completed", LocalTime.of(10, 0)
        ));
        List<AppointmentConflictDetectionService.Conflict> conflicts = conflictDetectionService.detectConflicts(second.id());
        assertTrue(conflicts.stream().noneMatch(c -> "DUPLICATE_PATIENT_APPOINTMENT".equals(c.code())),
                "COMPLETED appointment must NOT trigger DUPLICATE_PATIENT_APPOINTMENT conflict");
    }

    // =========================================================================
    // T12: Repeated submit with same requestKey (Idempotency) for BOTH Patient AND Staff
    // =========================================================================
    @Test
    @DisplayName("T12: Repeated submit with same requestKey replays identically for Patient, LE_TAN, and ADMIN")
    void t12_idempotencyRepeatedSubmit_patientAndStaff() throws Exception {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession adminSession = sessionFor(adminUser);

        // 1. Patient idempotency
        String patientKey = UUID.randomUUID().toString();
        var pReq = new PortalAppointmentService.BookingRequest(
                profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Idempotent patient", patientKey, LocalTime.of(8, 30), false
        );
        var pFirst = portalAppointmentService.book(patientSession, pReq);
        var pReplay = portalAppointmentService.book(patientSession, pReq);
        assertEquals(pFirst.id(), pReplay.id());
        assertEquals(pFirst.code(), pReplay.code());

        // 2. Receptionist (LE_TAN) idempotency via REST JSON with requestKey (ROLE-CRIT-03)
        String recepKey = UUID.randomUUID().toString();
        String recepBody = objectMapper.writeValueAsString(Map.of(
                "branchId", BRANCH_1_LEGACY,
                "profileId", profileIdB,
                "date", tomorrow.toString(),
                "session", "MORNING",
                "serviceId", SVC_30M,
                "symptoms", "Idempotent recep",
                "expectedTime", "09:30",
                "requestKey", recepKey
        ));
        MvcResult rRes1 = mockMvc.perform(post("/reception/appointments/api")
                        .session(recepSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recepBody))
                .andExpect(status().is2xxSuccessful())
                .andReturn();
        MvcResult rRes2 = mockMvc.perform(post("/reception/appointments/api")
                        .session(recepSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recepBody))
                .andExpect(status().is2xxSuccessful())
                .andReturn();

        JsonNode rJson1 = objectMapper.readTree(rRes1.getResponse().getContentAsString());
        JsonNode rJson2 = objectMapper.readTree(rRes2.getResponse().getContentAsString());
        assertEquals(rJson1.get("id").asLong(), rJson2.get("id").asLong(),
                "ROLE-CRIT-03: Repeated LE_TAN submit with same requestKey must replay same appointment ID");

        // 3. Admin idempotency via REST JSON with requestKey on Branch 2 Resource Engine
        StaffEmploymentProfileVO origStaff8 = grantStaffServicePermission(STAFF_DOC_B2, BRANCH_2_RESOURCE_ENGINE, SVC_30M);
        try {
            String adminKey = UUID.randomUUID().toString();
            String adminBody = objectMapper.writeValueAsString(Map.of(
                    "branchId", BRANCH_2_RESOURCE_ENGINE,
                    "profileId", profileIdC,
                    "date", tomorrow.toString(),
                    "session", "MORNING",
                    "serviceId", SVC_30M,
                    "symptoms", "Idempotent admin RE",
                    "expectedTime", "09:30",
                    "requestKey", adminKey
            ));
            MvcResult aRes1 = mockMvc.perform(post("/reception/appointments/api")
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(adminBody))
                    .andExpect(status().is2xxSuccessful())
                    .andReturn();
            MvcResult aRes2 = mockMvc.perform(post("/reception/appointments/api")
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(adminBody))
                    .andExpect(status().is2xxSuccessful())
                    .andReturn();

            JsonNode aJson1 = objectMapper.readTree(aRes1.getResponse().getContentAsString());
            JsonNode aJson2 = objectMapper.readTree(aRes2.getResponse().getContentAsString());
            assertEquals(aJson1.get("id").asLong(), aJson2.get("id").asLong(),
                    "ROLE-CRIT-03: Repeated ADMIN submit with same requestKey on RE branch must replay same appointment ID");
        } finally {
            restoreStaffEmploymentProfile(STAFF_DOC_B2, origStaff8);
        }
    }

    // =========================================================================
    // T13: Concurrent booking at exact same slot by 2 threads (1 winner, 0 double-booking)
    // =========================================================================
    @Test
    @DisplayName("T13: Concurrent booking (Patient vs Receptionist, and 2 Staff) -> exactly 1 winner, 0 double-booking")
    void t13_concurrentBookingExactSameSlot_exactlyOneWinnerZeroDoubleBooking() throws Exception {
        BranchSessionPoliciesVO original = setBranchDateCapacity(BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING, 1, 1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            // Part A: Patient vs Receptionist racing for the single 09:00 slot
            CyclicBarrier barrierA = new CyclicBarrier(2);
            AtomicInteger winsA = new AtomicInteger();
            AtomicInteger rejectsA = new AtomicInteger();

            Callable<Void> patientTask = () -> {
                barrierA.await(5, TimeUnit.SECONDS);
                try {
                    portalAppointmentService.book(sessionFor(patientUserA), new PortalAppointmentService.BookingRequest(
                            profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "Concurrent patient", UUID.randomUUID().toString(), LocalTime.of(9, 0), false
                    ));
                    winsA.incrementAndGet();
                } catch (Exception ex) {
                    rejectsA.incrementAndGet();
                }
                return null;
            };

            Callable<Void> recepTask = () -> {
                barrierA.await(5, TimeUnit.SECONDS);
                try {
                    receptionAppointmentService.create(sessionFor(recepUserB1), new ReceptionAppointmentService.CreateRequest(
                            BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                            null, SVC_30M, "Concurrent recep", LocalTime.of(9, 0)
                    ));
                    winsA.incrementAndGet();
                } catch (Exception ex) {
                    rejectsA.incrementAndGet();
                }
                return null;
            };

            Future<Void> f1 = pool.submit(patientTask);
            Future<Void> f2 = pool.submit(recepTask);
            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);

            assertEquals(1, winsA.get(), "Exactly 1 winner expected between Patient and Receptionist");
            assertEquals(1, rejectsA.get(), "Exactly 1 loser expected between Patient and Receptionist");

            // Part B: 2 Staff (LE_TAN vs ADMIN) racing for single AFTERNOON 14:00 slot
            setBranchDateCapacity(BRANCH_1_LEGACY, tomorrow, PreferredSession.AFTERNOON, 1, 1);
            CyclicBarrier barrierB = new CyclicBarrier(2);
            AtomicInteger winsB = new AtomicInteger();
            AtomicInteger rejectsB = new AtomicInteger();

            Callable<Void> staffTask1 = () -> {
                barrierB.await(5, TimeUnit.SECONDS);
                try {
                    receptionAppointmentService.create(sessionFor(recepUserB1), new ReceptionAppointmentService.CreateRequest(
                            BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.AFTERNOON,
                            null, SVC_30M, "Concurrent staff 1", LocalTime.of(14, 0)
                    ));
                    winsB.incrementAndGet();
                } catch (Exception ex) {
                    rejectsB.incrementAndGet();
                }
                return null;
            };

            Callable<Void> staffTask2 = () -> {
                barrierB.await(5, TimeUnit.SECONDS);
                try {
                    receptionAppointmentService.create(sessionFor(adminUser), new ReceptionAppointmentService.CreateRequest(
                            BRANCH_1_LEGACY, profileIdC, tomorrow, PreferredSession.AFTERNOON,
                            null, SVC_30M, "Concurrent staff 2", LocalTime.of(14, 0)
                    ));
                    winsB.incrementAndGet();
                } catch (Exception ex) {
                    rejectsB.incrementAndGet();
                }
                return null;
            };

            Future<Void> f3 = pool.submit(staffTask1);
            Future<Void> f4 = pool.submit(staffTask2);
            f3.get(15, TimeUnit.SECONDS);
            f4.get(15, TimeUnit.SECONDS);

            assertEquals(1, winsB.get(), "Exactly 1 winner expected between LE_TAN and ADMIN");
            assertEquals(1, rejectsB.get(), "Exactly 1 loser expected between LE_TAN and ADMIN");
        } finally {
            pool.shutdownNow();
            restoreBranchPolicies(BRANCH_1_LEGACY, original);
        }
    }

    // =========================================================================
    // T14: Security & RBAC
    // =========================================================================
    @Test
    @DisplayName("T14: Security & RBAC (IDOR, LE_TAN manual doctor, readonly write 403, foreign branch 403, internalNote privacy)")
    void t14_securityAndRbac_allFiveChecks() {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);
        MockHttpSession readonlySession = sessionFor(readonlyUserB1);
        Long activeDocB1 = findActiveDoctorForBranch(BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING);

        // (a) Patient passing another patient's profileId -> 403 or 404
        ResponseStatusException idorEx = assertThrows(ResponseStatusException.class, () ->
                portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                        profileIdB, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "IDOR attempt", UUID.randomUUID().toString(), LocalTime.of(9, 0), false
                )));
        assertTrue(idorEx.getStatusCode() == HttpStatus.FORBIDDEN || idorEx.getStatusCode() == HttpStatus.NOT_FOUND,
                "Cross-patient IDOR must return 403/404, got " + idorEx.getStatusCode());

        // (b) LE_TAN passing explicit doctorId -> 403 FORBIDDEN
        ResponseStatusException manualDocEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                        activeDocB1, SVC_30M, "LE_TAN manual doctor", LocalTime.of(9, 0)
                )));
        assertEquals(HttpStatus.FORBIDDEN, manualDocEx.getStatusCode());

        // (c) bk_readonly_b1 (APPOINTMENT_VIEW only) calling create / confirm / cancel -> 403 FORBIDDEN (ROLE-CRIT-02)
        ResponseStatusException roCreateEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(readonlySession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_1_LEGACY, profileIdB, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "Readonly create", LocalTime.of(9, 0)
                )));
        assertEquals(HttpStatus.FORBIDDEN, roCreateEx.getStatusCode(),
                "ROLE-CRIT-02: Read-only user must be blocked with 403 on create()");

        var pendingAppt = portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Target for readonly probe", UUID.randomUUID().toString(), LocalTime.of(9, 30), false
        ));
        ResponseStatusException roConfirmEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.confirm(readonlySession, pendingAppt.id(),
                        new ReceptionAppointmentService.ConfirmRequest(null)));
        assertEquals(HttpStatus.FORBIDDEN, roConfirmEx.getStatusCode(),
                "ROLE-CRIT-02: Read-only user must be blocked with 403 on confirm()");

        ResponseStatusException roCancelEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.cancel(readonlySession, pendingAppt.id(),
                        new ReceptionAppointmentService.CancelRequest("Khác", "Readonly cancel")));
        assertEquals(HttpStatus.FORBIDDEN, roCancelEx.getStatusCode(),
                "ROLE-CRIT-02: Read-only user must be blocked with 403 on cancel()");

        // (d) LE_TAN (Branch 1) passing foreign branchId = 2 -> 403 FORBIDDEN
        ResponseStatusException foreignBranchEx = assertThrows(ResponseStatusException.class, () ->
                receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                        BRANCH_2_RESOURCE_ENGINE, profileIdB, tomorrow, PreferredSession.MORNING,
                        null, SVC_30M, "Foreign branch", LocalTime.of(9, 0)
                )));
        assertEquals(HttpStatus.FORBIDDEN, foreignBranchEx.getStatusCode());

        // (e) Patient portal detail MUST NOT leak internalNote (ROLE-CRIT-01)
        portalAppointmentService.cancel(patientSession, pendingAppt.id(),
                new PortalAppointmentService.CancelRequest("Đổi lịch để test internalNote"));
        var staffBooked = receptionAppointmentService.create(recepSession, new ReceptionAppointmentService.CreateRequest(
                BRANCH_1_LEGACY, profileIdA, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Đau răng cửa", LocalTime.of(9, 30),
                null, null, null, null, false, "CONFIDENTIAL_INTERNAL_NOTE_T14"
        ));
        var portalDetail = portalAppointmentService.detail(patientSession, staffBooked.id());
        String sym = portalDetail.appointment().symptoms() != null ? portalDetail.appointment().symptoms() : "";
        assertFalse(sym.contains("CONFIDENTIAL_INTERNAL_NOTE_T14"),
                "ROLE-CRIT-01: Portal detail must not expose internalNote");
        assertFalse(sym.contains("[Ghi chú:"),
                "ROLE-CRIT-01: Portal detail must not contain '[Ghi chú:'");
    }

    // =========================================================================
    // T15: Database round-trip verification after save (Portal & Reception APIs)
    // =========================================================================
    @Test
    @DisplayName("T15: DB round-trip verification of appointments row, scheduling_snapshot_json, and Portal/Reception APIs")
    void t15_databaseRoundTripVerification_readableViaPortalAndReceptionApis() throws Exception {
        MockHttpSession patientSession = sessionFor(patientUserA);
        MockHttpSession recepSession = sessionFor(recepUserB1);

        var created = portalAppointmentService.book(patientSession, new PortalAppointmentService.BookingRequest(
                profileIdA, BRANCH_1_LEGACY, tomorrow, PreferredSession.MORNING,
                null, SVC_30M, "Round-trip DB check", UUID.randomUUID().toString(), LocalTime.of(10, 0), false
        ));

        Map<String, Object> dbRow = jdbcTemplate.queryForMap(
                "SELECT appointment_code, status, source, expected_time, expected_end_time, scheduling_snapshot_json "
                        + "FROM appointments WHERE appointment_id = ?",
                created.id()
        );
        assertEquals(created.code(), dbRow.get("appointment_code"));
        assertEquals("PENDING", dbRow.get("status"));
        assertEquals("ONLINE", dbRow.get("source"));
        assertNotNull(dbRow.get("expected_time"));
        assertNotNull(dbRow.get("expected_end_time"));
        String snapshotJson = String.valueOf(dbRow.get("scheduling_snapshot_json"));
        JsonNode snap = objectMapper.readTree(snapshotJson);
        assertEquals("MORNING", snap.get("session").asText());
        assertEquals(30, snap.get("durationMinutes").asInt());

        // Readable via Portal REST API
        MvcResult portalRes = mockMvc.perform(get("/portal/appointments/api/" + created.id())
                        .session(patientSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode portalNode = objectMapper.readTree(portalRes.getResponse().getContentAsString());
        assertEquals(created.code(), portalNode.path("appointment").path("code").asText());
        assertEquals("PENDING", portalNode.path("appointment").path("status").asText());

        // Readable via Reception REST API
        MvcResult recepRes = mockMvc.perform(get("/reception/appointments/api/" + created.id())
                        .session(recepSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode recepNode = objectMapper.readTree(recepRes.getResponse().getContentAsString());
        assertEquals(created.code(), recepNode.path("appointment").path("code").asText());
        assertEquals("ONLINE", recepNode.path("appointment").path("source").asText());
    }
}
