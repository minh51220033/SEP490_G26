package com.cvdcms.config;

import com.cvdcms.security.RbacCatalog;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Danh mục Tập quyền tĩnh chuẩn của hệ thống nay được quản lý trực tiếp trong {@link RbacCatalog}.
 * Class này giữ lại như một adapter tương thích cho các lời gọi {@code getStandardPermissionSeeds()}.
 */
@Component
public class PermissionDataInitializer implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) {
        // Static RBAC catalog is initialized eagerly in RbacCatalog; no DB seeding required.
    }

    public void syncAllPermissionsAndDefaultRoles() {
        // No-op: roles and permissions are statically defined in RbacCatalog.
    }

    public static List<PermissionSeed> getStandardPermissionSeeds() {
        return RbacCatalog.getAllPermissions().stream()
                .map(p -> new PermissionSeed(p.code(), p.module(), p.description()))
                .toList();
    }

    public record PermissionSeed(String code, String module, String description) {
    }
}
