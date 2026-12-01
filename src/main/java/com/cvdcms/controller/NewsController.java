package com.cvdcms.controller;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.CmsPost;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.CmsPostType;
import com.cvdcms.entity.vo.UserAccessControlVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.CmsPostRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/news")
public class NewsController {

    private final CmsPostRepository cmsPostRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final PatientProfileRepository patientProfileRepository;

    public NewsController(
            CmsPostRepository cmsPostRepository,
            BranchRepository branchRepository,
            UserRepository userRepository,
            PatientProfileRepository patientProfileRepository
    ) {
        this.cmsPostRepository = cmsPostRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.patientProfileRepository = patientProfileRepository;
    }

    // =====================================================
    // 1. TRANG DANH SÁCH TIN TỨC CÔNG KHAI (GET /news)
    // Cho phép khách vãng lai và tất cả người dùng (Admin/Bác sĩ/Nhân viên/Bệnh nhân)
    // =====================================================
    @GetMapping({"", "/"})
    public String publicNewsList(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(required = false) Long branchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "6") int size,
            HttpSession session,
            Model model
    ) {
        page = Math.max(page, 0);
        if (size != 6 && size != 9 && size != 12 && size != 18) {
            size = 6;
        }

        List<Branch> activeBranches = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        Map<Long, Branch> activeBranchMap = activeBranches.stream()
                .collect(Collectors.toMap(Branch::getBranchId, b -> b, (a, b) -> a));

        String searchKeyword = keyword == null ? "" : keyword.trim();
        User sessionUser = session != null ? (User) session.getAttribute("loggedInUser") : null;
        Long userScopedBranchId = null;

        if (sessionUser != null) {
            User currentUser = userRepository.findById(sessionUser.getUserId()).orElse(null);
            if (currentUser != null) {
                PatientProfile profile = patientProfileRepository
                        .findFirstByUser_UserIdAndIsDefaultTrue(currentUser.getUserId())
                        .orElse(null);

                if (profile != null && profile.getPreferredBranch() != null) {
                    userScopedBranchId = profile.getPreferredBranch().getBranchId();
                } else if (currentUser.getBranch() != null) {
                    userScopedBranchId = currentUser.getBranch().getBranchId();
                }
            }
        }
        if (userScopedBranchId == null && session != null && session.getAttribute("selectedPortalBranchId") instanceof Long sessBranchId) {
            userScopedBranchId = sessBranchId;
        }

        Long targetBranchId = userScopedBranchId != null ? userScopedBranchId : branchId;

        String currentBranchName = "Tất cả cơ sở";
        String currentBranchAddress = "";
        if (targetBranchId != null) {
            Branch matched = activeBranchMap.get(targetBranchId);
            if (matched != null) {
                currentBranchName = matched.getBranchName();
                currentBranchAddress = matched.getAddress() != null ? matched.getAddress() : "";
            }
        }

        String lowerKeyword = searchKeyword.toLowerCase(Locale.ROOT);
        List<CmsPost> filtered = cmsPostRepository
                .findByPostTypeAndStatusOrderByPublishedAtDescCreatedAtDesc(CmsPostType.NEWS_ARTICLE, "PUBLISHED")
                .stream()
                .filter(post -> {
                    Long postBranchId = post.getPostMeta() != null ? post.getPostMeta().getBranchId() : null;
                    if (postBranchId != null && !activeBranchMap.containsKey(postBranchId)) {
                        return false;
                    }
                    if (targetBranchId != null && !Objects.equals(postBranchId, targetBranchId)) {
                        return false;
                    }
                    if (!lowerKeyword.isEmpty()) {
                        String title = post.getTitle() != null ? post.getTitle().toLowerCase(Locale.ROOT) : "";
                        String summary = post.getSummary() != null ? post.getSummary().toLowerCase(Locale.ROOT) : "";
                        return title.contains(lowerKeyword) || summary.contains(lowerKeyword);
                    }
                    return true;
                })
                .peek(post -> {
                    Long postBranchId = post.getPostMeta() != null ? post.getPostMeta().getBranchId() : null;
                    if (postBranchId != null) {
                        post.setBranch(activeBranchMap.get(postBranchId));
                    }
                })
                .collect(Collectors.toList());

        Pageable pageable = PageRequest.of(page, size);
        int start = (int) Math.min(pageable.getOffset(), filtered.size());
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        Page<CmsPost> newsPage = new PageImpl<>(filtered.subList(start, end), pageable, filtered.size());

        model.addAttribute("activeNav", "news");
        model.addAttribute("newsPage", newsPage);
        model.addAttribute("keyword", searchKeyword);
        model.addAttribute("size", size);
        model.addAttribute("branches", activeBranches);
        model.addAttribute("selectedBranchId", targetBranchId);
        model.addAttribute("currentBranchName", currentBranchName);
        model.addAttribute("currentBranchAddress", currentBranchAddress);
        model.addAttribute("currentBranchId", targetBranchId);

        return "news/list";
    }

    // =====================================================
    // 2. TRANG CHI TIẾT BÀI VIẾT (GET /news/{slug})
    // =====================================================
    @GetMapping("/{slug}")
    public String newsDetail(
            @PathVariable String slug,
            @RequestParam(defaultValue = "0") int commentPage,
            HttpSession session,
            HttpServletResponse response,
            Model model
    ) {
        model.addAttribute("activeNav", "news");

        CmsPost news = cmsPostRepository.findBySlugAndPostType(slug, CmsPostType.NEWS_ARTICLE).orElse(null);
        Branch newsBranch = null;
        if (news != null && news.getPostMeta() != null && news.getPostMeta().getBranchId() != null) {
            newsBranch = branchRepository.findById(news.getPostMeta().getBranchId()).orElse(null);
            news.setBranch(newsBranch);
        }

        if (news == null
                || !"PUBLISHED".equalsIgnoreCase(news.getStatus())
                || (newsBranch != null && !Boolean.TRUE.equals(newsBranch.getIsActive()))) {
            if (response != null) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            }
            model.addAttribute("notFoundTitle", "Không tìm thấy bài viết");
            model.addAttribute("notFoundMessage", "Bài viết không tồn tại hoặc hiện chưa được xuất bản công khai.");
            model.addAttribute("backUrl", "/news");
            model.addAttribute("backLabel", "Quay lại danh sách tin tức");
            return "portal/not-found";
        }

        if (session != null && session.getAttribute("commentError") != null) {
            model.addAttribute("commentError", session.getAttribute("commentError"));
            session.removeAttribute("commentError");
        }
        if (session != null && session.getAttribute("commentSuccess") != null) {
            model.addAttribute("commentSuccess", session.getAttribute("commentSuccess"));
            session.removeAttribute("commentSuccess");
        }

        User loggedInUser = session != null ? (User) session.getAttribute("loggedInUser") : null;
        boolean isBanned = false;
        String banMessage = null;

        if (loggedInUser != null) {
            User freshUser = userRepository.findById(loggedInUser.getUserId()).orElse(loggedInUser);
            UserAccessControlVO.CommentBanInfo ban = getActiveBanInfo(freshUser);
            if (ban != null) {
                isBanned = true;
                if (ban.getExpiresAt() == null) {
                    banMessage = "Tài khoản của bạn đã bị cấm bình luận vĩnh viễn. Lý do: "
                            + (ban.getReason() != null ? ban.getReason() : "Vi phạm quy định.");
                } else {
                    banMessage = "Tài khoản của bạn đang bị cấm bình luận đến "
                            + ban.getExpiresAt().toLocalDate() + ". Lý do: "
                            + (ban.getReason() != null ? ban.getReason() : "Vi phạm quy định.");
                }
            }
        }

        model.addAttribute("isBanned", isBanned);
        model.addAttribute("banMessage", banMessage);

        long articleLikesCount = news.getEffectiveLikeCount();
        boolean isArticleLiked = loggedInUser != null && news.hasUserLiked(loggedInUser.getUserId());
        model.addAttribute("articleLikesCount", articleLikesCount);
        model.addAttribute("isArticleLiked", isArticleLiked);

        Pageable commentPageable = PageRequest.of(
                Math.max(commentPage, 0),
                10,
                Sort.by(Sort.Direction.ASC, "createdAt")
        );
        Page<CmsPost> commentPageResult = cmsPostRepository.findByPostTypeAndParentPost_PostIdAndStatus(
                CmsPostType.COMMENT,
                news.getPostId(),
                "ACTIVE",
                commentPageable
        );
        List<CmsPost> comments = commentPageResult.getContent();

        Map<Long, List<CmsPost>> repliesByComment = new HashMap<>();
        Map<Long, Long> likeCounts = new HashMap<>();
        Set<Long> likedCommentIds = new HashSet<>();

        for (CmsPost comment : comments) {
            List<CmsPost> replies = cmsPostRepository.findByPostTypeAndParentPost_PostIdAndStatusOrderByCreatedAtAsc(
                    CmsPostType.COMMENT,
                    comment.getPostId(),
                    "ACTIVE"
            );
            repliesByComment.put(comment.getPostId(), replies);
            likeCounts.put(comment.getPostId(), comment.getEffectiveLikeCount());
            if (loggedInUser != null && comment.hasUserLiked(loggedInUser.getUserId())) {
                likedCommentIds.add(comment.getPostId());
            }

            for (CmsPost reply : replies) {
                likeCounts.put(reply.getPostId(), reply.getEffectiveLikeCount());
                if (loggedInUser != null && reply.hasUserLiked(loggedInUser.getUserId())) {
                    likedCommentIds.add(reply.getPostId());
                }
            }
        }

        Long relatedBranchId = newsBranch != null ? newsBranch.getBranchId() : null;
        if (loggedInUser != null) {
            User currentUser = userRepository.findById(loggedInUser.getUserId()).orElse(null);
            if (currentUser != null) {
                PatientProfile profile = patientProfileRepository
                        .findFirstByUser_UserIdAndIsDefaultTrue(currentUser.getUserId())
                        .orElse(null);
                if (profile != null && profile.getPreferredBranch() != null) {
                    relatedBranchId = profile.getPreferredBranch().getBranchId();
                } else if (currentUser.getBranch() != null) {
                    relatedBranchId = currentUser.getBranch().getBranchId();
                }
            }
        } else if (session != null && session.getAttribute("selectedPortalBranchId") instanceof Long sessBranchId) {
            relatedBranchId = sessBranchId;
        }

        Map<Long, Branch> activeBranchMap = branchRepository.findByIsActiveTrueOrderByBranchNameAsc()
                .stream()
                .collect(Collectors.toMap(Branch::getBranchId, b -> b, (a, b) -> a));

        Long finalRelatedBranchId = relatedBranchId;
        Long excludePostId = news.getPostId();
        List<CmsPost> relatedNews = cmsPostRepository
                .findByPostTypeAndStatusOrderByPublishedAtDescCreatedAtDesc(CmsPostType.NEWS_ARTICLE, "PUBLISHED")
                .stream()
                .filter(post -> !Objects.equals(post.getPostId(), excludePostId))
                .filter(post -> {
                    Long postBranchId = post.getPostMeta() != null ? post.getPostMeta().getBranchId() : null;
                    if (postBranchId != null && !activeBranchMap.containsKey(postBranchId)) {
                        return false;
                    }
                    return finalRelatedBranchId == null || Objects.equals(postBranchId, finalRelatedBranchId);
                })
                .peek(post -> {
                    Long postBranchId = post.getPostMeta() != null ? post.getPostMeta().getBranchId() : null;
                    if (postBranchId != null) {
                        post.setBranch(activeBranchMap.get(postBranchId));
                    }
                })
                .limit(3)
                .collect(Collectors.toList());

        model.addAttribute("news", news);
        model.addAttribute("relatedNews", relatedNews);
        model.addAttribute("comments", comments);
        model.addAttribute("commentPage", commentPageResult);
        model.addAttribute("repliesByComment", repliesByComment);
        model.addAttribute("likeCounts", likeCounts);
        model.addAttribute("likedCommentIds", likedCommentIds);

        return "news/detail";
    }

    // =====================================================
    // 3. THÍCH / BỎ THÍCH BÀI VIẾT (POST /news/{id}/like)
    // =====================================================
    @PostMapping("/{id}/like")
    @Transactional
    public String toggleArticleLike(@PathVariable Long id, HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) {
            return "redirect:/login";
        }

        CmsPost news = cmsPostRepository.findById(id).orElse(null);
        if (news == null || news.getPostType() != CmsPostType.NEWS_ARTICLE || !"PUBLISHED".equalsIgnoreCase(news.getStatus())) {
            return "redirect:/news";
        }

        User freshUser = userRepository.findById(user.getUserId()).orElse(user);
        if (getActiveBanInfo(freshUser) != null) {
            session.setAttribute("commentError", "Tài khoản của bạn đang bị hạn chế tương tác.");
            return "redirect:/news/" + news.getSlug();
        }

        news.toggleLike(user.getUserId());
        cmsPostRepository.save(news);

        return "redirect:/news/" + news.getSlug();
    }

    private UserAccessControlVO.CommentBanInfo getActiveBanInfo(User user) {
        if (user == null || user.getAccessControl() == null || user.getAccessControl().getCommentBan() == null) {
            return null;
        }
        UserAccessControlVO.CommentBanInfo ban = user.getAccessControl().getCommentBan();
        if (!Boolean.TRUE.equals(ban.getActive())) {
            return null;
        }
        if (ban.getExpiresAt() != null && !ban.getExpiresAt().isAfter(LocalDateTime.now())) {
            ban.setActive(false);
            userRepository.save(user);
            return null;
        }
        return ban;
    }
}
