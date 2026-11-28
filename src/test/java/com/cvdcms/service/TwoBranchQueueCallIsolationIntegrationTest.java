package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:two_branch_queue_call_it;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000;NON_KEYWORDS=MONTH,YEAR",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.sql.init.mode=never",
        "app.seed.demo-data=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TwoBranchQueueCallIsolationIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Bangkok");
    private static final AtomicInteger SEQ = new AtomicInteger(1);

    @Autowired private BranchRepository branchRepo;
    @Autowired private RoomRepository roomRepo;
    @Autowired private DentalChairRepository chairRepo;
    @Autowired private WorkShiftRepository shiftRepo;
    @Autowired private RoleRepository roleRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private StaffProfileRepository staffRepo;
    @Autowired private StaffBranchAssignmentRepository branchAssignRepo;
    @Autowired private StaffScheduleRepository scheduleRepo;
    @Autowired private PatientProfileRepository patientRepo;
    @Autowired private VisitRepository visitRepo;
    @Autowired private ClinicalQueueTicketRepository ticketRepo;

    @Autowired private ClinicQueueCoordinatorService coordinator;
    @Autowired private QueueWorkflowService queueWorkflowService;

    private int next() {
        return SEQ.getAndIncrement();
    }

    private Branch seedBranch(String name) {
        int n = next();
        Branch b = new Branch();
        b.setBranchCode("BR-TB-" + n);
        b.setBranchName(name);
        b.setAddress("123 Test");
        b.setOpeningTime(LocalTime.of(0, 0));
        b.setClosingTime(LocalTime.of(23, 59));
        b.setWorkingDays("2,3,4,5,6,7,CN");
        b.setIsActive(true);
        b.setResourceEngineEnabled(false);
        return branchRepo.saveAndFlush(b);
    }

    private Room seedRoom(Branch branch, String roomName) {
        int n = next();
        Room r = new Room();
        r.setBranch(branch);
        r.setRoomCode("RM-TB-" + n);
        r.setRoomName(roomName);
        r.setRoomType(RoomType.EXAM);
        r.setStatus(RoomStatus.ACTIVE);
        return roomRepo.saveAndFlush(r);
    }

    private DentalChair seedChair(Branch branch, Room room, String chairName) {
        int n = next();
        DentalChair c = new DentalChair();
        c.setBranch(branch);
        c.setRoom(room);
        c.setChairCode("CH-TB-" + n);
        c.setChairName(chairName);
        c.setStatus(ChairStatus.AVAILABLE);
        return chairRepo.saveAndFlush(c);
    }

    private WorkShift seedAllDayShift() {
        int n = next();
        WorkShift s = new WorkShift();
        s.setShiftCode("ALL-TB-" + n);
        s.setShiftName("Ca ca ngay " + n);
        s.setStartTime(LocalTime.of(0, 0));
        s.setEndTime(LocalTime.of(23, 59));
        s.setIsActive(true);
        return shiftRepo.saveAndFlush(s);
    }

    private StaffProfile seedDoctor(Branch branch, WorkShift shift, LocalDate today) {
        int n = next();
        Role role = roleRepo.findByRoleName("BAC_SI").orElseGet(() -> {
            Role r = new Role();
            r.setRoleName("BAC_SI");
            r.setIsActive(true);
            return roleRepo.saveAndFlush(r);
        });
        User u = new User();
        u.setUsername("doc_tb_" + n);
        u.setPassword("hashed");
        u.setEmail("doc_tb_" + n + "@test.local");
        u.setPhoneNumber("090200" + String.format("%04d", n));
        u.setBranch(branch);
        u.setUserType(UserType.STAFF);
        u.setStatus("ACTIVE");
        u.setIsActive(true);
        u = userRepo.saveAndFlush(u);

        StaffProfile sp = new StaffProfile();
        sp.setUser(u);
        sp.setStaffCode("BS-TB-" + n);
        sp.setFullName("BS TwoBranch " + n);
        sp.setStatus(StaffStatus.ACTIVE);
        sp = staffRepo.saveAndFlush(sp);

        StaffBranchAssignment sba = new StaffBranchAssignment();
        sba.setStaff(sp);
        sba.setBranch(branch);
        sba.setRole(role);
        sba.setStatus(AssignmentStatus.ACTIVE);
        sba.setIsPrimary(true);
        sba.setStartDate(today.minusDays(1));
        branchAssignRepo.saveAndFlush(sba);

        StaffSchedule sc = new StaffSchedule();
        sc.setStaff(sp);
        sc.setBranch(branch);
        sc.setShift(shift);
        sc.setWorkDate(today);
        sc.setStatus(ScheduleStatus.SCHEDULED);
        scheduleRepo.saveAndFlush(sc);
        return sp;
    }

    private PatientProfile seedPatient(Branch branch, String fullName) {
        int n = next();
        PatientProfile p = new PatientProfile();
        p.setPatientCode("BN-TB-" + n);
        p.setFullName(fullName);
        p.setGender("Nam");
        p.setDob(LocalDate.of(1994, 5, 10));
        p.setAddress("123 Clinic");
        p.setPhoneNumber("091300" + String.format("%04d", n));
        p.setPreferredBranch(branch);
        p.setStatus("ACTIVE");
        return patientRepo.saveAndFlush(p);
    }

    private Visit seedWaitingVisit(Branch branch, PatientProfile patient, LocalDateTime checkInAt) {
        Visit v = new Visit();
        v.setVisitCode("VS-TB-" + next());
        v.setBranch(branch);
        v.setPatientProfile(patient);
        v.setVisitType(VisitType.WALK_IN);
        v.setCheckInAt(checkInAt);
        v.setStatus(VisitStatus.WAITING);
        return visitRepo.saveAndFlush(v);
    }

    @Test
    void twoBranchesHaveStrictlyIsolatedQueueNumbersRoomsChairsAndTvBoards() {
        LocalDate today = LocalDate.now(ZONE);
        LocalDateTime now = LocalDateTime.now(ZONE);

        Branch branchA = seedBranch("Cơ sở A");
        Room roomA2 = seedRoom(branchA, "Phòng khám số 02");
        DentalChair chairA1 = seedChair(branchA, roomA2, "Ghế số 01");

        Branch branchB = seedBranch("Cơ sở B");
        Room roomB1 = seedRoom(branchB, "Phòng khám số 01");
        DentalChair chairB2 = seedChair(branchB, roomB1, "Ghế số 02");

        // Branch A: Ticket 07 CALLED in Room 02, Chair 01
        Visit vA = seedWaitingVisit(branchA, seedPatient(branchA, "Nguyễn Văn A"), now.minusMinutes(10));
        vA.setRoomId(roomA2.getRoomId());
        vA.setChairId(chairA1.getChairId());
        visitRepo.saveAndFlush(vA);

        QueueTicket tA = new QueueTicket();
        tA.setVisit(vA);
        tA.setBranch(branchA);
        tA.setQueueDate(today);
        tA.setQueueType(QueueType.EXAM);
        tA.setTicketNumber(7);
        tA.setDisplayNumber("07");
        tA.setStatus(QueueStatus.CALLED);
        tA.setCalledAt(now.minusMinutes(1));
        tA.setIsPriority(false);
        tA.setIsEmergency(false);
        tA.setPriorityScore(50);
        tA.setIssuedAt(now.minusMinutes(10));
        tA = ticketRepo.saveAndFlush(tA);

        // Branch B: Ticket 03 CALLED in Room 01, Chair 02
        Visit vB = seedWaitingVisit(branchB, seedPatient(branchB, "Trần Thị B"), now.minusMinutes(8));
        vB.setRoomId(roomB1.getRoomId());
        vB.setChairId(chairB2.getChairId());
        visitRepo.saveAndFlush(vB);

        QueueTicket tB = new QueueTicket();
        tB.setVisit(vB);
        tB.setBranch(branchB);
        tB.setQueueDate(today);
        tB.setQueueType(QueueType.EXAM);
        tB.setTicketNumber(3);
        tB.setDisplayNumber("03");
        tB.setStatus(QueueStatus.CALLED);
        tB.setCalledAt(now);
        tB.setIsPriority(false);
        tB.setIsEmergency(false);
        tB.setPriorityScore(50);
        tB.setIssuedAt(now.minusMinutes(8));
        tB = ticketRepo.saveAndFlush(tB);

        // Corrupted foreign-branch roomId / missing chair edge case on Branch A must NOT appear in called()
        Visit vBad = seedWaitingVisit(branchA, seedPatient(branchA, "BN Thiếu Phòng"), now.minusMinutes(5));
        vBad.setRoomId(roomB1.getRoomId()); // Foreign branch room!
        vBad.setChairId(chairA1.getChairId());
        visitRepo.saveAndFlush(vBad);

        QueueTicket tBad = new QueueTicket();
        tBad.setVisit(vBad);
        tBad.setBranch(branchA);
        tBad.setQueueDate(today);
        tBad.setQueueType(QueueType.EXAM);
        tBad.setTicketNumber(9);
        tBad.setDisplayNumber("09");
        tBad.setStatus(QueueStatus.CALLED);
        tBad.setCalledAt(now);
        tBad.setIsPriority(false);
        tBad.setIsEmergency(false);
        tBad.setPriorityScore(50);
        tBad.setIssuedAt(now.minusMinutes(5));
        ticketRepo.saveAndFlush(tBad);

        // Completed ticket on Branch A must NOT appear in called()
        Visit vDone = seedWaitingVisit(branchA, seedPatient(branchA, "BN Đã Xong"), now.minusMinutes(20));
        vDone.setRoomId(roomA2.getRoomId());
        vDone.setChairId(chairA1.getChairId());
        vDone.setStatus(VisitStatus.COMPLETED);
        visitRepo.saveAndFlush(vDone);

        QueueTicket tDone = new QueueTicket();
        tDone.setVisit(vDone);
        tDone.setBranch(branchA);
        tDone.setQueueDate(today);
        tDone.setQueueType(QueueType.EXAM);
        tDone.setTicketNumber(1);
        tDone.setDisplayNumber("01");
        tDone.setStatus(QueueStatus.DONE);
        tDone.setCalledAt(now.minusMinutes(15));
        tDone.setIsPriority(false);
        tDone.setIsEmergency(false);
        tDone.setPriorityScore(50);
        tDone.setIssuedAt(now.minusMinutes(20));
        ticketRepo.saveAndFlush(tDone);

        // Assert Branch A TV board
        QueueWorkflowService.PublicBoard boardA = queueWorkflowService.publicBoard(branchA.getBranchId());
        assertEquals(branchA.getBranchId(), boardA.branchId());
        assertEquals(1, boardA.called().size(), "Branch A must show ONLY valid CALLED ticket 07 (excluding Branch B, foreign room, and DONE)");
        QueueWorkflowService.PublicNumber callA = boardA.called().get(0);
        assertEquals(tA.getTicketId(), callA.ticketId());
        assertEquals("07", callA.number());
        assertEquals("Phòng khám số 02", callA.room());
        assertEquals("Ghế số 01", callA.chair());
        assertEquals(branchA.getBranchId(), callA.branchId());

        // Assert Branch B TV board
        QueueWorkflowService.PublicBoard boardB = queueWorkflowService.publicBoard(branchB.getBranchId());
        assertEquals(branchB.getBranchId(), boardB.branchId());
        assertEquals(1, boardB.called().size(), "Branch B must show ONLY valid CALLED ticket 03");
        QueueWorkflowService.PublicNumber callB = boardB.called().get(0);
        assertEquals(tB.getTicketId(), callB.ticketId());
        assertEquals("03", callB.number());
        assertEquals("Phòng khám số 01", callB.room());
        assertEquals("Ghế số 02", callB.chair());
        assertEquals(branchB.getBranchId(), callB.branchId());
    }

    @Test
    void twoBranchesCallingConcurrentlyWithSameTicketNumberAndRoomNamesStayCompletelyIsolated() throws Exception {
        LocalDate today = LocalDate.now(ZONE);
        LocalDateTime now = LocalDateTime.now(ZONE);
        WorkShift shift = seedAllDayShift();

        Branch branchA = seedBranch("Cơ sở Đồng Thời A");
        Room roomA = seedRoom(branchA, "Phòng khám số 01");
        DentalChair chairA = seedChair(branchA, roomA, "Ghế số 01");
        StaffProfile docA = seedDoctor(branchA, shift, today);

        Branch branchB = seedBranch("Cơ sở Đồng Thời B");
        Room roomB = seedRoom(branchB, "Phòng khám số 01");
        DentalChair chairB = seedChair(branchB, roomB, "Ghế số 01");
        StaffProfile docB = seedDoctor(branchB, shift, today);

        Visit vA = seedWaitingVisit(branchA, seedPatient(branchA, "BN Đồng Thời A"), now.minusMinutes(2));
        Visit vB = seedWaitingVisit(branchB, seedPatient(branchB, "BN Đồng Thời B"), now.minusMinutes(2));

        // Issue ticket 01 on Branch A and ticket 01 on Branch B (same number, independent branches)
        QueueTicket tA = new QueueTicket();
        tA.setVisit(vA); tA.setBranch(branchA); tA.setQueueDate(today); tA.setQueueType(QueueType.EXAM);
        tA.setTicketNumber(1); tA.setDisplayNumber("01"); tA.setStatus(QueueStatus.WAITING);
        tA.setIsPriority(false); tA.setIsEmergency(false); tA.setPriorityScore(50); tA.setIssuedAt(now.minusMinutes(2));
        tA = ticketRepo.saveAndFlush(tA);

        QueueTicket tB = new QueueTicket();
        tB.setVisit(vB); tB.setBranch(branchB); tB.setQueueDate(today); tB.setQueueType(QueueType.EXAM);
        tB.setTicketNumber(1); tB.setDisplayNumber("01"); tB.setStatus(QueueStatus.WAITING);
        tB.setIsPriority(false); tB.setIsEmergency(false); tB.setPriorityScore(50); tB.setIssuedAt(now.minusMinutes(2));
        tB = ticketRepo.saveAndFlush(tB);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        try {
            Future<Optional<QueueTicket>> fA = pool.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                return coordinator.autoCallNextForDoctorIfIdle(branchA.getBranchId(), docA.getStaffId(), null);
            });
            Future<Optional<QueueTicket>> fB = pool.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                return coordinator.autoCallNextForDoctorIfIdle(branchB.getBranchId(), docB.getStaffId(), null);
            });
            Optional<QueueTicket> resA = fA.get(15, TimeUnit.SECONDS);
            Optional<QueueTicket> resB = fB.get(15, TimeUnit.SECONDS);

            assertTrue(resA.isPresent(), "Branch A must call its own ticket 01");
            assertTrue(resB.isPresent(), "Branch B must call its own ticket 01");
            assertEquals(tA.getTicketId(), resA.get().getTicketId());
            assertEquals(tB.getTicketId(), resB.get().getTicketId());

            Visit reloadedA = visitRepo.findById(vA.getVisitId()).orElseThrow();
            Visit reloadedB = visitRepo.findById(vB.getVisitId()).orElseThrow();
            assertEquals(roomA.getRoomId(), reloadedA.getRoomId());
            assertEquals(chairA.getChairId(), reloadedA.getChairId());
            assertEquals(roomB.getRoomId(), reloadedB.getRoomId());
            assertEquals(chairB.getChairId(), reloadedB.getChairId());

            QueueWorkflowService.PublicBoard boardA = queueWorkflowService.publicBoard(branchA.getBranchId());
            QueueWorkflowService.PublicBoard boardB = queueWorkflowService.publicBoard(branchB.getBranchId());
            assertEquals(1, boardA.called().size());
            assertEquals(tA.getTicketId(), boardA.called().get(0).ticketId());
            assertEquals(1, boardB.called().size());
            assertEquals(tB.getTicketId(), boardB.called().get(0).ticketId());
        } finally {
            pool.shutdownNow();
        }
    }
}
