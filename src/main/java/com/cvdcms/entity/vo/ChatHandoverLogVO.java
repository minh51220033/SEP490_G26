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
public class ChatHandoverLogVO {
    private Long fromStaffId;
    private Long toStaffId;
    private String reason;
    private LocalDateTime handedOverAt;
}
