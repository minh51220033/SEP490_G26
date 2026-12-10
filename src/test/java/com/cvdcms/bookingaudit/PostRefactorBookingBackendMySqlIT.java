package com.cvdcms.bookingaudit;

import com.cvdcms.controller.PublicBookingRestController;
import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.AppointmentSource;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.repository.AppointmentRepository;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.ServiceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.SystemAuditLogRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.repository.VisitRepository;
import com.cvdcms.service.AppointmentConflictDetectionService;
import com.cvdcms.service.AppointmentOverlapService;
import com.cvdcms.service.AppointmentPolicyService;
import com.cvdcms.service.PortalAppointmentService;
import com.cvdcms.service.PublicBookingRateLimiter;
import com.cvdcms.service.ReceptionAppointmentService;
import com.cvdcms.service.ReceptionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real MySQL 8.0 Integration & Defect Probe Suite for Booking Backend (Agent 1 - booking-qa).
 * Runs exclusively against isolated test database `cv_dcms_booking_e2e_test` (port 3307).
 *
 * Seeded baseline IDs (from booking_e2e_test_seed.sql):
 * - Branches: 1=HN (Legacy), 2=HCM (Resource Engine), 3=INACTIVE
 * - Services: 1=SVC-30 (30m), 2=SVC-60 (60m), 3=SVC-60-EST, 4=XRAY, 5=INACTIVE, 6=PRODUCT
 * - Users: 1=admin, 2=recep_b1_a, 3=recep_b1_b, 4=recep_b2, 5=doc_b1_avail, 6=doc_b1_leave,
 *          7=doc_b1_busy, 8=doc_b1_unassigned, 9=doc_b2_res, 10=readonly_b1,
 *          11=patient_a, 12=patient_b, 13=patient_incomp, 14=patient_b2, 15..18=pat_conc1..4
 * - Staff: 4=doc_b1_avail, 5=doc_b1_leave, 6=doc_b1_busy, 7=doc_b1_unassigned, 8=doc_b2_res
 * - Patients: 1=pat_a (u11), 2=pat_b (u12), 3=pat_incomp (u13), 4=pat_b2 (u14), 5..8=conc1..4 (u15..18)
 */
