package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.enums.SimulationStatusEnum;
import com.ecargohub.backend.dto.simulation.CreateSimulationRequest;
import com.ecargohub.backend.dto.simulation.SimulationDto;
import com.ecargohub.backend.entity.RouteEntity;
import com.ecargohub.backend.entity.SimulationEntity;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.mapper.SimulationMapper;
import com.ecargohub.backend.repository.RouteRepository;
import com.ecargohub.backend.repository.SimulationRepository;
import com.ecargohub.backend.repository.VehicleRepository;
import com.ecargohub.backend.websocket.SimulationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SimulationServiceImplTest {

    @Mock
    private SimulationRepository simulationRepository;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private RouteRepository routeRepository;
    @Mock
    private SimulationMapper mapper;
    @Mock
    private SimulationEventPublisher eventPublisher;

    private SimulationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SimulationServiceImpl(simulationRepository, vehicleRepository, routeRepository, mapper,
                eventPublisher);
    }

    @Test
    void createRequiresVehicleAndRoute() {
        VehicleEntity vehicle = new VehicleEntity();
        RouteEntity route = new RouteEntity();
        SimulationEntity entity = new SimulationEntity();
        CreateSimulationRequest request = new CreateSimulationRequest("Simulation", 1L, 2L, 1.0);
        SimulationDto dto = simulationDto(1L);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(routeRepository.findById(2L)).thenReturn(Optional.of(route));
        when(mapper.toEntity(request, vehicle, route)).thenReturn(entity);
        when(simulationRepository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(dto, service.create(request));
    }

    @Test
    void findAllAndFindByIdMapExistingSimulations() {
        SimulationEntity entity = new SimulationEntity();
        SimulationDto dto = simulationDto(1L);
        when(simulationRepository.findAll()).thenReturn(List.of(entity));
        when(simulationRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(List.of(dto), service.findAll());
        assertEquals(dto, service.findById(1L));
    }

    @Test
    void createRejectsUnknownVehicleBeforeLookingUpRoute() {
        CreateSimulationRequest request = new CreateSimulationRequest("Simulation", 999L, 2L, 1.0);
        when(vehicleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.create(request));
        verify(routeRepository, never()).findById(any());
    }

    @Test
    void createRejectsUnknownRouteAfterFindingVehicle() {
        CreateSimulationRequest request = new CreateSimulationRequest("Simulation", 1L, 999L, 1.0);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(new VehicleEntity()));
        when(routeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.create(request));
        verify(simulationRepository, never()).save(any());
    }

    @Test
    void startSetsRunningTimestampAndPublishesStatus() {
        SimulationEntity entity = new SimulationEntity();
        SimulationDto dto = simulationDto(1L);
        when(simulationRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(simulationRepository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto);

        service.start(1L);

        assertEquals(SimulationStatusEnum.RUNNING, entity.getStatus());
        assertNotNull(entity.getStartedAt());
        verify(eventPublisher).publishSimulationStatus(1L, dto);
    }

    @Test
    void pauseResumeAndStopUpdateLifecycle() {
        SimulationEntity entity = new SimulationEntity();
        when(simulationRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(simulationRepository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(simulationDto(1L));

        service.pause(1L);
        assertEquals(SimulationStatusEnum.PAUSED, entity.getStatus());
        service.resume(1L);
        assertEquals(SimulationStatusEnum.RUNNING, entity.getStatus());
        service.stop(1L);
        assertEquals(SimulationStatusEnum.STOPPED, entity.getStatus());
        assertNotNull(entity.getFinishedAt());
    }

    @Test
    void findByIdRejectsUnknownSimulation() {
        when(simulationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(999L));
    }

    @Test
    void lifecycleRejectsUnknownSimulation() {
        when(simulationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.start(999L));
        assertThrows(ResourceNotFoundException.class, () -> service.pause(999L));
        assertThrows(ResourceNotFoundException.class, () -> service.resume(999L));
        assertThrows(ResourceNotFoundException.class, () -> service.stop(999L));
    }

    private SimulationDto simulationDto(Long id) {
        return new SimulationDto(id, "Simulation", null, null, SimulationStatusEnum.RUNNING,
                null, null, 1.0);
    }
}
