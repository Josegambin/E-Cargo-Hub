package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.VehicleStatus;
import com.ecargohub.backend.domain.VehicleType;
import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import com.ecargohub.backend.dto.vehicle.CreateVehicleRequest;
import com.ecargohub.backend.dto.vehicle.UpdateVehicleRequest;
import com.ecargohub.backend.dto.vehicle.VehicleDto;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.mapper.VehicleMapper;
import com.ecargohub.backend.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceImplTest {

    @Mock
    private VehicleRepository repository;
    @Mock
    private VehicleMapper mapper;

    private VehicleServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new VehicleServiceImpl(repository, mapper);
    }

    @Test
    void findAllMapsEveryVehicle() {
        VehicleEntity first = entity(1L);
        VehicleEntity second = entity(2L);
        when(repository.findAll()).thenReturn(List.of(first, second));
        when(mapper.toDto(first)).thenReturn(dto(1L));
        when(mapper.toDto(second)).thenReturn(dto(2L));

        assertEquals(List.of(dto(1L), dto(2L)), service.findAll());
    }

    @Test
    void findByIdRejectsUnknownVehicle() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(999L));
    }

    @Test
    void findByIdMapsExistingVehicle() {
        VehicleEntity entity = entity(1L);
        VehicleDto dto = dto(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(dto, service.findById(1L));
    }

    @Test
    void createSetsStatusAndDefaultEnergyValues() {
        VehicleEntity entity = new VehicleEntity();
        CreateVehicleRequest request = new CreateVehicleRequest("V1", VehicleType.CAR, 100.0,
                VehicleEnergyTypeEnum.BATTERY_ELECTRIC, null, null);
        when(mapper.toEntity(request)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto(1L));

        service.create(request);

        assertEquals(VehicleStatus.IDLE, entity.getStatus());
        assertEquals(VehicleEnergyTypeEnum.BATTERY_ELECTRIC, entity.getEnergyType());
        assertEquals(75.0, entity.getEnergyCapacity());
        assertEquals(18.0, entity.getEnergyConsumptionPer100());
        assertEquals(75.0, entity.getRemainingEnergy());
    }

    @Test
    void createPreservesExistingFuelConfigurationAndDefaults() {
        VehicleEntity fuel = new VehicleEntity();
        fuel.setEnergyType(VehicleEnergyTypeEnum.FUEL);
        fuel.setEnergyCapacity(80.0);
        fuel.setEnergyConsumptionPer100(10.0);
        CreateVehicleRequest preserve = new CreateVehicleRequest("V1", VehicleType.CAR, 100.0,
                null, null, null);
        when(mapper.toEntity(preserve)).thenReturn(fuel);
        when(repository.save(fuel)).thenReturn(fuel);
        when(mapper.toDto(fuel)).thenReturn(dto(1L));

        service.create(preserve);

        assertEquals(VehicleEnergyTypeEnum.FUEL, fuel.getEnergyType());
        assertEquals(80.0, fuel.getEnergyCapacity());
        assertEquals(10.0, fuel.getEnergyConsumptionPer100());
        assertEquals(80.0, fuel.getRemainingEnergy());

        VehicleEntity defaults = new VehicleEntity();
        CreateVehicleRequest explicit = new CreateVehicleRequest("V2", VehicleType.CAR, 100.0,
                VehicleEnergyTypeEnum.FUEL, 60.0, 8.0);
        when(mapper.toEntity(explicit)).thenReturn(defaults);
        when(repository.save(defaults)).thenReturn(defaults);
        when(mapper.toDto(defaults)).thenReturn(dto(2L));

        service.create(explicit);

        assertEquals(VehicleEnergyTypeEnum.FUEL, defaults.getEnergyType());
        assertEquals(60.0, defaults.getEnergyCapacity());
        assertEquals(8.0, defaults.getEnergyConsumptionPer100());
        assertEquals(60.0, defaults.getRemainingEnergy());
    }

    @Test
    void updateRejectsRemainingEnergyAboveCapacity() {
        VehicleEntity entity = entity(1L);
        entity.setEnergyCapacity(75.0);
        entity.setRemainingEnergy(50.0);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        UpdateVehicleRequest request = new UpdateVehicleRequest("V1", VehicleType.CAR, 100.0,
                null, null, null, 76.0);

        assertThrows(IllegalArgumentException.class, () -> service.update(1L, request));
        verify(repository, never()).save(any());
    }

    @Test
    void updateClampsRemainingEnergyWhenCapacityChanges() {
        VehicleEntity entity = entity(1L);
        entity.setEnergyCapacity(75.0);
        entity.setRemainingEnergy(70.0);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto(1L));
        UpdateVehicleRequest request = new UpdateVehicleRequest("V1", VehicleType.CAR, 100.0,
                null, 50.0, null, null);

        service.update(1L, request);

        assertEquals(50.0, entity.getRemainingEnergy());
        verify(repository).save(entity);
    }

    @Test
    void updateInitializesRemainingEnergyAndAcceptsValidRemainingEnergy() {
        VehicleEntity entity = entity(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto(1L));
        UpdateVehicleRequest request = new UpdateVehicleRequest("V1", VehicleType.CAR, 100.0,
                VehicleEnergyTypeEnum.FUEL, 60.0, 8.0, null);

        service.update(1L, request);

        assertEquals(60.0, entity.getRemainingEnergy());

        UpdateVehicleRequest remaining = new UpdateVehicleRequest("V1", VehicleType.CAR, 100.0,
                null, null, null, 30.0);
        service.update(1L, remaining);

        assertEquals(30.0, entity.getRemainingEnergy());
    }

    @Test
    void deleteRejectsUnknownVehicleBeforeDeleting() {
        when(repository.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.delete(999L));
        verify(repository, never()).deleteById(any());
    }

    @Test
    void deleteRemovesExistingVehicle() {
        when(repository.existsById(1L)).thenReturn(true);

        service.delete(1L);

        ArgumentCaptor<Long> id = ArgumentCaptor.forClass(Long.class);
        verify(repository).deleteById(id.capture());
        assertEquals(1L, id.getValue());
    }

    private VehicleEntity entity(Long id) {
        VehicleEntity entity = new VehicleEntity();
        entity.setId(id);
        return entity;
    }

    private VehicleDto dto(Long id) {
        return new VehicleDto(id, "V" + id, VehicleType.CAR, 100.0, VehicleStatus.IDLE,
                VehicleEnergyTypeEnum.BATTERY_ELECTRIC, 75.0, 18.0, 100.0, null);
    }
}
