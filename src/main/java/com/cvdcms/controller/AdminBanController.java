package com.cvdcms.controller;

import com.cvdcms.DTO.CommentBanViewDTO;
import com.cvdcms.entity.User;
import com.cvdcms.entity.vo.UserAccessControlVO;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.SystemAuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

// Quản lý danh sách tài khoản bị cấm & Gỡ cấm (FT39 - SCR-39.3 & SCR-39.4)
@Controller
@RequestMapping("/admin/bans")
public class AdminBanController {

    private final UserRepository userRepository;
    private final SystemAuditLogService auditLogService;

    public AdminBanController(
            UserRepository userRepository,
            SystemAuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    private User getLoggedInUser(HttpSession session) {
        return (User) session.getAttribute("loggedInUser");
    }

    private boolean hasRole(User user, String roleName) {
        return user != null
                && user.getRoles() != null
                && user.getRoles().stream()
                .filter(role -> role != null)
                .anyMatch(role -> roleName.equals(role.getRoleName()));
    }

    private boolean isAdmin(HttpSession session) {
        User u = getLoggedInUser(session);
        if (u == null || u.getUserId() == null) return false;
        return hasRole(u, "ADMIN")
                || userRepository.hasActiveAdminRole(u.getUserId())
                || userRepository.hasActivePermission(u.getUserId(), "SYSTEM_BANS");
    }

    // =====================================================
    // 1. HIỂN THỊ DANH SÁCH TÀI KHOẢN BỊ CẤM (SCR-39.3)
    // =====================================================
    @GetMapping
    public String listBannedUsers(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpSession session,
            Model model) {

        if (!isAdmin(session)) {
            User user = (User) session.getAttribute("loggedInUser");
            if (user == null) return "redirect:/login";
            return "error/403";
        }

        page = Math.max(page, 0);
        if (size != 10 && size != 25 && size != 50 && size != 100) size = 10;

        List<CommentBanViewDTO> allBans = userRepository.findUsersWithAccessControl().stream()
                .filter(u -> u.getAccessControl() != null && u.getAccessControl().getCommentBan() != null)
                .map(this::toBanView)
                .sorted(Comparator.comparing(
                        CommentBanViewDTO::getBannedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .collect(Collectors.toList());

        long totalBans = allBans.size();
        long activeBans = allBans.stream().filter(b -> Boolean.TRUE.equals(b.getActive())).count();
        long revokedBans = totalBans - activeBans;

        String lowerKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<CommentBanViewDTO> filtered = allBans.stream()
                .filter(b -> activeOnly == null || Objects.equals(activeOnly, b.getActive()))
                .filter(b -> {
                    if (lowerKeyword.isEmpty()) return true;
                    String uname = b.getUser() != null && b.getUser().getUsername() != null
                            ? b.getUser().getUsername().toLowerCase(Locale.ROOT) : "";
                    String email = b.getUser() != null && b.getUser().getEmail() != null
                            ? b.getUser().getEmail().toLowerCase(Locale.ROOT) : "";
                    return uname.contains(lowerKeyword) || email.contains(lowerKeyword);
                })
                .collect(Collectors.toList());

        Pageable pageable = PageRequest.of(page, size);
        int start = (int) Math.min(pageable.getOffset(), filtered.size());
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        Page<CommentBanViewDTO> banPage = new PageImpl<>(filtered.subList(start, end), pageable, filtered.size());

        long totalItems = banPage.getTotalElements();
        int currentPage = banPage.getNumber();
        int pageSize = banPage.getSize();
        int totalPages = banPage.getTotalPages();
        long fromItem = totalItems == 0 ? 0 : ((long) currentPage * pageSize) + 1;
        long toItem = Math.min(((long) (currentPage + 1) * pageSize), totalItems);

        model.addAttribute("banPage", banPage);
        model.addAttribute("bans", banPage.getContent());
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("pageSize", pageSize);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("fromItem", fromItem);
        model.addAttribute("toItem", toItem);
        model.addAttribute("keyword", keyword);
        model.addAttribute("activeOnly", activeOnly);
        model.addAttribute("totalBans", totalBans);
        model.addAttribute("activeBans", activeBans);
        model.addAttribute("revokedBans", revokedBans);

        return "admin/bans/list";
    }

    // =====================================================
    // 2. TẠO LỆNH CẤM TRỰC TIẾP (SCR-39.4)
    // =====================================================
    @PostMapping("/create")
    public String createBan(
            @RequestParam String usernameOrEmail,
            @RequestParam String reason,
            @RequestParam(defaultValue = "0") int durationDays,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isAdmin(session)) {
            User user = (User) session.getAttribute("loggedInUser");
            if (user == null) return "redirect:/login";
            return "error/403";
        }

        User admin = getLoggedInUser(session);
        String query = usernameOrEmail != null ? usernameOrEmail.trim() : "";
        if (query.isBlank()) {
            redirectAttributes.addFlashAttribute("banError", "Vui lòng nhập tên đăng nhập hoặc email tài khoản.");
            return "redirect:/admin/bans";
        }

        User targetUser = userRepository.findByUsername(query)
                .or(() -> userRepository.findByEmail(query))
                .orElse(null);

        if (targetUser == null) {
            redirectAttributes.addFlashAttribute("banError", "Không tìm thấy người dùng phù hợp với: " + query);
            return "redirect:/admin/bans";
        }

        if (targetUser.getUserId().equals(admin.getUserId()) || hasRole(targetUser, "ADMIN")) {
            redirectAttributes.addFlashAttribute("banError", "Không thể áp dụng lệnh cấm đối với tài khoản Quản trị viên.");
            return "redirect:/admin/bans";
        }

        LocalDateTime expiresAt = durationDays > 0 ? LocalDateTime.now().plusDays(durationDays) : null;

        UserAccessControlVO accessControl = targetUser.getOrCreateAccessControl();
        boolean isUpdate = accessControl.getCommentBan() != null;
        String cleanReason = reason != null && !reason.isBlank() ? reason.trim() : "Vi phạm quy chế bình luận";

        accessControl.setCommentBan(UserAccessControlVO.CommentBanInfo.builder()
                .active(true)
                .reason(cleanReason)
                .bannedByUserId(admin.getUserId())
                .bannedByUsername(admin.getUsername())
                .bannedAt(LocalDateTime.now())
                .expiresAt(expiresAt)
                .build());
        userRepository.save(targetUser);

        auditLogService.logAction(
                admin,
                admin.getBranch(),
                "BAN_USER_COMMENT",
                "comment_bans",
                targetUser.getUserId(),
                request.getRemoteAddr(),
                null,
                Map.of(
                        "targetUser", targetUser.getUsername(),
                        "reason", cleanReason,
                        "expiresAt", expiresAt != null ? expiresAt.toString() : "Vĩnh viễn"
                )
        );

        redirectAttributes.addFlashAttribute("banSuccess",
                (isUpdate ? "Đã cập nhật lệnh cấm bình luận thành công cho tài khoản: " : "Đã thiết lập lệnh cấm bình luận thành công cho tài khoản: ")
                        + targetUser.getUsername());
        return "redirect:/admin/bans";
    }

    // =====================================================
    // 3. CHỨC NĂNG GỠ CẤM (UNBAN - SCR-39.4)
    // =====================================================
    @PostMapping("/{id}/unban")
    public String unbanUser(
            @PathVariable Long id,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isAdmin(session)) {
            User user = (User) session.getAttribute("loggedInUser");
            if (user == null) return "redirect:/login";
            return "error/403";
        }

        User targetUser = userRepository.findById(id).orElse(null);
        if (targetUser != null
                && targetUser.getAccessControl() != null
                && targetUser.getAccessControl().getCommentBan() != null) {
            User admin = getLoggedInUser(session);
            targetUser.getAccessControl().getCommentBan().setActive(false);
            userRepository.save(targetUser);

            auditLogService.logAction(
                    admin,
                    admin.getBranch(),
                    "UNBAN_USER_COMMENT",
                    "comment_bans",
                    targetUser.getUserId(),
                    request.getRemoteAddr(),
                    Map.of("active", true, "targetUser", targetUser.getUsername()),
                    Map.of("active", false, "unbannedBy", admin.getUsername())
            );

            redirectAttributes.addFlashAttribute("banSuccess", "Đã gỡ cấm bình luận thành công cho tài khoản: " + targetUser.getUsername());
        }

        return "redirect:/admin/bans";
    }

    private CommentBanViewDTO toBanView(User user) {
        UserAccessControlVO.CommentBanInfo info = user.getAccessControl().getCommentBan();
        User bannedBy = null;
        if (info.getBannedByUsername() != null || info.getBannedByUserId() != null) {
            bannedBy = new User();
            bannedBy.setUserId(info.getBannedByUserId());
            bannedBy.setUsername(info.getBannedByUsername());
        }
        return CommentBanViewDTO.builder()
                .banId(user.getUserId())
                .user(user)
                .bannedBy(bannedBy)
                .reason(info.getReason())
                .bannedAt(info.getBannedAt())
                .expiresAt(info.getExpiresAt())
                .active(Boolean.TRUE.equals(info.getActive()))
                .build();
    }
}
