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
public class BranchBankAccountVO {
    private Long accountId;
    private String bankBin;
    private String bankName;
    private String bankShortName;
    private String accountNumber;
    private String accountHolderName;
    @Builder.Default
    private Boolean isDefault = false;
    @Builder.Default
    private Boolean isActive = true;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
