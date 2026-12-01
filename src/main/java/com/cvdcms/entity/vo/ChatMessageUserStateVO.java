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
public class ChatMessageUserStateVO {
    private Boolean isRead;
    private LocalDateTime readAt;
    private Boolean isDeleted;
    private LocalDateTime deletedAt;
}