@SpringBootTest
@ActiveProfiles("booking-e2e-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
public class PostRefactorBookingBackendMySqlIT {

    private static final ZoneId CLINIC_ZONE = AppointmentPolicyService.CLINIC_ZONE;

    @Autowired private PortalAppointmentService portalAppointmentService;
    @Autowired private ReceptionAppointmentService receptionAppointmentService;
    @Autowired private PublicBookingRestController publicBookingRestController;
    @Autowired private ReceptionService receptionService;
    @Autowired private AppointmentConflictDetectionService conflictDetectionService;
    @Autowired private AppointmentOverlapService overlapService;
    @Autowired private PublicBookingRateLimiter rateLimiter;

    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private VisitRepository visitRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private PatientProfileRepository patientProfileRepository;
    @Autowired private StaffProfileRepository staffProfileRepository;
    @Autowired private ServiceRepository serviceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private SystemAuditLogRepository auditLogRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final Set<Long> createdAppointmentIds = ConcurrentHashMap.newKeySet();
    private final Map<Long, String> originalBranchSessionPolicies = new ConcurrentHashMap<>();
    private final Map<Long, String> originalStaffEmploymentProfiles = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        createdAppointmentIds.clear();
        originalBranchSessionPolicies.clear();
        originalStaffEmploymentProfiles.clear();
        rateLimiter.clear();
        receptionService.setClock(Clock.system(CLINIC_ZONE));
    }

    @AfterEach
    void tearDown() {
        receptionService.setClock(Clock.system(CLINIC_ZONE));
        rateLimiter.clear();

        // Restore any branch session_policies_json modified during capacity tests
        for (Map.Entry<Long, String> entry : originalBranchSessionPolicies.entrySet()) {
            jdbcTemplate.update(
                    "UPDATE branches SET session_policies_json = ? WHERE branch_id = ?",
                    entry.getValue(), entry.getKey()
            );
        }
        // Restore any staff employment_profile_json modified during Resource Engine tests
        for (Map.Entry<Long, String> entry : originalStaffEmploymentProfiles.entrySet()) {
            jdbcTemplate.update(
                    "UPDATE staff_profiles SET employment_profile_json = ? WHERE staff_id = ?",
                    entry.getValue(), entry.getKey()
            );
        }

        // Also capture any newly created appointments (> seeded max ID 6) just in case
        List<Long> extraIds = jdbcTemplate.queryForList(
                "SELECT appointment_id FROM appointments WHERE appointment_id > 6", Long.class);
        createdAppointmentIds.addAll(extraIds);

        if (!createdAppointmentIds.isEmpty()) {
            String inClause = createdAppointmentIds.stream()
                    .map(String::valueOf)
                    .collect(Collectors.joining(","));

            jdbcTemplate.update(
                    "DELETE FROM queue_tickets WHERE visit_id IN (SELECT visit_id FROM visits WHERE appointment_id IN (" + inClause + "))");
            jdbcTemplate.update(
                    "DELETE FROM visits WHERE appointment_id IN (" + inClause + ")");
            jdbcTemplate.update(
                    "DELETE FROM crm_tasks WHERE appointment_id IN (" + inClause + ")");
            jdbcTemplate.update(
                    "DELETE FROM audit_logs WHERE entity_type = 'APPOINTMENT' AND entity_id IN (" + inClause + ")");
            jdbcTemplate.update(
                    "DELETE FROM appointments WHERE appointment_id IN (" + inClause + ")");
        }
    }

    private MockHttpSession sessionForUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Seeded user not found: " + userId));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);
        return session;
    }

    private LocalDate tomorrow() {
        return LocalDate.now(CLINIC_ZONE).plusDays(1);
    }

    private LocalDate dayAfterTomorrow() {
        return LocalDate.now(CLINIC_ZONE).plusDays(2);
    }

    private void setBranchDateCapacity(Long branchId, LocalDate date, PreferredSession session, int branchCap, int doctorCap) {
        originalBranchSessionPolicies.computeIfAbsent(branchId, id ->
                jdbcTemplate.queryForObject("SELECT session_policies_json FROM branches WHERE branch_id = ?", String.class, id));
        String updatedJson = jdbcTemplate.queryForObject(
                "SELECT JSON_SET(session_policies_json, '$.datePolicies', JSON_ARRAY(JSON_OBJECT('appointmentDate', ?, 'preferredSession', ?, 'branchCapacity', ?, 'doctorCapacity', ?))) FROM branches WHERE branch_id = ?",
                String.class,
                date.toString(), session.name(), branchCap, doctorCap, branchId
        );
        jdbcTemplate.update("UPDATE branches SET session_policies_json = ? WHERE branch_id = ?", updatedJson, branchId);
    }

    // =========================================================================
    // TEST 01: VALID BOOKING & PERSISTENCE
    // =========================================================================

    @Test
    @DisplayName("TEST 01a: Valid Portal booking persists Appointment, expectedEndTime, schedulingSnapshot, and AuditLog")
    void test01a_validPortalBookingPersistsAppointmentAndAudit() {
        MockHttpSession session = sessionForUser(11L); // bk_patient_a (profileId = 1)
        String reqKey = UUID.randomUUID().toString();

        var req = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                4L, 1L, "Đau răng hàm dưới", reqKey, LocalTime.of(9, 0), false
        );
        PortalAppointmentService.AppointmentView view = portalAppointmentService.book(session, req);
        assertNotNull(view.id());
        createdAppointmentIds.add(view.id());

        assertEquals(AppointmentStatus.PENDING, view.status());
        assertEquals(4L, view.requestedDoctorId());
        assertEquals(LocalTime.of(9, 0), view.expectedTime());
        assertEquals(30, view.durationMinutes());

        Appointment saved = appointmentRepository.findById(view.id()).orElseThrow();
        assertEquals(LocalTime.of(9, 30), saved.getExpectedEndTime());
        assertEquals(reqKey, saved.getRequestKey());
        assertTrue(Boolean.TRUE.equals(saved.getIsDoctorRequested()));
        assertFalse(auditLogRepository
                .findByEntityTableAndEntityIdOrderByCreatedAtAscLogIdAsc("APPOINTMENT", view.id())
                .isEmpty());
    }

    @Test
    @DisplayName("TEST 01b: Valid Portal booking with doctorId=null auto-assigns an available doctor")
    void test01b_validPortalAutoAssignBookingAssignsDoctor() {
        MockHttpSession session = sessionForUser(11L);
        var req = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                null, 1L, "Khám tổng quát", UUID.randomUUID().toString(), LocalTime.of(9, 30), false
        );
        PortalAppointmentService.AppointmentView view = portalAppointmentService.book(session, req);
        createdAppointmentIds.add(view.id());

        assertNotNull(view.requestedDoctorId(), "Auto-assign must populate an active scheduled doctor");
        Appointment saved = appointmentRepository.findById(view.id()).orElseThrow();
        assertFalse(Boolean.TRUE.equals(saved.getIsDoctorRequested()));
    }

    // =========================================================================
    // TEST 02: INVALID INPUTS, NON-EXISTENT PATIENT, INACTIVE/PRODUCT SERVICE, INVALID DOCTOR
    // =========================================================================

    @Test
    @DisplayName("TEST 02a: Missing required fields and invalid requestKey are rejected with 400")
    void test02a_missingFieldsAndInvalidRequestKeyRejected() {
        MockHttpSession patientSession = sessionForUser(11L);

        // Invalid non-UUID requestKey on Portal
        var badKeyReq = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                4L, 1L, "Test", "not-a-valid-uuid", LocalTime.of(9, 0), false
        );
        ResponseStatusException ex1 = assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(patientSession, badKeyReq));
        assertEquals(HttpStatus.BAD_REQUEST, ex1.getStatusCode());

        // Missing branchId on Public Booking
        PublicBookingRestController.QuickBookingForm missingBranch = new PublicBookingRestController.QuickBookingForm();
        missingBranch.setProfileId(1L);
        missingBranch.setAppointmentDate(tomorrow().toString());
        missingBranch.setPreferredSession("MORNING");
        ResponseEntity<Map<String, Object>> resp = publicBookingRestController.submitBooking(
                patientSession, new MockHttpServletRequest(), missingBranch);
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
    }

    @Test
    @DisplayName("TEST 02b: Non-existent patient and inactive branch are rejected")
    void test02b_nonExistentPatientAndInactiveBranchRejected() {
        MockHttpSession patientSession = sessionForUser(11L);

        // Non-existent patient profile
        var nonExistentProfile = new PortalAppointmentService.BookingRequest(
                999999L, 1L, tomorrow(), PreferredSession.MORNING,
                4L, 1L, null, UUID.randomUUID().toString(), LocalTime.of(9, 0), false
        );
        ResponseStatusException exProfile = assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(patientSession, nonExistentProfile));
        assertEquals(HttpStatus.NOT_FOUND, exProfile.getStatusCode());

        // Inactive branch (Branch 3 = BK-INACT)
        var inactiveBranch = new PortalAppointmentService.BookingRequest(
                1L, 3L, tomorrow(), PreferredSession.MORNING,
                null, 1L, null, UUID.randomUUID().toString(), LocalTime.of(9, 0), false
        );
        ResponseStatusException exBranch = assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(patientSession, inactiveBranch));
        assertEquals(HttpStatus.BAD_REQUEST, exBranch.getStatusCode());
    }

    @Test
    @DisplayName("TEST 02c [HIGH-04]: Inactive service and ServiceType.PRODUCT must be rejected on Portal & Reception")
    void test02c_inactiveServiceAndProductServiceRejected() {
        MockHttpSession patientSession = sessionForUser(11L);
        MockHttpSession recepSession = sessionForUser(2L); // bk_recep_b1_a

        // Inactive service (Service 5 = SVC-INACT) -> 400
        var inactiveSvcReq = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                4L, 5L, null, UUID.randomUUID().toString(), LocalTime.of(9, 0), false
        );
        ResponseStatusException exInact = assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(patientSession, inactiveSvcReq));
        assertEquals(HttpStatus.BAD_REQUEST, exInact.getStatusCode());

        // PRODUCT service (Service 6 = SVC-PROD) on Reception -> MUST be rejected (400), NOT booked!
        var productReq = new ReceptionAppointmentService.CreateRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                null, 6L, "Mua bàn chải", LocalTime.of(10, 0)
        );
        ResponseStatusException exProd = assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.create(recepSession, productReq),
                "HIGH-04: ReceptionAppointmentService.service() must reject ServiceType.PRODUCT");
        assertEquals(HttpStatus.BAD_REQUEST, exProd.getStatusCode());
    }

    @Test
    @DisplayName("TEST 02d: Wrong-branch doctor, on-leave doctor, and unassigned doctor are rejected")
    void test02d_wrongBranchOnLeaveAndUnassignedDoctorRejected() {
        MockHttpSession patientSession = sessionForUser(11L);

        // Wrong-branch doctor (Staff 8 belongs to Branch 2, booked at Branch 1)
        var wrongBranchDoc = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                8L, 1L, null, UUID.randomUUID().toString(), LocalTime.of(9, 0), false
        );
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(patientSession, wrongBranchDoc)).getStatusCode());

        // On-leave doctor (Staff 5 has APPROVED FULL_DAY leave on TODAY+1)
        var leaveDoc = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                5L, 1L, null, UUID.randomUUID().toString(), LocalTime.of(9, 0), false
        );
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(patientSession, leaveDoc)).getStatusCode());

        // Unassigned doctor (Staff 7 has 0 shifts)
        var unassignedDoc = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                7L, 1L, null, UUID.randomUUID().toString(), LocalTime.of(9, 0), false
        );
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(patientSession, unassignedDoc)).getStatusCode());
    }

    // =========================================================================
    // TEST 06: CONCURRENCY, IDEMPOTENCY & TRANSACTION ISOLATION
    // =========================================================================

    @Test
    @DisplayName("TEST 06a: Concurrent double-booking of same doctor & slot on MySQL 8 allows exactly 1 winner")
    void test06a_concurrentDoubleBookingSameDoctorAndSlotOnlyOneWins() throws Exception {
        LocalDate targetDate = dayAfterTomorrow();
        LocalTime targetSlot = LocalTime.of(10, 0);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<PortalAppointmentService.AppointmentView> task1 = () -> {
            MockHttpSession s = sessionForUser(15L); // pat_conc1 (profile 5)
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return portalAppointmentService.book(s, new PortalAppointmentService.BookingRequest(
                    5L, 1L, targetDate, PreferredSession.MORNING,
                    4L, 1L, "Conc 1", UUID.randomUUID().toString(), targetSlot, false));
        };
        Callable<PortalAppointmentService.AppointmentView> task2 = () -> {
            MockHttpSession s = sessionForUser(16L); // pat_conc2 (profile 6)
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return portalAppointmentService.book(s, new PortalAppointmentService.BookingRequest(
                    6L, 1L, targetDate, PreferredSession.MORNING,
                    4L, 1L, "Conc 2", UUID.randomUUID().toString(), targetSlot, false));
        };

        Future<PortalAppointmentService.AppointmentView> f1 = pool.submit(task1);
        Future<PortalAppointmentService.AppointmentView> f2 = pool.submit(task2);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        int successes = 0;
        int conflicts = 0;
        for (Future<PortalAppointmentService.AppointmentView> f : List.of(f1, f2)) {
            try {
                PortalAppointmentService.AppointmentView v = f.get(15, TimeUnit.SECONDS);
                createdAppointmentIds.add(v.id());
                successes++;
            } catch (Exception ex) {
                Throwable cause = ex.getCause();
                assertInstanceOf(ResponseStatusException.class, cause, "Unexpected failure: " + cause);
                assertEquals(HttpStatus.CONFLICT, ((ResponseStatusException) cause).getStatusCode());
                conflicts++;
            }
        }
        pool.shutdownNow();

        assertEquals(1, successes, "Exactly one concurrent booking should win");
        assertEquals(1, conflicts, "The losing concurrent booking must fail with 409 CONFLICT");
    }

    @Test
    @DisplayName("TEST 06b [CRITICAL-01]: Portal auto-assign idempotent retry (doctorId=null, same requestKey) must replay, not throw 409")
    void test06b_portalAutoAssignIdempotentRetryMustReplayNotConflict() {
        MockHttpSession session = sessionForUser(11L);
        String requestKey = UUID.randomUUID().toString();
        var req = new PortalAppointmentService.BookingRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                null, 1L, "Auto-assign retry test", requestKey, LocalTime.of(10, 0), false
        );

        PortalAppointmentService.AppointmentView first = portalAppointmentService.book(session, req);
        createdAppointmentIds.add(first.id());
        assertNotNull(first.requestedDoctorId());

        // Exact same payload retried (double-click / network timeout retry)
        PortalAppointmentService.AppointmentView replay = assertDoesNotThrow(
                () -> portalAppointmentService.book(session, req),
                "CRITICAL-01: Legitimate idempotent retry with doctorId=null must replay existing appointment instead of throwing 409"
        );
        assertEquals(first.id(), replay.id());
        assertEquals(first.code(), replay.code());
    }

    @Test
    @DisplayName("TEST 06c [CRITICAL-02]: cancel() must run at Isolation.READ_COMMITTED and concurrent cancel vs check-in must preserve state invariant")
    void test06c_cancelMustUseReadCommittedAndRespectConcurrentCheckIn() throws Exception {
        // 1. Verify @Transactional(isolation = READ_COMMITTED) on both cancel() methods
        Method portalCancel = PortalAppointmentService.class.getMethod(
                "cancel", jakarta.servlet.http.HttpSession.class, Long.class, PortalAppointmentService.CancelRequest.class);
        Transactional portalTx = portalCancel.getAnnotation(Transactional.class);
        assertNotNull(portalTx, "CRITICAL-02: PortalAppointmentService.cancel() must declare @Transactional(isolation = READ_COMMITTED)");
        assertEquals(Isolation.READ_COMMITTED, portalTx.isolation(),
                "CRITICAL-02: PortalAppointmentService.cancel() must use Isolation.READ_COMMITTED to prevent MySQL REPEATABLE READ stale snapshot");

        Method recepCancel = ReceptionAppointmentService.class.getMethod(
                "cancel", jakarta.servlet.http.HttpSession.class, Long.class, ReceptionAppointmentService.CancelRequest.class);
        Transactional recepTx = recepCancel.getAnnotation(Transactional.class);
        assertNotNull(recepTx, "CRITICAL-02: ReceptionAppointmentService.cancel() must declare @Transactional(isolation = READ_COMMITTED)");
        assertEquals(Isolation.READ_COMMITTED, recepTx.isolation(),
                "CRITICAL-02: ReceptionAppointmentService.cancel() must use Isolation.READ_COMMITTED");

        // 2. Concurrent execution on real MySQL 8: Portal cancel vs Reception check-in
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        Instant fixedNineAm = today.atTime(9, 0).atZone(CLINIC_ZONE).toInstant();
        receptionService.setClock(Clock.fixed(fixedNineAm, CLINIC_ZONE));

        Appointment appt = new Appointment();
        appt.setAppointmentCode("LH-RACE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        appt.setBranch(branchRepository.findById(1L).orElseThrow());
        appt.setPatientProfile(patientProfileRepository.findById(5L).orElseThrow());
        appt.setDoctor(staffProfileRepository.findById(4L).orElseThrow());
        appt.setService(serviceRepository.findById(1L).orElseThrow());
        appt.setAppointmentDate(today);
        appt.setPreferredSession(PreferredSession.MORNING);
        appt.setExpectedTime(LocalTime.of(9, 0));
        appt.setDurationMinutes(30);
        appt.syncExpectedEndTime();
        appt.setSource(AppointmentSource.ONLINE);
        appt.setStatus(AppointmentStatus.CONFIRMED);
        appt = appointmentRepository.saveAndFlush(appt);
        Long apptId = appt.getAppointmentId();
        createdAppointmentIds.add(apptId);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<?> cancelFuture = pool.submit(() -> {
            MockHttpSession patSess = sessionForUser(15L);
            ready.countDown();
            try { start.await(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
            portalAppointmentService.cancel(patSess, apptId, new PortalAppointmentService.CancelRequest("Đổi kế hoạch"));
        });
        Future<?> checkInFuture = pool.submit(() -> {
            MockHttpSession recSess = sessionForUser(2L);
            ready.countDown();
            try { start.await(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
            receptionService.checkInAppointment(recSess, apptId, "Đến khám", UUID.randomUUID().toString());
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        int wins = 0;
        for (Future<?> f : List.of(cancelFuture, checkInFuture)) {
            try {
                f.get(15, TimeUnit.SECONDS);
                wins++;
            } catch (Exception ignored) {}
        }
        pool.shutdownNow();

        Appointment after = appointmentRepository.findById(apptId).orElseThrow();
        List<Visit> linkedVisits = visitRepository.findByAppointmentIdIn(List.of(apptId));
        boolean hasActiveVisit = linkedVisits.stream().anyMatch(v -> v.getStatus() != VisitStatus.CANCELLED);

        assertEquals(1, wins, "Exactly one of cancel or check-in must succeed");
        if (hasActiveVisit) {
            assertEquals(AppointmentStatus.CHECKED_IN, after.getStatus(),
                    "CRITICAL-02: Checked-in appointment with active Visit must NEVER be overwritten to CANCELLED");
        } else {
            assertEquals(AppointmentStatus.CANCELLED, after.getStatus());
        }
    }

    private void grantStaffServicePermission(Long staffId, Long branchId, Long serviceId) {
        originalStaffEmploymentProfiles.computeIfAbsent(staffId, id ->
                jdbcTemplate.queryForObject("SELECT employment_profile_json FROM staff_profiles WHERE staff_id = ?", String.class, id));
        String updatedJson = jdbcTemplate.queryForObject(
                "SELECT JSON_SET(employment_profile_json, '$.servicePermissions', JSON_ARRAY(JSON_OBJECT('permissionId', 1, 'branchId', ?, 'serviceId', ?, 'status', 'ACTIVE'))) FROM staff_profiles WHERE staff_id = ?",
                String.class,
                branchId, serviceId, staffId
        );
        jdbcTemplate.update("UPDATE staff_profiles SET employment_profile_json = ? WHERE staff_id = ?", updatedJson, staffId);
    }

    @Test
    @DisplayName("TEST 06d [CRITICAL-04]: Resource Engine concurrent bookings must enforce branchCapacity under lock (no TOCTOU)")
    void test06d_resourceEngineConcurrentBookingsMustEnforceBranchCapacity() throws Exception {
        LocalDate targetDate = dayAfterTomorrow();
        // Ensure Staff 8 has explicit servicePermissions VO for Resource Engine (seed used allowedServiceIds)
        grantStaffServicePermission(8L, 2L, 1L);
        // Set Branch 2 (HCM, resource_engine_enabled=1) branchCapacity=1 for TODAY+2 MORNING
        setBranchDateCapacity(2L, targetDate, PreferredSession.MORNING, 1, 10);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<ResponseEntity<Map<String, Object>>> bookSlot1 = () -> {
            MockHttpSession s = sessionForUser(15L); // profile 5
            PublicBookingRestController.QuickBookingForm form = new PublicBookingRestController.QuickBookingForm();
            form.setBranchId(2L);
            form.setServiceId(1L);
            form.setProfileId(5L);
            form.setDoctorId(8L);
            form.setAppointmentDate(targetDate.toString());
            form.setPreferredSession("MORNING");
            form.setSlotTime("09:00");
            form.setRequestKey(UUID.randomUUID().toString());
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return publicBookingRestController.submitBooking(s, new MockHttpServletRequest(), form);
        };
        Callable<ResponseEntity<Map<String, Object>>> bookSlot2 = () -> {
            MockHttpSession s = sessionForUser(16L); // profile 6
            PublicBookingRestController.QuickBookingForm form = new PublicBookingRestController.QuickBookingForm();
            form.setBranchId(2L);
            form.setServiceId(1L);
            form.setProfileId(6L);
            form.setDoctorId(8L);
            form.setAppointmentDate(targetDate.toString());
            form.setPreferredSession("MORNING");
            form.setSlotTime("09:30"); // non-overlapping slot -> only branchCapacity=1 guards this!
            form.setRequestKey(UUID.randomUUID().toString());
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return publicBookingRestController.submitBooking(s, new MockHttpServletRequest(), form);
        };

        Future<ResponseEntity<Map<String, Object>>> f1 = pool.submit(bookSlot1);
        Future<ResponseEntity<Map<String, Object>>> f2 = pool.submit(bookSlot2);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        int successes = 0;
        for (Future<ResponseEntity<Map<String, Object>>> f : List.of(f1, f2)) {
            ResponseEntity<Map<String, Object>> resp = f.get(15, TimeUnit.SECONDS);
            if (resp.getStatusCode().is2xxSuccessful() && Boolean.TRUE.equals(resp.getBody().get("success"))) {
                Object idObj = resp.getBody().get("appointmentId");
                if (idObj instanceof Number n) createdAppointmentIds.add(n.longValue());
                successes++;
            }
        }
        pool.shutdownNow();

        assertEquals(1, successes,
                "CRITICAL-04: Resource Engine mode must re-verify branchCapacity under lock so concurrent bookings cannot exceed branchCapacity=1");
    }

    // =========================================================================
    // TEST 07: DUPLICATE GUARD, CANCEL & REBOOK, RESCHEDULE, OVERLAP, CONFLICT DETECTION
    // =========================================================================

    @Test
    @DisplayName("TEST 07a & 07b: Duplicate active booking across branches is blocked; cancel frees slot & allows rebooking")
    void test07a_duplicateGuardAndCancelRebook() {
        MockHttpSession session = sessionForUser(11L); // profile 1
        LocalDate date = dayAfterTomorrow();

        PortalAppointmentService.AppointmentView first = portalAppointmentService.book(session,
                new PortalAppointmentService.BookingRequest(
                        1L, 1L, date, PreferredSession.MORNING,
                        4L, 1L, "First", UUID.randomUUID().toString(), LocalTime.of(8, 30), false));
        createdAppointmentIds.add(first.id());

        // Attempt 2nd active booking on same day at Branch 2 -> 409 Conflict
        var dupCrossBranch = new PortalAppointmentService.BookingRequest(
                1L, 2L, date, PreferredSession.AFTERNOON,
                8L, 1L, "Dup", UUID.randomUUID().toString(), LocalTime.of(14, 0), false);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.book(session, dupCrossBranch)).getStatusCode());

        // Cancel first -> status CANCELLED
        PortalAppointmentService.AppointmentView cancelled = portalAppointmentService.cancel(
                session, first.id(), new PortalAppointmentService.CancelRequest("Bận việc đột xuất"));
        assertEquals(AppointmentStatus.CANCELLED, cancelled.status());
        assertEquals("Bận việc đột xuất", cancelled.cancelReason());

        // Rebook same slot -> succeeds
        PortalAppointmentService.AppointmentView rebooked = portalAppointmentService.book(session,
                new PortalAppointmentService.BookingRequest(
                        1L, 1L, date, PreferredSession.MORNING,
                        4L, 1L, "Rebooked", UUID.randomUUID().toString(), LocalTime.of(8, 30), false));
        createdAppointmentIds.add(rebooked.id());
        assertEquals(AppointmentStatus.PENDING, rebooked.status());
    }

    @Test
    @DisplayName("TEST 07c: Portal reschedule enforces max 3 reschedules limit")
    void test07c_rescheduleEnforcesMaxThreeLimit() {
        MockHttpSession session = sessionForUser(11L);
        LocalDate d1 = tomorrow();
        LocalDate d2 = dayAfterTomorrow();

        PortalAppointmentService.AppointmentView appt = portalAppointmentService.book(session,
                new PortalAppointmentService.BookingRequest(
                        1L, 1L, d1, PreferredSession.MORNING,
                        4L, 1L, "Initial", UUID.randomUUID().toString(), LocalTime.of(8, 30), false));
        createdAppointmentIds.add(appt.id());

        portalAppointmentService.reschedule(session, appt.id(),
                new PortalAppointmentService.RescheduleRequest(d1, PreferredSession.MORNING, 4L, "R1", LocalTime.of(9, 0), false));
        portalAppointmentService.reschedule(session, appt.id(),
                new PortalAppointmentService.RescheduleRequest(d1, PreferredSession.MORNING, 4L, "R2", LocalTime.of(9, 30), false));
        PortalAppointmentService.AppointmentView third = portalAppointmentService.reschedule(session, appt.id(),
                new PortalAppointmentService.RescheduleRequest(d2, PreferredSession.MORNING, 4L, "R3", LocalTime.of(9, 0), false));
        assertEquals(3, third.rescheduleCount());

        // 4th reschedule must fail with 409
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.reschedule(session, appt.id(),
                        new PortalAppointmentService.RescheduleRequest(d2, PreferredSession.MORNING, 4L, "R4", LocalTime.of(9, 30), false)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    @DisplayName("TEST 07d [HIGH-05]: Completed appointment must NOT trigger DUPLICATE_PATIENT_APPOINTMENT conflict warning")
    void test07d_completedAppointmentMustNotTriggerDuplicateConflict() {
        // Seeded Appointment #2 (LH-BK-COMP) is COMPLETED today for Patient 1.
        // Create a new PENDING appointment for Patient 1 today afternoon.
        Appointment newAppt = new Appointment();
        newAppt.setAppointmentCode("LH-COMP-CHK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        newAppt.setBranch(branchRepository.findById(1L).orElseThrow());
        newAppt.setPatientProfile(patientProfileRepository.findById(1L).orElseThrow());
        newAppt.setDoctor(staffProfileRepository.findById(4L).orElseThrow());
        newAppt.setService(serviceRepository.findById(1L).orElseThrow());
        newAppt.setAppointmentDate(LocalDate.now(CLINIC_ZONE));
        newAppt.setPreferredSession(PreferredSession.AFTERNOON);
        newAppt.setExpectedTime(LocalTime.of(14, 0));
        newAppt.setDurationMinutes(30);
        newAppt.syncExpectedEndTime();
        newAppt.setSource(AppointmentSource.ONLINE);
        newAppt.setStatus(AppointmentStatus.PENDING);
        newAppt = appointmentRepository.saveAndFlush(newAppt);
        createdAppointmentIds.add(newAppt.getAppointmentId());

        List<AppointmentConflictDetectionService.Conflict> conflicts = conflictDetectionService.detectConflicts(newAppt);
        boolean hasFalseDuplicate = conflicts.stream().anyMatch(c -> "DUPLICATE_PATIENT_APPOINTMENT".equals(c.code()));
        assertFalse(hasFalseDuplicate,
                "HIGH-05: COMPLETED appointment must NOT be treated as occupying or trigger DUPLICATE_PATIENT_APPOINTMENT");
    }

    @Test
    @DisplayName("TEST 07e [HIGH-02]: Reception create with doctorId=null and expectedTime in legacy mode must auto-assign a doctor")
    void test07e_receptionCreateLegacyModeAutoAssignsDoctor() {
        MockHttpSession recepSession = sessionForUser(2L); // bk_recep_b1_a (Branch 1, legacy mode)
        var req = new ReceptionAppointmentService.CreateRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                null, 1L, "Lễ tân đặt không chọn BS", LocalTime.of(10, 30)
        );
        ReceptionAppointmentService.AppointmentView created = receptionAppointmentService.create(recepSession, req);
        createdAppointmentIds.add(created.id());

        assertNotNull(created.doctorId(),
                "HIGH-02: ReceptionAppointmentService.create() with doctorId=null & expectedTime must auto-assign an available doctor in legacy mode");
    }

    @Test
    @DisplayName("TEST 07f [HIGH-01]: AppointmentOverlapService soft-overlap check must still work when session hits full capacity")
    void test07f_overlapCheckWorksWhenSessionAtFullCapacity() {
        LocalDate targetDate = dayAfterTomorrow();
        setBranchDateCapacity(1L, targetDate, PreferredSession.AFTERNOON, 1, 10);

        // Fill Branch 1 AFTERNOON capacity (1/1)
        MockHttpSession patSession = sessionForUser(15L);
        PortalAppointmentService.AppointmentView booked = portalAppointmentService.book(patSession,
                new PortalAppointmentService.BookingRequest(
                        5L, 1L, targetDate, PreferredSession.AFTERNOON,
                        4L, 1L, "Fill cap", UUID.randomUUID().toString(), LocalTime.of(14, 0), false));
        createdAppointmentIds.add(booked.id());

        // Overlap check at 14:30 should still evaluate as validOperatingWindow=true (soft cap reached)
        AppointmentOverlapService.OverlapCheckResult res = overlapService.checkOverlap(
                1L, targetDate, PreferredSession.AFTERNOON, LocalTime.of(14, 30), 4L, 1L, null);
        assertTrue(res.validOperatingWindow(),
                "HIGH-01: OverlapCheck must recognize full session capacity as soft warning, not fail validOperatingWindow (stale reason string bug)");
    }

    // =========================================================================
    // TEST 14: SECURITY & RBAC
    // =========================================================================

    @Test
    @DisplayName("TEST 14a: Patient A cannot view, reschedule, or cancel Patient B's appointment (Anti-IDOR)")
    void test14a_patientCannotAccessOtherPatientsAppointment() {
        MockHttpSession patASession = sessionForUser(11L); // profile 1
        MockHttpSession patBSession = sessionForUser(12L); // profile 2

        PortalAppointmentService.AppointmentView patBAppt = portalAppointmentService.book(patBSession,
                new PortalAppointmentService.BookingRequest(
                        2L, 1L, tomorrow(), PreferredSession.MORNING,
                        4L, 1L, "Pat B private", UUID.randomUUID().toString(), LocalTime.of(11, 0), false));
        createdAppointmentIds.add(patBAppt.id());

        // Patient A tries to view, reschedule, and cancel Patient B's appointment -> all 404
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.detail(patASession, patBAppt.id())).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.reschedule(patASession, patBAppt.id(),
                        new PortalAppointmentService.RescheduleRequest(dayAfterTomorrow(), PreferredSession.MORNING, 4L, "Hack", LocalTime.of(9, 0), false)))
                .getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> portalAppointmentService.cancel(patASession, patBAppt.id(),
                        new PortalAppointmentService.CancelRequest("Hack"))).getStatusCode());
    }

    @Test
    @DisplayName("TEST 14b: Receptionist cannot tamper branchId (cross-branch) or manually assign doctorId")
    void test14b_receptionistBranchTamperingAndDoctorAssignBlocked() {
        MockHttpSession recepB1 = sessionForUser(2L); // bk_recep_b1_a (Branch 1 only)

        // Cross-branch create (Branch 2) -> 403 FORBIDDEN
        var crossBranchReq = new ReceptionAppointmentService.CreateRequest(
                2L, 4L, tomorrow(), PreferredSession.MORNING,
                null, 1L, "Cross branch", LocalTime.of(9, 0)
        );
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.create(recepB1, crossBranchReq)).getStatusCode());

        // Cross-branch detail on seeded Branch 2 appointment (#5) -> 404 NOT_FOUND
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.detail(recepB1, 5L)).getStatusCode());

        // Manual doctor assignment by regular receptionist -> 403 FORBIDDEN
        var manualDocReq = new ReceptionAppointmentService.CreateRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                4L, 1L, "Manual doc", LocalTime.of(9, 0)
        );
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.create(recepB1, manualDocReq)).getStatusCode());
    }

    @Test
    @DisplayName("TEST 14c [CRITICAL-03]: Read-only staff (bk_readonly_b1) and Doctor (BAC_SI) MUST be blocked (403) from mutating Reception appointments")
    void test14c_readOnlyStaffAndDoctorCannotMutateReceptionAppointments() {
        MockHttpSession readonlySession = sessionForUser(10L); // bk_readonly_b1 (only APPOINTMENT_VIEW)
        MockHttpSession doctorSession = sessionForUser(5L);    // bk_doc_b1_avail (BAC_SI, no APPOINTMENT_MANAGE)

        // Read-only staff tries to CREATE appointment -> MUST be 403 FORBIDDEN
        var createReq = new ReceptionAppointmentService.CreateRequest(
                1L, 1L, tomorrow(), PreferredSession.MORNING,
                null, 1L, "Unauthorized create", LocalTime.of(10, 0)
        );
        ResponseStatusException exCreateRo = assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.create(readonlySession, createReq),
                "CRITICAL-03: User with only APPOINTMENT_VIEW must receive 403 on ReceptionAppointmentService.create()");
        assertEquals(HttpStatus.FORBIDDEN, exCreateRo.getStatusCode());

        // Doctor tries to CREATE appointment via Reception API -> MUST be 403 FORBIDDEN
        ResponseStatusException exCreateDoc = assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.create(doctorSession, createReq),
                "CRITICAL-03: Doctor (BAC_SI) without APPOINTMENT_MANAGE must receive 403 on ReceptionAppointmentService.create()");
        assertEquals(HttpStatus.FORBIDDEN, exCreateDoc.getStatusCode());

        // Create a valid PENDING appointment as patient, then verify read-only staff cannot CONFIRM or CANCEL it
        MockHttpSession patSession = sessionForUser(11L);
        PortalAppointmentService.AppointmentView pending = portalAppointmentService.book(patSession,
                new PortalAppointmentService.BookingRequest(
                        1L, 1L, dayAfterTomorrow(), PreferredSession.MORNING,
                        4L, 1L, "Pending for RBAC test", UUID.randomUUID().toString(), LocalTime.of(11, 0), false));
        createdAppointmentIds.add(pending.id());

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.confirm(readonlySession, pending.id(), new ReceptionAppointmentService.ConfirmRequest(null)),
                "CRITICAL-03: Read-only staff must receive 403 on confirm()").getStatusCode());

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> receptionAppointmentService.cancel(readonlySession, pending.id(),
                        new ReceptionAppointmentService.CancelRequest("Bệnh nhân đổi kế hoạch", null)),
                "CRITICAL-03: Read-only staff must receive 403 on cancel()").getStatusCode());
    }

    @Test
    @DisplayName("TEST 14d: PublicBookingRateLimiter blocks rapid requests exceeding IP/session threshold with 429")
    void test14d_publicBookingRateLimiterBlocksRapidRequests() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("192.168.99.55");
        MockHttpSession session = new MockHttpSession();

        // Default limit is 5 requests per 60s
        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkIpAndSession(req, session));
        }
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> rateLimiter.checkIpAndSession(req, session));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
    }
}
