package com.cvdcms.service;

import com.cvdcms.entity.RoleConfig;
import com.cvdcms.repository.RoleConfigRepository;
import com.cvdcms.security.RbacCatalog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Đồng bộ bền vững bộ quyền của 6 vai trò chuẩn giữa bảng `roles` (MySQL) và `RbacCatalog`.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleConfigSyncService {

    private final RoleConfigRepository roleConfigRepository;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void loadOrSeedRolesOnStartup() {
        try {
            List<RoleConfig> stored = roleConfigRepository.findAllByOrderByRoleIdAsc();
            for (RoleConfig rc : stored) {
                RbacCatalog.RoleDef def = RbacCatalog.findRoleById(rc.getRoleId());
                if (def == null && rc.getRoleCode() != null) {
                    def = RbacCatalog.findRoleByCode(rc.getRoleCode());
                }
                if (def != null) {
                    if (rc.getDisplayName() != null && !rc.getDisplayName().isBlank()) {
                        def.setDisplayName(rc.getDisplayName().trim());
                    }
                    def.setDescription(rc.getDescription());
                    if (rc.getIsActive() != null) {
                        def.setActive(rc.getIsActive());
                    }
                    if (!"ADMIN".equalsIgnoreCase(def.getCode()) && !"BENH_NHAN".equalsIgnoreCase(def.getCode())) {
                        RbacCatalog.updateRolePermissions(def.getId(), rc.getPermissions());
                    }
                }
            }

            // Đảm bảo đủ 6 vai trò cốt lõi đều đã có dòng tương ứng trong bảng `roles`
            for (RbacCatalog.RoleDef builtIn : RbacCatalog.getAllRoles()) {
                if (builtIn.isSystem() && !roleConfigRepository.existsById(builtIn.getId())) {
                    roleConfigRepository.save(toEntity(builtIn));
                }
            }
            log.info("RoleConfigSyncService: Đã đồng bộ {} vai trò chuẩn với bảng `roles`.", RbacCatalog.getAllRoles().size());
        } catch (Exception ex) {
            log.warn("RoleConfigSyncService: Không thể đồng bộ bảng `roles` lúc khởi động: {}", ex.getMessage());
        }
    }

    @Transactional
    public void persistRole(Long roleId) {
        if (roleId == null) return;
        RbacCatalog.RoleDef def = RbacCatalog.findRoleById(roleId);
        if (def == null) return;
        RoleConfig entity = roleConfigRepository.findById(roleId).orElseGet(() -> toEntity(def));
        entity.setRoleId(def.getId());
        entity.setRoleCode(def.getCode());
        entity.setPrimaryRole(def.getPrimaryRole());
        entity.setDisplayName(def.getDisplayName());
        entity.setDescription(def.getDescription());
        entity.setPermissions(new ArrayList<>(def.getPermissionCodes()));
        entity.setIsSystem(def.isSystem());
        entity.setIsActive(def.isActive());
        roleConfigRepository.save(entity);
    }

    private RoleConfig toEntity(RbacCatalog.RoleDef def) {
        RoleConfig entity = new RoleConfig();
        entity.setRoleId(def.getId());
        entity.setRoleCode(def.getCode());
        entity.setPrimaryRole(def.getPrimaryRole());
        entity.setDisplayName(def.getDisplayName());
        entity.setDescription(def.getDescription());
        entity.setPermissions(new ArrayList<>(def.getPermissionCodes()));
        entity.setIsSystem(def.isSystem());
        entity.setIsActive(def.isActive());
        return entity;
    }
}
