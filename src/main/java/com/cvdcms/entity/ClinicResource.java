package com.cvdcms.entity;

import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.ClinicResourceSpecsVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Locale;

@Entity
@Table(
        name = "clinic_resources",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_resources_branch_code", columnNames = {"branch_id", "resource_code"})
        },
        indexes = {
                @Index(name = "idx_resources_branch_type", columnList = "branch_id, resource_type, status"),
                @Index(name = "idx_resources_parent", columnList = "parent_resource_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class ClinicResource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "resource_id")
    private Long resourceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_resource_id")
    private ClinicResource parentResource;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, length = 30)
    private ClinicResourceType resourceType;

    @Column(name = "resource_code", nullable = false, length = 50)
    private String resourceCode;

    @Column(name = "resource_name", nullable = false, length = 150)
    private String resourceName;

    @Column(name = "room_category", length = 60)
    private String roomCategory;

    @Column(name = "is_exclusive", nullable = false)
    private Boolean isExclusive = false;

    @Column(name = "turnover_minutes", nullable = false)
    private Integer turnoverMinutes = 10;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "ACTIVE";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "specs_json", columnDefinition = "json")
    private ClinicResourceSpecsVO specs;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Transient
    public ClinicResourceSpecsVO getSpecsSafe() {
        if (this.specs == null) {
            this.specs = new ClinicResourceSpecsVO();
        }
        return this.specs;
    }

    // ==================== Room compatibility helpers ====================

    @Transient
    public Long getRoomId() {
        return resourceId;
    }

    @Transient
    public String getRoomCode() {
        return resourceCode;
    }

    public void setRoomCode(String roomCode) {
        this.resourceCode = roomCode;
    }

    @Transient
    public String getRoomName() {
        return resourceName;
    }

    public void setRoomName(String roomName) {
        this.resourceName = roomName;
    }

    @Transient
    public RoomType getRoomType() {
        if (roomCategory == null || roomCategory.isBlank()) {
            return RoomType.TREATMENT;
        }
        try {
            return RoomType.valueOf(roomCategory.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return RoomType.TREATMENT;
        }
    }

    public void setRoomType(RoomType roomType) {
        this.roomCategory = (roomType != null ? roomType : RoomType.TREATMENT).name();
    }

    @Transient
    public RoomStatus getRoomStatus() {
        if (status == null || status.isBlank()) {
            return RoomStatus.ACTIVE;
        }
        try {
            return RoomStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return RoomStatus.ACTIVE;
        }
    }

    public void setRoomStatus(RoomStatus roomStatus) {
        this.status = (roomStatus != null ? roomStatus : RoomStatus.ACTIVE).name();
    }

    @Transient
    public String getFloorLabel() {
        return specs != null ? specs.getFloorLabel() : null;
    }

    public void setFloorLabel(String floorLabel) {
        getSpecsSafe().setFloorLabel(floorLabel);
    }

    @Transient
    public String getZoneLabel() {
        return specs != null ? specs.getZoneLabel() : null;
    }

    public void setZoneLabel(String zoneLabel) {
        getSpecsSafe().setZoneLabel(zoneLabel);
    }

    @Transient
    public Integer getFloorOrder() {
        Integer order = specs != null ? specs.getFloorOrder() : null;
        return order != null ? order : 1;
    }

    public void setFloorOrder(Integer floorOrder) {
        getSpecsSafe().setFloorOrder(floorOrder != null ? floorOrder : 1);
    }

    // ==================== DentalChair compatibility helpers ====================

    @Transient
    public Long getChairId() {
        return resourceId;
    }

    @Transient
    public String getChairCode() {
        return resourceCode;
    }

    public void setChairCode(String chairCode) {
        this.resourceCode = chairCode;
    }

    @Transient
    public String getChairName() {
        return resourceName;
    }

    public void setChairName(String chairName) {
        this.resourceName = chairName;
    }

    @Transient
    public ClinicResource getRoom() {
        return parentResource;
    }

    public void setRoom(ClinicResource room) {
        this.parentResource = room;
    }

    @Transient
    public ChairStatus getChairStatus() {
        if (status == null || status.isBlank() || "CLEANING".equalsIgnoreCase(status.trim())) {
            return ChairStatus.AVAILABLE;
        }
        try {
            return ChairStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return ChairStatus.AVAILABLE;
        }
    }

    public void setChairStatus(ChairStatus chairStatus) {
        this.status = (chairStatus != null ? chairStatus : ChairStatus.AVAILABLE).name();
    }

    @Transient
    public LocalDateTime getTurnoverStartedAt() {
        return specs != null ? specs.getTurnoverStartedAt() : null;
    }

    public void setTurnoverStartedAt(LocalDateTime turnoverStartedAt) {
        getSpecsSafe().setTurnoverStartedAt(turnoverStartedAt);
    }

    @Transient
    public Integer getTurnoverDurationMinutes() {
        if (specs != null && specs.getTurnoverDurationMinutes() != null) {
            return specs.getTurnoverDurationMinutes();
        }
        return turnoverMinutes;
    }

    public void setTurnoverDurationMinutes(Integer turnoverDurationMinutes) {
        getSpecsSafe().setTurnoverDurationMinutes(turnoverDurationMinutes);
        if (turnoverDurationMinutes != null) {
            this.turnoverMinutes = turnoverDurationMinutes;
        }
    }

    // ==================== ClinicEquipment compatibility helpers ====================

    @Transient
    public Long getEquipmentId() {
        return resourceId;
    }

    @Transient
    public String getEquipmentCode() {
        return resourceCode;
    }

    public void setEquipmentCode(String equipmentCode) {
        this.resourceCode = equipmentCode;
    }

    @Transient
    public String getEquipmentName() {
        return resourceName;
    }

    public void setEquipmentName(String equipmentName) {
        this.resourceName = equipmentName;
    }

    @Transient
    public EquipmentType getEquipmentType() {
        if (specs != null && specs.getEquipmentType() != null) {
            return specs.getEquipmentType();
        }
        if (roomCategory != null && !roomCategory.isBlank()) {
            try {
                return EquipmentType.valueOf(roomCategory.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        return EquipmentType.OTHER;
    }

    public void setEquipmentType(EquipmentType equipmentType) {
        EquipmentType effective = equipmentType != null ? equipmentType : EquipmentType.OTHER;
        getSpecsSafe().setEquipmentType(effective);
        this.roomCategory = effective.name();
    }

    @Transient
    public EquipmentAllocationMode getAllocationMode() {
        if (specs != null && specs.getAllocationMode() != null) {
            return specs.getAllocationMode();
        }
        return parentResource != null ? EquipmentAllocationMode.FIXED_ROOM : EquipmentAllocationMode.BRANCH_SHARED;
    }

    public void setAllocationMode(EquipmentAllocationMode allocationMode) {
        getSpecsSafe().setAllocationMode(allocationMode != null ? allocationMode : EquipmentAllocationMode.FIXED_ROOM);
    }

    @Transient
    public ClinicResource getFixedRoom() {
        return parentResource;
    }

    public void setFixedRoom(ClinicResource fixedRoom) {
        this.parentResource = fixedRoom;
    }

    @Transient
    public Long getCurrentRoomId() {
        if (specs != null && specs.getCurrentRoomId() != null) {
            return specs.getCurrentRoomId();
        }
        return parentResource != null ? parentResource.getResourceId() : null;
    }

    public void setCurrentRoomId(Long currentRoomId) {
        getSpecsSafe().setCurrentRoomId(currentRoomId);
    }

    @Transient
    public String getDeviceSerialNumber() {
        return specs != null ? specs.getDeviceSerialNumber() : null;
    }

    public void setDeviceSerialNumber(String deviceSerialNumber) {
        getSpecsSafe().setDeviceSerialNumber(deviceSerialNumber);
    }

    @Transient
    public EquipmentStatus getEquipmentStatus() {
        if (status == null || status.isBlank()) {
            return EquipmentStatus.PENDING_VERIFICATION;
        }
        try {
            return EquipmentStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return EquipmentStatus.PENDING_VERIFICATION;
        }
    }

    public void setEquipmentStatus(EquipmentStatus equipmentStatus) {
        this.status = (equipmentStatus != null ? equipmentStatus : EquipmentStatus.PENDING_VERIFICATION).name();
    }
}
