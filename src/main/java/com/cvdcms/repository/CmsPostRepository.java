package com.cvdcms.repository;

import com.cvdcms.entity.CmsPost;
import com.cvdcms.entity.enums.CmsPostType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CmsPostRepository extends JpaRepository<CmsPost, Long> {

    @EntityGraph(attributePaths = {"authorUser"})
    Optional<CmsPost> findBySlug(String slug);

    @EntityGraph(attributePaths = {"authorUser"})
    Optional<CmsPost> findBySlugAndPostType(String slug, CmsPostType postType);

    boolean existsBySlug(String slug);

    @EntityGraph(attributePaths = {"authorUser"})
    List<CmsPost> findByPostTypeOrderByPublishedAtDescCreatedAtDesc(CmsPostType postType);

    @EntityGraph(attributePaths = {"authorUser"})
    List<CmsPost> findByPostTypeAndStatusOrderByPublishedAtDescCreatedAtDesc(CmsPostType postType, String status);

    long countByPostType(CmsPostType postType);

    long countByPostTypeAndStatus(CmsPostType postType, String status);

    // =========================================================================
    // Comments queries (parentPost = NEWS_ARTICLE for root comments,
    //                   parentPost = COMMENT for replies)
    // =========================================================================

    @EntityGraph(attributePaths = {"authorUser", "parentPost"})
    Page<CmsPost> findByPostTypeAndParentPost_PostIdAndStatus(
            CmsPostType postType,
            Long parentPostId,
            String status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"authorUser", "parentPost"})
    Page<CmsPost> findByPostTypeAndParentPost_PostId(
            CmsPostType postType,
            Long parentPostId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"authorUser", "parentPost"})
    List<CmsPost> findByPostTypeAndParentPost_PostIdAndStatusOrderByCreatedAtAsc(
            CmsPostType postType,
            Long parentPostId,
            String status
    );

    @EntityGraph(attributePaths = {"authorUser", "parentPost"})
    List<CmsPost> findByPostTypeAndParentPost_PostIdInOrderByCreatedAtAsc(
            CmsPostType postType,
            List<Long> parentPostIds
    );

    @Modifying
    @Query("""
            DELETE FROM CmsPost c
            WHERE c.postType = com.cvdcms.entity.enums.CmsPostType.COMMENT
              AND c.parentPost.postId IN (
                  SELECT p.postId FROM CmsPost p
                  WHERE p.postType = com.cvdcms.entity.enums.CmsPostType.COMMENT
                    AND p.parentPost.postId = :newsId
              )
            """)
    void deleteRepliesByNewsId(@Param("newsId") Long newsId);

    @Modifying
    @Query("""
            DELETE FROM CmsPost c
            WHERE c.postType = com.cvdcms.entity.enums.CmsPostType.COMMENT
              AND c.parentPost.postId = :newsId
            """)
    void deleteDirectCommentsByNewsId(@Param("newsId") Long newsId);

    @Query(
            value = """
                SELECT c FROM CmsPost c
                LEFT JOIN FETCH c.authorUser u
                LEFT JOIN FETCH c.parentPost p
                LEFT JOIN FETCH p.parentPost gp
                WHERE c.postType = com.cvdcms.entity.enums.CmsPostType.COMMENT
                  AND (
                      :keyword = ''
                      OR c.contentBody LIKE CONCAT('%', :keyword, '%')
                      OR LOWER(COALESCE(u.username, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(COALESCE(p.title, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(COALESCE(gp.title, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  )
                  AND (:status = '' OR c.status = :status)
                  AND (
                      :newsId IS NULL
                      OR (p.postType = com.cvdcms.entity.enums.CmsPostType.NEWS_ARTICLE AND p.postId = :newsId)
                      OR (gp.postType = com.cvdcms.entity.enums.CmsPostType.NEWS_ARTICLE AND gp.postId = :newsId)
                  )
            """,
            countQuery = """
                SELECT count(c) FROM CmsPost c
                LEFT JOIN c.authorUser u
                LEFT JOIN c.parentPost p
                LEFT JOIN p.parentPost gp
                WHERE c.postType = com.cvdcms.entity.enums.CmsPostType.COMMENT
                  AND (
                      :keyword = ''
                      OR c.contentBody LIKE CONCAT('%', :keyword, '%')
                      OR LOWER(COALESCE(u.username, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(COALESCE(p.title, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(COALESCE(gp.title, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  )
                  AND (:status = '' OR c.status = :status)
                  AND (
                      :newsId IS NULL
                      OR (p.postType = com.cvdcms.entity.enums.CmsPostType.NEWS_ARTICLE AND p.postId = :newsId)
                      OR (gp.postType = com.cvdcms.entity.enums.CmsPostType.NEWS_ARTICLE AND gp.postId = :newsId)
                  )
            """
    )
    Page<CmsPost> searchCommentsAdmin(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("newsId") Long newsId,
            Pageable pageable
    );

    // =========================================================================
    // Service review queries
    // =========================================================================

    Optional<CmsPost> findByPostTypeAndVisit_VisitId(CmsPostType postType, Long visitId);

    List<CmsPost> findByPostTypeAndService_ServiceIdOrderByCreatedAtDesc(CmsPostType postType, Long serviceId);
}
