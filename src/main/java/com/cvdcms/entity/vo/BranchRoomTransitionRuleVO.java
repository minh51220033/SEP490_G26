package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.TransitionRuleScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BranchRoomTransitionRuleVO {
    private Long ruleId;
    private TransitionRuleScope ruleScope;
    private String fromFloorLabel;
    private String toFloorLabel;
    private Long fromRoomId;
    private Long toRoomId;
    @Builder.Default
    private Integer travelBufferMinutes = 0;
    @Builder.Default
    private Boolean isActive = true;
    private String ruleSignature;

    public String computeSignature(Long branchId) {
        long bId = branchId != null ? branchId : 0L;
        String scopeStr = ruleScope != null ? ruleScope.name() : "UNKNOWN";
        long fRoom = fromRoomId != null ? fromRoomId : 0L;
        long tRoom = toRoomId != null ? toRoomId : 0L;
        String fFloor = (fromFloorLabel != null && !fromFloorLabel.isBlank())
                ? fromFloorLabel.trim().toUpperCase() : "*";
        String tFloor = (toFloorLabel != null && !toFloorLabel.isBlank())
                ? toFloorLabel.trim().toUpperCase() : "*";
        this.ruleSignature = bId + ":" + scopeStr + ":" + fRoom + ":" + tRoom + ":" + fFloor + ":" + tFloor;
        return this.ruleSignature;
    }
}
