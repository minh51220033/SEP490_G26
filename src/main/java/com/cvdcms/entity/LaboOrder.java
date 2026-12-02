package com.cvdcms.entity;

import com.cvdcms.entity.enums.LaboOrderStatus;
import com.cvdcms.entity.enums.LaboOrderType;
import com.cvdcms.entity.vo.LaboSpecsVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Đơn đặt Labo & xét nghiệm gửi ngoài — khớp bảng labo_orders (16 cột) trong cv_dcms_v2_compact.sql.
 * Đã loại bỏ FK bắc cầu patient_id/branch_id (truy cập qua visit) và gom LabExternalOrder vào labo_specs_json.
 */
@Entity
@Table(
        name = "labo_orders",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_labo_code", columnNames = "labo_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class LaboOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "labo_id")
    private Long laboId;

    @Column(name = "labo_code", nullable = false, length = 40, unique = true)
    private String laboCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_id", nullable = false)
    private Visit visit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private StaffProfile doctor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false, length = 50)
    private LaboOrderType orderType = LaboOrderType.NEW;

    @Column(name = "tooth_positions", length = 150)
    private String toothPositions;

    @Column(name = "quantity", nullable = false)
    private Integer quantity = 1;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Column(name = "cost_to_clinic", nullable = false, precision = 15, scale = 2)
    private BigDecimal costToClinic = BigDecimal.ZERO;

    @Column(name = "expected_date")
    private LocalDate expectedDate;

    @Column(name = "received_date")
    private LocalDate receivedDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "labo_specs_json", columnDefinition = "json")
    private LaboSpecsVO laboSpecs;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private LaboOrderStatus status = LaboOrderStatus.SENT;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Transient
    private PatientProfile transientPatientProfile;

    @Transient
    private Branch transientBranch;

    private LaboSpecsVO specsOrCreate() {
        if (this.laboSpecs == null) {
            this.laboSpecs = new LaboSpecsVO();
        }
        return this.laboSpecs;
    }

    @Transient
    public PatientProfile getPatientProfile() {
        if (this.visit != null && this.visit.getPatientProfile() != null) {
            return this.visit.getPatientProfile();
        }
        return this.transientPatientProfile;
    }

    public void setPatientProfile(PatientProfile patientProfile) {
        this.transientPatientProfile = patientProfile;
    }

    @Transient
    public Branch getBranch() {
        if (this.visit != null && this.visit.getBranch() != null) {
            return this.visit.getBranch();
        }
        return this.transientBranch;
    }

    public void setBranch(Branch branch) {
        this.transientBranch = branch;
    }

    @Transient
    public String getMaterialType() {
        return laboSpecs != null ? laboSpecs.getMaterialType() : null;
    }

    public void setMaterialType(String materialType) {
        specsOrCreate().setMaterialType(materialType);
    }

    @Transient
    public String getShadeColor() {
        return laboSpecs != null ? laboSpecs.getShadeColor() : null;
    }

    public void setShadeColor(String shadeColor) {
        specsOrCreate().setShadeColor(shadeColor);
    }

    @Transient
    public LocalDate getSentDate() {
        if (laboSpecs != null && laboSpecs.getSentDate() != null) {
            return laboSpecs.getSentDate();
        }
        return createdAt != null ? createdAt.toLocalDate() : null;
    }

    public void setSentDate(LocalDate sentDate) {
        specsOrCreate().setSentDate(sentDate);
    }

    @Transient
    public LocalDate getTryInDate() {
        return laboSpecs != null ? laboSpecs.getTryInDate() : null;
    }

    public void setTryInDate(LocalDate tryInDate) {
        specsOrCreate().setTryInDate(tryInDate);
    }

    @Transient
    public String getTryInTime() {
        return laboSpecs != null ? laboSpecs.getTryInTime() : null;
    }

    public void setTryInTime(String tryInTime) {
        specsOrCreate().setTryInTime(tryInTime);
    }

    @Transient
    public String getBridgeInfo() {
        return laboSpecs != null ? laboSpecs.getBridgeInfo() : null;
    }

    public void setBridgeInfo(String bridgeInfo) {
        specsOrCreate().setBridgeInfo(bridgeInfo);
    }

    @Transient
    public String getCrownInfo() {
        return laboSpecs != null ? laboSpecs.getCrownInfo() : null;
    }

    public void setCrownInfo(String crownInfo) {
        specsOrCreate().setCrownInfo(crownInfo);
    }

    @Transient
    public String getImageUrl() {
        return laboSpecs != null ? laboSpecs.getImageUrl() : null;
    }

    public void setImageUrl(String imageUrl) {
        specsOrCreate().setImageUrl(imageUrl);
    }

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.laboCode == null || this.laboCode.isEmpty()) {
            this.laboCode = "LAB-" + String.format("%04d", (int) (Math.random() * 9000) + 1000);
        }
        if (getSentDate() == null) {
            setSentDate(LocalDate.now());
        }
        if (this.expectedDate == null) {
            this.expectedDate = getSentDate().plusDays(4);
        }
        if (this.quantity == null || this.quantity <= 0) {
            this.quantity = 1;
        }
        if (this.unitPrice == null) {
            this.unitPrice = BigDecimal.ZERO;
        }
        if (this.costToClinic == null || this.costToClinic.compareTo(BigDecimal.ZERO) == 0) {
            this.costToClinic = this.unitPrice.multiply(BigDecimal.valueOf(this.quantity));
        }
    }
}
