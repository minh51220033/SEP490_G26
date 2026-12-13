package com.cvdcms.DTO;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record PortalProfileForm(
        @NotBlank @Size(max = 100) String fullName,
        @NotNull @PastOrPresent LocalDate dob,
        @NotBlank @Pattern(regexp = "Nam|Nữ|Khác|MALE|FEMALE|OTHER") String gender,
        @Pattern(regexp = "^$|^0\\d{9,10}$") String phoneNumber,
        @NotBlank @Size(max = 255) String address,
        @NotNull Long branchId,
        @Size(max = 1000) String allergyDetails,
        @Size(max = 1000) String underlyingDiseaseDetails,
        @Size(max = 100) String guardianName,
        @Pattern(regexp = "^$|^0\\d{9,10}$") @Size(max = 20) String guardianPhone,
        @Size(max = 50) String guardianRelationship,
        @Pattern(regexp = "^$|^\\d{9}$|^\\d{12}$", message = "Số CCCD/CMND phải gồm 9 hoặc 12 chữ số.") @Size(max = 20) String idCardNumber,
        @Pattern(regexp = "^$|^[A-Za-z0-9]{10,15}$", message = "Mã số thẻ BHYT phải gồm 10–15 ký tự chữ và số.") @Size(max = 20) String healthInsuranceNumber,
        boolean confirmDuplicate
) {}
