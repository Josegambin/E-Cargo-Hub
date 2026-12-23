package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import com.ecargohub.backend.dto.status.VehicleStatusDto;
import com.ecargohub.backend.entity.VehicleCurrentStatusEntity;
import com.ecargohub.backend.repository.VehicleCurrentStatusRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleStatusServiceTest {

    @Mock
    private VehicleCurrentStatusRepository repository;

    private VehicleStatusService service;

    @BeforeEach
    void setUp() {
        service = new VehicleStatusService(repository);
    }

    @Test
    void updateStatusCreatesAndSavesCurrentStatus() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        service.updateStatus(1L, 38.0, -0.9, 25, 50.0, "RUNNING",
                75.0, VehicleEnergyTypeEnum.BATTERY_ELECTRIC, "D3");

        ArgumentCaptor<VehicleCurrentStatusEntity> saved = ArgumentCaptor.forClass(VehicleCurrentStatusEntity.class);
        verify(repository).save(saved.capture());
        assertEquals(1L, saved.getValue().getVehicleId());
        assertEquals(75.0, saved.getValue().getEnergyPercent());
        assertEquals("BATTERY_ELECTRIC", saved.getValue().getEnergyType());
        assertEquals("D3", saved.getValue().getGearPosition());
    }

    @Test
    void updateStatusPreservesOptionalFieldsWhenNull() {
        VehicleCurrentStatusEntity entity = new VehicleCurrentStatusEntity();
        entity.setVehicleId(1L);
        entity.setEnergyPercent(50.0);
        entity.setEnergyType("FUEL");
        entity.setGearPosition("P");
        when(repository.findById(1L)).thenReturn(Optional.of(entity));

        service.updateStatus(1L, 38.0, -0.9, 25, 50.0, "RUNNING");

        assertEquals(50.0, entity.getEnergyPercent());
        assertEquals("FUEL", entity.getEnergyType());
        assertEquals("P", entity.getGearPosition());
    }

    @Test
    void getStatusMapsStoredEntity() {
        VehicleCurrentStatusEntity entity = new VehicleCurrentStatusEntity();
        entity.setVehicleId(1L);
        entity.setLatitude(38.0);
        entity.setLongitude(-0.9);
        entity.setProgress(25);
        entity.setSpeedKmh(50.0);
        entity.setEnergyPercent(75.0);
        entity.setEnergyType("BATTERY_ELECTRIC");
        entity.setGearPosition("D3");
        entity.setStatus("RUNNING");
        when(repository.findById(1L)).thenReturn(Optional.of(entity));

        assertTrue(service.getStatus(1L).isPresent());
        VehicleStatusDto dto = service.getStatus(1L).orElseThrow();
        assertEquals(VehicleEnergyTypeEnum.BATTERY_ELECTRIC, dto.energyType());
        assertEquals("D3", dto.gearPosition());
    }

    @Test
    void getStatusAllowsMissingEnergyType() {
        VehicleCurrentStatusEntity entity = new VehicleCurrentStatusEntity();
        entity.setVehicleId(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));

        assertEquals(null, service.getStatus(1L).orElseThrow().energyType());
    }
}
