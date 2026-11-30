package com.cvdcms.service;

import com.cvdcms.entity.SystemNotification;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.NotificationType;
import com.cvdcms.repository.SystemNotificationRepository;
import com.cvdcms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Service quản lý trung tâm thông báo dành riêng cho Quản trị viên hệ thống (ADMIN).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminNotificationService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final SystemNotificationRepository notificationRepository;
    private final UserRepository userRepository;

    /** Gửi thông báo hệ thống tới toàn bộ tài khoản Quản trị viên đang hoạt động. */
    @Transactional
    public void notifyAdmins(
            Long branchId,
            NotificationType type,
            String title,
            String message,
            String priorityLevel,
            String actionUrl,
            Long excludeUserId) {
        if (title == null || title.isBlank()) {
            return;
        }
        List<User> admins = userRepository.findActiveAdminUsers();
        if (admins == null || admins.isEmpty()) {
            return;
        }
        String safeTitle = title.length() > 195 ? title.substring(0, 195) : title;
        String safeMessage = (message != null && !message.isBlank()) ? message : safeTitle;
        NotificationType resolvedType = type != null ? type : NotificationType.SYSTEM;
        String resolvedPriority = (priorityLevel != null && !priorityLevel.isBlank()) ? priorityLevel : "NORMAL";

        for (User admin : admins) {
            if (admin == null || admin.getUserId() == null) {
                continue;
            }
            if (excludeUserId != null && excludeUserId.equals(admin.getUserId())) {
                continue;
            }
            SystemNotification notif = new SystemNotification();
            notif.setUser(admin);
            notif.setTitle(safeTitle);
            notif.setMessage(safeMessage);
            notif.setNotificationType(resolvedType);
            notif.setIsRead(false);
            notif.setBranchId(branchId);
            notif.setPriorityLevel(resolvedPriority);
            notif.setActionUrl(actionUrl);
            notificationRepository.save(notif);
        }
    }

    /** Lấy top thông báo mới nhất cho badge/toast trên sidebar của Quản trị viên. */
    @Transactional(readOnly = true)
    public Map<String, Object> getNotifications(Long userId, String category, boolean unreadOnly, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 80));
        List<SystemNotification> raw = notificationRepository.findByUser_UserIdOrderByCreatedAtDesc(
                userId, PageRequest.of(0, 80));
        long unreadCount = notificationRepository.countByUser_UserIdAndIsReadFalse(userId);

        Map<String, Long> categoryCounts = initCategoryCounts();
        List<SystemNotification> matched = collectCountsAndFilter(raw, category, unreadOnly, categoryCounts);

        int endIdx = Math.min(safeLimit, matched.size());
        List<Map<String, Object>> items = new ArrayList<>(endIdx);
        for (int i = 0; i < endIdx; i++) {
            items.add(toItemMap(matched.get(i)));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("unreadCount", unreadCount);
        out.put("categoryCounts", categoryCounts);
        out.put("notifications", items);
        return out;
    }

    /** Lấy danh sách thông báo quản trị có phân trang theo danh mục và trạng thái chưa đọc. */
    @Transactional(readOnly = true)
    public Map<String, Object> getNotificationsPaged(
            Long userId, String category, boolean unreadOnly, int page, int size) {
        int safeSize = Math.max(1, Math.min(size, 100));
        List<SystemNotification> raw = notificationRepository.findByUser_UserIdOrderByCreatedAtDesc(userId);
        long unreadCount = notificationRepository.countByUser_UserIdAndIsReadFalse(userId);

        Map<String, Long> categoryCounts = initCategoryCounts();
        List<SystemNotification> matched = collectCountsAndFilter(raw, category, unreadOnly, categoryCounts);

        int totalItems = matched.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / safeSize));
        int safePage = Math.max(1, Math.min(page, totalPages));
        int fromIdx = (safePage - 1) * safeSize;
        int toIdx = Math.min(fromIdx + safeSize, totalItems);

        List<Map<String, Object>> pageItems = new ArrayList<>(Math.max(0, toIdx - fromIdx));
        for (int i = fromIdx; i < toIdx; i++) {
            pageItems.add(toItemMap(matched.get(i)));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("unreadCount", unreadCount);
        out.put("categoryCounts", categoryCounts);
        out.put("notifications", pageItems);
        out.put("page", safePage);
        out.put("size", safeSize);
        out.put("totalItems", totalItems);
        out.put("totalPages", totalPages);
        out.put("fromItem", totalItems == 0 ? 0 : fromIdx + 1);
        out.put("toItem", totalItems == 0 ? 0 : toIdx);
        return out;
    }

    /** Đánh dấu một thông báo quản trị là đã đọc. */
    @Transactional
    public Map<String, Object> markAsRead(Long notificationId, Long userId) {
        SystemNotification notif = notificationRepository.findByNotificationIdAndUser_UserId(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy thông báo."));
        if (!Boolean.TRUE.equals(notif.getIsRead())) {
            notif.setIsRead(true);
            notif.setReadAt(LocalDateTime.now());
            notificationRepository.save(notif);
        }
        long unreadCount = notificationRepository.countByUser_UserIdAndIsReadFalse(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("unreadCount", unreadCount);
        out.put("notification", toItemMap(notif));
        return out;
    }

    /** Đánh dấu toàn bộ thông báo của Quản trị viên hiện tại là đã đọc. */
    @Transactional
    public Map<String, Object> markAllAsRead(Long userId) {
        int updated = notificationRepository.markAllReadByUserId(userId, LocalDateTime.now());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("updatedCount", updated);
        out.put("unreadCount", 0L);
        return out;
    }

    private Map<String, Long> initCategoryCounts() {
        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        categoryCounts.put("ALL", 0L);
        categoryCounts.put("LEAVE_APPROVAL", 0L);
        categoryCounts.put("APPOINTMENT", 0L);
        categoryCounts.put("CUSTOMER_CARE", 0L);
        categoryCounts.put("PAYROLL", 0L);
        categoryCounts.put("SYSTEM", 0L);
        return categoryCounts;
    }

    private List<SystemNotification> collectCountsAndFilter(
            List<SystemNotification> raw,
            String category,
            boolean unreadOnly,
            Map<String, Long> categoryCounts) {
        List<SystemNotification> matched = new ArrayList<>();
        String normCategory = category != null ? category.trim().toUpperCase(Locale.ROOT) : "ALL";
        for (SystemNotification n : raw) {
            String itemCat = resolveCategory(n);
            categoryCounts.put("ALL", categoryCounts.get("ALL") + 1L);
            if (categoryCounts.containsKey(itemCat)) {
                categoryCounts.put(itemCat, categoryCounts.get(itemCat) + 1L);
            }
            if (unreadOnly && Boolean.TRUE.equals(n.getIsRead())) {
                continue;
            }
            if (!"ALL".equals(normCategory) && !normCategory.equals(itemCat)) {
                continue;
            }
            matched.add(n);
        }
        return matched;
    }

    private String resolveCategory(SystemNotification n) {
        NotificationType t = n.getNotificationType();
        if (t == NotificationType.LEAVE_APPROVAL) return "LEAVE_APPROVAL";
        if (t == NotificationType.APPOINTMENT) return "APPOINTMENT";
        if (t == NotificationType.CUSTOMER_CARE) return "CUSTOMER_CARE";
        if (t == NotificationType.PAYROLL) return "PAYROLL";
        return "SYSTEM";
    }

    private String resolveTypeLabel(String cat) {
        return switch (cat) {
            case "LEAVE_APPROVAL" -> "Nghỉ phép & Nhân sự";
            case "APPOINTMENT" -> "Lịch hẹn & Điều phối";
            case "CUSTOMER_CARE" -> "CSKH & Phản hồi";
            case "PAYROLL" -> "Tài chính & Lương";
            default -> "Hệ thống & Vận hành";
        };
    }

    private String resolveFallbackActionUrl(String cat) {
        return switch (cat) {
            case "LEAVE_APPROVAL" -> "/admin/leave-requests";
            case "APPOINTMENT" -> "/reception/appointments";
            case "CUSTOMER_CARE" -> "/customer-care";
            case "PAYROLL" -> "/finance/payroll";
            default -> "/admin/audit";
        };
    }

    private Map<String, Object> toItemMap(SystemNotification n) {
        String cat = resolveCategory(n);
        String actionUrl = (n.getActionUrl() != null && !n.getActionUrl().isBlank())
                ? n.getActionUrl()
                : resolveFallbackActionUrl(cat);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("notificationId", n.getNotificationId());
        m.put("title", n.getTitle());
        m.put("message", n.getMessage());
        m.put("category", cat);
        m.put("notificationType", n.getNotificationType() != null ? n.getNotificationType().name() : "SYSTEM");
        m.put("typeLabel", resolveTypeLabel(cat));
        m.put("priorityLevel", n.getPriorityLevel() != null ? n.getPriorityLevel() : "NORMAL");
        m.put("isRead", Boolean.TRUE.equals(n.getIsRead()));
        m.put("actionUrl", actionUrl);
        m.put("branchId", n.getBranchId());
        m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
        m.put("createdAtText", n.getCreatedAt() != null ? n.getCreatedAt().format(TIME_FMT) : "");
        m.put("relativeTime", formatRelative(n.getCreatedAt()));
        return m;
    }

    private String formatRelative(LocalDateTime dt) {
        if (dt == null) return "";
        long mins = Math.max(0, Duration.between(dt, LocalDateTime.now()).toMinutes());
        if (mins < 1) return "Vừa xong";
        if (mins < 60) return mins + " phút trước";
        long hours = mins / 60;
        if (hours < 24) return hours + " giờ trước";
        return (hours / 24) + " ngày trước";
    }
}
