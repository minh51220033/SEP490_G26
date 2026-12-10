package com.cvdcms.postrefactor;

import com.cvdcms.DTO.ChatConversationDTO;
import com.cvdcms.DTO.ChatMessageDTO;
import com.cvdcms.DTO.ChatSendRequestDTO;
import com.cvdcms.DTO.ChatUserSearchItemDTO;
import com.cvdcms.config.ChatStompChannelInterceptor;
import com.cvdcms.config.ChatStompPrincipal;
import com.cvdcms.config.ChatWebSocketHandshakeInterceptor;
import com.cvdcms.controller.ChatWebSocketController;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ChatConversation;
import com.cvdcms.entity.ChatMessage;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.ChatChannel;
import com.cvdcms.entity.enums.ChatStatus;
import com.cvdcms.entity.enums.PrimaryRole;
import com.cvdcms.entity.enums.SenderType;
import com.cvdcms.entity.vo.ChatConversationUserStateVO;
import com.cvdcms.entity.vo.ChatHandoverLogVO;
import com.cvdcms.entity.vo.ChatMessageAttachmentVO;
import com.cvdcms.entity.vo.ChatMessageUserStateVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ChatConversationRepository;
import com.cvdcms.repository.ChatMessageRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.ChatService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.WebSocketHandler;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Post-Refactor Real MySQL 8.0 Integration, Security, Concurrency & WebSocket/STOMP Test Suite
 * for Module 3: Realtime Branch-Scoped Chatbox.
 * <p>
 * Targets ONLY the isolated test database {@code cv_dcms_post_refactor_test} on port 3307
 * via {@code application-postrefactor-mysql.properties}.
 * Asserts the EXPECTED CORRECT business & security behavior so real defects fail loudly until fixed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@ActiveProfiles("postrefactor-mysql")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
public class PostRefactorChatboxMySqlIT {

    // Seeded Branch IDs (read-only reference)
    private static final Long BRANCH_HN_ID = 1L;
    private static final Long BRANCH_HCM_ID = 2L;

    // Seeded User IDs (from post_refactor_test_seed.sql — never destructively mutated)
    private static final Long SYS_ADMIN_ID = 1L;
    private static final Long INV_MGR_B1_ID = 3L;      // INVENTORY_MANAGER with position_title lacking "kho"/"vật tư"
    private static final Long ACCOUNTANT_B1_ID = 6L;
    private static final Long DOCTOR_B1_ID = 7L;
    private static final Long RECEP_B1_A_ID = 9L;
    private static final Long RECEP_B1_B_ID = 10L;
    private static final Long RECEP_B2_ID = 11L;
    private static final Long STAFF_UNASSIGNED_ID = 12L;
    private static final Long PATIENT_A_ID = 13L;      // Branch 1, 2 PatientProfiles (BN-TEST-001, BN-TEST-002)
    private static final Long PATIENT_B_ID = 14L;      // Branch 1
    private static final Long PATIENT_C_ID = 15L;      // Branch 2
    private static final Long PATIENT_LOCKED_ID = 16L; // LOCKED

