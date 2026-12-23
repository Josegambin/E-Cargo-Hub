package com.ecargohub.backend.entity;

import com.ecargohub.backend.domain.VehicleStatus;
import com.ecargohub.backend.domain.VehicleType;
import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;

import jakarta.persistence.*;

@Entity
@Table(name = "vehicles")
public class VehicleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VehicleType type;

    @Column(name = "max_speed", nullable = false)
    private Double maxSpeed;

    @Enumerated(EnumType.STRING)
    @Column(name = "energy_type", length = 24)
    private VehicleEnergyTypeEnum energyType;

    @Column(name = "energy_capacity")
    private Double energyCapacity;

    @Column(name = "energy_consumption_per_100")
    private Double energyConsumptionPer100;

    @Column(name = "remaining_energy")
    private Double remainingEnergy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VehicleStatus status;

    @PostLoad
    @PrePersist
    @PreUpdate
    private void ensureEnergyConfiguration() {
        if (energyType == null) {
            energyType = VehicleEnergyTypeEnum.BATTERY_ELECTRIC;
        }
        if (energyCapacity == null) {
            energyCapacity = energyType == VehicleEnergyTypeEnum.BATTERY_ELECTRIC ? 75.0 : 60.0;
        }
        if (energyConsumptionPer100 == null) {
            energyConsumptionPer100 = energyType == VehicleEnergyTypeEnum.BATTERY_ELECTRIC ? 18.0 : 8.0;
        }
        if (remainingEnergy == null) {
            remainingEnergy = energyCapacity;
        }
    }

    @Transient
    public Double getEnergyPercent() {
        return energyCapacity == null || energyCapacity == 0 || remainingEnergy == null ? 100.0
                : Math.max(0.0, Math.min(100.0, remainingEnergy / energyCapacity * 100.0));
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public VehicleType getType() {
        return type;
    }

    public void setType(VehicleType type) {
        this.type = type;
    }

    public Double getMaxSpeed() {
        return maxSpeed;
    }

    public void setMaxSpeed(Double maxSpeed) {
        this.maxSpeed = maxSpeed;
    }

    public VehicleEnergyTypeEnum getEnergyType() {
        return energyType;
    }

    public void setEnergyType(VehicleEnergyTypeEnum energyType) {
        this.energyType = energyType;
    }

    public Double getEnergyCapacity() {
        return energyCapacity;
    }

    public void setEnergyCapacity(Double energyCapacity) {
        this.energyCapacity = energyCapacity;
    }

    public Double getEnergyConsumptionPer100() {
        return energyConsumptionPer100;
    }

    public void setEnergyConsumptionPer100(Double energyConsumptionPer100) {
        this.energyConsumptionPer100 = energyConsumptionPer100;
    }

    public Double getRemainingEnergy() {
        return remainingEnergy;
    }

    public void setRemainingEnergy(Double remainingEnergy) {
        this.remainingEnergy = remainingEnergy;
    }

    public VehicleStatus getStatus() {
        return status;
    }

    public void setStatus(VehicleStatus status) {
        this.status = status;
    }

}
