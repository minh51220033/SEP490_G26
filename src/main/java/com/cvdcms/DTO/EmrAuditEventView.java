package com.cvdcms.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmrAuditEventView {
    private Long eventId;
    private Long recordId;
    private Long versionId;
    private String actorUsername;
    private String action;
    private String details;
    private LocalDateTime createdAt;
}
