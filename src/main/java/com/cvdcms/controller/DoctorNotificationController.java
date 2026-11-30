package com.cvdcms.controller;

import com.cvdcms.entity.User;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.DoctorNotificationService;
import com.cvdcms.service.DoctorNotificationService.RoleNotifMeta;
import com.cvdcms.service.DoctorNotificationService.RoleNotifProfile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class DoctorNotificationController {

    private final DoctorNotificationService doctorNotificationService;
    private final UserRepository userRepository;

    /** Hiển thị trang trung tâm thông báo theo đúng vai trò người dùng đang đăng nhập. */
    @GetMapping({"/notifications", "/doctor/notifications"})
    public String notificationsPage(HttpServletRequest request, HttpSession session, Model model) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User user) || user.getUserId() == null) {
            return "redirect:/login";
        }
        RoleNotifProfile profile = resolveCurrentProfile(request, session, user);
        RoleNotifMeta meta = doctorNotificationService.getRoleMeta(profile);

        model.addAttribute("activeMenu", "notifications");
        model.addAttribute("currentUserId", user.getUserId());
        model.addAttribute("notifProfile", profile.name());
        model.addAttribute("notifPageTitle", meta.pageTitle());
        model.addAttribute("notifPageSubtitle", meta.pageSubtitle());
        model.addAttribute("notifEmptyHint", meta.emptyHint());
        model.addAttribute("notifTabs", meta.tabs());
        model.addAttribute("notifApiBase", "/api/notifications");
        return "doctor/notifications";
    }

    /** Lấy danh sách thông báo của người dùng theo danh mục riêng của vai trò và trạng thái chưa đọc. */
    @GetMapping({"/api/notifications", "/api/doctor/notifications"})
    @ResponseBody
    public Map<String, Object> listNotifications(
            @RequestParam(defaultValue = "ALL") String category,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "30") int limit,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpServletRequest request,
            HttpSession session) {
        User user = requireSessionUser(session);
        RoleNotifProfile profile = resolveCurrentProfile(request, session, user);
        if (page != null || size != null) {
            return doctorNotificationService.getNotificationsPaged(
                    user.getUserId(),
                    profile,
                    category,
                    unreadOnly,
                    page != null ? page : 1,
                    size != null ? size : 10
            );
        }
        return doctorNotificationService.getNotifications(user.getUserId(), profile, category, unreadOnly, limit);
    }

    /** Đánh dấu một thông báo cụ thể là đã đọc. */
    @PostMapping({"/api/notifications/{id}/read", "/api/doctor/notifications/{id}/read"})
    @ResponseBody
    public Map<String, Object> markRead(@PathVariable Long id, HttpServletRequest request, HttpSession session) {
        User user = requireSessionUser(session);
        RoleNotifProfile profile = resolveCurrentProfile(request, session, user);
        return doctorNotificationService.markAsRead(id, user.getUserId(), profile);
    }

    /** Đánh dấu toàn bộ thông báo của người dùng hiện tại là đã đọc. */
    @PostMapping({"/api/notifications/read-all", "/api/doctor/notifications/read-all"})
    @ResponseBody
    public Map<String, Object> markAllRead(HttpSession session) {
        User user = requireSessionUser(session);
        return doctorNotificationService.markAllAsRead(user.getUserId());
    }

    private RoleNotifProfile resolveCurrentProfile(HttpServletRequest request, HttpSession session, User user) {
        boolean isAdmin = false;
        Object reqAdmin = request != null ? request.getAttribute("isAdmin") : null;
        if (reqAdmin instanceof Boolean b) {
            isAdmin = b;
        } else if (session != null && session.getAttribute("isAdmin") instanceof Boolean b) {
            isAdmin = b;
        }

        List<String> roles = extractRoles(request != null ? request.getAttribute("roleNames") : null);
        if (roles.isEmpty() && session != null) {
            roles = extractRoles(session.getAttribute("roleNames"));
        }
        if (roles.isEmpty() && user != null && user.getUserId() != null) {
            roles = userRepository.findActiveRoleNamesByUserId(user.getUserId());
            if (roles == null) {
                roles = Collections.emptyList();
            }
            if (session != null) {
                session.setAttribute("roleNames", roles);
            }
        }
        if (!isAdmin && user != null && user.getUserId() != null && roles.isEmpty()) {
            isAdmin = userRepository.hasActiveAdminRole(user.getUserId());
        }
        return doctorNotificationService.resolveRoleProfile(roles, isAdmin);
    }

    private List<String> extractRoles(Object raw) {
        if (!(raw instanceof Collection<?> col) || col.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>();
        for (Object item : col) {
            if (item != null && !item.toString().isBlank()) {
                out.add(item.toString());
            }
        }
        return out;
    }

    private User requireSessionUser(HttpSession session) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User user) || user.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập.");
        }
        return user;
    }
}
