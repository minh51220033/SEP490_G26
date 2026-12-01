package com.cvdcms.controller;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.CmsPost;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.CmsPostType;
import com.cvdcms.entity.vo.CmsPostMetaVO;
import com.cvdcms.entity.vo.UserAccessControlVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.CmsPostRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.SystemAuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.Map;

// Quản lý kiểm duyệt bình luận tập trung (FT39 - SCR-39.1 & SCR-39.2)
@Controller
@RequestMapping("/admin")
public class AdminCommentController {

    private final CmsPostRepository cmsPostRepository;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final SystemAuditLogService auditLogService;

    public AdminCommentController(
            CmsPostRepository cmsPostRepository,
            UserRepository userRepository,
            BranchRepository branchRepository,
            SystemAuditLogService auditLogService) {

        this.cmsPostRepository = cmsPostRepository;
        this.userRepository = userRepository;
        this.branchRepository = branchRepository;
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

    private boolean isModerator(HttpSession session) {
        User user = getLoggedInUser(session);
        if (user == null || user.getUserId() == null) return false;
        return hasRole(user, "ADMIN")
                || userRepository.hasActiveAdminRole(user.getUserId())
                || userRepository.hasActivePermission(user.getUserId(), "NEWS_COMMENTS_MODERATE")
                || userRepository.hasActivePermission(user.getUserId(), "CATALOG_NEWS");
    }

    // =====================================================
    // 1. DANH SÁCH BÌNH LUẬN CẦN KIỂM DUYỆT (SCR-39.1)
    // =====================================================
    @GetMapping("/comments")
    public String listComments(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(required = false) Long newsId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            HttpSession session,
            Model model) {

        if (!isModerator(session)) {
            if (getLoggedInUser(session) == null) return "redirect:/login";
            return "error/403";
        }

        page = Math.max(page, 0);
        if (size != 10 && size != 25 && size != 50 && size != 100) {
            size = 10;
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<CmsPost> commentPage = cmsPostRepository.searchCommentsAdmin(
                keyword != null ? keyword.trim() : "",
                status != null ? status.trim() : "",
                newsId,
                pageable
        );

        long totalComments = cmsPostRepository.countByPostType(CmsPostType.COMMENT);
        long activeComments = cmsPostRepository.countByPostTypeAndStatus(CmsPostType.COMMENT, "ACTIVE");
        long deletedComments = cmsPostRepository.countByPostTypeAndStatus(CmsPostType.COMMENT, "DELETED");

        long totalItems = commentPage.getTotalElements();
        int currentPage = commentPage.getNumber();
        int pageSize = commentPage.getSize();
        int totalPages = commentPage.getTotalPages();
        long fromItem = totalItems == 0 ? 0 : ((long) currentPage * pageSize) + 1;
        long toItem = Math.min(((long) (currentPage + 1) * pageSize), totalItems);

        model.addAttribute("commentPage", commentPage);
        model.addAttribute("comments", commentPage.getContent());
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("pageSize", pageSize);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("fromItem", fromItem);
        model.addAttribute("toItem", toItem);
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("newsId", newsId);
        model.addAttribute("totalComments", totalComments);
        model.addAttribute("activeComments", activeComments);
        model.addAttribute("deletedComments", deletedComments);
        model.addAttribute("newsArticles", cmsPostRepository.findByPostTypeOrderByPublishedAtDescCreatedAtDesc(CmsPostType.NEWS_ARTICLE));

        return "admin/comments/list";
    }

    // =====================================================
    // 2. XÓA BÌNH LUẬN DO VI PHẠM (SCR-39.2)
    // =====================================================
    @PostMapping("/comments/{id}/delete")
    public String deleteComment(
            @PathVariable Long id,
            @RequestParam(required = false) String returnUrl,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isModerator(session)) {
            if (session.getAttribute("loggedInUser") == null) return "redirect:/login";
            return "error/403";
        }

        CmsPost comment = cmsPostRepository.findById(id).orElse(null);
        if (comment == null || comment.getPostType() != CmsPostType.COMMENT) return "redirect:/admin/comments";

        User admin = (User) session.getAttribute("loggedInUser");

        String oldStatus = comment.getStatus();
        comment.setStatus("DELETED");
        CmsPostMetaVO meta = comment.getOrCreateMeta();
        meta.setDeletedAt(LocalDateTime.now());
        meta.setDeletedByUserId(admin != null ? admin.getUserId() : null);
        meta.setDeletedByUsername(admin != null ? admin.getUsername() : null);
        cmsPostRepository.save(comment);

        CmsPost news = comment.getNews();
        auditLogService.logAction(
                admin,
                resolveNewsBranch(news),
                "DELETE_COMMENT",
                "comments",
                comment.getPostId(),
                request.getRemoteAddr(),
                Map.of("status", oldStatus, "content", comment.getContentBody()),
                Map.of("status", "DELETED", "deletedBy", admin != null ? admin.getUsername() : "")
        );

        redirectAttributes.addFlashAttribute("commentSuccess", "Đã xóa bình luận thành công.");

        if (returnUrl != null && !returnUrl.isBlank()) {
            return "redirect:" + returnUrl;
        }
        return news != null ? "redirect:/news/" + news.getSlug() : "redirect:/admin/comments";
    }

    // =====================================================
    // 3. KHÔI PHỤC BÌNH LUẬN ĐÃ XÓA (SCR-39.2)
    // =====================================================
    @PostMapping("/comments/{id}/restore")
    public String restoreComment(
            @PathVariable Long id,
            @RequestParam(required = false) String returnUrl,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isModerator(session)) {
            if (session.getAttribute("loggedInUser") == null) return "redirect:/login";
            return "error/403";
        }

        CmsPost comment = cmsPostRepository.findById(id).orElse(null);
        if (comment == null || comment.getPostType() != CmsPostType.COMMENT) return "redirect:/admin/comments";

        User admin = (User) session.getAttribute("loggedInUser");

        String oldStatus = comment.getStatus();
        comment.setStatus("ACTIVE");
        CmsPostMetaVO meta = comment.getOrCreateMeta();
        meta.setDeletedAt(null);
        meta.setDeletedByUserId(null);
        meta.setDeletedByUsername(null);
        cmsPostRepository.save(comment);

        CmsPost news = comment.getNews();
        auditLogService.logAction(
                admin,
                resolveNewsBranch(news),
                "RESTORE_COMMENT",
                "comments",
                comment.getPostId(),
                request.getRemoteAddr(),
                Map.of("status", oldStatus),
                Map.of("status", "ACTIVE", "restoredBy", admin != null ? admin.getUsername() : "")
        );

        redirectAttributes.addFlashAttribute("commentSuccess", "Đã khôi phục bình luận thành công.");

        if (returnUrl != null && !returnUrl.isBlank()) {
            return "redirect:" + returnUrl;
        }
        return "redirect:/admin/comments";
    }

