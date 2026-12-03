package com.cvdcms.DTO;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class AccountUpdateDTO {

    private String email;

    private String phoneNumber;

    private String fullName;

    // Chi nhánh chính của tài khoản (để trống với ADMIN = Toàn hệ thống)
    private Long branchId;

    // Danh sách ID chi nhánh được quản lý thêm (dành cho Admin phụ quản lý nhiều cơ sở)
    private List<Long> managedBranchIds;

    // Vai trò và quyền hạn được phân quyền
    private Integer roleId;

    private List<Long> permissionIds;

    private Boolean customPermissionsSubmitted = false;

}
