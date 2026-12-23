package com.ecargohub.backend.entity;

import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class EntityTest {

    @Test
    void vehicleEnergyConfigurationCoversDefaultsAndExistingValues() {
        VehicleEntity vehicle = new VehicleEntity();
        ReflectionTestUtils.invokeMethod(vehicle, "ensureEnergyConfiguration");
        assertEquals(VehicleEnergyTypeEnum.BATTERY_ELECTRIC, vehicle.getEnergyType());
        assertEquals(75.0, vehicle.getEnergyCapacity());
        assertEquals(18.0, vehicle.getEnergyConsumptionPer100());
        assertEquals(75.0, vehicle.getRemainingEnergy());

        vehicle = new VehicleEntity();
        vehicle.setEnergyType(VehicleEnergyTypeEnum.FUEL);
        ReflectionTestUtils.invokeMethod(vehicle, "ensureEnergyConfiguration");
        assertEquals(60.0, vehicle.getEnergyCapacity());
        assertEquals(8.0, vehicle.getEnergyConsumptionPer100());
        assertEquals(60.0, vehicle.getRemainingEnergy());

        vehicle = new VehicleEntity();
        vehicle.setEnergyType(VehicleEnergyTypeEnum.BATTERY_ELECTRIC);
        vehicle.setEnergyCapacity(100.0);
        vehicle.setEnergyConsumptionPer100(20.0);
        vehicle.setRemainingEnergy(50.0);
        ReflectionTestUtils.invokeMethod(vehicle, "ensureEnergyConfiguration");
        assertEquals(100.0, vehicle.getEnergyCapacity());
        assertEquals(20.0, vehicle.getEnergyConsumptionPer100());
        assertEquals(50.0, vehicle.getRemainingEnergy());
    }

    @Test
    void vehicleEnergyPercentCoversAllBranches() {
        VehicleEntity vehicle = new VehicleEntity();
        assertEquals(100.0, vehicle.getEnergyPercent());
        vehicle.setEnergyCapacity(0.0);
        assertEquals(100.0, vehicle.getEnergyPercent());
        vehicle.setEnergyCapacity(100.0);
        assertEquals(100.0, vehicle.getEnergyPercent());
        vehicle.setRemainingEnergy(-10.0);
        assertEquals(0.0, vehicle.getEnergyPercent());
        vehicle.setRemainingEnergy(50.0);
        assertEquals(50.0, vehicle.getEnergyPercent());
        vehicle.setRemainingEnergy(200.0);
        assertEquals(100.0, vehicle.getEnergyPercent());
    }

    @Test
    void commandAndTelemetryPrePersistSetMissingTimestamps() {
        VehicleCommandEntity command = new VehicleCommandEntity();
        command.prePersist();
        assertNotNull(command.getCommandId());
        assertNotNull(command.getCreatedAt());

        UUID commandId = UUID.randomUUID();
        OffsetDateTime createdAt = OffsetDateTime.now();
        command.setCommandId(commandId);
        command.setCreatedAt(createdAt);
        command.prePersist();
        assertEquals(commandId, command.getCommandId());
        assertEquals(createdAt, command.getCreatedAt());

        VehicleTelemetryEntity telemetry = new VehicleTelemetryEntity();
        telemetry.prePersist();
        assertNotNull(telemetry.getRecordedAt());
        telemetry.setRecordedAt(createdAt);
        telemetry.prePersist();
        assertEquals(createdAt, telemetry.getRecordedAt());

        AaosTelemetryEntity aaos = new AaosTelemetryEntity();
        aaos.prePersist();
        assertNotNull(aaos.getReceivedAt());
        aaos.setReceivedAt(createdAt);
        aaos.prePersist();
        assertEquals(createdAt, aaos.getReceivedAt());

        assertNull(new VehicleTelemetryEntity().getRecordedAt());
    }
}
