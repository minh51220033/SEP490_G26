package com.cvdcms.service;

import com.cvdcms.entity.SystemNotification;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.NotificationType;
import com.cvdcms.repository.SystemNotificationRepository;
import com.cvdcms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DoctorNotificationService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final SystemNotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    private SimpMessagingTemplate messagingTemplate;

    public record DoctorNotificationRealtimeEvent(String username, Map<String, Object> payload) {}

    public enum RoleNotifProfile {
        ADMIN,
        DOCTOR,
        PATIENT,
        RECEPTION,
        STAFF
    }

    public record CategoryTab(String code, String label) {}

    public record RoleNotifMeta(String pageTitle, String pageSubtitle, String emptyHint, List<CategoryTab> tabs) {}

    public RoleNotifProfile resolveRoleProfile(Collection<String> roleNames, boolean isAdmin) {
        if (isAdmin) {
            return RoleNotifProfile.ADMIN;
        }
        if (roleNames != null) {
            boolean hasDoctor = false;
            boolean hasReception = false;
            boolean hasOtherStaff = false;
            boolean hasPatient = false;
            for (String raw : roleNames) {
                if (raw == null || raw.isBlank()) continue;
                String r = raw.trim().toUpperCase(Locale.ROOT);
                if ("ADMIN".equals(r) || "ROLE_ADMIN".equals(r)) {
                    return RoleNotifProfile.ADMIN;
                }
                if ("BAC_SI".equals(r) || "ROLE_BAC_SI".equals(r)) {
                    hasDoctor = true;
                } else if ("LE_TAN".equals(r) || "ROLE_LE_TAN".equals(r)) {
                    hasReception = true;
                } else if ("BENH_NHAN".equals(r) || "ROLE_BENH_NHAN".equals(r)
                        || "PATIENT".equals(r) || "ROLE_PATIENT".equals(r)) {
                    hasPatient = true;
                } else {
                    hasOtherStaff = true;
                }
            }
            if (hasDoctor) return RoleNotifProfile.DOCTOR;
            if (hasReception) return RoleNotifProfile.RECEPTION;
            if (hasOtherStaff) return RoleNotifProfile.STAFF;
            if (hasPatient) return RoleNotifProfile.PATIENT;
        }
        return RoleNotifProfile.STAFF;
    }

    public RoleNotifMeta getRoleMeta(RoleNotifProfile profile) {
        RoleNotifProfile effective = profile != null ? profile : RoleNotifProfile.DOCTOR;
        return switch (effective) {
            case ADMIN -> new RoleNotifMeta(
                    "Thông báo quản trị",
                    "Thông báo hệ thống, điều phối lịch hẹn, duyệt nghỉ phép, CSKH và tài chính toàn cơ sở.",
                    "Khi có cập nhật vận hành, yêu cầu duyệt nghỉ phép hoặc cảnh báo mới, thông báo sẽ hiện tại đây.",
                    List.of(
                            new CategoryTab("ALL", "Tất cả"),
                            new CategoryTab("SYSTEM", "Hệ thống"),
                            new CategoryTab("APPOINTMENT", "Lịch hẹn"),
                            new CategoryTab("LEAVE_APPROVAL", "Nghỉ phép"),
                            new CategoryTab("CUSTOMER_CARE", "CSKH"),
                            new CategoryTab("PAYROLL", "Tài chính & Lương")
                    )
            );
            case DOCTOR -> new RoleNotifMeta(
                    "Thông báo của bác sĩ",
                    "Ca chuyển BS, kết quả X-Quang / xét nghiệm ngoài viện, ca CSKH cần hỗ trợ và lịch trực.",
                    "Khi có ca chuyển BS, kết quả CLS hoặc lịch trực mới, thông báo sẽ hiện tại đây.",
                    List.of(
                            new CategoryTab("ALL", "Tất cả"),
                            new CategoryTab("HANDOVER", "Chuyển BS"),
                            new CategoryTab("LAB_RESULT", "CLS & X-Quang"),
                            new CategoryTab("CUSTOMER_CARE", "CSKH hỗ trợ"),
                            new CategoryTab("LEAVE_APPROVAL", "Nghỉ phép")
                    )
            );
            case PATIENT -> new RoleNotifMeta(
                    "Thông báo của tôi",
                    "Cập nhật xác nhận lịch hẹn, thay đổi bác sĩ, kết quả khám và lời nhắc tái khám từ phòng khám.",
                    "Khi có xác nhận lịch hẹn, thay đổi bác sĩ hoặc lời nhắc tái khám, thông báo sẽ hiện tại đây.",
                    List.of(
                            new CategoryTab("ALL", "Tất cả"),
                            new CategoryTab("APPOINTMENT", "Lịch hẹn"),
                            new CategoryTab("LAB_RESULT", "Kết quả khám"),
                            new CategoryTab("CUSTOMER_CARE", "Chăm sóc & Nhắc lịch"),
                            new CategoryTab("SYSTEM", "Hệ thống")
                    )
            );
            case RECEPTION -> new RoleNotifMeta(
                    "Thông báo lễ tân",
                    "Điều phối lịch hẹn, thay đổi lịch bác sĩ, yêu cầu CSKH và lịch trực tại cơ sở.",
                    "Khi có lịch hẹn cần điều phối hoặc ca CSKH mới, thông báo sẽ hiện tại đây.",
                    List.of(
                            new CategoryTab("ALL", "Tất cả"),
                            new CategoryTab("APPOINTMENT", "Lịch hẹn & Điều phối"),
                            new CategoryTab("CUSTOMER_CARE", "CSKH"),
                            new CategoryTab("LEAVE_APPROVAL", "Lịch trực & Nghỉ phép"),
                            new CategoryTab("SYSTEM", "Hệ thống")
                    )
            );
            case STAFF -> new RoleNotifMeta(
                    "Thông báo nhân sự",
                    "Thông báo lương thưởng, lịch trực nghỉ phép, CSKH và cập nhật từ hệ thống.",
                    "Khi có bảng lương, duyệt nghỉ phép hoặc thông báo mới, hệ thống sẽ hiển thị tại đây.",
                    List.of(
                            new CategoryTab("ALL", "Tất cả"),
                            new CategoryTab("PAYROLL", "Lương & Tài chính"),
                            new CategoryTab("LEAVE_APPROVAL", "Nghỉ phép & Lịch trực"),
                            new CategoryTab("CUSTOMER_CARE", "CSKH"),
                            new CategoryTab("SYSTEM", "Hệ thống")
                    )
            );
        };
    }

    @Transactional
    public void notifyDoctor(
            Long targetUserId,
            Long branchId,
            NotificationType type,
            String title,
            String message,
            String priorityLevel,
            String actionUrl) {
        if (targetUserId == null || title == null || title.isBlank()) {
            return;
        }
        userRepository.findById(targetUserId).ifPresent(user -> {
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                return;
            }
            SystemNotification notif = new SystemNotification();
            notif.setUser(user);
            notif.setTitle(title.length() > 195 ? title.substring(0, 195) : title);
            notif.setMessage(message != null && !message.isBlank() ? message : title);
            notif.setNotificationType(type != null ? type : NotificationType.SYSTEM);
            notif.setIsRead(false);
            notif.setBranchId(branchId);
            notif.setPriorityLevel(priorityLevel != null ? priorityLevel : "NORMAL");
            notif.setActionUrl(actionUrl);
            SystemNotification saved = notificationRepository.save(notif);

            if (user.getUsername() != null && !user.getUsername().isBlank()) {
                eventPublisher.publishEvent(new DoctorNotificationRealtimeEvent(
                        user.getUsername().trim(),
                        toItemMap(saved)
                ));
            }
        });
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getNotifications(Long userId, String category, boolean unreadOnly, int limit) {
        return getNotifications(userId, RoleNotifProfile.DOCTOR, category, unreadOnly, limit);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getNotifications(
            Long userId,
            RoleNotifProfile profile,
            String category,
            boolean unreadOnly,
            int limit) {
        RoleNotifProfile effectiveProfile = profile != null ? profile : RoleNotifProfile.DOCTOR;
        int safeLimit = Math.max(1, Math.min(limit, 80));
        List<SystemNotification> raw = notificationRepository.findByUser_UserIdOrderByCreatedAtDesc(
                userId, PageRequest.of(0, 80));

        long unreadCount = notificationRepository.countByUser_UserIdAndIsReadFalse(userId);
        Map<String, Long> categoryCounts = initCategoryCounts(effectiveProfile);

        List<Map<String, Object>> filtered = new ArrayList<>();
        String normCategory = category != null ? category.trim().toUpperCase(Locale.ROOT) : "ALL";

        for (SystemNotification n : raw) {
            String itemCat = resolveCategory(n, effectiveProfile);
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
            if (filtered.size() < safeLimit) {
                filtered.add(toItemMap(n, effectiveProfile));
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("unreadCount", unreadCount);
        out.put("categoryCounts", categoryCounts);
        out.put("notifications", filtered);
        return out;
    }

    /** Lấy danh sách thông báo có phân trang theo danh mục và trạng thái chưa đọc. */
    @Transactional(readOnly = true)
    public Map<String, Object> getNotificationsPaged(Long userId, String category, boolean unreadOnly, int page, int size) {
        return getNotificationsPaged(userId, RoleNotifProfile.DOCTOR, category, unreadOnly, page, size);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getNotificationsPaged(
            Long userId,
            RoleNotifProfile profile,
            String category,
            boolean unreadOnly,
            int page,
            int size) {
        RoleNotifProfile effectiveProfile = profile != null ? profile : RoleNotifProfile.DOCTOR;
        int safeSize = Math.max(1, Math.min(size, 100));
        List<SystemNotification> raw = notificationRepository.findByUser_UserIdOrderByCreatedAtDesc(userId);

        long unreadCount = notificationRepository.countByUser_UserIdAndIsReadFalse(userId);
        Map<String, Long> categoryCounts = initCategoryCounts(effectiveProfile);

        List<SystemNotification> matched = new ArrayList<>();
        String normCategory = category != null ? category.trim().toUpperCase(Locale.ROOT) : "ALL";

        for (SystemNotification n : raw) {
            String itemCat = resolveCategory(n, effectiveProfile);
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

        int totalItems = matched.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / safeSize));
        int safePage = Math.max(1, Math.min(page, totalPages));
        int fromIdx = (safePage - 1) * safeSize;
        int toIdx = Math.min(fromIdx + safeSize, totalItems);

        List<Map<String, Object>> pageItems = new ArrayList<>(Math.max(0, toIdx - fromIdx));
        for (int i = fromIdx; i < toIdx; i++) {
            pageItems.add(toItemMap(matched.get(i), effectiveProfile));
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

    @Transactional
    public Map<String, Object> markAsRead(Long notificationId, Long userId) {
        return markAsRead(notificationId, userId, RoleNotifProfile.DOCTOR);
    }

    @Transactional
    public Map<String, Object> markAsRead(Long notificationId, Long userId, RoleNotifProfile profile) {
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
        out.put("notification", toItemMap(notif, profile != null ? profile : RoleNotifProfile.DOCTOR));
        return out;
    }

    @Transactional
    public Map<String, Object> markAllAsRead(Long userId) {
        int updated = notificationRepository.markAllReadByUserId(userId, LocalDateTime.now());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("updatedCount", updated);
        out.put("unreadCount", 0L);
        return out;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onRealtimeDoctorNotification(DoctorNotificationRealtimeEvent event) {
        if (event == null || messagingTemplate == null || event.username() == null || event.payload() == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(
                    event.username(),
                    "/queue/doctor/notifications",
                    event.payload()
            );
        } catch (Exception ex) {
            log.debug("Không thể phát WebSocket thông báo bác sĩ: {}", ex.getMessage());
        }
    }

    private Map<String, Long> initCategoryCounts(RoleNotifProfile profile) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (CategoryTab tab : getRoleMeta(profile).tabs()) {
            counts.put(tab.code(), 0L);
        }
        return counts;
    }

    private String resolveCategory(SystemNotification n, RoleNotifProfile profile) {
        NotificationType t = n.getNotificationType();
        RoleNotifProfile effective = profile != null ? profile : RoleNotifProfile.DOCTOR;
        return switch (effective) {
            case DOCTOR -> {
                if (t == NotificationType.LAB_RESULT) yield "LAB_RESULT";
                if (t == NotificationType.CUSTOMER_CARE) yield "CUSTOMER_CARE";
                if (t == NotificationType.LEAVE_APPROVAL) yield "LEAVE_APPROVAL";
                yield "HANDOVER";
            }
            case ADMIN -> {
                if (t == NotificationType.APPOINTMENT) yield "APPOINTMENT";
                if (t == NotificationType.LEAVE_APPROVAL) yield "LEAVE_APPROVAL";
                if (t == NotificationType.CUSTOMER_CARE) yield "CUSTOMER_CARE";
                if (t == NotificationType.PAYROLL) yield "PAYROLL";
                yield "SYSTEM";
            }
            case PATIENT -> {
                if (t == NotificationType.APPOINTMENT) yield "APPOINTMENT";
                if (t == NotificationType.LAB_RESULT) yield "LAB_RESULT";
                if (t == NotificationType.CUSTOMER_CARE) yield "CUSTOMER_CARE";
                yield "SYSTEM";
            }
            case RECEPTION -> {
                if (t == NotificationType.APPOINTMENT) yield "APPOINTMENT";
                if (t == NotificationType.CUSTOMER_CARE) yield "CUSTOMER_CARE";
                if (t == NotificationType.LEAVE_APPROVAL) yield "LEAVE_APPROVAL";
                yield "SYSTEM";
            }
            case STAFF -> {
                if (t == NotificationType.PAYROLL) yield "PAYROLL";
                if (t == NotificationType.LEAVE_APPROVAL) yield "LEAVE_APPROVAL";
                if (t == NotificationType.CUSTOMER_CARE) yield "CUSTOMER_CARE";
                yield "SYSTEM";
            }
        };
    }

    private Map<String, Object> toItemMap(SystemNotification n) {
        return toItemMap(n, RoleNotifProfile.DOCTOR);
    }

    private Map<String, Object> toItemMap(SystemNotification n, RoleNotifProfile profile) {
        RoleNotifProfile effective = profile != null ? profile : RoleNotifProfile.DOCTOR;
        String cat = resolveCategory(n, effective);
        String typeLabel = switch (cat) {
            case "HANDOVER" -> n.getNotificationType() == NotificationType.APPOINTMENT
                    ? "Lịch hẹn & Ca khám"
                    : "Chuyển BS / Ca khám";
            case "APPOINTMENT" -> "Lịch hẹn";
            case "LAB_RESULT" -> effective == RoleNotifProfile.PATIENT
                    ? "Kết quả khám & CLS"
                    : "Cận lâm sàng & X-Quang";
            case "CUSTOMER_CARE" -> effective == RoleNotifProfile.PATIENT
                    ? "Chăm sóc & Nhắc lịch"
                    : "CSKH hỗ trợ";
            case "LEAVE_APPROVAL" -> "Lịch trực & Nghỉ phép";
            case "PAYROLL" -> "Lương & Tài chính";
            default -> "Hệ thống";
        };
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("notificationId", n.getNotificationId());
        m.put("title", n.getTitle());
        m.put("message", n.getMessage());
        m.put("category", cat);
        m.put("notificationType", n.getNotificationType() != null ? n.getNotificationType().name() : "SYSTEM");
        m.put("typeLabel", typeLabel);
        m.put("priorityLevel", n.getPriorityLevel() != null ? n.getPriorityLevel() : "NORMAL");
        m.put("isRead", Boolean.TRUE.equals(n.getIsRead()));
        m.put("actionUrl", n.getActionUrl());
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
