package com.cvdcms.entity;

import com.cvdcms.entity.enums.PrimaryRole;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "roles",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_roles_code", columnNames = "role_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class RoleConfig {

    @Id
    @Column(name = "role_id")
    private Long roleId;

    @Column(name = "role_code", nullable = false, length = 50)
    private String roleCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_role", nullable = false, length = 30)
    private PrimaryRole primaryRole;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "description", length = 255)
    private String description;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "permissions_json", nullable = false, columnDefinition = "json")
    private List<String> permissions = new ArrayList<>();

    @Column(name = "is_system", nullable = false)
    private Boolean isSystem = true;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
