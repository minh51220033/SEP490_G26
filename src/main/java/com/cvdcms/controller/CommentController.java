package com.cvdcms.controller;

import com.cvdcms.DTO.CommentCreateDTO;
import com.cvdcms.entity.CmsPost;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.CmsPostType;
import com.cvdcms.entity.vo.CmsPostMetaVO;
import com.cvdcms.entity.vo.UserAccessControlVO;
import com.cvdcms.repository.CmsPostRepository;
import com.cvdcms.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Controller
public class CommentController {

    private final CmsPostRepository cmsPostRepository;
    private final UserRepository userRepository;

    public CommentController(
            CmsPostRepository cmsPostRepository,
            UserRepository userRepository) {
        this.cmsPostRepository = cmsPostRepository;
        this.userRepository = userRepository;
    }

    // =====================================================
    // 1. ĐĂNG BÌNH LUẬN GỐC (POST /news/{id}/comments)
    // =====================================================
    @PostMapping("/news/{id}/comments")
    public String createComment(
            @PathVariable Long id,
            @Valid @ModelAttribute CommentCreateDTO dto,
            BindingResult bindingResult,
            HttpSession session) {

        CmsPost news = cmsPostRepository.findById(id).orElse(null);
        if (news == null || news.getPostType() != CmsPostType.NEWS_ARTICLE || !"PUBLISHED".equals(news.getStatus())) {
            session.setAttribute("commentError", "Bài viết không tồn tại hoặc chưa được xuất bản.");
            return "redirect:/news";
        }

        String detailUrl = "redirect:/news/" + news.getSlug();

        User user = getLoggedInUser(session);
        if (user == null) {
            return "redirect:/login";
        }

        if (bindingResult.hasErrors()
                || dto.getContent() == null
                || dto.getContent().trim().isEmpty()) {
            session.setAttribute("commentError", "Nội dung bình luận không được để trống (tối thiểu 2 ký tự).");
            return detailUrl;
        }

        if (isCommentBanned(user)) {
            session.setAttribute("commentError", getBanMessage(user));
            return detailUrl;
        }

        CmsPost comment = new CmsPost();
        comment.setPostType(CmsPostType.COMMENT);
        comment.setParentPost(news);
        comment.setAuthorUser(user);
        comment.setContentBody(dto.getContent().trim());
        comment.setStatus("ACTIVE");
        comment.setLikeCount(0);
        comment.setPostMeta(new CmsPostMetaVO());

        cmsPostRepository.save(comment);

        session.setAttribute("commentSuccess", "Đăng bình luận thành công.");
        return detailUrl;
    }

    // =====================================================
    // 2. PHẢN HỒI BÌNH LUẬN (POST /comments/{id}/reply)
    // =====================================================
    @PostMapping("/comments/{id}/reply")
    public String reply(
            @PathVariable Long id,
            @Valid @ModelAttribute CommentCreateDTO dto,
            BindingResult bindingResult,
            HttpSession session) {

        User user = getLoggedInUser(session);
        if (user == null) return "redirect:/login";

        CmsPost parent = cmsPostRepository.findById(id).orElse(null);
        if (parent == null || parent.getPostType() != CmsPostType.COMMENT) return "redirect:/news";

        CmsPost news = parent.getNews();
        if (news == null || !"PUBLISHED".equals(news.getStatus())) {
            session.setAttribute("commentError", "Bài viết không còn khả dụng.");
            return "redirect:/news";
        }

        String detailUrl = "redirect:/news/" + news.getSlug();

        if (!"ACTIVE".equals(parent.getStatus())) {
            session.setAttribute("commentError", "Không thể phản hồi bình luận đã bị xóa.");
            return detailUrl;
        }

        if (bindingResult.hasErrors() || isCommentBanned(user)) {
            if (isCommentBanned(user)) session.setAttribute("commentError", getBanMessage(user));
            return detailUrl;
        }

        // Giới hạn 1 cấp phản hồi: nếu parent vốn là 1 reply thì không cho lồng thêm
        if (parent.getParentComment() != null) {
            return detailUrl;
        }

        CmsPost reply = new CmsPost();
        reply.setPostType(CmsPostType.COMMENT);
        reply.setParentPost(parent);
        reply.setAuthorUser(user);
        reply.setContentBody(dto.getContent().trim());
        reply.setStatus("ACTIVE");
        reply.setLikeCount(0);
        reply.setPostMeta(new CmsPostMetaVO());

        cmsPostRepository.save(reply);
        session.setAttribute("commentSuccess", "Gửi phản hồi thành công.");
        return detailUrl;
    }

