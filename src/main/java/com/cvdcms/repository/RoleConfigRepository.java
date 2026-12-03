package com.cvdcms.repository;

import com.cvdcms.entity.RoleConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoleConfigRepository extends JpaRepository<RoleConfig, Long> {

    Optional<RoleConfig> findByRoleCodeIgnoreCase(String roleCode);

    List<RoleConfig> findAllByOrderByRoleIdAsc();
}
