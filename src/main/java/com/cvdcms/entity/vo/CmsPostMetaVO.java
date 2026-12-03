package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CmsPostMetaVO {
    private String summary;
    private String thumbnailUrl;
    private Long branchId;
    private String branchName;
    @Builder.Default
    private List<Long> likedUserIds = new ArrayList<>();
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Long deletedByUserId;
    private String deletedByUsername;
    private String tags;
    private String clinicResponse;

    @JsonIgnore
    public List<Long> getOrCreateLikedUserIds() {
        if (this.likedUserIds == null) {
            this.likedUserIds = new ArrayList<>();
        }
        return this.likedUserIds;
    }
}