    // =====================================================
    // 3. CHỈNH SỬA BÌNH LUẬN (POST /comments/{id}/edit)
    // =====================================================
    @PostMapping("/comments/{id}/edit")
    public String editComment(
            @PathVariable Long id,
            @RequestParam("content") String content,
            HttpSession session) {

        User user = getLoggedInUser(session);
        if (user == null) return "redirect:/login";

        CmsPost comment = cmsPostRepository.findById(id).orElse(null);
        if (comment == null || comment.getPostType() != CmsPostType.COMMENT || !"ACTIVE".equals(comment.getStatus())) {
            return "redirect:/news";
        }

        CmsPost news = comment.getNews();
        String detailUrl = news != null ? "redirect:/news/" + news.getSlug() : "redirect:/news";

        if (isCommentBanned(user)) {
            session.setAttribute("commentError", "Tài khoản của bạn đã bị cấm, không được phép chỉnh sửa bình luận!");
            return detailUrl;
        }

        boolean isOwner = comment.getAuthorUser() != null
                && comment.getAuthorUser().getUserId().equals(user.getUserId());
        boolean admin = isAdmin(user);

        if (!isOwner && !admin) {
            return detailUrl;
        }

        if (content != null && !content.trim().isEmpty()) {
            comment.setContentBody(content.trim());
            comment.getOrCreateMeta().setUpdatedAt(LocalDateTime.now());
            cmsPostRepository.save(comment);
            session.setAttribute("commentSuccess", "Cập nhật bình luận thành công.");
        }

        return detailUrl;
    }

    // =====================================================
    // 4. XÓA BÌNH LUẬN CỦA CHÍNH MÌNH (POST /comments/{id}/delete)
    // =====================================================
    @PostMapping("/comments/{id}/delete")
    public String deleteOwnComment(
            @PathVariable Long id,
            HttpSession session) {

        User user = getLoggedInUser(session);
        if (user == null) return "redirect:/login";

        CmsPost comment = cmsPostRepository.findById(id).orElse(null);
        if (comment == null || comment.getPostType() != CmsPostType.COMMENT) return "redirect:/news";

        CmsPost news = comment.getNews();
        String detailUrl = news != null ? "redirect:/news/" + news.getSlug() : "redirect:/news";

        boolean admin = isAdmin(user);
        if (!admin && isCommentBanned(user)) {
            session.setAttribute("commentError", "Tài khoản của bạn đã bị cấm, không thể xóa bình luận.");
            return detailUrl;
        }

        boolean isOwner = comment.getAuthorUser() != null
                && comment.getAuthorUser().getUserId().equals(user.getUserId());

        if (!isOwner && !admin) {
            return detailUrl;
        }

        if (!"ACTIVE".equals(comment.getStatus())) {
            return detailUrl;
        }

        comment.setStatus("DELETED");
        CmsPostMetaVO meta = comment.getOrCreateMeta();
        meta.setDeletedAt(LocalDateTime.now());
        meta.setDeletedByUserId(user.getUserId());
        meta.setDeletedByUsername(user.getUsername());
        cmsPostRepository.save(comment);

        session.setAttribute("commentSuccess", "Đã xóa bình luận.");
        return detailUrl;
    }

    // =====================================================
    // 5. THÍCH / BỎ THÍCH BÌNH LUẬN (POST /comments/{id}/like)
    // =====================================================
    @PostMapping("/comments/{id}/like")
    @Transactional
    public String toggleLike(@PathVariable Long id, HttpSession session) {
        User user = getLoggedInUser(session);
        if (user == null) return "redirect:/login";

        CmsPost comment = cmsPostRepository.findById(id).orElse(null);
        if (comment == null || comment.getPostType() != CmsPostType.COMMENT || !"ACTIVE".equals(comment.getStatus())) {
            return "redirect:/news";
        }

        CmsPost news = comment.getNews();
        String detailUrl = news != null ? "redirect:/news/" + news.getSlug() : "redirect:/news";

        if (isCommentBanned(user)) {
            session.setAttribute("commentError", "Tài khoản của bạn đang bị cấm tương tác.");
            return detailUrl;
        }

        comment.toggleLike(user.getUserId());
        cmsPostRepository.save(comment);

        return detailUrl;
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

    private boolean isAdmin(User user) {
        return hasRole(user, "ADMIN");
    }

    private UserAccessControlVO.CommentBanInfo getActiveBanInfo(User user) {
        if (user == null || user.getUserId() == null) {
            return null;
        }
        User freshUser = userRepository.findById(user.getUserId()).orElse(user);
        if (freshUser.getAccessControl() == null || freshUser.getAccessControl().getCommentBan() == null) {
            return null;
        }
        UserAccessControlVO.CommentBanInfo ban = freshUser.getAccessControl().getCommentBan();
        if (!Boolean.TRUE.equals(ban.getActive())) {
            return null;
        }
        if (ban.getExpiresAt() != null && !ban.getExpiresAt().isAfter(LocalDateTime.now())) {
            ban.setActive(false);
            userRepository.save(freshUser);
            return null;
        }
        return ban;
    }

    private boolean isCommentBanned(User user) {
        return getActiveBanInfo(user) != null;
    }

    private String getBanMessage(User user) {
        UserAccessControlVO.CommentBanInfo ban = getActiveBanInfo(user);
        if (ban == null) {
            return "Tài khoản của bạn không thể bình luận.";
        }
        return ban.getExpiresAt() == null
                ? "Tài khoản của bạn đã bị cấm bình luận vĩnh viễn."
                : "Tài khoản của bạn đã bị cấm bình luận đến " + ban.getExpiresAt().toLocalDate() + ".";
    }
}
