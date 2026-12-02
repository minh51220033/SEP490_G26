package com.cvdcms.entity;

import com.cvdcms.entity.enums.InventoryItemType;
import com.cvdcms.entity.vo.InventoryPharmaSpecsVO;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "inventory_items",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_inv_items_code", columnNames = "item_code")
        },
        indexes = {
                @Index(name = "idx_inv_items_type_active", columnList = "item_type, is_active")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Long itemId;

    @Column(name = "item_code", nullable = false, length = 40, unique = true)
    private String itemCode;

    @Column(name = "item_name", nullable = false, length = 200)
    private String itemName;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 30)
    private InventoryItemType itemType = InventoryItemType.DENTAL_MATERIAL;

    @Column(name = "category_name", length = 100)
    private String categoryName;

    @Column(name = "base_unit", nullable = false, length = 30)
    private String baseUnit = "Viên";

    @Column(name = "cost_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal costPrice = BigDecimal.ZERO;

    @Column(name = "selling_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal sellingPrice = BigDecimal.ZERO;

    @Column(name = "min_stock_threshold", nullable = false, precision = 12, scale = 2)
    private BigDecimal minStockThreshold = new BigDecimal("10.00");

    @Column(name = "is_prescription_drug", nullable = false)
    private Boolean isPrescriptionDrug = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pharma_specs_json", columnDefinition = "json")
    private InventoryPharmaSpecsVO pharmaSpecs;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Transient
    @JsonIgnore
    public InventoryPharmaSpecsVO getPharmaSpecsSafe() {
        if (this.pharmaSpecs == null) {
            this.pharmaSpecs = new InventoryPharmaSpecsVO();
        }
        return this.pharmaSpecs;
    }

    @Transient
    @JsonIgnore
    public boolean isMedication() {
        return this.itemType == InventoryItemType.MEDICATION;
    }

    // ==================== Material API JSON & code compatibility helpers ====================

    @Transient
    @JsonProperty("materialId")
    public Long getMaterialId() {
        return itemId;
    }

    public void setMaterialId(Long id) {
        this.itemId = id;
    }

    @Transient
    @JsonProperty("materialCode")
    public String getMaterialCode() {
        return itemCode;
    }

    public void setMaterialCode(String code) {
        this.itemCode = code;
    }

    @Transient
    @JsonProperty("materialName")
    public String getMaterialName() {
        return itemName;
    }

    public void setMaterialName(String name) {
        this.itemName = name;
    }

    @Transient
    @JsonProperty("category")
    public String getCategory() {
        return categoryName;
    }

    public void setCategory(String category) {
        this.categoryName = category;
    }

    @Transient
    @JsonProperty("unit")
    public String getUnit() {
        return baseUnit;
    }

    public void setUnit(String unit) {
        this.baseUnit = unit;
    }

    @Transient
    @JsonProperty("medicationId")
    public Long getMedicationId() {
        return isMedication() ? itemId : null;
    }

    // ==================== Medication compatibility helpers ====================

    @Transient
    @JsonIgnore
    public String getDrugCode() {
        return itemCode;
    }

    public void setDrugCode(String code) {
        this.itemCode = code;
    }

    @Transient
    @JsonIgnore
    public String getDrugName() {
        return itemName;
    }

    public void setDrugName(String name) {
        this.itemName = name;
    }

    @Transient
    @JsonIgnore
    public BigDecimal getSalePrice() {
        return sellingPrice;
    }

    public void setSalePrice(BigDecimal price) {
        this.sellingPrice = price != null ? price : BigDecimal.ZERO;
    }

    @Transient
    @JsonIgnore
    public String getActiveIngredient() {
        return pharmaSpecs != null ? pharmaSpecs.getActiveIngredient() : null;
    }

    public void setActiveIngredient(String activeIngredient) {
        getPharmaSpecsSafe().setActiveIngredient(activeIngredient);
    }

    @Transient
    @JsonIgnore
    public String getUsageInstruction() {
        return pharmaSpecs != null ? pharmaSpecs.getUsageInstruction() : null;
    }

    public void setUsageInstruction(String usageInstruction) {
        getPharmaSpecsSafe().setUsageInstruction(usageInstruction);
    }
}
