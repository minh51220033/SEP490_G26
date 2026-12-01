package com.cvdcms.entity;

import com.cvdcms.entity.enums.CmsPostType;
import com.cvdcms.entity.vo.CmsPostMetaVO;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(
        name = "cms_posts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cms_posts_slug", columnNames = "slug")
        },
        indexes = {
                @Index(name = "idx_cms_posts_type_status", columnList = "post_type, status, published_at"),
                @Index(name = "idx_cms_posts_parent", columnList = "parent_post_id"),
                @Index(name = "idx_cms_posts_service", columnList = "service_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CmsPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_id")
    private Long postId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_post_id")
    private CmsPost parentPost;

    @Enumerated(EnumType.STRING)
    @Column(name = "post_type", nullable = false, length = 30)
    private CmsPostType postType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_user_id")
    private User authorUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id")
    private Visit visit;

    @Column(name = "slug", length = 180)
    private String slug;

    @Column(name = "title", length = 255)
    private String title;

    @Lob
    @Column(name = "content_body", nullable = false, columnDefinition = "LONGTEXT")
    private String contentBody;

    @Column(name = "rating")
    private Integer rating;

    @Column(name = "like_count", nullable = false)
    private Integer likeCount = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "post_meta_json", columnDefinition = "json")
    private CmsPostMetaVO postMeta = new CmsPostMetaVO();

    @Column(name = "status", nullable = false, length = 30)
    private String status = "PUBLISHED";

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private Branch branch;

    public CmsPostMetaVO getOrCreateMeta() {
        if (this.postMeta == null) {
            this.postMeta = new CmsPostMetaVO();
        }
        return this.postMeta;
    }

    // =========================================================================
    // Compatibility getters/helpers for Thymeleaf templates (Contract Freeze)
    // =========================================================================

    public Long getNewsId() {
        return this.postId;
    }

    public Long getCommentId() {
        return this.postId;
    }

    public String getContent() {
        return this.contentBody;
    }

    public void setContent(String content) {
        this.contentBody = content;
    }

    public String getSummary() {
        return this.postMeta != null ? this.postMeta.getSummary() : null;
    }

    public String getThumbnail() {
        return this.postMeta != null ? this.postMeta.getThumbnailUrl() : null;
    }

    public LocalDateTime getUpdatedAt() {
        return this.postMeta != null ? this.postMeta.getUpdatedAt() : null;
    }

    public User getCreatedBy() {
        return this.authorUser;
    }

    public User getUser() {
        return this.authorUser;
    }

    public Branch getBranch() {
        if (this.branch != null) {
            return this.branch;
        }
        if (this.postMeta != null && this.postMeta.getBranchId() != null) {
            Branch b = new Branch();
            b.setBranchId(this.postMeta.getBranchId());
            b.setBranchName(this.postMeta.getBranchName());
            b.setIsActive(true);
            return b;
        }
        return null;
    }

    public void applyBranch(Branch branch) {
        this.branch = branch;
        CmsPostMetaVO meta = getOrCreateMeta();
        if (branch != null) {
            meta.setBranchId(branch.getBranchId());
            meta.setBranchName(branch.getBranchName());
        } else {
            meta.setBranchId(null);
            meta.setBranchName(null);
        }
    }

    public CmsPost getNews() {
        if (this.postType == CmsPostType.NEWS_ARTICLE) {
            return this;
        }
        if (this.parentPost == null) {
            return null;
        }
        if (this.parentPost.getPostType() == CmsPostType.NEWS_ARTICLE) {
            return this.parentPost;
        }
        if (this.parentPost.getParentPost() != null
                && this.parentPost.getParentPost().getPostType() == CmsPostType.NEWS_ARTICLE) {
            return this.parentPost.getParentPost();
        }
        return this.parentPost;
    }

    public CmsPost getParentComment() {
        if (this.postType == CmsPostType.COMMENT
                && this.parentPost != null
                && this.parentPost.getPostType() == CmsPostType.COMMENT) {
            return this.parentPost;
        }
        return null;
    }

    public boolean hasUserLiked(Long userId) {
        if (userId == null || this.postMeta == null || this.postMeta.getLikedUserIds() == null) {
            return false;
        }
        return this.postMeta.getLikedUserIds().contains(userId);
    }

    public boolean toggleLike(Long userId) {
        if (userId == null) {
            return false;
        }
        List<Long> likedIds = getOrCreateMeta().getOrCreateLikedUserIds();
        boolean liked;
        if (likedIds.contains(userId)) {
            likedIds.remove(userId);
            liked = false;
        } else {
            likedIds.add(userId);
            liked = true;
        }
        this.likeCount = likedIds.size();
        return liked;
    }

    public long getEffectiveLikeCount() {
        if (this.postMeta != null && this.postMeta.getLikedUserIds() != null) {
            return this.postMeta.getLikedUserIds().size();
        }
        return this.likeCount != null ? this.likeCount : 0L;
    }
}