    // Seeded Conversation & Message IDs (read-only reference)
    private static final Long SEED_CONV_PATIENT_A_B1 = 1L;
    private static final Long SEED_CONV_PATIENT_B_B1 = 2L;
    private static final Long SEED_CONV_PATIENT_C_B2 = 3L;
    private static final Long SEED_CONV_DIRECT_DOC_INV_B1 = 4L;
    private static final Long SEED_MSG_PATIENT_B = 4L;

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ChatService chatService;
    @Autowired private ChatConversationRepository conversationRepository;
    @Autowired private ChatMessageRepository messageRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private ChatWebSocketHandshakeInterceptor handshakeInterceptor;
    @Autowired private ChatStompChannelInterceptor stompChannelInterceptor;
    @Autowired private ChatWebSocketController chatWebSocketController;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TransactionTemplate transactionTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    // Track freshly created test records for strict data hygiene cleanup
    private final Set<Long> createdConversationIds = ConcurrentHashMap.newKeySet();
    private final Set<Long> createdUserIds = ConcurrentHashMap.newKeySet();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        createdConversationIds.clear();
        createdUserIds.clear();
    }

    @AfterEach
    void cleanUpTestRecords() {
        // Discover any conversations created by our fresh test users (e.g. concurrent creation tests)
        if (!createdUserIds.isEmpty()) {
            for (Long uid : createdUserIds) {
                List<Long> convs = jdbcTemplate.queryForList(
                        "SELECT conversation_id FROM chat_conversations WHERE (user_id = ? OR recipient_user_id = ?) AND conversation_id > 4",
                        Long.class, uid, uid
                );
                createdConversationIds.addAll(convs);
            }
        }
        for (Long cid : createdConversationIds) {
            if (cid != null && cid > 4L) {
                jdbcTemplate.update("DELETE FROM chat_messages WHERE conversation_id = ?", cid);
                jdbcTemplate.update("DELETE FROM chat_conversations WHERE conversation_id = ?", cid);
            }
        }
        for (Long uid : createdUserIds) {
            if (uid != null && uid > 16L) {
                jdbcTemplate.update("DELETE FROM patients WHERE owner_user_id = ?", uid);
                jdbcTemplate.update("DELETE FROM staff_profiles WHERE user_id = ?", uid);
                jdbcTemplate.update("DELETE FROM users WHERE user_id = ?", uid);
            }
        }
        createdConversationIds.clear();
        createdUserIds.clear();
    }

    private User createFreshUser(PrimaryRole role, Long branchId, String tag) {
        String suffix = tag + "_" + System.nanoTime();
        User u = new User();
        u.setUsername("chatit_" + suffix);
        u.setEmail("chatit_" + suffix + "@cvdcms.test");
        u.setPhoneNumber("098" + String.format("%07d", Math.abs(suffix.hashCode()) % 10_000_000));
        u.setPassword("$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse");
        u.setPrimaryRole(role);
        u.setStatus("ACTIVE");
        if (branchId != null) {
            u.setBranch(branchRepository.findById(branchId).orElseThrow());
        }
        User saved = userRepository.saveAndFlush(u);
        createdUserIds.add(saved.getUserId());
        return saved;
    }

    private MockHttpSession sessionForUser(Long userId) {
        User u = userRepository.findById(userId).orElseThrow();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("loggedInUser", u);
        session.setAttribute("roleNames", List.of(u.getPrimaryRole().name(), u.getPrimaryRole().getLegacyCode()));
        return session;
    }

    private Message<byte[]> stompFrame(
            StompCommand command,
            String destination,
            ChatStompPrincipal principal,
            Map<String, Object> sessionAttrs) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setLeaveMutable(true);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        if (principal != null) {
            accessor.setUser(principal);
        }
        if (sessionAttrs != null) {
            accessor.setSessionAttributes(sessionAttrs);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    // =========================================================================
    // SUITE A: Real MySQL 8.0 & Hibernate 6 JSON Persistence, Precision & Order
    // =========================================================================

    @Test
    @DisplayName("A1: Seeded chat rows & full JSON VO round-trip persist and reload accurately from MySQL 8.0")
    void A1_seededConversationsAndJsonRoundTrip_persistAndReloadFromMySql() {
        // 1. Verify all 4 seeded conversations & 6 messages load cleanly with real Hibernate JSON deserialization
        ChatConversation seedConv1 = conversationRepository.findByIdWithDetails(SEED_CONV_PATIENT_A_B1).orElseThrow();
        assertEquals("CHAT-SEED-001", seedConv1.getConversationCode());
        assertEquals(PATIENT_A_ID, seedConv1.getUser().getUserId());
        assertEquals(BRANCH_HN_ID, seedConv1.getBranch().getBranchId());
        assertNotNull(seedConv1.getUserState(PATIENT_A_ID));
        assertNotNull(seedConv1.getUserState(PATIENT_A_ID).getLastReadAt());

        List<ChatMessage> seedMsgs = messageRepository.findByConversationIdOrderBySentAtAsc(SEED_CONV_PATIENT_A_B1);
        assertEquals(3, seedMsgs.size());
        assertEquals(SenderType.PATIENT, seedMsgs.get(0).getSenderType());
        assertNotNull(seedMsgs.get(0).getUserState(PATIENT_A_ID));
        assertTrue(Boolean.TRUE.equals(seedMsgs.get(0).getUserState(PATIENT_A_ID).getIsRead()));

        // 2. Round-trip ALL 4 Chat JSON VOs in a fresh transaction and reload in a separate transaction
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "a1");
        LocalDateTime ts = LocalDateTime.of(2026, 12, 1, 10, 15, 30);

        Long[] savedIds = transactionTemplate.execute(status -> {
            Branch b1 = branchRepository.findById(BRANCH_HN_ID).orElseThrow();
            ChatConversation conv = new ChatConversation();
            conv.setUser(freshPatient);
            conv.setBranch(b1);
            conv.setChannel(ChatChannel.WEB_WIDGET);
            conv.setStatus(ChatStatus.STAFF_HANDLING);
            conv.setCreatedAt(ts);
            conv.setLastMessageAt(ts);
            conv.putUserState(freshPatient.getUserId(), ChatConversationUserStateVO.builder()
                    .lastReadAt(ts)
                    .clearedAt(ts.minusMinutes(5))
                    .pinned(true)
                    .muted(false)
                    .build());
            conv.setHandoverLogs(new ArrayList<>(List.of(
                    ChatHandoverLogVO.builder()
                            .fromStaffId(8L)
                            .toStaffId(9L)
                            .reason("Chuyển ca trực lễ tân")
                            .handedOverAt(ts)
                            .build()
            )));
            ChatConversation savedConv = conversationRepository.saveAndFlush(conv);
            createdConversationIds.add(savedConv.getConversationId());

            ChatMessage msg = new ChatMessage();
            msg.setConversation(savedConv);
            msg.setSenderType(SenderType.PATIENT);
            msg.setSenderId(freshPatient.getUserId());
            msg.setMessageText("Kiểm tra JSON round-trip trên MySQL 8.0");
            msg.setIsRead(false);
            msg.setIsEdited(false);
            msg.setIsRecalled(false);
            msg.setAttachments(new ArrayList<>(List.of(
                    ChatMessageAttachmentVO.builder()
                            .url("/uploads/chat/xray-01.png")
                            .fileName("xray-01.png")
                            .mimeType("image/png")
                            .byteSize(24576L)
                            .build()
            )));
            msg.putUserState(freshPatient.getUserId(), ChatMessageUserStateVO.builder()
                    .isRead(true)
                    .readAt(ts)
                    .isDeleted(false)
                    .build());
            ChatMessage savedMsg = messageRepository.saveAndFlush(msg);
            return new Long[]{savedConv.getConversationId(), savedMsg.getMessageId()};
        });

        assertNotNull(savedIds);
        // Reload in completely new persistence context
        transactionTemplate.executeWithoutResult(status -> {
            ChatConversation reloadedConv = conversationRepository.findByIdWithDetails(savedIds[0]).orElseThrow();
            ChatConversationUserStateVO uState = reloadedConv.getUserState(freshPatient.getUserId());
            assertNotNull(uState);
            assertEquals(ts, uState.getLastReadAt());
            assertEquals(ts.minusMinutes(5), uState.getClearedAt());
            assertEquals(Boolean.TRUE, uState.getPinned());
            assertEquals(Boolean.FALSE, uState.getMuted());
            assertEquals(1, reloadedConv.getHandoverLogs().size());
            assertEquals("Chuyển ca trực lễ tân", reloadedConv.getHandoverLogs().get(0).getReason());
            assertEquals(ts, reloadedConv.getHandoverLogs().get(0).getHandedOverAt());

            ChatMessage reloadedMsg = messageRepository.findByIdWithConversation(savedIds[1]).orElseThrow();
            assertEquals(1, reloadedMsg.getAttachments().size());
            assertEquals("xray-01.png", reloadedMsg.getAttachments().get(0).getFileName());
            assertEquals(24576L, reloadedMsg.getAttachments().get(0).getByteSize());
            ChatMessageUserStateVO mState = reloadedMsg.getUserState(freshPatient.getUserId());
            assertNotNull(mState);
            assertEquals(Boolean.TRUE, mState.getIsRead());
            assertEquals(ts, mState.getReadAt());
            assertEquals(Boolean.FALSE, mState.getIsDeleted());
        });
    }

    @Test
    @DisplayName("A2: Hibernate 6 dirty tracking persists in-place mutations on existing JSON VO map entries")
    void A2_hibernateDirtyTracking_inPlaceJsonVoMutationPersistsToMySql() throws Exception {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "a2");
        ChatMessageDTO sent = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("Tin nhắn test Hibernate JSON dirty tracking").build()
        );
        createdConversationIds.add(sent.getConversationId());

        // sendMessage already wrote readBy[freshPatient] = {isRead=true, isDeleted=false}.
        // Now deleteMessageForUser loads that SAME ChatMessage, gets existing VO, mutates isDeleted=true in place.
        chatService.deleteMessageForUser(freshPatient.getUserId(), sent.getMessageId());

        // Reload in brand-new persistence context and confirm SQL UPDATE actually flushed to MySQL
        ChatMessage reloadedMsg = transactionTemplate.execute(s ->
                messageRepository.findByIdWithConversation(sent.getMessageId()).orElseThrow()
        );
        assertNotNull(reloadedMsg.getUserState(freshPatient.getUserId()));
        assertTrue(Boolean.TRUE.equals(reloadedMsg.getUserState(freshPatient.getUserId()).getIsDeleted()),
                "In-place mutation of existing readBy VO entry must flush isDeleted=true to MySQL");
        assertNotNull(reloadedMsg.getUserState(freshPatient.getUserId()).getDeletedAt());

        @SuppressWarnings("unchecked")
        List<ChatMessageDTO> visibleForPatient = (List<ChatMessageDTO>) chatService
                .getConversationMessages(freshPatient.getUserId(), sent.getConversationId())
                .get("messages");
        assertTrue(visibleForPatient.isEmpty(), "Self-deleted message must stay hidden after DB reload");

        // Second check: markConversationAsRead twice mutates existing ChatConversationUserStateVO in place
        chatService.markConversationAsRead(RECEP_B1_A_ID, sent.getConversationId());
        ChatConversationUserStateVO firstState = transactionTemplate.execute(s ->
                conversationRepository.findByIdWithDetails(sent.getConversationId()).orElseThrow()
                        .getUserState(RECEP_B1_A_ID)
        );
        Thread.sleep(1050);
        ChatMessageDTO secondSent = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder()
                        .conversationId(sent.getConversationId())
                        .messageText("Tin nhắn 2 test in-place VO update")
                        .build()
        );
        chatService.markConversationAsRead(RECEP_B1_A_ID, sent.getConversationId());
        ChatConversationUserStateVO secondState = transactionTemplate.execute(s ->
                conversationRepository.findByIdWithDetails(sent.getConversationId()).orElseThrow()
                        .getUserState(RECEP_B1_A_ID)
        );
        assertNotNull(firstState);
        assertNotNull(secondState);
        assertNotNull(firstState.getLastReadAt());
        assertNotNull(secondState.getLastReadAt());
        assertTrue(secondState.getLastReadAt().isAfter(firstState.getLastReadAt()),
                "Second markConversationAsRead in-place VO mutation must flush updated lastReadAt to MySQL");
        assertEquals(secondSent.getMessageId(), secondState.getLastReadMessageId(),
                "Second markConversationAsRead in-place VO mutation must flush updated lastReadMessageId to MySQL");
    }

    @Test
    @DisplayName("A3 [CHAT-HIGH-3]: markConversationAsRead & deleteConversationForUser must NOT overwrite chat_conversations.last_message_at")
    void A3_markAsReadAndSelfDelete_mustNotMutateConversationLastMessageAt() {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "a3");
        ChatMessageDTO sent = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("Tin nhắn gốc 10 phút trước").build()
        );
        Long convId = sent.getConversationId();
        createdConversationIds.add(convId);

        // Set last_message_at back 10 minutes in MySQL to detect @UpdateTimestamp overwrite deterministically
        jdbcTemplate.update(
                "UPDATE chat_conversations SET last_message_at = DATE_SUB(NOW(), INTERVAL 10 MINUTE) WHERE conversation_id = ?",
                convId
        );
        Timestamp beforeRead = jdbcTemplate.queryForObject(
                "SELECT last_message_at FROM chat_conversations WHERE conversation_id = ?",
                Timestamp.class, convId
        );

        chatService.markConversationAsRead(RECEP_B1_A_ID, convId);

        Timestamp afterRead = jdbcTemplate.queryForObject(
                "SELECT last_message_at FROM chat_conversations WHERE conversation_id = ?",
                Timestamp.class, convId
        );
        assertEquals(beforeRead, afterRead,
                "[CHAT-HIGH-3] markConversationAsRead corrupted chat_conversations.last_message_at via @UpdateTimestamp! "
                        + "Before=" + beforeRead + ", After=" + afterRead);

        chatService.deleteConversationForUser(RECEP_B1_B_ID, convId);
        Timestamp afterDeleteSelf = jdbcTemplate.queryForObject(
                "SELECT last_message_at FROM chat_conversations WHERE conversation_id = ?",
                Timestamp.class, convId
        );
        assertEquals(beforeRead, afterDeleteSelf,
                "[CHAT-HIGH-3] deleteConversationForUser corrupted chat_conversations.last_message_at via @UpdateTimestamp! "
                        + "Before=" + beforeRead + ", After=" + afterDeleteSelf);
    }

    @Test
    @DisplayName("A4 [CHAT-CRITICAL-2]: New message sent within the same second after markRead/clear must remain unread & visible on MySQL DATETIME(0)")
    void A4_mysqlDatetimeZeroPrecision_sameSecondNewMessageAfterReadOrClearMustRemainVisibleAndUnread() throws Exception {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "a4");
        ChatMessageDTO m1 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("Tin 1 trước khi đọc/xóa").build()
        );
        Long convId = m1.getConversationId();
        createdConversationIds.add(convId);

        // Align right after a second boundary (100ms..250ms) so markRead/clear gets non-zero nanos (.1xx)
        // while the immediately following sendMessage lands in the exact same MySQL DATETIME(0) second!
        waitForEarlyWindowInSecond();

        // 1. Mark read, then immediately send new message in the same wall-clock second
        chatService.markConversationAsRead(RECEP_B1_A_ID, convId);
        ChatMessageDTO m2 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder()
                        .conversationId(convId)
                        .messageText("Tin 2 gửi ngay trong cùng giây sau khi đã đọc")
                        .build()
        );

        Page<ChatConversationDTO> inboxAfterRead = chatService.searchInboxConversations(
                RECEP_B1_A_ID, freshPatient.getUsername(), null, BRANCH_HN_ID, false, PageRequest.of(0, 10)
        );
        assertEquals(1, inboxAfterRead.getTotalElements());
        assertTrue(inboxAfterRead.getContent().get(0).getUnreadCount() >= 1,
                "[CHAT-CRITICAL-2] New message #" + m2.getMessageId()
                        + " sent within the same second after markConversationAsRead was silently marked READ due to MySQL DATETIME(0) vs JSON nanosecond precision!");

        // 2. Clear conversation (delete for self), then immediately send new message in the same second
        waitForEarlyWindowInSecond();
        chatService.deleteConversationForUser(RECEP_B1_B_ID, convId);
        ChatMessageDTO m3 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder()
                        .conversationId(convId)
                        .messageText("Tin 3 gửi ngay trong cùng giây sau khi xóa hội thoại phía tôi")
                        .build()
        );

        @SuppressWarnings("unchecked")
        List<ChatMessageDTO> visibleAfterClear = (List<ChatMessageDTO>) chatService
                .getConversationMessages(RECEP_B1_B_ID, convId)
                .get("messages");
        boolean m3Visible = visibleAfterClear.stream().anyMatch(dto -> Objects.equals(dto.getMessageId(), m3.getMessageId()));
        assertTrue(m3Visible,
                "[CHAT-CRITICAL-2] New message #" + m3.getMessageId()
                        + " sent within the same second after deleteConversationForUser was silently HIDDEN as deleted due to MySQL DATETIME(0) vs JSON nanosecond precision!");
    }

    private void waitForEarlyWindowInSecond() throws InterruptedException {
        long deadline = System.currentTimeMillis() + 2500;
        while (System.currentTimeMillis() < deadline) {
            int nanos = LocalDateTime.now().getNano();
            if (nanos >= 100_000_000 && nanos <= 300_000_000) {
                return;
            }
            Thread.sleep(20);
        }
    }

    @Test
    @DisplayName("A5: Long conversation history (150 messages) reloads with exact content & deterministic (sentAt ASC, messageId ASC) ordering")
    void A5_longHistory150Messages_deterministicOrderingAndReloadAccuracy() {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "a5");
        Long convId = null;
        List<Long> expectedIds = new ArrayList<>(150);

        for (int i = 1; i <= 150; i++) {
            Long senderId = (i % 2 == 1) ? freshPatient.getUserId() : RECEP_B1_A_ID;
            ChatMessageDTO dto = chatService.sendMessage(
                    senderId,
                    ChatSendRequestDTO.builder()
                            .conversationId(convId)
                            .messageText("Long history msg #" + i)
                            .build()
            );
            if (convId == null) {
                convId = dto.getConversationId();
                createdConversationIds.add(convId);
            }
            expectedIds.add(dto.getMessageId());
        }

        Map<String, Object> loaded = chatService.getConversationMessages(freshPatient.getUserId(), convId);
        @SuppressWarnings("unchecked")
        List<ChatMessageDTO> messages = (List<ChatMessageDTO>) loaded.get("messages");
        assertEquals(150, messages.size(), "All 150 messages must reload accurately");

        for (int i = 0; i < 150; i++) {
            ChatMessageDTO cur = messages.get(i);
            assertEquals(expectedIds.get(i), cur.getMessageId(), "Message order mismatch at index " + i);
            assertEquals("Long history msg #" + (i + 1), cur.getMessageText());
            assertEquals(i == 0, cur.isFirstMessageInConversation(), "Only first initiator message should have firstMessageInConversation=true");
            if (i > 0) {
                ChatMessageDTO prev = messages.get(i - 1);
                assertFalse(cur.getSentAt().isBefore(prev.getSentAt()), "sentAt must be non-decreasing");
                if (cur.getSentAt().isEqual(prev.getSentAt())) {
                    assertTrue(cur.getMessageId() > prev.getMessageId(), "Same-second messages must be ordered by messageId ASC");
                }
            }
        }
    }

    // =========================================================================
    // SUITE B: Authorization, Role/Branch Isolation, Per-User State & Edit/Recall
    // =========================================================================

    @Test
    @DisplayName("B1 [CHAT-CRITICAL-1]: INVENTORY_MANAGER without 'kho'/'vật tư' in StaffProfile must resolve to QUAN_LY_KHO and be blocked from patient chats")
    void B1_inventoryManager_mustNotEscalateToReceptionistOrAccessPatientChats() {
        String resolvedRole = chatService.resolvePrimaryRoleCode(INV_MGR_B1_ID);
        assertEquals("QUAN_LY_KHO", resolvedRole,
                "[CHAT-CRITICAL-1] User inv_mgr_b1 (primary_role=INVENTORY_MANAGER) escalated to role '" + resolvedRole + "'!");

        ResponseStatusException readEx = assertThrows(ResponseStatusException.class,
                () -> chatService.getConversationMessages(INV_MGR_B1_ID, SEED_CONV_PATIENT_A_B1),
                "[CHAT-CRITICAL-1] INVENTORY_MANAGER must receive 403 FORBIDDEN when reading a patient conversation");
        assertEquals(HttpStatus.FORBIDDEN, readEx.getStatusCode());

        ResponseStatusException sendEx = assertThrows(ResponseStatusException.class,
                () -> chatService.sendMessage(INV_MGR_B1_ID,
                        ChatSendRequestDTO.builder()
                                .conversationId(SEED_CONV_PATIENT_A_B1)
                                .messageText("Unauthorized reply from warehouse")
                                .build()),
                "[CHAT-CRITICAL-1] INVENTORY_MANAGER must receive 403 FORBIDDEN when replying to a patient conversation");
        assertEquals(HttpStatus.FORBIDDEN, sendEx.getStatusCode());

        Page<ChatConversationDTO> invInbox = chatService.searchInboxConversations(
                INV_MGR_B1_ID, null, null, BRANCH_HN_ID, false, PageRequest.of(0, 50)
        );
        boolean seesPatientConv = invInbox.getContent().stream()
                .anyMatch(c -> Objects.equals(c.getConversationId(), SEED_CONV_PATIENT_A_B1)
                        || Objects.equals(c.getConversationId(), SEED_CONV_PATIENT_B_B1));
        assertFalse(seesPatientConv, "[CHAT-CRITICAL-1] INVENTORY_MANAGER inbox must NEVER include patient conversations");

        assertFalse(chatService.canAccessBranchTopic(INV_MGR_B1_ID, BRANCH_HN_ID),
                "[CHAT-CRITICAL-1] INVENTORY_MANAGER must NOT be allowed to subscribe to /topic/chat/branch/1");
    }

    @Test
    @DisplayName("B2: Patient isolation — blocked from other patients' conversations, staff inbox, recipient search & locked accounts")
    void B2_patientIsolation_cannotAccessOtherPatientOrStaffInboxOrSpecifyRecipient() {
        // Patient A trying to read/write/mutate Patient B's conversation (Conv 2, Msg 4)
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.getConversationMessages(PATIENT_A_ID, SEED_CONV_PATIENT_B_B1)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.sendMessage(PATIENT_A_ID, ChatSendRequestDTO.builder()
                        .conversationId(SEED_CONV_PATIENT_B_B1).messageText("Intrusion").build())).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.markConversationAsRead(PATIENT_A_ID, SEED_CONV_PATIENT_B_B1)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.deleteConversationForUser(PATIENT_A_ID, SEED_CONV_PATIENT_B_B1)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.editMessage(PATIENT_A_ID, SEED_MSG_PATIENT_B, "Hacked")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.recallMessage(PATIENT_A_ID, SEED_MSG_PATIENT_B)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.deleteMessageForUser(PATIENT_A_ID, SEED_MSG_PATIENT_B)).getStatusCode());

        // Patient A cannot access staff inbox, search recipients, start direct chat, or pass recipientUserId
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.requireInboxAccess(PATIENT_A_ID)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.searchRecipientUsers(PATIENT_A_ID, null, null, null)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.startOrGetConversationWithRecipient(PATIENT_A_ID, DOCTOR_B1_ID, BRANCH_HN_ID)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.sendMessage(PATIENT_A_ID, ChatSendRequestDTO.builder()
                        .recipientUserId(RECEP_B1_A_ID).messageText("Direct attempt").build())).getStatusCode());

        // Locked patient rejected everywhere
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.getOrInitMyWidgetConversation(PATIENT_LOCKED_ID)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.sendMessage(PATIENT_LOCKED_ID, ChatSendRequestDTO.builder()
                        .messageText("Locked attempt").build())).getStatusCode());
    }

    @Test
    @DisplayName("B3: Accountant isolation, strict Branch 1 vs Branch 2 isolation, Admin cross-branch, and fail-closed unassigned staff")
    void B3_accountantAndBranchIsolation_plusFailClosedUnassignedStaff() {
        // Accountant (Branch 1) blocked from patient chats & patient recipient search
        assertEquals("KE_TOAN", chatService.resolvePrimaryRoleCode(ACCOUNTANT_B1_ID));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.getConversationMessages(ACCOUNTANT_B1_ID, SEED_CONV_PATIENT_A_B1)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.startOrGetConversationWithRecipient(ACCOUNTANT_B1_ID, PATIENT_A_ID, BRANCH_HN_ID)).getStatusCode());
        assertTrue(chatService.searchRecipientUsers(ACCOUNTANT_B1_ID, null, "BENH_NHAN", BRANCH_HN_ID).isEmpty());
        assertFalse(chatService.canAccessBranchTopic(ACCOUNTANT_B1_ID, BRANCH_HN_ID));

        // Branch 1 staff blocked from Branch 2 conversations & filtering Branch 2
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.getConversationMessages(RECEP_B1_A_ID, SEED_CONV_PATIENT_C_B2)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.searchInboxConversations(RECEP_B1_A_ID, null, null, BRANCH_HCM_ID, false, PageRequest.of(0, 10))).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.searchRecipientUsers(RECEP_B1_A_ID, null, null, BRANCH_HCM_ID)).getStatusCode());

        // Branch 2 staff blocked from Branch 1 but can access Branch 2
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.getConversationMessages(RECEP_B2_ID, SEED_CONV_PATIENT_A_B1)).getStatusCode());
        assertEquals(SEED_CONV_PATIENT_C_B2, chatService.getConversationMessages(RECEP_B2_ID, SEED_CONV_PATIENT_C_B2).get("conversationId"));

        // System Admin accesses both Branch 1 & Branch 2
        assertEquals(SEED_CONV_PATIENT_A_B1, chatService.getConversationMessages(SYS_ADMIN_ID, SEED_CONV_PATIENT_A_B1).get("conversationId"));
        assertEquals(SEED_CONV_PATIENT_C_B2, chatService.getConversationMessages(SYS_ADMIN_ID, SEED_CONV_PATIENT_C_B2).get("conversationId"));

        // Unassigned staff (user 12, primary_branch_id=NULL, no staff_profile) fails closed across all APIs
        assertTrue(chatService.getAccessibleBranchesForInbox(STAFF_UNASSIGNED_ID).isEmpty());
        assertFalse(chatService.canAccessBranchTopic(STAFF_UNASSIGNED_ID, BRANCH_HN_ID));
        assertEquals(0L, chatService.getTotalUnreadCount(STAFF_UNASSIGNED_ID));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.searchInboxConversations(STAFF_UNASSIGNED_ID, null, null, null, false, PageRequest.of(0, 10))).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.searchRecipientUsers(STAFF_UNASSIGNED_ID, null, null, null)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.getConversationMessages(STAFF_UNASSIGNED_ID, SEED_CONV_PATIENT_A_B1)).getStatusCode());
    }

    @Test
    @DisplayName("B4: Direct 1-1 staff conversation privacy & multi-profile patient recipient search")
    void B4_directOneToOnePrivacy_andMultiProfilePatientSearch() {
        // Seed Conv 4 is direct 1-1 between doctor_b1 (7) and inv_mgr_b1 (3) in Branch 1.
        // Same-branch Receptionist A (9) is NOT a participant -> 403 FORBIDDEN & hidden from inbox
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.getConversationMessages(RECEP_B1_A_ID, SEED_CONV_DIRECT_DOC_INV_B1)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.sendMessage(RECEP_B1_A_ID, ChatSendRequestDTO.builder()
                        .conversationId(SEED_CONV_DIRECT_DOC_INV_B1).messageText("Eavesdrop").build())).getStatusCode());
        Page<ChatConversationDTO> recepInbox = chatService.searchInboxConversations(
                RECEP_B1_A_ID, null, null, BRANCH_HN_ID, false, PageRequest.of(0, 50));
        assertFalse(recepInbox.getContent().stream().anyMatch(c -> Objects.equals(c.getConversationId(), SEED_CONV_DIRECT_DOC_INV_B1)));

        // Both participants & Admin can view Conv 4
        assertEquals(true, chatService.getConversationMessages(DOCTOR_B1_ID, SEED_CONV_DIRECT_DOC_INV_B1).get("directConversation"));
        assertEquals(true, chatService.getConversationMessages(INV_MGR_B1_ID, SEED_CONV_DIRECT_DOC_INV_B1).get("directConversation"));
        assertEquals(true, chatService.getConversationMessages(SYS_ADMIN_ID, SEED_CONV_DIRECT_DOC_INV_B1).get("directConversation"));

        // Multi-profile patient search: searching child profile "BN-TEST-002" returns 1 User (patient_a, id=13) with count=2 & existingConv=1
        List<ChatUserSearchItemDTO> matches = chatService.searchRecipientUsers(RECEP_B1_A_ID, "BN-TEST-002", "BENH_NHAN", BRANCH_HN_ID);
        assertEquals(1, matches.size());
        assertEquals(PATIENT_A_ID, matches.get(0).getUserId());
        assertEquals(2, matches.get(0).getPatientProfileCount());
        assertEquals(SEED_CONV_PATIENT_A_B1, matches.get(0).getExistingConversationId());
    }

    @Test
    @DisplayName("B5: Independent per-user read/unread & self-delete states do not mutate shared ChatMessage.isRead or affect peers")
    void B5_independentPerUserReadUnreadAndSelfDelete_doesNotMutateSharedIsRead() throws Exception {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "b5");
        ChatMessageDTO m1 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("B5 tin nhắn 1").build()
        );
        Long convId = m1.getConversationId();
        createdConversationIds.add(convId);

        ChatMessageDTO m2 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().conversationId(convId).messageText("B5 tin nhắn 2").build()
        );

        // Before reading: Recep A, Recep B, Doctor all see unreadCount = 2 on this conversation
        assertEquals(2L, getConvUnreadForUser(RECEP_B1_A_ID, freshPatient.getUsername()));
        assertEquals(2L, getConvUnreadForUser(RECEP_B1_B_ID, freshPatient.getUsername()));
        assertEquals(2L, getConvUnreadForUser(DOCTOR_B1_ID, freshPatient.getUsername()));

        // Recep A marks conversation read -> Recep A = 0, Recep B & Doctor STILL 2, DB is_read STILL 0
        chatService.markConversationAsRead(RECEP_B1_A_ID, convId);
        assertEquals(0L, getConvUnreadForUser(RECEP_B1_A_ID, freshPatient.getUsername()));
        assertEquals(2L, getConvUnreadForUser(RECEP_B1_B_ID, freshPatient.getUsername()));
        assertEquals(2L, getConvUnreadForUser(DOCTOR_B1_ID, freshPatient.getUsername()));

        Boolean sharedIsRead = jdbcTemplate.queryForObject(
                "SELECT is_read FROM chat_messages WHERE message_id = ?", Boolean.class, m1.getMessageId());
        assertEquals(Boolean.FALSE, sharedIsRead, "Shared chat_messages.is_read must remain false");

        // Recep A deletes m1 for self -> Recep A sees only [m2], Patient & Recep B still see [m1, m2]
        chatService.deleteMessageForUser(RECEP_B1_A_ID, m1.getMessageId());
        assertEquals(List.of(m2.getMessageId()), getVisibleMessageIds(RECEP_B1_A_ID, convId));
        assertEquals(List.of(m1.getMessageId(), m2.getMessageId()), getVisibleMessageIds(freshPatient.getUserId(), convId));
        assertEquals(List.of(m1.getMessageId(), m2.getMessageId()), getVisibleMessageIds(RECEP_B1_B_ID, convId));

        // Recep A clears whole conversation -> hidden from Recep A's inbox, visible to Recep B
        chatService.deleteConversationForUser(RECEP_B1_A_ID, convId);
        Page<ChatConversationDTO> aInboxCleared = chatService.searchInboxConversations(
                RECEP_B1_A_ID, freshPatient.getUsername(), null, BRANCH_HN_ID, false, PageRequest.of(0, 10));
        assertEquals(0, aInboxCleared.getTotalElements());
        Page<ChatConversationDTO> bInboxStillThere = chatService.searchInboxConversations(
                RECEP_B1_B_ID, freshPatient.getUsername(), null, BRANCH_HN_ID, false, PageRequest.of(0, 10));
        assertEquals(1, bInboxStillThere.getTotalElements());

        // Wait >1s (avoiding DATETIME(0) precision bug tested in A4) then send m3 -> reappears for Recep A with ONLY m3
        Thread.sleep(1100);
        ChatMessageDTO m3 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().conversationId(convId).messageText("B5 tin nhắn 3 sau xóa").build()
        );
        Page<ChatConversationDTO> aInboxReappeared = chatService.searchInboxConversations(
                RECEP_B1_A_ID, freshPatient.getUsername(), null, BRANCH_HN_ID, false, PageRequest.of(0, 10));
        assertEquals(1, aInboxReappeared.getTotalElements());
        assertEquals(List.of(m3.getMessageId()), getVisibleMessageIds(RECEP_B1_A_ID, convId));
    }

    private long getConvUnreadForUser(Long viewerId, String keyword) {
        Page<ChatConversationDTO> page = chatService.searchInboxConversations(
                viewerId, keyword, null, BRANCH_HN_ID, false, PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
        return page.getContent().get(0).getUnreadCount();
    }

    @SuppressWarnings("unchecked")
    private List<Long> getVisibleMessageIds(Long viewerId, Long convId) {
        List<ChatMessageDTO> list = (List<ChatMessageDTO>) chatService.getConversationMessages(viewerId, convId).get("messages");
        return list.stream().map(ChatMessageDTO::getMessageId).toList();
    }

    @Test
    @DisplayName("B6: Edit & Recall 10-minute window, ownership checks, recalled keyword exclusion & input validation")
    void B6_editAndRecallTenMinuteWindow_andValidationGuards() {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "b6");
        String secretWord = "TuKhoaBiMatB6_" + System.nanoTime();
        ChatMessageDTO m1 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("Nội dung gốc " + secretWord).build()
        );
        Long convId = m1.getConversationId();
        createdConversationIds.add(convId);

        ChatMessageDTO m2 = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().conversationId(convId).messageText("Tin nhắn sẽ hết hạn 10 phút").build()
        );

        // Blank & >2000 char rejected with 400
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> chatService.sendMessage(freshPatient.getUserId(),
                        ChatSendRequestDTO.builder().conversationId(convId).messageText("   ").build())).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> chatService.sendMessage(freshPatient.getUserId(),
                        ChatSendRequestDTO.builder().conversationId(convId).messageText("x".repeat(2001)).build())).getStatusCode());

        // Non-owner cannot edit or recall
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.editMessage(RECEP_B1_A_ID, m1.getMessageId(), "Sửa trái phép")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> chatService.recallMessage(RECEP_B1_A_ID, m1.getMessageId())).getStatusCode());

        // Owner edits m1 within 10 min -> persisted in MySQL
        ChatMessageDTO edited = chatService.editMessage(freshPatient.getUserId(), m1.getMessageId(), "Đã sửa " + secretWord);
        assertEquals("EDIT", edited.getEventType());
        assertTrue(edited.isEdited());
        assertNotNull(edited.getEditedAt());
        assertEquals("Đã sửa " + secretWord, edited.getMessageText());

        // Owner recalls m1 within 10 min -> text masked & excluded from inbox keyword search
        ChatMessageDTO recalled = chatService.recallMessage(freshPatient.getUserId(), m1.getMessageId());
        assertEquals("RECALL", recalled.getEventType());
        assertTrue(recalled.isRecalled());
        assertEquals(ChatService.RECALLED_MESSAGE_PLACEHOLDER, recalled.getMessageText());

        // Cannot edit recalled message or recall twice
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> chatService.editMessage(freshPatient.getUserId(), m1.getMessageId(), "Sửa sau thu hồi")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> chatService.recallMessage(freshPatient.getUserId(), m1.getMessageId())).getStatusCode());

        // Recalled text excluded from inbox keyword search
        Page<ChatConversationDTO> kwSearch = chatService.searchInboxConversations(
                RECEP_B1_A_ID, secretWord, null, BRANCH_HN_ID, false, PageRequest.of(0, 10));
        assertEquals(0, kwSearch.getTotalElements(), "Recalled message text must not match inbox keyword search");

        // Age m2 past 10 minutes via SQL -> both edit & recall rejected with 400
        jdbcTemplate.update(
                "UPDATE chat_messages SET sent_at = DATE_SUB(NOW(), INTERVAL 11 MINUTE) WHERE message_id = ?",
                m2.getMessageId()
        );
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> chatService.editMessage(freshPatient.getUserId(), m2.getMessageId(), "Quá hạn sửa")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> chatService.recallMessage(freshPatient.getUserId(), m2.getMessageId())).getStatusCode());
    }

    // =========================================================================
    // SUITE C: Retry Deduplication, Idempotency & Multi-Threaded Concurrency
    // =========================================================================

    @Test
    @DisplayName("C1: Sequential retry with identical clientMessageId persists only 1 row in MySQL")
    void C1_sequentialRetryDedup_sameClientMessageIdCreatesSingleRow() {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "c1");
        String cidKey = "seq-dedup-" + UUID.randomUUID();
        ChatSendRequestDTO req = ChatSendRequestDTO.builder()
                .messageText("Gửi lặp tuần tự")
                .clientMessageId(cidKey)
                .build();

        ChatMessageDTO first = chatService.sendMessage(freshPatient.getUserId(), req);
        createdConversationIds.add(first.getConversationId());
        ChatMessageDTO second = chatService.sendMessage(freshPatient.getUserId(), req);

        assertEquals(first.getMessageId(), second.getMessageId());
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_messages WHERE conversation_id = ?",
                Integer.class, first.getConversationId());
        assertEquals(1, count, "Sequential retry with same clientMessageId must create exactly 1 row");
    }

    @Test
    @DisplayName("C2 [CHAT-HIGH-5]: Concurrent double-submit with identical clientMessageId must insert only 1 row")
    void C2_concurrentDoubleSubmit_sameClientMessageIdMustNotInsertDuplicateRows() throws Exception {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "c2");
        // Pre-create conversation so this test isolates clientMessageId dedup race
        ChatMessageDTO init = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("Init conv C2").build()
        );
        Long convId = init.getConversationId();
        createdConversationIds.add(convId);

        int threads = 5;
        String sharedClientMsgId = "concurrent-dedup-" + UUID.randomUUID();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ChatMessageDTO>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return chatService.sendMessage(
                        freshPatient.getUserId(),
                        ChatSendRequestDTO.builder()
                                .conversationId(convId)
                                .messageText("Double-clicked payload")
                                .clientMessageId(sharedClientMsgId)
                                .build()
                );
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        Set<Long> returnedIds = new HashSet<>();
        for (Future<ChatMessageDTO> f : futures) {
            returnedIds.add(f.get(15, TimeUnit.SECONDS).getMessageId());
        }
        pool.shutdownNow();

        Integer rowsForPayload = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_messages WHERE conversation_id = ? AND message_text = 'Double-clicked payload'",
                Integer.class, convId
        );
        assertEquals(1, rowsForPayload,
                "[CHAT-HIGH-5] Concurrent double-submit with identical clientMessageId inserted " + rowsForPayload + " duplicate rows into MySQL!");
        assertEquals(1, returnedIds.size(),
                "[CHAT-HIGH-5] All concurrent retries must resolve to the same messageId, got: " + returnedIds);
    }

    @Test
    @DisplayName("C3 [CHAT-HIGH-5]: Retry with same clientMessageId after Edit/Recall must NOT return stale cached text")
    void C3_retryAfterEditOrRecall_mustNotReturnStaleCachedMessage() {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "c3");
        String clientIdEdit = "stale-edit-" + UUID.randomUUID();
        String clientIdRecall = "stale-recall-" + UUID.randomUUID();

        ChatMessageDTO mEdit = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("Original before edit").clientMessageId(clientIdEdit).build()
        );
        Long convId = mEdit.getConversationId();
        createdConversationIds.add(convId);

        chatService.editMessage(freshPatient.getUserId(), mEdit.getMessageId(), "Updated after edit");
        ChatMessageDTO retryEdit = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().conversationId(convId).messageText("Original before edit").clientMessageId(clientIdEdit).build()
        );
        assertEquals("Updated after edit", retryEdit.getMessageText(),
                "[CHAT-HIGH-5] Retry after edit returned stale cached text from recentClientMessages!");
        assertTrue(retryEdit.isEdited(), "[CHAT-HIGH-5] Retry after edit must preserve isEdited=true");

        ChatMessageDTO mRecall = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().conversationId(convId).messageText("Sensitive text to recall").clientMessageId(clientIdRecall).build()
        );
        chatService.recallMessage(freshPatient.getUserId(), mRecall.getMessageId());
        ChatMessageDTO retryRecall = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().conversationId(convId).messageText("Sensitive text to recall").clientMessageId(clientIdRecall).build()
        );
        assertTrue(retryRecall.isRecalled(),
                "[CHAT-HIGH-5] Retry after recall returned stale unrecalled DTO from recentClientMessages!");
        assertEquals(ChatService.RECALLED_MESSAGE_PLACEHOLDER, retryRecall.getMessageText(),
                "[CHAT-HIGH-5] Retry after recall leaked recalled text: " + retryRecall.getMessageText());
    }

    @Test
    @DisplayName("C4 [CHAT-HIGH-4]: Concurrent first-message & direct-chat creation must NOT create duplicate active conversations")
    void C4_concurrentConversationCreation_mustNotCreateDuplicateActiveConversations() throws Exception {
        // Part 1: 5 concurrent first messages from a brand-new patient with no conversationId
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "c4pat");
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ChatMessageDTO>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return chatService.sendMessage(
                        freshPatient.getUserId(),
                        ChatSendRequestDTO.builder().messageText("First concurrent msg #" + idx).build()
                );
            }));
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        for (Future<ChatMessageDTO> f : futures) {
            ChatMessageDTO dto = f.get(15, TimeUnit.SECONDS);
            createdConversationIds.add(dto.getConversationId());
        }

        Integer activePatientConvs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_conversations WHERE user_id = ? AND recipient_user_id IS NULL AND status <> 'CLOSED'",
                Integer.class, freshPatient.getUserId()
        );
        assertEquals(1, activePatientConvs,
                "[CHAT-HIGH-4] Concurrent first patient sends created " + activePatientConvs + " duplicate active conversations!");

        // Part 2: 4 concurrent direct-conversation starts between two fresh Branch 1 staff members (both directions)
        User staffX = createFreshUser(PrimaryRole.RECEPTIONIST, BRANCH_HN_ID, "c4sx");
        User staffY = createFreshUser(PrimaryRole.DOCTOR, BRANCH_HN_ID, "c4sy");
        CountDownLatch ready2 = new CountDownLatch(4);
        CountDownLatch start2 = new CountDownLatch(1);
        List<Future<Map<String, Object>>> futures2 = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final boolean forward = (i % 2 == 0);
            futures2.add(pool.submit(() -> {
                ready2.countDown();
                start2.await(5, TimeUnit.SECONDS);
                return chatService.startOrGetConversationWithRecipient(
                        forward ? staffX.getUserId() : staffY.getUserId(),
                        forward ? staffY.getUserId() : staffX.getUserId(),
                        BRANCH_HN_ID
                );
            }));
        }
        assertTrue(ready2.await(5, TimeUnit.SECONDS));
        start2.countDown();
        for (Future<Map<String, Object>> f : futures2) {
            Map<String, Object> res = f.get(15, TimeUnit.SECONDS);
            createdConversationIds.add(((Number) res.get("conversationId")).longValue());
        }
        pool.shutdownNow();

        Integer activeDirectConvs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_conversations WHERE recipient_user_id IS NOT NULL "
                        + "AND ((user_id = ? AND recipient_user_id = ?) OR (user_id = ? AND recipient_user_id = ?)) "
                        + "AND status <> 'CLOSED'",
                Integer.class, staffX.getUserId(), staffY.getUserId(), staffY.getUserId(), staffX.getUserId()
        );
        assertEquals(1, activeDirectConvs,
                "[CHAT-HIGH-4] Concurrent direct conversation starts created " + activeDirectConvs + " duplicate active 1-1 conversations!");
    }

    @Test
    @DisplayName("C5: Concurrent multi-user messaging into same conversation persists all messages with deterministic order")
    void C5_concurrentMessagingIntoExistingConversation_noLostMessagesAndDeterministicOrder() throws Exception {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "c5");
        ChatMessageDTO seed = chatService.sendMessage(
                freshPatient.getUserId(),
                ChatSendRequestDTO.builder().messageText("Seed msg C5").build()
        );
        Long convId = seed.getConversationId();
        createdConversationIds.add(convId);

        int threads = 6;
        int msgsPerThread = 3; // 18 concurrent messages + 1 seed = 19 total
        Long[] actors = {freshPatient.getUserId(), RECEP_B1_A_ID, DOCTOR_B1_ID};
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        AtomicInteger failures = new AtomicInteger(0);

        for (int t = 0; t < threads; t++) {
            final int tid = t;
            final Long actorId = actors[t % actors.length];
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                int ok = 0;
                for (int m = 0; m < msgsPerThread; m++) {
                    try {
                        chatService.sendMessage(actorId, ChatSendRequestDTO.builder()
                                .conversationId(convId)
                                .messageText("C5-T" + tid + "-M" + m)
                                .build());
                        ok++;
                    } catch (Exception ex) {
                        failures.incrementAndGet();
                    }
                }
                return ok;
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        int totalOk = 0;
        for (Future<Integer> f : futures) {
            totalOk += f.get(20, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        assertEquals(0, failures.get(), "Concurrent messaging should not fail");
        assertEquals(threads * msgsPerThread, totalOk);

        @SuppressWarnings("unchecked")
        List<ChatMessageDTO> reloaded = (List<ChatMessageDTO>) chatService
                .getConversationMessages(freshPatient.getUserId(), convId)
                .get("messages");
        assertEquals(1 + threads * msgsPerThread, reloaded.size(), "Zero messages should be lost under concurrency");
    }

    @Test
    @DisplayName("C6 [CHAT-HIGH-2]: Concurrent per-user JSON state updates (user_states_json & read_by_json) must NOT lose peer updates")
    void C6_concurrentPerUserJsonStateUpdates_mustNotLoseConcurrentReadOrDeleteStates() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        int lostReadByRounds = 0;
        int lostConvStateRounds = 0;
        int rounds = 8;

        try {
            for (int r = 0; r < rounds; r++) {
                User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "c6r" + r);
                ChatMessageDTO m = chatService.sendMessage(
                        freshPatient.getUserId(),
                        ChatSendRequestDTO.builder().messageText("Concurrent JSON state round " + r).build()
                );
                Long convId = m.getConversationId();
                Long msgId = m.getMessageId();
                createdConversationIds.add(convId);

                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch start = new CountDownLatch(1);

                Future<?> f1 = pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    chatService.markConversationAsRead(RECEP_B1_A_ID, convId);
                    return null;
                });
                Future<?> f2 = pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    chatService.markConversationAsRead(DOCTOR_B1_ID, convId);
                    return null;
                });

                assertTrue(ready.await(5, TimeUnit.SECONDS));
                start.countDown();
                f1.get(15, TimeUnit.SECONDS);
                f2.get(15, TimeUnit.SECONDS);

                ChatConversation reloadedConv = transactionTemplate.execute(s ->
                        conversationRepository.findByIdWithDetails(convId).orElseThrow());
                ChatMessage reloadedMsg = transactionTemplate.execute(s ->
                        messageRepository.findByIdWithConversation(msgId).orElseThrow());

                if (reloadedConv.getUserState(RECEP_B1_A_ID) == null || reloadedConv.getUserState(DOCTOR_B1_ID) == null) {
                    lostConvStateRounds++;
                }
                if (reloadedMsg.getUserState(RECEP_B1_A_ID) == null || reloadedMsg.getUserState(DOCTOR_B1_ID) == null) {
                    lostReadByRounds++;
                }
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(0, lostConvStateRounds,
                "[CHAT-HIGH-2] Lost update detected on chat_conversations.user_states_json in "
                        + lostConvStateRounds + "/" + rounds + " concurrent markConversationAsRead rounds!");
        assertEquals(0, lostReadByRounds,
                "[CHAT-HIGH-2] Lost update detected on chat_messages.read_by_json in "
                        + lostReadByRounds + "/" + rounds + " concurrent markConversationAsRead rounds!");
    }

    // =========================================================================
    // SUITE D: WebSocket/STOMP Auth & HTTP SecurityConfig (Real Spring Beans)
    // =========================================================================

    @Test
    @DisplayName("D1 [CHAT-MEDIUM-1]: WebSocket handshake enforces session auth & must reject users locked in DB after login")
    void D1_websocketHandshake_enforcesSessionAuthAndRejectsDbLockedUser() {
        ServerHttpResponse res = mock(ServerHttpResponse.class);
        WebSocketHandler handler = mock(WebSocketHandler.class);

        // 1. Unauthenticated -> rejected
        MockHttpServletRequest unauthReq = new MockHttpServletRequest();
        assertFalse(handshakeInterceptor.beforeHandshake(new ServletServerHttpRequest(unauthReq), res, handler, new HashMap<>()));

        // 2. Active user -> accepted & attributes populated
        MockHttpServletRequest activeReq = new MockHttpServletRequest();
        activeReq.setSession(sessionForUser(RECEP_B1_A_ID));
        Map<String, Object> attrs = new HashMap<>();
        assertTrue(handshakeInterceptor.beforeHandshake(new ServletServerHttpRequest(activeReq), res, handler, attrs));
        assertEquals(RECEP_B1_A_ID, attrs.get(ChatWebSocketHandshakeInterceptor.ATTR_USER_ID));
        assertEquals("recep_b1_a", attrs.get(ChatWebSocketHandshakeInterceptor.ATTR_USERNAME));

        // 3. Locked user -> rejected
        MockHttpServletRequest lockedReq = new MockHttpServletRequest();
        lockedReq.setSession(sessionForUser(PATIENT_LOCKED_ID));
        assertFalse(handshakeInterceptor.beforeHandshake(new ServletServerHttpRequest(lockedReq), res, handler, new HashMap<>()));

        // 4. Stale HttpSession check: user logged in while ACTIVE, then admin LOCKS account in MySQL DB
        User freshUser = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "d1stale");
        MockHttpSession staleSession = sessionForUser(freshUser.getUserId()); // cached User has status=ACTIVE
        jdbcTemplate.update("UPDATE users SET status = 'LOCKED' WHERE user_id = ?", freshUser.getUserId());

        MockHttpServletRequest staleReq = new MockHttpServletRequest();
        staleReq.setSession(staleSession);
        boolean allowedAfterDbLock = handshakeInterceptor.beforeHandshake(
                new ServletServerHttpRequest(staleReq), res, handler, new HashMap<>());
        assertFalse(allowedAfterDbLock,
                "[CHAT-MEDIUM-1] ChatWebSocketHandshakeInterceptor accepted a stale HttpSession whose user was LOCKED in DB!");
    }

    @Test
    @DisplayName("D2 [CHAT-CRITICAL-1]: STOMP channel interceptor enforces CONNECT, SUBSCRIBE & SEND across all roles and blocks INVENTORY_MANAGER")
    void D2_stompChannelInterceptor_enforcesConnectSubscribeSendAndBlocksInventoryManager() {
        MessageChannel dummyChannel = mock(MessageChannel.class);

        // CONNECT auth
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.preSend(stompFrame(StompCommand.CONNECT, null, null, new HashMap<>()), dummyChannel));
        Map<String, Object> sessionAttrs = new HashMap<>();
        sessionAttrs.put(ChatWebSocketHandshakeInterceptor.ATTR_USER_ID, RECEP_B1_A_ID);
        sessionAttrs.put(ChatWebSocketHandshakeInterceptor.ATTR_USERNAME, "recep_b1_a");
        Message<?> connected = stompChannelInterceptor.preSend(stompFrame(StompCommand.CONNECT, null, null, sessionAttrs), dummyChannel);
        assertInstanceOf(ChatStompPrincipal.class, StompHeaderAccessor.wrap(connected).getUser());

        // Patient subscriptions
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(PATIENT_A_ID, "/user/queue/chat/messages"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(PATIENT_A_ID, "/topic/chat/branch/1"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(PATIENT_A_ID, "/topic/chat/admin"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(PATIENT_A_ID, "/topic/customer-care/branch/1"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(PATIENT_A_ID, "/topic/queue/branch/1"));

        // Branch 1 Receptionist & Doctor subscriptions
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(RECEP_B1_A_ID, "/topic/chat/branch/1"));
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(DOCTOR_B1_ID, "/topic/chat/branch/1"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(RECEP_B1_A_ID, "/topic/chat/branch/2"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(RECEP_B1_A_ID, "/topic/chat/admin"));

        // Accountant & Unassigned Staff blocked from branch topics
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(ACCOUNTANT_B1_ID, "/topic/chat/branch/1"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(STAFF_UNASSIGNED_ID, "/topic/chat/branch/1"));

        // INVENTORY_MANAGER (inv_mgr_b1) MUST be blocked from /topic/chat/branch/1 and /topic/customer-care/branch/1
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.validateSubscription(INV_MGR_B1_ID, "/topic/chat/branch/1"),
                "[CHAT-CRITICAL-1] INVENTORY_MANAGER was allowed to subscribe to /topic/chat/branch/1!");
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.validateSubscription(INV_MGR_B1_ID, "/topic/customer-care/branch/1"),
                "[CHAT-CRITICAL-1] INVENTORY_MANAGER was allowed to subscribe to /topic/customer-care/branch/1!");

        // Admin allowed everywhere; unknown topic rejected
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(SYS_ADMIN_ID, "/topic/chat/admin"));
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(SYS_ADMIN_ID, "/topic/chat/branch/1"));
        assertDoesNotThrow(() -> stompChannelInterceptor.validateSubscription(SYS_ADMIN_ID, "/topic/chat/branch/2"));
        assertThrows(AccessDeniedException.class, () -> stompChannelInterceptor.validateSubscription(SYS_ADMIN_ID, "/topic/unknown/room"));

        // SEND destination whitelist
        ChatStompPrincipal p = new ChatStompPrincipal(RECEP_B1_A_ID, "recep_b1_a");
        assertNotNull(stompChannelInterceptor.preSend(stompFrame(StompCommand.SEND, "/app/chat.send", p, null), dummyChannel));
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.preSend(stompFrame(StompCommand.SEND, "/app/chat.other", p, null), dummyChannel));
        assertThrows(AccessDeniedException.class,
                () -> stompChannelInterceptor.preSend(stompFrame(StompCommand.SEND, "/app/chat.send", null, new HashMap<>()), dummyChannel));
    }

    @Test
    @DisplayName("D3 [CHAT-MEDIUM-3]: HTTP SecurityConfig & ChatRestController RBAC + invalid start payload returns 400 not 500")
    void D3_httpSecurityAndRestEndpoints_mockMvcWithSpringSecurity() throws Exception {
        // 1. Unauthenticated access checks
        mockMvc.perform(get("/api/chat/context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false));

        mockMvc.perform(get("/api/chat/my-conversation"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/chat/conversations"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/chat/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageText\":\"unauth\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/chat"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        // 2. Authenticated Patient A checks
        MockHttpSession patientASession = sessionForUser(PATIENT_A_ID);
        mockMvc.perform(get("/chat").session(patientASession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/recipients").session(patientASession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/conversations/" + SEED_CONV_PATIENT_B_B1 + "/messages").session(patientASession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/my-conversation").session(patientASession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value(SEED_CONV_PATIENT_A_B1));

        // 3. Authenticated Receptionist B1 checks
        MockHttpSession recepB1Session = sessionForUser(RECEP_B1_A_ID);
        mockMvc.perform(get("/chat").session(recepB1Session))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/chat/conversations/" + SEED_CONV_PATIENT_C_B2 + "/messages").session(recepB1Session))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/chat/conversations/" + SEED_CONV_PATIENT_A_B1 + "/messages").session(recepB1Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value(SEED_CONV_PATIENT_A_B1));

        // 4. Malformed non-numeric targetUserId on POST /api/chat/conversations/start must return 400 (not unhandled 500 NumberFormatException)
        try {
            MvcResult badStartRes = mockMvc.perform(post("/api/chat/conversations/start")
                            .session(recepB1Session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"targetUserId\":\"abc\",\"branchId\":1}"))
                    .andReturn();
            assertEquals(HttpStatus.BAD_REQUEST.value(), badStartRes.getResponse().getStatus(),
                    "[CHAT-MEDIUM-3] Non-numeric targetUserId on POST /api/chat/conversations/start returned HTTP "
                            + badStartRes.getResponse().getStatus() + " instead of 400 Bad Request!");
        } catch (jakarta.servlet.ServletException ex) {
            fail("[CHAT-MEDIUM-3] Non-numeric targetUserId on POST /api/chat/conversations/start threw unhandled "
                    + ex.getCause() + " (HTTP 500) instead of returning 400 Bad Request!");
        }
    }

    @Test
    @DisplayName("D4: End-to-end REST POST /api/chat/messages & STOMP /app/chat.send persist cleanly to MySQL and reload")
    void D4_stompSendAndRestBroadcast_persistsToMySqlAndRoutesToCorrectTopics() throws Exception {
        User freshPatient = createFreshUser(PrimaryRole.PATIENT, BRANCH_HN_ID, "d4");
        MockHttpSession patientSession = sessionForUser(freshPatient.getUserId());

        // 1. Send via REST MockMvc -> persists to MySQL & broadcasts STOMP
        String payload = objectMapper.writeValueAsString(ChatSendRequestDTO.builder()
                .messageText("Xin chào qua REST API")
                .clientMessageId("d4-rest-" + UUID.randomUUID())
                .build());
        MvcResult restRes = mockMvc.perform(post("/api/chat/messages")
                        .session(patientSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageText").value("Xin chào qua REST API"))
                .andExpect(jsonPath("$.firstMessageInConversation").value(true))
                .andReturn();

        @SuppressWarnings("unchecked")
        Map<String, Object> body = objectMapper.readValue(restRes.getResponse().getContentAsString(), Map.class);
        Long convId = ((Number) body.get("conversationId")).longValue();
        createdConversationIds.add(convId);

        // 2. Send reply via STOMP ChatWebSocketController.handleSendMessage -> persists to MySQL
        chatWebSocketController.handleSendMessage(
                ChatSendRequestDTO.builder()
                        .conversationId(convId)
                        .messageText("Phản hồi qua STOMP /app/chat.send")
                        .build(),
                new ChatStompPrincipal(RECEP_B1_A_ID, "recep_b1_a"),
                SimpMessageHeaderAccessor.create()
        );

        // 3. Unauthenticated STOMP send rejected
        assertThrows(AccessDeniedException.class, () -> chatWebSocketController.handleSendMessage(
                ChatSendRequestDTO.builder().conversationId(convId).messageText("Unauth").build(),
                null,
                SimpMessageHeaderAccessor.create()
        ));

        // 4. Reload via REST GET confirms both messages persisted in order
        mockMvc.perform(get("/api/chat/conversations/" + convId + "/messages").session(patientSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].messageText").value("Xin chào qua REST API"))
                .andExpect(jsonPath("$.messages[1].messageText").value("Phản hồi qua STOMP /app/chat.send"));
    }
}
