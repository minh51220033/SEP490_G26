package com.cvdcms.controller;

import com.cvdcms.entity.User;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.AdminNotificationService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Controller trang và API trung tâm thông báo dành riêng cho Quản trị viên (ADMIN).
 */
@Controller
@RequiredArgsConstructor
public class AdminNotificationController {

    private final AdminNotificationService adminNotificationService;
    private final UserRepository userRepository;

    /** Hiển thị trang trung tâm thông báo quản trị. */
    @GetMapping("/admin/notifications")
    public String notificationsPage(HttpSession session, Model model) {
        User user = requireAdminUser(session);
        model.addAttribute("activeMenu", "admin-notifications");
        model.addAttribute("currentUserId", user.getUserId());
        return "admin/notifications";
    }

    /** Lấy danh sách thông báo quản trị theo danh mục và trạng thái chưa đọc (hỗ trợ phân trang tùy chọn). */
    @GetMapping("/api/admin/notifications")
    @ResponseBody
    public Map<String, Object> listNotifications(
            @RequestParam(defaultValue = "ALL") String category,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "30") int limit,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpSession session) {
        User user = requireAdminUser(session);
        if (page != null || size != null) {
            return adminNotificationService.getNotificationsPaged(
                    user.getUserId(),
                    category,
                    unreadOnly,
                    page != null ? page : 1,
                    size != null ? size : 10
            );
        }
        return adminNotificationService.getNotifications(user.getUserId(), category, unreadOnly, limit);
    }

    /** Đánh dấu một thông báo quản trị là đã đọc. */
    @PostMapping("/api/admin/notifications/{id}/read")
    @ResponseBody
    public Map<String, Object> markRead(@PathVariable Long id, HttpSession session) {
        User user = requireAdminUser(session);
        return adminNotificationService.markAsRead(id, user.getUserId());
    }

    /** Đánh dấu toàn bộ thông báo quản trị là đã đọc. */
    @PostMapping("/api/admin/notifications/read-all")
    @ResponseBody
    public Map<String, Object> markAllRead(HttpSession session) {
        User user = requireAdminUser(session);
        return adminNotificationService.markAllAsRead(user.getUserId());
    }

    private User requireAdminUser(HttpSession session) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User user) || user.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        if (!userRepository.hasActiveAdminRole(user.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ Quản trị viên mới có quyền truy cập thông báo quản trị.");
        }
        return user;
    }
}
