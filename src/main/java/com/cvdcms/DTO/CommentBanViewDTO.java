package com.cvdcms.DTO;

import com.cvdcms.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentBanViewDTO {
    private Long banId;
    private User user;
    private User bannedBy;
    private String reason;
    private LocalDateTime bannedAt;
    private LocalDateTime expiresAt;
    private Boolean active;
}
