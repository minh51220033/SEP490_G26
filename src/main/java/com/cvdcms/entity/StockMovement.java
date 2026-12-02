package com.cvdcms.entity;

import com.cvdcms.entity.enums.StockMovementType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "stock_movements",
        indexes = {
                @Index(name = "idx_stock_mov_code", columnList = "movement_code"),
                @Index(name = "idx_stock_mov_branch_time", columnList = "branch_id, movement_at"),
                @Index(name = "idx_stock_mov_batch", columnList = "batch_id"),
                @Index(name = "idx_stock_mov_ref", columnList = "reference_type, reference_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "movement_id")
    private Long movementId;

    @Column(name = "movement_code", nullable = false, length = 40)
    private String movementCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 30)
    private StockMovementType movementType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private InventoryItem item;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private InventoryBatch batch;

    @Column(name = "reference_type", length = 40)
    private String referenceType;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "qty_change", nullable = false, precision = 12, scale = 2)
    private BigDecimal qtyChange = BigDecimal.ZERO;

    @Column(name = "qty_balance_after", nullable = false, precision = 12, scale = 2)
    private BigDecimal qtyBalanceAfter = BigDecimal.ZERO;

    @Column(name = "unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCost = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performed_by_user_id")
    private User performedBy;

    @Column(name = "notes", length = 255)
    private String notes;

    @Column(name = "movement_at", nullable = false)
    private LocalDateTime movementAt;

    @PrePersist
    public void prePersist() {
        if (this.movementAt == null) {
            this.movementAt = LocalDateTime.now();
        }
    }
}
