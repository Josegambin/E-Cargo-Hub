package com.ecargohub.backend.service;

import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleEnergyServiceTest {

    @Mock
    private VehicleRepository repository;

    private VehicleEnergyService service;

    @BeforeEach
    void setUp() {
        service = new VehicleEnergyService(repository);
    }

    @Test
    void consumeDistanceSubtractsEnergyAndReturnsPercent() {
        VehicleEntity vehicle = vehicle(75.0, 18.0, 75.0);
        when(repository.findById(1L)).thenReturn(Optional.of(vehicle));

        assertEquals(99.76, service.consumeDistance(1L, 1000.0), 0.001);
        assertEquals(74.82, vehicle.getRemainingEnergy(), 0.001);
        verify(repository).save(vehicle);
    }

    @Test
    void consumeDistanceClampsAtZero() {
        VehicleEntity vehicle = vehicle(75.0, 18.0, 1.0);
        when(repository.findById(1L)).thenReturn(Optional.of(vehicle));

        assertEquals(0.0, service.consumeDistance(1L, 100_000.0), 0.001);
        assertEquals(0.0, vehicle.getRemainingEnergy(), 0.001);
    }

    @Test
    void getEnergyPercentClampsToOneHundred() {
        VehicleEntity vehicle = vehicle(75.0, 18.0, 90.0);
        when(repository.findById(1L)).thenReturn(Optional.of(vehicle));

        assertEquals(100.0, service.getEnergyPercent(1L), 0.001);
    }

    @Test
    void unknownVehicleIsRejected() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getEnergyPercent(999L));
    }

    @Test
    void consumeDistanceRejectsUnknownVehicle() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.consumeDistance(999L, 1000.0));
    }

    private VehicleEntity vehicle(double capacity, double consumption, double remaining) {
        VehicleEntity vehicle = new VehicleEntity();
        vehicle.setEnergyCapacity(capacity);
        vehicle.setEnergyConsumptionPer100(consumption);
        vehicle.setRemainingEnergy(remaining);
        return vehicle;
    }
}
