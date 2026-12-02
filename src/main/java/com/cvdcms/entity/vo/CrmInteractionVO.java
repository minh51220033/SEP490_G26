package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CrmInteractionVO {

    private Long interactionId;
    private Long staffId;
    private String staffName;
    private Long actorUserId;
    private String actorName;
    private Long targetUserId;
    private String targetName;
    private String channel;
    private String contactResult;
    private String action;
    private String oldStatus;
    private String newStatus;
    private String notes;
    private LocalDateTime nextRetryAt;
    private LocalDateTime createdAt;
}
