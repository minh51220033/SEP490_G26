package com.cvdcms.bookingaudit;

import com.cvdcms.entity.Appointment;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.QueueTicket;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.AppointmentSource;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.entity.enums.QueueStatus;
import com.cvdcms.entity.enums.QueueType;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.enums.VisitType;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicalQueueTicketRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.ReceptionCheckInAppointmentRepository;
import com.cvdcms.repository.ReceptionVisitRepository;
import com.cvdcms.repository.ServiceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.ClinicQueueCoordinatorService;
import com.cvdcms.service.ReceptionAppointmentService;
import com.cvdcms.service.ReceptionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real-MySQL 8.0 (port 3307, cv_dcms_booking_e2e_test) Integration Audit Suite
 * for Reception & Check-In (TEST 08, 09, 10, 11, 12 + DEFECT-R1/R2/R3/RBAC probes).
 *
 * Asserts authoritative business & security behavior so real defects fail on baseline
 * and pass only after verified fixes. Never mutates or deletes seeded base rows.
 */
@SpringBootTest
@ActiveProfiles("booking-e2e-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PostRefactorReceptionCheckInMySqlIT {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired private ReceptionService receptionService;
    @Autowired private ReceptionAppointmentService receptionAppointmentService;
    @Autowired private ClinicQueueCoordinatorService queueCoordinator;
    @Autowired private ReceptionCheckInAppointmentRepository appointmentRepo;
    @Autowired private ReceptionVisitRepository visitRepo;
    @Autowired private ClinicalQueueTicketRepository ticketRepo;
    @Autowired private BranchRepository branchRepo;
    @Autowired private PatientProfileRepository patientRepo;
    @Autowired private StaffProfileRepository staffRepo;
    @Autowired private ServiceRepository serviceRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private JdbcTemplate jdbcTemplate;

    private LocalDate today;
    private Long maxAuditLogIdBefore;
    private Long maxNotificationIdBefore;

    @BeforeEach
    void setUp() {
        today = LocalDate.now(CLINIC_ZONE);
        setFixedClock(today, LocalTime.of(9, 0, 0));
        maxAuditLogIdBefore = queryMaxId("SELECT COALESCE(MAX(log_id), 0) FROM audit_logs");
        maxNotificationIdBefore = queryMaxId("SELECT COALESCE(MAX(notification_id), 0) FROM system_notifications");
    }

    @AfterEach
    void tearDown() {
        Clock systemClock = Clock.system(CLINIC_ZONE);
        receptionService.setClock(systemClock);
        queueCoordinator.setClock(systemClock);

        // Clean up only test-created records; preserve all seeded base IDs (appointments 1..6, visits 1..2, tickets 1..2)
        jdbcTemplate.update("DELETE FROM queue_tickets WHERE ticket_id > 2 OR visit_id > 2");
        jdbcTemplate.update("DELETE FROM visits WHERE visit_id > 2");
        jdbcTemplate.update("DELETE FROM appointments WHERE appointment_id > 6");
        if (maxAuditLogIdBefore != null) {
            jdbcTemplate.update("DELETE FROM audit_logs WHERE log_id > ?", maxAuditLogIdBefore);
        }
        if (maxNotificationIdBefore != null) {
            jdbcTemplate.update("DELETE FROM system_notifications WHERE notification_id > ?", maxNotificationIdBefore);
        }
    }

    private Long queryMaxId(String sql) {
        try {
            return jdbcTemplate.queryForObject(sql, Long.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void setFixedClock(LocalDate date, LocalTime time) {
        Clock fixed = Clock.fixed(LocalDateTime.of(date, time).atZone(CLINIC_ZONE).toInstant(), CLINIC_ZONE);
        receptionService.setClock(fixed);
        queueCoordinator.setClock(fixed);
    }

    private MockHttpSession sessionFor(String username) {
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Missing seeded user: " + username));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);
        return session;
    }

    private Appointment createAppointment(Long branchId, Long patientId, Long doctorId,
                                          LocalDate date, LocalTime expectedTime,
                                          boolean isDoctorRequested, AppointmentStatus status) {
        Branch branch = branchRepo.findById(branchId).orElseThrow();
        PatientProfile patient = patientRepo.findById(patientId).orElseThrow();
        StaffProfile doctor = doctorId != null ? staffRepo.findById(doctorId).orElseThrow() : null;
        com.cvdcms.entity.Service svc = serviceRepo.findById(1L).orElseThrow();

        Appointment appt = new Appointment();
        appt.setAppointmentCode("LH-RCQ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        appt.setBranch(branch);
        appt.setPatientProfile(patient);
        appt.setDoctor(doctor);
        appt.setService(svc);
        appt.setAppointmentDate(date);
        appt.setPreferredSession(expectedTime != null && expectedTime.isAfter(LocalTime.of(12, 0))
                ? PreferredSession.AFTERNOON : PreferredSession.MORNING);
        appt.setExpectedTime(expectedTime);
        appt.setDurationMinutes(30);
        appt.syncExpectedEndTime();
        appt.setIsDoctorRequested(isDoctorRequested);
        appt.setSource(AppointmentSource.ONLINE);
        appt.setStatus(status);
        appt.setInitialSymptoms("Khám định kỳ kiểm thử");
        return appointmentRepo.saveAndFlush(appt);
    }

    // =========================================================================
    // TEST 08: On-time check-in -> CHECKED_IN + 1 Visit + 1 QueueTicket + idempotency
    // =========================================================================
    @Test
    void test08_onTimeCheckIn_createsExactlyOneVisitAndOneQueueTicket_andIsIdempotentByRequestKey() {
        Appointment appt = createAppointment(1L, 5L, 4L, today, LocalTime.of(9, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 0, 0));
        MockHttpSession recepSession = sessionFor("bk_recep_b1_a");
        String reqKey = UUID.randomUUID().toString();

        ReceptionService.VisitResult first = receptionService.checkInAppointment(
                recepSession, appt.getAppointmentId(), "Đau răng hàm trên", reqKey);

        Appointment reloadedAppt = appointmentRepo.findById(appt.getAppointmentId()).orElseThrow();
        assertEquals(AppointmentStatus.CHECKED_IN, reloadedAppt.getStatus(), "Appointment must transition to CHECKED_IN");

        List<Visit> apptVisits = visitRepo.findAllByAppointmentIdOrderByVisitIdDesc(appt.getAppointmentId());
        assertEquals(1, apptVisits.size(), "Check-in must create EXACTLY 1 Visit");
        Visit visit = apptVisits.get(0);
        assertEquals(first.id(), visit.getVisitId());
        assertEquals(VisitStatus.WAITING, visit.getStatus());
        assertEquals(VisitType.APPOINTMENT, visit.getVisitType());
        assertTrue(Boolean.TRUE.equals(visit.getIsBookedAndOnTime()), "On-time check-in must set isBookedAndOnTime=true");
        assertEquals(reqKey, visit.getCheckinKeyToken());
        assertNotNull(visit.getPrimaryDoctor());
        assertEquals(4L, visit.getPrimaryDoctor().getStaffId());

        List<QueueTicket> visitTickets = ticketRepo.findByVisitVisitIdAndQueueType(visit.getVisitId(), QueueType.EXAM);
        assertEquals(1, visitTickets.size(), "Check-in must create EXACTLY 1 EXAM QueueTicket");
        QueueTicket ticket = visitTickets.get(0);
        assertEquals(75, ticket.getPriorityScore());
        assertTrue(Boolean.TRUE.equals(ticket.getIsPriority()));
        assertNotNull(ticket.getPriorityReason());
        assertTrue(ticket.getPriorityReason().contains("ON_TIME"), "Ticket priorityReason should be ON_TIME");

        // Same requestKey replay must be idempotent (no duplicate Visit or Ticket)
        ReceptionService.VisitResult replay = receptionService.checkInAppointment(
                recepSession, appt.getAppointmentId(), "Đau răng hàm trên", reqKey);
        assertEquals(first.id(), replay.id());
        assertEquals(1, visitRepo.findAllByAppointmentIdOrderByVisitIdDesc(appt.getAppointmentId()).size());
        assertEquals(1, ticketRepo.findByVisitVisitIdAndQueueType(visit.getVisitId(), QueueType.EXAM).size());
    }

    // =========================================================================
    // TEST 09A: Exact boundary -16m -> EARLY_WAITING (held back) -> promoted at -15m
    // =========================================================================
    @Test
    void test09a_exactTimeBoundary_minus16Min_isEarlyWaiting_andPromotedAtMinus15Min() {
        Appointment appt = createAppointment(1L, 5L, 4L, today, LocalTime.of(10, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 44, 0)); // -16 minutes
        MockHttpSession recepSession = sessionFor("bk_recep_b1_a");

        ReceptionService.VisitResult res = receptionService.checkInAppointment(
                recepSession, appt.getAppointmentId(), "Đến sớm 16 phút", UUID.randomUUID().toString());

        Visit visit = visitRepo.findById(res.id()).orElseThrow();
        assertFalse(Boolean.TRUE.equals(visit.getIsBookedAndOnTime()), "Check-in at -16m must NOT be ON_TIME");

        List<QueueTicket> visitTickets = ticketRepo.findByVisitVisitIdAndQueueType(visit.getVisitId(), QueueType.EXAM);
        assertEquals(1, visitTickets.size());
        QueueTicket ticket = visitTickets.get(0);
        assertEquals(QueueStatus.WAITING, ticket.getStatus(), "EARLY_WAITING ticket must stay WAITING before -15m window");
        assertEquals(50, ticket.getPriorityScore());
        assertFalse(Boolean.TRUE.equals(ticket.getIsPriority()));
        assertNotNull(ticket.getPriorityReason());
        assertTrue(ticket.getPriorityReason().contains("EARLY_WAITING"), "Expected EARLY_WAITING reason at -16m");

        // Advance clock to exact -15m boundary (09:45:00) and run promotion
        LocalDateTime windowStart = LocalDateTime.of(today, LocalTime.of(9, 45, 0));
        setFixedClock(today, LocalTime.of(9, 45, 0));
        int promoted = queueCoordinator.promoteEligibleEarlyWaitingTickets(windowStart);
        assertTrue(promoted >= 1, "EARLY_WAITING ticket must be promoted at exact -15m boundary");

        Visit promotedVisit = visitRepo.findById(res.id()).orElseThrow();
        QueueTicket promotedTicket = ticketRepo.findById(ticket.getTicketId()).orElseThrow();
        assertTrue(Boolean.TRUE.equals(promotedVisit.getIsBookedAndOnTime()), "Promoted visit must have isBookedAndOnTime=true");
        assertEquals(75, promotedTicket.getPriorityScore());
        assertTrue(Boolean.TRUE.equals(promotedTicket.getIsPriority()));
        assertTrue(promotedTicket.getPriorityReason().contains("ON_TIME"));
    }

    // =========================================================================
    // TEST 09B: Exact boundaries -15m, 0m, +15m -> ON_TIME
    // =========================================================================
    @Test
    void test09b_exactTimeBoundaries_minus15Min_zero_plus15Min_areAllOnTime() {
        MockHttpSession recepSession = sessionFor("bk_recep_b1_a");

        // -15m exact (09:45:00 for 10:00)
        Appointment aMinus15 = createAppointment(1L, 5L, 4L, today, LocalTime.of(10, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 45, 0));
        ReceptionService.VisitResult rMinus15 = receptionService.checkInAppointment(
                recepSession, aMinus15.getAppointmentId(), "Đúng biên -15p", UUID.randomUUID().toString());
        assertTrue(Boolean.TRUE.equals(visitRepo.findById(rMinus15.id()).orElseThrow().getIsBookedAndOnTime()),
                "Exact -15m must be ON_TIME");

        // 0m exact (10:00:00 for 10:00)
        Appointment aZero = createAppointment(1L, 6L, 4L, today, LocalTime.of(10, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(10, 0, 0));
        ReceptionService.VisitResult rZero = receptionService.checkInAppointment(
                recepSession, aZero.getAppointmentId(), "Đúng giờ 0p", UUID.randomUUID().toString());
        assertTrue(Boolean.TRUE.equals(visitRepo.findById(rZero.id()).orElseThrow().getIsBookedAndOnTime()),
                "Exact 0m must be ON_TIME");

        // +15m exact (10:15:00 for 10:00)
        Appointment aPlus15 = createAppointment(1L, 7L, 4L, today, LocalTime.of(10, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(10, 15, 0));
        ReceptionService.VisitResult rPlus15 = receptionService.checkInAppointment(
                recepSession, aPlus15.getAppointmentId(), "Đúng biên +15p", UUID.randomUUID().toString());
        assertTrue(Boolean.TRUE.equals(visitRepo.findById(rPlus15.id()).orElseThrow().getIsBookedAndOnTime()),
                "Exact +15m must be ON_TIME");
    }

    // =========================================================================
    // TEST 09C: Exact boundaries +16m and +30m -> LATE_BOOKING
    // =========================================================================
    @Test
    void test09c_exactTimeBoundaries_plus16Min_and_plus30Min_areLateBooking() {
        MockHttpSession recepSession = sessionFor("bk_recep_b1_a");

        // +16m exact (09:16:00 for 09:00)
        Appointment aPlus16 = createAppointment(1L, 5L, 4L, today, LocalTime.of(9, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 16, 0));
        ReceptionService.VisitResult rPlus16 = receptionService.checkInAppointment(
                recepSession, aPlus16.getAppointmentId(), "Trễ 16 phút", UUID.randomUUID().toString());
        Visit v16 = visitRepo.findById(rPlus16.id()).orElseThrow();
        assertFalse(Boolean.TRUE.equals(v16.getIsBookedAndOnTime()), "+16m must NOT be ON_TIME");
        QueueTicket t16 = ticketRepo.findByVisitVisitIdAndQueueType(v16.getVisitId(), QueueType.EXAM).get(0);
        assertEquals(25, t16.getPriorityScore(), "+16m must be LATE_BOOKING score 25");
        assertTrue(t16.getPriorityReason().contains("LATE_BOOKING"));

        // +30m exact (09:30:00 for 09:00)
        Appointment aPlus30 = createAppointment(1L, 6L, 4L, today, LocalTime.of(9, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 30, 0));
        ReceptionService.VisitResult rPlus30 = receptionService.checkInAppointment(
                recepSession, aPlus30.getAppointmentId(), "Trễ 30 phút", UUID.randomUUID().toString());
        Visit v30 = visitRepo.findById(rPlus30.id()).orElseThrow();
        assertFalse(Boolean.TRUE.equals(v30.getIsBookedAndOnTime()), "+30m must NOT be ON_TIME");
        QueueTicket t30 = ticketRepo.findByVisitVisitIdAndQueueType(v30.getVisitId(), QueueType.EXAM).get(0);
        assertEquals(25, t30.getPriorityScore(), "+30m must be LATE_BOOKING score 25");
        assertTrue(t30.getPriorityReason().contains("LATE_BOOKING"));
    }

    // =========================================================================
    // TEST 09D: Exact boundary +31m -> MUST reject with 409 & mark NO_SHOW (probes DEFECT-R1)
    // =========================================================================
    @Test
    void test09d_exactTimeBoundary_plus31Min_mustRejectCheckInAndMarkNoShow_probingDefectR1() {
        Appointment appt = createAppointment(1L, 5L, 4L, today, LocalTime.of(9, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 31, 0)); // +31 minutes (> 30m authoritative NO_SHOW cutoff)
        MockHttpSession recepSession = sessionFor("bk_recep_b1_a");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(
                        recepSession, appt.getAppointmentId(), "Trễ 31 phút", UUID.randomUUID().toString()),
                "DEFECT-R1: Check-in at +31m must be rejected per authoritative 30m NO_SHOW_CUTOFF_MINUTES policy");
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());

        // No-show job at +31m must transition appointment to NO_SHOW
        receptionAppointmentService.markNoShow(appt.getAppointmentId(), LocalDateTime.of(today, LocalTime.of(9, 31, 0)));
        Appointment afterNoShow = appointmentRepo.findById(appt.getAppointmentId()).orElseThrow();
        assertEquals(AppointmentStatus.NO_SHOW, afterNoShow.getStatus(),
                "DEFECT-R1: Appointment at +31m must be marked NO_SHOW by ReceptionAppointmentService.markNoShow");
    }

    // =========================================================================
    // TEST 10: Concurrent 2-staff check-in on same appointment -> 1 Visit, 1 Ticket, 2nd staff 409
    // =========================================================================
    @Test
    void test10_concurrentTwoStaffCheckIn_sameAppointment_createsOnlyOneVisitAndRejectsSecondWith409() throws Exception {
        Appointment appt = createAppointment(1L, 5L, 4L, today, LocalTime.of(9, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 0, 0));
        MockHttpSession staffA = sessionFor("bk_recep_b1_a");
        MockHttpSession staffB = sessionFor("bk_recep_b1_b");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<ReceptionService.VisitResult> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Runnable taskA = () -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                    successes.add(receptionService.checkInAppointment(
                            staffA, appt.getAppointmentId(), "Staff A check-in", UUID.randomUUID().toString()));
                } catch (Throwable t) {
                    failures.add(t);
                }
            };
            Runnable taskB = () -> {
                ready.countDown();
                try {
                    start.await(5, TimeUnit.SECONDS);
                    successes.add(receptionService.checkInAppointment(
                            staffB, appt.getAppointmentId(), "Staff B check-in", UUID.randomUUID().toString()));
                } catch (Throwable t) {
                    failures.add(t);
                }
            };

            Future<?> fA = pool.submit(taskA);
            Future<?> fB = pool.submit(taskB);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            fA.get(15, TimeUnit.SECONDS);
            fB.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        List<Visit> createdVisits = visitRepo.findAllByAppointmentIdOrderByVisitIdDesc(appt.getAppointmentId());
        assertEquals(1, createdVisits.size(), "Concurrent 2-staff check-in must create EXACTLY 1 Visit");
        List<QueueTicket> createdTickets = ticketRepo.findByVisitVisitIdAndQueueType(createdVisits.get(0).getVisitId(), QueueType.EXAM);
        assertEquals(1, createdTickets.size(), "Concurrent 2-staff check-in must create EXACTLY 1 QueueTicket");

        assertEquals(1, successes.size(),
                "DEFECT-R2: Exactly 1 staff should succeed; 2nd staff with different requestKey must get 409 CONFLICT");
        assertEquals(1, failures.size());
        assertInstanceOf(ResponseStatusException.class, failures.get(0));
        assertEquals(HttpStatus.CONFLICT, ((ResponseStatusException) failures.get(0)).getStatusCode());
    }

    // =========================================================================
    // TEST 11: Walk-in patient -> 0 fake appointment, 1 Visit, 1 QueueTicket, proper queue order
    // =========================================================================
    @Test
    void test11_walkInPatient_createsNoAppointment_noDuplicateTicket_andRespectsQueuePriority() {
        setFixedClock(today, LocalTime.of(9, 0, 0));
        MockHttpSession recepSession = sessionFor("bk_recep_b1_a");
        long apptCountBefore = appointmentRepo.count();
        String reqKey = UUID.randomUUID().toString();

        ReceptionService.VisitResult walkInRes = receptionService.checkInWalkIn(
                recepSession, 1L, 8L, "Đau răng hàm dưới bên trái", false, false, reqKey);

        assertEquals(apptCountBefore, appointmentRepo.count(), "Walk-in must NOT create any fake Appointment");

        Visit visit = visitRepo.findById(walkInRes.id()).orElseThrow();
        assertNull(visit.getAppointmentId(), "Walk-in Visit must have null appointmentId");
        assertEquals(VisitType.WALK_IN, visit.getVisitType());
        assertFalse(Boolean.TRUE.equals(visit.getIsBookedAndOnTime()));
        assertFalse(Boolean.TRUE.equals(visit.getIsEmergency()));

        List<QueueTicket> tickets = ticketRepo.findByVisitVisitIdAndQueueType(visit.getVisitId(), QueueType.EXAM);
        assertEquals(1, tickets.size(), "Walk-in must create EXACTLY 1 QueueTicket");
        assertEquals(50, tickets.get(0).getPriorityScore(), "Normal Walk-in must have Tier 3 score 50");
        assertFalse(Boolean.TRUE.equals(tickets.get(0).getIsPriority()));

        // Replay with same requestKey -> idempotent
        ReceptionService.VisitResult replay = receptionService.checkInWalkIn(
                recepSession, 1L, 8L, "Đau răng hàm dưới bên trái", false, false, reqKey);
        assertEquals(walkInRes.id(), replay.id());
        assertEquals(1, ticketRepo.findByVisitVisitIdAndQueueType(visit.getVisitId(), QueueType.EXAM).size());

        // Different requestKey for same patient with active visit -> 409 CONFLICT
        ResponseStatusException dupEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInWalkIn(
                        recepSession, 1L, 8L, "Đau răng lần 2", false, false, UUID.randomUUID().toString()));
        assertEquals(HttpStatus.CONFLICT, dupEx.getStatusCode());

        // Emergency walk-in with < 10 chars symptoms -> 400 BAD_REQUEST
        ResponseStatusException shortSymEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInWalkIn(
                        recepSession, 1L, 7L, "Đau", true, false, UUID.randomUUID().toString()));
        assertEquals(HttpStatus.BAD_REQUEST, shortSymEx.getStatusCode());
    }

    // =========================================================================
    // TEST 12: Cross-branch appointment check-in -> rejected 403 FORBIDDEN
    // =========================================================================
    @Test
    void test12_crossBranchAppointmentCheckIn_rejectedWith403() {
        // Fresh CONFIRMED appointment belonging to Branch 2 (HCM), today 10:00 (isolated from any prior-test sweeps)
        setFixedClock(today, LocalTime.of(10, 0, 0));
        Appointment b2Seed = createAppointment(2L, 6L, 8L, today, LocalTime.of(10, 0), true, AppointmentStatus.CONFIRMED);
        MockHttpSession recepB1 = sessionFor("bk_recep_b1_a");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(
                        recepB1, b2Seed.getAppointmentId(), "Cross-branch check-in attempt", UUID.randomUUID().toString()));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());

        Appointment b2Appt = appointmentRepo.findById(b2Seed.getAppointmentId()).orElseThrow();
        assertEquals(AppointmentStatus.CONFIRMED, b2Appt.getStatus(), "Cross-branch appointment must remain CONFIRMED");
        assertTrue(visitRepo.findAllByAppointmentIdOrderByVisitIdDesc(b2Seed.getAppointmentId()).isEmpty(),
                "No Visit may be created for rejected cross-branch check-in");
    }

    // =========================================================================
    // Invalid appointment states: CANCELLED, NO_SHOW, CHECKED_IN, COMPLETED (probes DEFECT-R2)
    // =========================================================================
    @Test
    void test_cancelled_noShow_alreadyCheckedIn_andCompletedAppointments_rejectedWith409() {
        setFixedClock(today, LocalTime.of(9, 0, 0));
        MockHttpSession recepB1 = sessionFor("bk_recep_b1_a");

        // 1. Seeded CANCELLED (#1) -> 409
        ResponseStatusException cancelEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(recepB1, 1L, "Check-in cancelled", UUID.randomUUID().toString()));
        assertEquals(HttpStatus.CONFLICT, cancelEx.getStatusCode());

        // 2. Seeded NO_SHOW (#4) -> 409
        ResponseStatusException noShowEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(recepB1, 4L, "Check-in no-show", UUID.randomUUID().toString()));
        assertEquals(HttpStatus.CONFLICT, noShowEx.getStatusCode());

        // 3. Seeded CHECKED_IN (#3) with DIFFERENT requestKey -> MUST throw 409 (probes DEFECT-R2!)
        ResponseStatusException checkedInEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(recepB1, 3L, "Duplicate check-in", UUID.randomUUID().toString()),
                "DEFECT-R2: Already CHECKED_IN appointment with different requestKey must throw 409 CONFLICT");
        assertEquals(HttpStatus.CONFLICT, checkedInEx.getStatusCode());

        // 4. Seeded COMPLETED (#2) with DIFFERENT requestKey -> MUST throw 409 (probes DEFECT-R2!)
        ResponseStatusException completedEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(recepB1, 2L, "Re-check-in completed", UUID.randomUUID().toString()),
                "DEFECT-R2: COMPLETED appointment must throw 409 CONFLICT instead of returning old visit");
        assertEquals(HttpStatus.CONFLICT, completedEx.getStatusCode());
    }

    // =========================================================================
    // DEFECT-R3 probe: checkInQuickConsultation must reject CANCELLED / COMPLETED appointments
    // =========================================================================
    @Test
    void test_checkInQuickConsultation_mustRejectCancelledAndCompletedAppointments_probingDefectR3() {
        setFixedClock(today, LocalTime.of(11, 50, 0));
        MockHttpSession recepB1 = sessionFor("bk_recep_b1_a");

        ResponseStatusException cancelEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInQuickConsultation(recepB1, 1L, "Tư vấn nhanh", UUID.randomUUID().toString()),
                "DEFECT-R3: checkInQuickConsultation must reject CANCELLED appointment #1 with 409 CONFLICT");
        assertEquals(HttpStatus.CONFLICT, cancelEx.getStatusCode());

        ResponseStatusException compEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInQuickConsultation(recepB1, 2L, "Tư vấn nhanh", UUID.randomUUID().toString()),
                "DEFECT-R3: checkInQuickConsultation must reject COMPLETED appointment #2 with 409 CONFLICT");
        assertEquals(HttpStatus.CONFLICT, compEx.getStatusCode());
    }

    // =========================================================================
    // Unauthorized & Read-only staff check-in attempts -> 401 / 403
    // =========================================================================
    @Test
    void test_unauthorizedAndReadOnlyStaff_cannotPerformCheckIn() {
        Appointment appt = createAppointment(1L, 5L, 4L, today, LocalTime.of(9, 0), true, AppointmentStatus.CONFIRMED);
        setFixedClock(today, LocalTime.of(9, 0, 0));

        // Unauthenticated -> 401
        ResponseStatusException unauthEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(new MockHttpSession(), appt.getAppointmentId(), "Unauth", UUID.randomUUID().toString()));
        assertEquals(HttpStatus.UNAUTHORIZED, unauthEx.getStatusCode());

        // Patient role -> 403
        MockHttpSession patientSession = sessionFor("bk_patient_a");
        ResponseStatusException patEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(patientSession, appt.getAppointmentId(), "Patient self check-in", UUID.randomUUID().toString()));
        assertEquals(HttpStatus.FORBIDDEN, patEx.getStatusCode());

        // Read-only staff (bk_readonly_b1 has only APPOINTMENT_VIEW, NO RECEPTION_CHECKIN) -> 403
        MockHttpSession readOnlySession = sessionFor("bk_readonly_b1");
        ResponseStatusException roEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(readOnlySession, appt.getAppointmentId(), "Readonly check-in", UUID.randomUUID().toString()),
                "RBAC gap: Read-only user with only APPOINTMENT_VIEW must be blocked (403) from check-in mutations");
        assertEquals(HttpStatus.FORBIDDEN, roEx.getStatusCode());
    }

    // =========================================================================
    // Multi-day appointments (future day rejected) & branch-scoped patient search
    // =========================================================================
    @Test
    void test_multiDayAppointmentsRejected_andPatientSearchBranchScoped() {
        setFixedClock(today, LocalTime.of(9, 0, 0));
        MockHttpSession recepB1 = sessionFor("bk_recep_b1_a");

        // Seeded Appointment #6 is PENDING on TODAY+3 -> confirmAndCheckIn must reject 409
        ResponseStatusException futurePendingEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.confirmAndCheckIn(recepB1, 6L, "Future day check-in", UUID.randomUUID().toString()));
        assertEquals(HttpStatus.CONFLICT, futurePendingEx.getStatusCode());

        // Fresh CONFIRMED appointment for TODAY+1 -> checkInAppointment must reject 409
        Appointment tomorrowAppt = createAppointment(1L, 5L, 4L, today.plusDays(1), LocalTime.of(9, 0), true, AppointmentStatus.CONFIRMED);
        ResponseStatusException tomorrowEx = assertThrows(ResponseStatusException.class, () ->
                receptionService.checkInAppointment(recepB1, tomorrowAppt.getAppointmentId(), "Tomorrow check-in", UUID.randomUUID().toString()));
        assertEquals(HttpStatus.CONFLICT, tomorrowEx.getStatusCode());

        // Branch-scoped patient search: exact phone of Branch 2 patient returns crossBranch=true; non-exact name is hidden
        List<ReceptionService.PatientRow> exactCross = receptionService.searchPatients(recepB1, 1L, "0940000004");
        assertEquals(1, exactCross.size());
        assertTrue(exactCross.get(0).crossBranch(), "Exact phone search for other-branch patient must be flagged crossBranch=true");

        List<ReceptionService.PatientRow> nameCross = receptionService.searchPatients(recepB1, 1L, "Chi Nhánh HCM");
        assertTrue(nameCross.isEmpty(), "Non-exact name search must NOT leak other-branch patients");
    }
}
