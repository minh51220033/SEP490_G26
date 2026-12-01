package com.cvdcms.DTO;

import com.cvdcms.entity.enums.EquipmentTransferType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentTransferLogView {
    private Long transferId;
    private Long equipmentId;
    private EquipmentTransferType transferType;
    private Long fromBranchId;
    private Long toBranchId;
    private Long fromRoomId;
    private Long toRoomId;
    private String reason;
    private Long transferredBy;
    private LocalDateTime transferredAt;
    private LocalDateTime effectiveFrom;
}