    // =====================================================
    // 4. CẤM NGƯỜI DÙNG BÌNH LUẬN TỪ COMMENT (SCR-39.4)
    // =====================================================
    @PostMapping("/comments/{id}/ban")
    public String banUser(
            @PathVariable Long id,
            @RequestParam(value = "reason", defaultValue = "Vi phạm quy định bình luận") String reason,
            @RequestParam(value = "durationDays", defaultValue = "0") int durationDays,
            @RequestParam(required = false) String returnUrl,
            HttpServletRequest request,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (!isModerator(session)) {
            if (session.getAttribute("loggedInUser") == null) return "redirect:/login";
            return "error/403";
        }

        CmsPost comment = cmsPostRepository.findById(id).orElse(null);
        if (comment == null || comment.getPostType() != CmsPostType.COMMENT) return "redirect:/admin/comments";

        User targetUserRef = comment.getAuthorUser();
        User admin = getLoggedInUser(session);

        if (targetUserRef == null || admin == null) {
            return "redirect:/admin/comments";
        }

        User targetUser = userRepository.findById(targetUserRef.getUserId()).orElse(targetUserRef);
        CmsPost news = comment.getNews();
        String fallbackUrl = news != null ? "redirect:/news/" + news.getSlug() : "redirect:/admin/comments";

        if (targetUser.getUserId().equals(admin.getUserId()) || hasRole(targetUser, "ADMIN")) {
            redirectAttributes.addFlashAttribute("commentError", "Không thể cấm tài khoản Quản trị viên.");
            if (returnUrl != null && !returnUrl.isBlank()) return "redirect:" + returnUrl;
            return fallbackUrl;
        }

        UserAccessControlVO accessControl = targetUser.getOrCreateAccessControl();
        UserAccessControlVO.CommentBanInfo existingBan = accessControl.getCommentBan();
        boolean alreadyBanned = existingBan != null
                && Boolean.TRUE.equals(existingBan.getActive())
                && (existingBan.getExpiresAt() == null || existingBan.getExpiresAt().isAfter(LocalDateTime.now()));

        if (alreadyBanned) {
            redirectAttributes.addFlashAttribute("commentError", "Tài khoản này hiện đang trong thời gian bị cấm.");
            if (returnUrl != null && !returnUrl.isBlank()) return "redirect:" + returnUrl;
            return fallbackUrl;
        }

        LocalDateTime expiresAt = durationDays > 0 ? LocalDateTime.now().plusDays(durationDays) : null;
        UserAccessControlVO.CommentBanInfo banInfo = UserAccessControlVO.CommentBanInfo.builder()
                .active(true)
                .reason(reason.trim())
                .bannedByUserId(admin.getUserId())
                .bannedByUsername(admin.getUsername())
                .bannedAt(LocalDateTime.now())
                .expiresAt(expiresAt)
                .build();
        accessControl.setCommentBan(banInfo);
        userRepository.save(targetUser);

        if ("ACTIVE".equals(comment.getStatus())) {
            comment.setStatus("DELETED");
            CmsPostMetaVO meta = comment.getOrCreateMeta();
            meta.setDeletedAt(LocalDateTime.now());
            meta.setDeletedByUserId(admin.getUserId());
            meta.setDeletedByUsername(admin.getUsername());
            cmsPostRepository.save(comment);
        }

        auditLogService.logAction(
                admin,
                resolveNewsBranch(news),
                "BAN_USER_COMMENT",
                "comment_bans",
                targetUser.getUserId(),
                request.getRemoteAddr(),
                null,
                Map.of(
                        "targetUser", targetUser.getUsername(),
                        "reason", reason.trim(),
                        "expiresAt", expiresAt != null ? expiresAt.toString() : "Vĩnh viễn"
                )
        );

        redirectAttributes.addFlashAttribute("commentSuccess", "Đã áp dụng lệnh cấm bình luận đối với tài khoản: " + targetUser.getUsername());

        if (returnUrl != null && !returnUrl.isBlank()) {
            return "redirect:" + returnUrl;
        }
        return fallbackUrl;
    }

    private Branch resolveNewsBranch(CmsPost news) {
        if (news == null || news.getPostMeta() == null || news.getPostMeta().getBranchId() == null) {
            return null;
        }
        return branchRepository.findById(news.getPostMeta().getBranchId()).orElse(null);
    }
}
