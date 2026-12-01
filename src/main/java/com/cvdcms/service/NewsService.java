package com.cvdcms.service;

import com.cvdcms.entity.CmsPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface NewsService {

    Page<CmsPost> searchPublished(
            String keyword,
            Pageable pageable
    );

    Page<CmsPost> searchAdmin(
            String keyword,
            String status,
            Pageable pageable
    );

    CmsPost findById(Long id);

    CmsPost findBySlug(String slug);

    CmsPost create(
            CmsPost news
    );

    CmsPost update(
            CmsPost news
    );

    void publish(Long id);

    void archive(Long id);
}