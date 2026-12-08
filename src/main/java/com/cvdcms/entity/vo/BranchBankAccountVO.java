package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonAlias;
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
public class BranchBankAccountVO {
    @JsonAlias({"id", "bankAccountId"})
    private Long accountId;
    @JsonAlias({"bin", "bankCode"})
    private String bankBin;
    private String bankName;
    @JsonAlias({"shortName", "bankShortCode"})
    private String bankShortName;
    @JsonAlias({"accountNo", "bankAccountNumber"})
    private String accountNumber;
    @JsonAlias({"accountName", "holderName", "accountHolder"})
    private String accountHolderName;
    @Builder.Default
    private Boolean isDefault = false;
    @Builder.Default
    private Boolean isActive = true;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
