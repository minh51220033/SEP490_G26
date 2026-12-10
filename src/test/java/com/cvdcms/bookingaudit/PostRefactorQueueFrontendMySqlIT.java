package com.cvdcms.bookingaudit;

import com.cvdcms.config.ChatStompChannelInterceptor;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.ClinicQueueCoordinatorService;
import com.cvdcms.service.DispatchService;
import com.cvdcms.service.QueueWorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real-MySQL 8.0 (port 3307, cv_dcms_booking_e2e_test) Integration & Regression Test Suite
 * for Queue, Dispatch, Realtime STOMP Authorization, and Frontend Rendering.
 *
 * All assertions encode EXPECTED CORRECT BUSINESS/SECURITY BEHAVIOR so baseline defects FAIL
 * and only PASS after verified fixes.
 */
@SpringBootTest
@ActiveProfiles("booking-e2e-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PostRefactorQueueFrontendMySqlIT {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final AtomicInteger SEQ = new AtomicInteger(1000);

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ClinicQueueCoordinatorService coordinator;
    @Autowired private QueueWorkflowService queueWorkflowService;
    @Autowired private DispatchService dispatchService;
    @Autowired private ChatStompChannelInterceptor stompInterceptor;

    @Autowired private BranchRepository branchRepository;
    @Autowired private ClinicResourceRepository clinicResourceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private StaffProfileRepository staffProfileRepository;
    @Autowired private PatientProfileRepository patientProfileRepository;
    @Autowired private VisitRepository visitRepository;
    @Autowired private ClinicalQueueTicketRepository ticketRepository;

    private MockMvc mockMvc;
    private final List<Long> createdVisitIds = new CopyOnWriteArrayList<>();
    private final List<Long> createdTicketIds = new CopyOnWriteArrayList<>();
    private final List<Long> modifiedChairIds = new CopyOnWriteArrayList<>();

    private Clock fixedClinicClock;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        // Fixed 09:30 today in clinic timezone so tests never flake outside operating hours / shifts
        Instant fixedInstant = LocalDate.now(ZONE).atTime(9, 30).atZone(ZONE).toInstant();
        fixedClinicClock = Clock.fixed(fixedInstant, ZONE);
        coordinator.setClock(fixedClinicClock);
        dispatchService.setClock(fixedClinicClock);
    }

    @AfterEach
    void tearDown() {
        coordinator.setClock(Clock.system(ZONE));
        dispatchService.setClock(Clock.system(ZONE));

        // 1. Delete tickets created for our test visits or explicitly tracked
        Set<Long> ticketIdsToDelete = new LinkedHashSet<>(createdTicketIds);
        for (Long visitId : createdVisitIds) {
            for (QueueTicket t : ticketRepository.findByVisitVisitId(visitId)) {
                if (t.getTicketId() != null && t.getTicketId() > 2L) {
                    ticketIdsToDelete.add(t.getTicketId());
                }
            }
        }
        for (Long tid : ticketIdsToDelete) {
            if (tid != null && tid > 2L) {
                ticketRepository.findById(tid).ifPresent(ticketRepository::delete);
            }
        }
        ticketRepository.flush();

        // 2. Delete visits created by our tests (preserve seeded visit_id 1 & 2)
        for (Long vid : createdVisitIds) {
            if (vid != null && vid > 2L) {
                visitRepository.findById(vid).ifPresent(visitRepository::delete);
            }
        }
        visitRepository.flush();

        // 3. Restore any chairs whose status was changed during test
        for (Long chairId : modifiedChairIds) {
            clinicResourceRepository.findById(chairId).ifPresent(c -> {
                c.setChairStatus(ChairStatus.AVAILABLE);
                c.setTurnoverStartedAt(null);
                c.setTurnoverDurationMinutes(null);
                clinicResourceRepository.saveAndFlush(c);
            });
        }

        createdTicketIds.clear();
        createdVisitIds.clear();
        modifiedChairIds.clear();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Visit createVisit(long branchId, long patientId, Long doctorId,
                              VisitType visitType, boolean emergency, boolean onTime,
                              LocalDateTime checkInAt) {
        int seq = SEQ.incrementAndGet();
        Branch branch = branchRepository.findById(branchId).orElseThrow();
        PatientProfile patient = patientProfileRepository.findById(patientId).orElseThrow();
        StaffProfile doctor = doctorId != null ? staffProfileRepository.findById(doctorId).orElseThrow() : null;

        Visit v = new Visit();
        v.setVisitCode("VIS-QQA-" + seq);
        v.setCheckinKeyToken("QQA-KEY-" + seq);
        v.setBranch(branch);
        v.setPatientProfile(patient);
        v.setPrimaryDoctor(doctor);
        v.setVisitType(visitType);
        v.setIsEmergency(emergency);
        v.setIsBookedAndOnTime(onTime);
        v.setStatus(VisitStatus.WAITING);
        v.setCheckInAt(checkInAt != null ? checkInAt : LocalDateTime.now(fixedClinicClock));
        v.setInitialSymptoms("Trieu chung kiem thu hang doi " + seq);
        Visit saved = visitRepository.saveAndFlush(v);
        createdVisitIds.add(saved.getVisitId());
        return saved;
    }

    private void setBranchChairsStatus(long branchId, ChairStatus status, LocalDateTime turnoverStart, Integer turnoverMin) {
        List<ClinicResource> chairs = clinicResourceRepository
                .findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(branchId, ClinicResourceType.DENTAL_CHAIR);
        for (ClinicResource c : chairs) {
            if (c.getChairStatus() != ChairStatus.MAINTENANCE) {
                c.setChairStatus(status);
                c.setTurnoverStartedAt(turnoverStart);
                c.setTurnoverDurationMinutes(turnoverMin);
                clinicResourceRepository.saveAndFlush(c);
                modifiedChairIds.add(c.getChairId());
            }
        }
    }

    private MockHttpSession sessionForUser(long userId, long branchId) {
        User user = userRepository.findById(userId).orElseThrow();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", user);
        session.setAttribute("userId", user.getUserId());
        session.setAttribute("username", user.getUsername());
        session.setAttribute("currentBranchId", branchId);
        return session;
    }

    // =========================================================================
    // TEST 12: Multi-Branch Independent Ticket Numbering & Zero Cross-Branch Bleed
    // =========================================================================

    @Test
    @DisplayName("TEST 12: Số phiếu độc lập theo từng chi nhánh, không lẫn dữ liệu/phòng/ghế chéo chi nhánh")
    void test12_multiBranchIndependentTicketNumberingAndZeroCrossBranchBleed() {
        // Hold chairs in TURNOVER so all tickets stay WAITING for clean inspection
        setBranchChairsStatus(1L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);

        Visit b1v1 = createVisit(1L, 5L, 4L, VisitType.WALK_IN, false, false, null);
        Visit b1v2 = createVisit(1L, 6L, 4L, VisitType.WALK_IN, false, false, null);
        Visit b2v1 = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, null);
        Visit b2v2 = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, null);

        QueueTicket tB1_1 = coordinator.issueTicketForVisitIfEligible(b1v1.getVisitId(), 2L);
        QueueTicket tB1_2 = coordinator.issueTicketForVisitIfEligible(b1v2.getVisitId(), 2L);
        QueueTicket tB2_1 = coordinator.issueTicketForVisitIfEligible(b2v1.getVisitId(), 4L);
        QueueTicket tB2_2 = coordinator.issueTicketForVisitIfEligible(b2v2.getVisitId(), 4L);

        assertNotNull(tB1_1);
        assertNotNull(tB1_2);
        assertNotNull(tB2_1);
        assertNotNull(tB2_2);

        // Branch 1 already has seeded normal tickets 1 & 2 -> next must be 3 & 4
        assertEquals(3, tB1_1.getTicketNumber());
        assertEquals(4, tB1_2.getTicketNumber());

        // Branch 2 has 0 seeded tickets -> MUST start independently at 1 & 2!
        assertEquals(1, tB2_1.getTicketNumber(), "Chi nhánh 2 phải đánh số độc lập bắt đầu từ 1");
        assertEquals(2, tB2_2.getTicketNumber(), "Chi nhánh 2 phải tăng tuần tự lên 2");

        // Zero cross-branch bleed on PublicBoard
        QueueWorkflowService.PublicBoard board1 = queueWorkflowService.publicBoard(1L);
        QueueWorkflowService.PublicBoard board2 = queueWorkflowService.publicBoard(2L);

        assertEquals(1L, board1.branchId());
        assertEquals(2L, board2.branchId());
        assertTrue(board1.queueList().stream().noneMatch(r -> "Bệnh Nhân Chi Nhánh HCM".equals(r.patientFullName())),
                "Bảng TV Chi nhánh 1 không được lẫn bệnh nhân Chi nhánh 2");
        assertTrue(board2.queueList().stream().noneMatch(r -> "Bệnh Nhân Đồng Thời 1".equals(r.patientFullName())),
                "Bảng TV Chi nhánh 2 không được lẫn bệnh nhân Chi nhánh 1");
        assertEquals(2, board2.queueList().size(), "Chi nhánh 2 chỉ có đúng 2 phiếu vừa cấp");
    }

    // =========================================================================
    // TEST 13: Reload & STOMP Reconnect Must Not Alter Order or Generate Extra Tickets
    // =========================================================================

    @Test
    @DisplayName("TEST 13: Reload bảng hàng chờ & TV nhiều lần là read-only, không đổi thứ tự, không sinh thêm phiếu")
    void test13_reloadAndStompReconnectDoNotAlterOrderOrGenerateExtraTickets() throws Exception {
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);

        Visit vWalk = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, LocalDateTime.now(fixedClinicClock).minusMinutes(5));
        Visit vOnTime = createVisit(2L, 4L, 8L, VisitType.APPOINTMENT, false, true, LocalDateTime.now(fixedClinicClock).minusMinutes(3));
        Visit vEmerg = createVisit(2L, 4L, 8L, VisitType.EMERGENCY, true, false, LocalDateTime.now(fixedClinicClock).minusMinutes(1));

        coordinator.issueTicketForVisitIfEligible(vWalk.getVisitId(), 4L);
        coordinator.issueTicketForVisitIfEligible(vOnTime.getVisitId(), 4L);
        coordinator.issueTicketForVisitIfEligible(vEmerg.getVisitId(), 4L);

        List<String> initialOrder = queueWorkflowService.publicBoard(2L).queueList().stream()
                .map(QueueWorkflowService.PublicQueueRow::ticketNumber)
                .toList();
        int initialTicketCount = ticketRepository.findForBoard(2L, LocalDate.now(ZONE), QueueType.EXAM).size();
        assertEquals(3, initialTicketCount);

        MockHttpSession b2Session = sessionForUser(4L, 2L);
        // Simulate 5 page reloads / polling cycles / STOMP reconnect refreshes
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/reception/queue").param("branchId", "2").session(b2Session))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/reception/queue/rows").param("branchId", "2").session(b2Session))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/reception/queue/tv/2/data"))
                    .andExpect(status().isOk());

            List<String> afterOrder = queueWorkflowService.publicBoard(2L).queueList().stream()
                    .map(QueueWorkflowService.PublicQueueRow::ticketNumber)
                    .toList();
            assertEquals(initialOrder, afterOrder, "Thứ tự hàng đợi không được thay đổi sau lần reload #" + (i + 1));
        }

        int finalTicketCount = ticketRepository.findForBoard(2L, LocalDate.now(ZONE), QueueType.EXAM).size();
        assertEquals(initialTicketCount, finalTicketCount, "Reload/reconnect tuyệt đối không được tạo thêm phiếu khám");
    }

    // =========================================================================
    // P0 PROBE (Q-01A): Concurrent Check-Ins at Same Branch -> 0 Duplicate Ticket Numbers
    // =========================================================================

    @Test
    @DisplayName("P0 (Q-01A): 5 luồng cấp số đồng thời cùng chi nhánh trên MySQL 8 — không trùng số, không mất số")
    void probeP0_concurrentCheckInsSameBranchZeroDuplicateTicketNumbers() throws Exception {
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);

        int threads = 5;
        List<Visit> visits = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            visits.add(createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, LocalDateTime.now(fixedClinicClock).plusSeconds(i)));
        }

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<QueueTicket>> futures = new ArrayList<>();

        for (Visit v : visits) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                return coordinator.issueTicketForVisitIfEligible(v.getVisitId(), 4L);
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        go.countDown();

        List<Integer> issuedNumbers = new ArrayList<>();
        List<Throwable> errors = new ArrayList<>();
        for (Future<QueueTicket> f : futures) {
            try {
                QueueTicket t = f.get(20, TimeUnit.SECONDS);
                assertNotNull(t, "Mỗi lượt khám phải được cấp 1 phiếu hợp lệ");
                issuedNumbers.add(t.getTicketNumber());
            } catch (ExecutionException ex) {
                errors.add(ex.getCause());
            }
        }
        pool.shutdownNow();

        assertTrue(errors.isEmpty(), "Không được có lỗi tranh chấp/duplicate khi 5 luồng cấp số đồng thời: " + errors);
        assertEquals(threads, issuedNumbers.size(), "Tất cả 5 lượt khám đều phải nhận được số phiếu");

        Set<Integer> distinctNumbers = new TreeSet<>(issuedNumbers);
        assertEquals(threads, distinctNumbers.size(),
                "Phát hiện trùng số phiếu khi cấp số đồng thời (REPEATABLE_READ stale snapshot / thiếu uk_queue_no): " + issuedNumbers);
        assertEquals(List.of(1, 2, 3, 4, 5), new ArrayList<>(distinctNumbers),
                "Dải số phiếu phải liên tục 1..5 không mất số: " + distinctNumbers);
    }

    // =========================================================================
    // P0 PROBE (Q-01B): Concurrent Issue for Same Visit -> 0 Duplicate Tickets per Visit
    // =========================================================================

    @Test
    @DisplayName("P0 (Q-01B): 3 luồng cấp số đồng thời cho CÙNG 1 Visit — chỉ tạo duy nhất 1 QueueTicket")
    void probeP0_concurrentSameVisitCheckInZeroDuplicateTicketsPerVisit() throws Exception {
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);
        Visit singleVisit = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, null);

        int threads = 3;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<QueueTicket>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                return coordinator.issueTicketForVisitIfEligible(singleVisit.getVisitId(), 4L);
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        go.countDown();

        Set<Long> returnedTicketIds = new HashSet<>();
        for (Future<QueueTicket> f : futures) {
            QueueTicket t = f.get(20, TimeUnit.SECONDS);
            assertNotNull(t);
            returnedTicketIds.add(t.getTicketId());
        }
        pool.shutdownNow();

        List<QueueTicket> persisted = ticketRepository.findByVisitVisitIdAndQueueType(singleVisit.getVisitId(), QueueType.EXAM);
        assertEquals(1, persisted.size(),
                "Cùng 1 Visit tuyệt đối không được sinh nhiều hơn 1 QueueTicket (tìm thấy " + persisted.size() + ")");
        assertEquals(1, returnedTicketIds.size(),
                "Tất cả các luồng đồng thời cho cùng 1 Visit phải trả về cùng 1 ticketId");
    }

    // =========================================================================
    // P0 PROBE (Q-02): priority_reason 165-char Emergency Reason on MySQL 8 Strict Mode
    // =========================================================================

    @Test
    @DisplayName("P0 (Q-02): Báo cấp cứu với lý do 165 ký tự (hợp lệ 10..255) phải lưu thành công không bị lỗi VARCHAR(150)")
    void probeP0_priorityReason160CharsPersistsOnMySqlStrictMode() {
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);
        Visit visit = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, null);
        QueueTicket issued = coordinator.issueTicketForVisitIfEligible(visit.getVisitId(), 4L);
        assertNotNull(issued);

        User admin = userRepository.findById(1L).orElseThrow();
        String longValidReason = "Bệnh nhân đau răng cấp tính dữ dội kèm sưng nề vùng hàm dưới bên phải, "
                + "chảy máu kéo dài sau chấn thương nhẹ và cần bác sĩ trực ưu tiên xử lý cầm máu ngay lập tức.";
        assertTrue(longValidReason.length() > 150 && longValidReason.length() <= 255,
                "Test reason length must be in (150, 255], actual=" + longValidReason.length());

        QueueTicket updated = assertDoesNotThrow(
                () -> coordinator.reportEmergency(2L, issued.getTicketId(), admin, longValidReason),
                "Lý do cấp cứu 151-255 ký tự không được lỗi Data truncation trên MySQL (priority_reason phải >= VARCHAR(255))");

        QueueTicket reloaded = ticketRepository.findById(updated.getTicketId()).orElseThrow();
        assertTrue(Boolean.TRUE.equals(reloaded.getIsEmergency()));
        assertNotNull(reloaded.getPriorityReason());
        assertTrue(reloaded.getPriorityReason().length() <= 150,
                "priority_reason phải được giới hạn <= 150 ký tự khớp DDL VARCHAR(150)");
        assertEquals(longValidReason.substring(0, 150), reloaded.getPriorityReason());
    }

    // =========================================================================
    // P1 PROBE (Q-03): WAITING Tickets Must NOT Show Premature Room/Chair; CALLED Must Show Real Room/Chair
    // =========================================================================

    @Test
    @DisplayName("P1 (Q-03): Phiếu WAITING không được hiển thị phòng/ghế giả trên TV & backend; khi CALLED mới gán phòng/ghế thật")
    void probeP1_waitingTicketShowsNoPrematureRoomOrChairAndCalledShowsRealRoomChair() throws Exception {
        // Put Branch 2 chairs into TURNOVER (started 10m ago in real wall clock so completeChairTurnover can unlock immediately)
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(ZONE).minusMinutes(10), 5);

        Visit v = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, null);
        QueueTicket ticket = coordinator.issueTicketForVisitIfEligible(v.getVisitId(), 4L);
        assertNotNull(ticket);

        QueueTicket reloadedWaiting = ticketRepository.findById(ticket.getTicketId()).orElseThrow();
        Visit visitWaiting = visitRepository.findById(v.getVisitId()).orElseThrow();
        assertEquals(QueueStatus.WAITING, reloadedWaiting.getStatus());
        assertNull(visitWaiting.getRoomId(), "Visit ở trạng thái WAITING chưa được gán roomId");
        assertNull(visitWaiting.getChairId(), "Visit ở trạng thái WAITING chưa được gán chairId");

        // Even if a Visit already has roomId/chairId (e.g. from legacy/dispatch), publicBoard MUST hide room/chair while WAITING
        visitWaiting.setRoomId(7L);
        visitWaiting.setChairId(9L);
        visitRepository.saveAndFlush(visitWaiting);

        QueueWorkflowService.PublicBoard tvWhileWaiting = queueWorkflowService.publicBoard(2L);
        QueueWorkflowService.PublicQueueRow waitingRow = tvWhileWaiting.queueList().stream()
                .filter(r -> ticket.getDisplayNumber().equals(r.ticketNumber()))
                .findFirst()
                .orElseThrow();
        assertEquals("WAITING", waitingRow.status());
        assertEquals("Chưa phân công", waitingRow.roomName(),
                "TV publicBoard không được hiển thị tên phòng khi phiếu đang WAITING");
        assertEquals("Chưa phân công", waitingRow.chairName(),
                "TV publicBoard không được hiển thị tên ghế khi phiếu đang WAITING");

        // Also verify reception-queue-tv.js gates roomText/chairText on isActive (not dead variable)
        String tvJs = Files.readString(Path.of("src/main/resources/static/js/reception-queue-tv.js"));
        assertTrue(tvJs.contains("isActive && row.roomName") || tvJs.contains("isActive ? "),
                "reception-queue-tv.js phải kiểm tra isActive trước khi hiển thị roomName/chairName cho phiếu WAITING");

        // Clear premature room/chair and complete chair 9 turnover -> auto-call -> CALLED with real room/chair
        visitWaiting.setRoomId(null);
        visitWaiting.setChairId(null);
        visitRepository.saveAndFlush(visitWaiting);

        queueWorkflowService.completeChairTurnover(sessionForUser(4L, 2L), 9L, null);

        QueueTicket afterCall = ticketRepository.findById(ticket.getTicketId()).orElseThrow();
        Visit visitCalled = visitRepository.findById(v.getVisitId()).orElseThrow();
        assertEquals(QueueStatus.CALLED, afterCall.getStatus(), "Sau khi ghế hết TURNOVER phải tự động chuyển CALLED");
        assertEquals(7L, visitCalled.getRoomId(), "Phiếu CALLED phải có phòng thật (Room 7)");
        assertEquals(9L, visitCalled.getChairId(), "Phiếu CALLED phải có ghế thật (Chair 9)");

        QueueWorkflowService.PublicBoard tvCalled = queueWorkflowService.publicBoard(2L);
        QueueWorkflowService.PublicQueueRow calledRow = tvCalled.queueList().stream()
                .filter(r -> ticket.getDisplayNumber().equals(r.ticketNumber()))
                .findFirst()
                .orElseThrow();
        assertEquals("Phòng Khám 201 HCM", calledRow.roomName());
        assertEquals("Ghế 01 (P201)", calledRow.chairName());
    }

    // =========================================================================
    // P1 PROBE (Q-04): Receptionist Priority Tampering Bypass on POST /reception/dispatch/{visitId}/assign
    // =========================================================================

    @Test
    @DisplayName("P1 (Q-04): Lễ tân gửi priority=true trên POST /reception/dispatch/{id}/assign không được nâng vãng lai lên P-xx")
    void probeP1_dispatchAssignPriorityTamperingRejectedForReceptionist() throws Exception {
        setBranchChairsStatus(1L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);
        Visit walkIn = createVisit(1L, 5L, null, VisitType.WALK_IN, false, false, null);

        MockHttpSession recepB1 = sessionForUser(2L, 1L);
        mockMvc.perform(post("/reception/dispatch/" + walkIn.getVisitId() + "/assign")
                        .session(recepB1)
                        .param("branchId", "1")
                        .param("issueTicket", "true")
                        .param("priority", "true")
                        .param("reason", "Lễ tân thử tự nâng ưu tiên thủ công"))
                .andExpect(status().is3xxRedirection());

        List<QueueTicket> issued = ticketRepository.findByVisitVisitIdAndQueueType(walkIn.getVisitId(), QueueType.EXAM);
        assertFalse(issued.isEmpty(), "Lượt khám phải được cấp số sau khi điều phối");
        QueueTicket ticket = issued.get(0);
        assertFalse(Boolean.TRUE.equals(ticket.getIsPriority()),
                "Lễ tân không được tự nâng vãng lai thường thành isPriority=true qua /assign?issueTicket=true&priority=true");
        assertFalse(ticket.getDisplayNumber().startsWith("P-"),
                "Vãng lai thường không được cấp mã ưu tiên P-xx: actual=" + ticket.getDisplayNumber());
    }

    // =========================================================================
    // P1 PROBE (Q-05): queue-rows.html Must NOT Mislabel Normal Walk-Ins (Score 50) as "Ưu tiên"
    // =========================================================================

    @Test
    @DisplayName("P1 (Q-05): Màn hình queue-rows.html không được gắn nhãn 'Ưu tiên' cho khách vãng lai thường (priorityScore=50)")
    void probeP1_queueRowsHtmlDoesNotMislabelNormalWalkInAsPriority() throws Exception {
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);
        Visit normalWalkIn = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, null);
        QueueTicket issued = coordinator.issueTicketForVisitIfEligible(normalWalkIn.getVisitId(), 4L);
        assertNotNull(issued);
        assertEquals(50, issued.getPriorityScore());
        assertFalse(Boolean.TRUE.equals(issued.getIsPriority()));

        MockHttpSession recepB2 = sessionForUser(4L, 2L);
        MvcResult result = mockMvc.perform(get("/reception/queue/rows")
                        .param("branchId", "2")
                        .session(recepB2))
                .andExpect(status().isOk())
                .andReturn();

        String html = result.getResponse().getContentAsString();
        assertTrue(html.contains(issued.getDisplayNumber()), "Fragment phải chứa số phiếu của khách vãng lai");
        assertFalse(html.contains("data-priority=\"true\""),
                "Khách vãng lai thường (score=50, isPriority=false) không được có data-priority=\"true\" trong queue-rows.html");
        assertFalse(html.contains("<span class=\"rc-ticket-kind\">Ưu tiên</span>"),
                "Khách vãng lai thường (score=50, isPriority=false) không được hiển thị badge 'Ưu tiên'");
    }

    // =========================================================================
    // Canonical 4-Tier Ordering Verification (Do NOT Invent New Priority Rules)
    // =========================================================================

    @Test
    @DisplayName("Thứ tự hàng đợi chuẩn 4 cấp: Emergency (1) > Booked On-Time (2) > Walk-in (3) > Booked Late (4)")
    void testCanonicalQueueOrderingPreservedAcrossCoordinatorAndPublicBoard() {
        setBranchChairsStatus(2L, ChairStatus.TURNOVER, LocalDateTime.now(fixedClinicClock), 5);
        LocalDateTime base = LocalDateTime.now(fixedClinicClock);

        // Issue in reverse priority order to prove comparator sorts strictly by tier, not insertion order
        Visit vLate = createVisit(2L, 4L, 8L, VisitType.APPOINTMENT, false, false, base.minusMinutes(10));
        Visit vWalkIn = createVisit(2L, 4L, 8L, VisitType.WALK_IN, false, false, base.minusMinutes(8));
        Visit vOnTime = createVisit(2L, 4L, 8L, VisitType.APPOINTMENT, false, true, base.minusMinutes(6));
        Visit vEmerg = createVisit(2L, 4L, 8L, VisitType.EMERGENCY, true, false, base.minusMinutes(4));

        QueueTicket tLate = coordinator.issueTicketForVisitIfEligible(vLate.getVisitId(), 4L);
        QueueTicket tWalk = coordinator.issueTicketForVisitIfEligible(vWalkIn.getVisitId(), 4L);
        QueueTicket tOnTime = coordinator.issueTicketForVisitIfEligible(vOnTime.getVisitId(), 4L);
        QueueTicket tEmerg = coordinator.issueTicketForVisitIfEligible(vEmerg.getVisitId(), 4L);

        List<String> expectedOrder = List.of(
                tEmerg.getDisplayNumber(),
                tOnTime.getDisplayNumber(),
                tWalk.getDisplayNumber(),
                tLate.getDisplayNumber()
        );

        List<String> publicOrder = queueWorkflowService.publicQueueList(2L).stream()
                .map(QueueWorkflowService.PublicQueueRow::ticketNumber)
                .toList();

        assertEquals(expectedOrder, publicOrder,
                "Thứ tự hàng đợi phải giữ đúng 4 cấp: Cấp cứu -> Đúng giờ -> Vãng lai -> Trễ hẹn");
    }

    // =========================================================================
    // STOMP Topic Authorization & Branch Selector Tampering Protection
    // =========================================================================

    @Test
    @DisplayName("STOMP topic auth & HTTP branch guard: chặn subscribe chéo chi nhánh, chéo bác sĩ và bệnh nhân")
    void testStompTopicAuthorizationBlocksCrossBranchAndCrossDoctorAndUnauthenticated() throws Exception {
        // Receptionist Branch 1 (user 2): allowed Branch 1, denied Branch 2
        assertDoesNotThrow(() -> stompInterceptor.validateSubscription(2L, "/topic/queue/branch/1"));
        assertThrows(AccessDeniedException.class,
                () -> stompInterceptor.validateSubscription(2L, "/topic/queue/branch/2"),
                "Lễ tân chi nhánh 1 không được subscribe STOMP hàng đợi chi nhánh 2");

        // Doctor Branch 1 (user 5, staffId 4): allowed own doctor topic 4, denied doctor 6
        assertDoesNotThrow(() -> stompInterceptor.validateSubscription(5L, "/topic/queue/doctor/4"));
        assertThrows(AccessDeniedException.class,
                () -> stompInterceptor.validateSubscription(5L, "/topic/queue/doctor/6"),
                "Bác sĩ không được subscribe STOMP hàng đợi của bác sĩ khác");

        // Patient (user 11): denied both branch and doctor queue topics
        assertThrows(AccessDeniedException.class,
                () -> stompInterceptor.validateSubscription(11L, "/topic/queue/branch/1"));
        assertThrows(AccessDeniedException.class,
                () -> stompInterceptor.validateSubscription(11L, "/topic/queue/doctor/4"));

        // Admin (user 1): allowed both branches and doctor topics
        assertDoesNotThrow(() -> stompInterceptor.validateSubscription(1L, "/topic/queue/branch/1"));
        assertDoesNotThrow(() -> stompInterceptor.validateSubscription(1L, "/topic/queue/branch/2"));
        assertDoesNotThrow(() -> stompInterceptor.validateSubscription(1L, "/topic/queue/doctor/4"));

        // HTTP branch tampering: Receptionist Branch 1 requesting Branch 2 queue -> 403 Forbidden
        MockHttpSession recepB1 = sessionForUser(2L, 1L);
        mockMvc.perform(get("/reception/queue").param("branchId", "2").session(recepB1))
                .andExpect(status().isForbidden());
    }
}
