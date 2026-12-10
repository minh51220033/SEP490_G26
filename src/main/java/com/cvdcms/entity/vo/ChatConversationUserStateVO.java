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
public class ChatConversationUserStateVO {
    private LocalDateTime lastReadAt;
    private Long lastReadMessageId;
    private LocalDateTime clearedAt;
    private Long clearedMessageId;
    private Boolean pinned;
    private Boolean muted;
}
