package com.cvdcms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "audit_logs",
        indexes = {
                @Index(name = "idx_audit_entity", columnList = "entity_type, entity_id, created_at"),
                @Index(name = "idx_audit_actor_time", columnList = "actor_user_id, created_at"),
                @Index(name = "idx_audit_branch_time", columnList = "branch_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class SystemAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long logId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @Column(name = "action_code", nullable = false, length = 60)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 60)
    private String entityTable;

    @Column(name = "entity_id", nullable = false)
    private Long entityId = 0L;

    @Column(name = "before_state_json", columnDefinition = "json")
    private String oldValuesJson;

    @Column(name = "after_state_json", columnDefinition = "json")
    private String newValuesJson;

    @Column(name = "metadata_json", columnDefinition = "json")
    private String metadataJson;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void ensureEntityIdNonNull() {
        if (this.entityId == null) {
            this.entityId = 0L;
        }
    }
}
