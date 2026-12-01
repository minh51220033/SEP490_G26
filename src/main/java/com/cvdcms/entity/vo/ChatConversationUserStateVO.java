package com.cvdcms.entity.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationUserStateVO {
    private LocalDateTime lastReadAt;
    private LocalDateTime clearedAt;
    private Boolean pinned;
    private Boolean muted;
}
