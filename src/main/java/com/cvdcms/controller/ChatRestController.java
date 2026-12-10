package com.cvdcms.controller;

import com.cvdcms.DTO.ChatConversationDTO;
import com.cvdcms.DTO.ChatMessageDTO;
import com.cvdcms.DTO.ChatSendRequestDTO;
import com.cvdcms.DTO.ChatUserSearchItemDTO;
import com.cvdcms.entity.User;
import com.cvdcms.service.ChatService;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API Controller phục vụ chức năng Realtime Chat theo Cơ sở (cho cả Floating Widget và trang Hộp thư):
 * <ul>
 *     <li>Ngữ cảnh &amp; hội thoại Floating Widget: {@code GET /api/chat/context}, {@code GET /api/chat/my-conversation}.</li>
 *     <li>Đếm tổng số tin nhắn chưa đọc riêng theo từng tài khoản (dựa trên trạng thái cá nhân, không sửa {@code ChatMessage.isRead}):
 *     {@code GET /api/chat/unread-count}.</li>
 *     <li>Tìm kiếm người nhận trong cùng cơ sở &amp; khởi tạo hội thoại trực tiếp:
 *     {@code GET /api/chat/recipients}, {@code GET /api/chat/recipients/page}, {@code POST /api/chat/conversations/start}.</li>
 *     <li>Danh sách hội thoại &amp; lịch sử tin nhắn: {@code GET /api/chat/conversations},
 *     {@code GET /api/chat/conversations/{conversationId}/messages}.</li>
 *     <li><b>Luồng gửi tin nhắn chính từ Frontend JS:</b> {@code POST /api/chat/messages} → {@link ChatService#sendMessage}
 *     lưu MySQL → {@link ChatWebSocketController#broadcastSavedMessage} phát đồng bộ realtime qua STOMP.</li>
 *     <li>Chỉnh sửa &amp; thu hồi tin nhắn trong vòng 10 phút kể từ lúc gửi:
 *     {@code PUT /api/chat/messages/{messageId}}, {@code POST /api/chat/messages/{messageId}/recall}.</li>
 *     <li>Xóa tin nhắn / xóa hội thoại chỉ ở phía tài khoản hiện tại và đánh dấu đã đọc riêng theo từng người dùng:
 *     {@code DELETE /api/chat/messages/{messageId}/self}, {@code DELETE /api/chat/conversations/{conversationId}/self},
 *     {@code POST /api/chat/conversations/{conversationId}/read}.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/chat")
public class ChatRestController {

    private final ChatService chatService;
    private final ChatWebSocketController chatWebSocketController;

    public ChatRestController(
            ChatService chatService,
            ChatWebSocketController chatWebSocketController) {
        this.chatService = chatService;
        this.chatWebSocketController = chatWebSocketController;
    }

    /**
     * Lấy {@code userId} từ {@link HttpSession} (thuộc tính {@code loggedInUser});
     * ném {@link ResponseStatusException} với mã {@code 401 UNAUTHORIZED} nếu chưa đăng nhập.
     */
    private Long requireSessionUserId(HttpSession session) {
        Object obj = session != null ? session.getAttribute("loggedInUser") : null;
        if (obj instanceof User user && user.getUserId() != null) {
            return user.getUserId();
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để sử dụng chức năng chat.");
    }

    /**
     * Kiểm tra trạng thái đăng nhập và thông tin cơ sở của người dùng cho Floating Chat Widget.
     */
    @GetMapping("/context")
    public ResponseEntity<Map<String, Object>> getChatContext(HttpSession session) {
        Object obj = session != null ? session.getAttribute("loggedInUser") : null;
        if (!(obj instanceof User user) || user.getUserId() == null) {
            Map<String, Object> unauth = new LinkedHashMap<>();
            unauth.put("authenticated", false);
            unauth.put("totalUnreadCount", 0L);
            return ResponseEntity.ok(unauth);
        }
        try {
            return ResponseEntity.ok(chatService.getUserChatContext(user.getUserId()));
        } catch (Exception ex) {
            Map<String, Object> unauth = new LinkedHashMap<>();
            unauth.put("authenticated", false);
            unauth.put("totalUnreadCount", 0L);
            return ResponseEntity.ok(unauth);
        }
    }

    /**
     * Lấy tổng số tin nhắn chưa đọc của riêng tài khoản đang đăng nhập (phục vụ Badge trên Sidebar và Icon User).
     */
    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Object>> getUnreadCount(HttpSession session) {
        Object obj = session != null ? session.getAttribute("loggedInUser") : null;
        if (!(obj instanceof User user) || user.getUserId() == null) {
            return ResponseEntity.ok(Map.of("authenticated", false, "totalUnreadCount", 0L));
        }
        try {
            long totalUnread = chatService.getTotalUnreadCount(user.getUserId());
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("authenticated", true);
            res.put("userId", user.getUserId());
            res.put("totalUnreadCount", totalUnread);
            return ResponseEntity.ok(res);
        } catch (Exception ex) {
            return ResponseEntity.ok(Map.of("authenticated", false, "totalUnreadCount", 0L));
        }
    }

    /**
     * Lấy cuộc hội thoại hiện tại (kèm lịch sử tin nhắn) của người dùng đang đăng nhập trên Floating Widget.
     */
    @GetMapping("/my-conversation")
    public ResponseEntity<Map<String, Object>> getMyWidgetConversation(HttpSession session) {
        Long userId = requireSessionUserId(session);
        return ResponseEntity.ok(chatService.getOrInitMyWidgetConversation(userId));
    }

    /**
     * Tìm kiếm tất cả các tài khoản trong cùng cơ sở để gửi tin nhắn.
     * Chỉ cho phép các vai trò ngoài Bệnh nhân (LE_TAN, BAC_SI, QUAN_LY_KHO, KE_TOAN, ADMIN).
     * Bệnh nhân gọi API này sẽ bị từ chối với lỗi 403 FORBIDDEN.
     */
    @GetMapping("/recipients")
    public ResponseEntity<List<ChatUserSearchItemDTO>> searchRecipientUsers(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "role", required = false) String role,
            @RequestParam(name = "branchId", required = false) Long branchId,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        if (page != null || size != null) {
            int safePage = page != null ? Math.max(page, 0) : 0;
            int safeSize = size != null ? Math.min(Math.max(size, 1), 100) : 30;
            Page<ChatUserSearchItemDTO> paged = chatService.searchRecipientUsersPage(
                    userId, keyword, role, branchId, PageRequest.of(safePage, safeSize));
            return ResponseEntity.ok()
                    .header("X-Total-Count", String.valueOf(paged.getTotalElements()))
                    .header("X-Total-Pages", String.valueOf(paged.getTotalPages()))
                    .header("X-Has-More", String.valueOf(paged.hasNext()))
                    .body(paged.getContent());
        }
        return ResponseEntity.ok(chatService.searchRecipientUsers(userId, keyword, role, branchId));
    }

    /**
     * Tìm kiếm tài khoản người nhận có phân trang chuẩn Page<ChatUserSearchItemDTO>.
     */
    @GetMapping("/recipients/page")
    public ResponseEntity<Page<ChatUserSearchItemDTO>> searchRecipientUsersPage(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "role", required = false) String role,
            @RequestParam(name = "branchId", required = false) Long branchId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "30") int size,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return ResponseEntity.ok(chatService.searchRecipientUsersPage(
                userId, keyword, role, branchId, PageRequest.of(safePage, safeSize)));
    }

    /**
     * Mở hoặc tạo mới cuộc hội thoại với một tài khoản người nhận cụ thể trong cùng cơ sở.
     * Chỉ dành cho các vai trò ngoài Bệnh nhân (LE_TAN, BAC_SI, QUAN_LY_KHO, KE_TOAN, ADMIN).
     */
    @PostMapping("/conversations/start")
    public ResponseEntity<Map<String, Object>> startConversationWithRecipient(
            @RequestBody Map<String, Object> body,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        Long targetUserId = null;
        Long branchId = null;

        if (body != null) {
            targetUserId = parseOptionalLong(body.get("targetUserId"), "Mã tài khoản người nhận không hợp lệ.");
            branchId = parseOptionalLong(body.get("branchId"), "Mã cơ sở không hợp lệ.");
        }

        return ResponseEntity.ok(chatService.startOrGetConversationWithRecipient(userId, targetUserId, branchId));
    }

    private Long parseOptionalLong(Object raw, String errorMessage) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number num) {
            return num.longValue();
        }
        if (raw instanceof String str) {
            String trimmed = str.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            try {
                return Long.parseLong(trimmed);
            } catch (NumberFormatException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage);
    }

    /**
     * Tìm kiếm, lọc và phân trang danh sách cuộc hội thoại cho Hộp thư nhân viên / Admin.
     */
    @GetMapping("/conversations")
    public ResponseEntity<Page<ChatConversationDTO>> searchConversations(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "initiatorRole", required = false) String initiatorRole,
            @RequestParam(name = "branchId", required = false) Long branchId,
            @RequestParam(name = "unreadOnly", required = false) Boolean unreadOnly,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "30") int size,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        Page<ChatConversationDTO> result = chatService.searchInboxConversations(
                userId, keyword, initiatorRole, branchId, unreadOnly, pageable
        );
        return ResponseEntity.ok(result);
    }

    /**
     * Xem lịch sử tin nhắn của một cuộc hội thoại.
     */
    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<Map<String, Object>> getConversationMessages(
            @PathVariable("conversationId") Long conversationId,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        return ResponseEntity.ok(chatService.getConversationMessages(userId, conversationId));
    }

    /**
     * Gửi tin nhắn mới (lưu MySQL và phát sự kiện STOMP tới các bên liên quan).
     */
    @PostMapping("/messages")
    public ResponseEntity<ChatMessageDTO> sendMessage(
            @RequestBody ChatSendRequestDTO request,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        ChatMessageDTO savedMessage = chatService.sendMessage(userId, request);
        chatWebSocketController.broadcastSavedMessage(savedMessage);
        return ResponseEntity.ok(savedMessage);
    }

    /**
     * Chỉnh sửa tin nhắn đã gửi (chỉ chính chủ và trong vòng 10 phút kể từ lúc gửi).
     */
    @PutMapping("/messages/{messageId}")
    public ResponseEntity<ChatMessageDTO> editMessage(
            @PathVariable("messageId") Long messageId,
            @RequestBody Map<String, String> body,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        String newText = body != null ? body.get("messageText") : null;
        ChatMessageDTO edited = chatService.editMessage(userId, messageId, newText);
        chatWebSocketController.broadcastSavedMessage(edited);
        return ResponseEntity.ok(edited);
    }

    /**
     * Thu hồi / Gỡ tin nhắn đã gửi (chỉ chính chủ và trong vòng 10 phút kể từ lúc gửi).
     */
    @PostMapping("/messages/{messageId}/recall")
    public ResponseEntity<ChatMessageDTO> recallMessage(
            @PathVariable("messageId") Long messageId,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        ChatMessageDTO recalled = chatService.recallMessage(userId, messageId);
        chatWebSocketController.broadcastSavedMessage(recalled);
        return ResponseEntity.ok(recalled);
    }

    /**
     * Xóa 1 tin nhắn ở phía tài khoản hiện tại (không ảnh hưởng tới các tài khoản khác).
     */
    @DeleteMapping("/messages/{messageId}/self")
    public ResponseEntity<Map<String, Object>> deleteMessageForSelf(
            @PathVariable("messageId") Long messageId,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        return ResponseEntity.ok(chatService.deleteMessageForUser(userId, messageId));
    }

    /**
     * Xóa toàn bộ cuộc hội thoại ở phía tài khoản hiện tại (không ảnh hưởng tới các tài khoản khác).
     */
    @DeleteMapping("/conversations/{conversationId}/self")
    public ResponseEntity<Map<String, Object>> deleteConversationForSelf(
            @PathVariable("conversationId") Long conversationId,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        return ResponseEntity.ok(chatService.deleteConversationForUser(userId, conversationId));
    }

    /**
     * Đánh dấu cuộc hội thoại là đã đọc (riêng cho tài khoản đang đăng nhập).
     */
    @PostMapping("/conversations/{conversationId}/read")
    public ResponseEntity<Map<String, Object>> markConversationAsRead(
            @PathVariable("conversationId") Long conversationId,
            HttpSession session) {

        Long userId = requireSessionUserId(session);
        return ResponseEntity.ok(chatService.markConversationAsRead(userId, conversationId));
    }

    /**
     * Xử lý tập trung {@link ResponseStatusException} trong controller và trả về JSON {@code {"message": ...}}
     * kèm đúng HTTP status code để phía Frontend hiển thị thông báo lỗi rõ ràng.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException ex) {
        String msg = ex.getReason() != null ? ex.getReason() : "Yêu cầu không hợp lệ.";
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", msg));
    }
}
