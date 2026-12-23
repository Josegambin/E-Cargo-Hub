package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.enums.AlertSeverityEnum;
import com.ecargohub.backend.domain.enums.AlertTypeEnum;
import com.ecargohub.backend.dto.alert.VehicleAlertDto;
import com.ecargohub.backend.entity.SimulationEntity;
import com.ecargohub.backend.entity.VehicleAlertEntity;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.mapper.AlertMapper;
import com.ecargohub.backend.repository.SimulationRepository;
import com.ecargohub.backend.repository.VehicleAlertRepository;
import com.ecargohub.backend.repository.VehicleRepository;
import com.ecargohub.backend.websocket.SimulationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertServiceImplTest {

    @Mock
    private VehicleAlertRepository alertRepository;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private SimulationRepository simulationRepository;
    @Mock
    private AlertMapper mapper;
    @Mock
    private SimulationEventPublisher eventPublisher;

    private AlertServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AlertServiceImpl(alertRepository, vehicleRepository, simulationRepository, mapper,
                eventPublisher);
    }

    @Test
    void findAlertsUsesCombinedVehicleSimulationSeverityQuery() {
        VehicleAlertEntity entity = new VehicleAlertEntity();
        VehicleAlertDto dto = alertDto(1L, 2L);
        when(alertRepository.findByVehicleIdAndSimulationIdAndSeverity(1L, 2L, AlertSeverityEnum.CRITICAL))
                .thenReturn(List.of(entity));
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(List.of(dto),
                service.findAlerts(1L, 2L, AlertSeverityEnum.CRITICAL));
    }

    @Test
    void findAlertsUsesAllWhenNoFiltersAreProvided() {
        VehicleAlertEntity entity = new VehicleAlertEntity();
        when(alertRepository.findAll()).thenReturn(List.of(entity));
        when(mapper.toDto(entity)).thenReturn(alertDto(1L, null));

        assertEquals(1, service.findAlerts(null, null, null).size());
    }

    @Test
    void findAlertsUsesEverySupportedFilterCombination() {
        VehicleAlertEntity entity = new VehicleAlertEntity();
        VehicleAlertDto dto = alertDto(1L, null);
        when(alertRepository.findByVehicleIdAndSimulationId(1L, 2L)).thenReturn(List.of(entity));
        when(alertRepository.findByVehicleIdAndSeverity(1L, AlertSeverityEnum.CRITICAL))
                .thenReturn(List.of(entity));
        when(alertRepository.findBySimulationIdAndSeverity(2L, AlertSeverityEnum.CRITICAL))
                .thenReturn(List.of(entity));
        when(alertRepository.findByVehicleId(1L)).thenReturn(List.of(entity));
        when(alertRepository.findBySimulationId(2L)).thenReturn(List.of(entity));
        when(alertRepository.findBySeverity(AlertSeverityEnum.CRITICAL)).thenReturn(List.of(entity));
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(1, service.findAlerts(1L, 2L, null).size());
        assertEquals(1, service.findAlerts(1L, null, AlertSeverityEnum.CRITICAL).size());
        assertEquals(1, service.findAlerts(null, 2L, AlertSeverityEnum.CRITICAL).size());
        assertEquals(1, service.findAlerts(1L, null, null).size());
        assertEquals(1, service.findAlerts(null, 2L, null).size());
        assertEquals(1, service.findAlerts(null, null, AlertSeverityEnum.CRITICAL).size());
    }

    @Test
    void createSavesAlertAndPublishesIt() {
        VehicleEntity vehicle = new VehicleEntity();
        SimulationEntity simulation = new SimulationEntity();
        VehicleAlertDto dto = alertDto(1L, 2L);
        VehicleAlertDto saved = alertDto(1L, 2L);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(simulationRepository.findById(2L)).thenReturn(Optional.of(simulation));
        when(alertRepository.save(any(VehicleAlertEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toDto(any(VehicleAlertEntity.class))).thenReturn(saved);

        assertEquals(saved, service.create(dto));
        verify(eventPublisher).publishAlert(saved);
    }

    @Test
    void createWithoutSimulationSavesAndPublishesAlert() {
        VehicleEntity vehicle = new VehicleEntity();
        VehicleAlertDto dto = alertDto(1L, null);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(alertRepository.save(any(VehicleAlertEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toDto(any(VehicleAlertEntity.class))).thenReturn(dto);

        assertEquals(dto, service.create(dto));
        verify(eventPublisher).publishAlert(dto);
        verify(simulationRepository, never()).findById(any());
    }

    @Test
    void createRejectsUnknownVehicle() {
        when(vehicleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.create(alertDto(999L, null)));
        verify(alertRepository, never()).save(any());
    }

    @Test
    void createRejectsUnknownSimulation() {
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(new VehicleEntity()));
        when(simulationRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.create(alertDto(1L, 999L)));
        verify(alertRepository, never()).save(any());
    }

    private VehicleAlertDto alertDto(Long vehicleId, Long simulationId) {
        return new VehicleAlertDto(10L, vehicleId, simulationId, AlertTypeEnum.SPEED_LIMIT_EXCEEDED,
                AlertSeverityEnum.CRITICAL, "Speed exceeded", 80.0, 60.0, OffsetDateTime.now());
    }
}
