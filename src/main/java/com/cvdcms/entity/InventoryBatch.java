package com.cvdcms.entity;

import com.cvdcms.entity.enums.BatchStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "inventory_batches",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_inv_batches_branch_item_no", columnNames = {"branch_id", "item_id", "batch_number"})
        },
        indexes = {
                @Index(name = "idx_inv_batches_fefo", columnList = "branch_id, item_id, expiry_date, qty_on_hand")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class InventoryBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "batch_id")
    private Long batchId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private InventoryItem item;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @Column(name = "batch_number", nullable = false, length = 60)
    private String batchNumber;

    @Column(name = "manufacturing_date")
    private LocalDate manufacturingDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "import_unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal importUnitCost = BigDecimal.ZERO;

    @Column(name = "qty_imported", nullable = false, precision = 12, scale = 2)
    private BigDecimal qtyImported = BigDecimal.ZERO;

    @Column(name = "qty_on_hand", nullable = false, precision = 12, scale = 2)
    private BigDecimal qtyOnHand = BigDecimal.ZERO;

    @Column(name = "qty_reserved", nullable = false, precision = 12, scale = 2)
    private BigDecimal qtyReserved = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private BatchStatus status = BatchStatus.AVAILABLE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // ==================== MaterialBatch compatibility helpers ====================

    @Transient
    public InventoryItem getMaterial() {
        return item;
    }

    public void setMaterial(InventoryItem item) {
        this.item = item;
    }

    @Transient
    public BigDecimal getQuantityRemaining() {
        return qtyOnHand;
    }

    public void setQuantityRemaining(BigDecimal qty) {
        this.qtyOnHand = qty != null ? qty : BigDecimal.ZERO;
    }

    @Transient
    public BigDecimal getImportPrice() {
        return importUnitCost;
    }

    public void setImportPrice(BigDecimal price) {
        this.importUnitCost = price != null ? price : BigDecimal.ZERO;
    }
}
