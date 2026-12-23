package com.ecargohub.backend.service;

import com.ecargohub.backend.dto.position.VehiclePositionDto;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.entity.VehiclePositionEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.mapper.PositionMapper;
import com.ecargohub.backend.repository.VehiclePositionRepository;
import com.ecargohub.backend.repository.VehicleRepository;
import com.ecargohub.backend.websocket.SimulationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehiclePositionServiceImplTest {

    @Mock
    private VehiclePositionRepository positionRepository;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private PositionMapper mapper;
    @Mock
    private SimulationEventPublisher eventPublisher;

    private VehiclePositionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new VehiclePositionServiceImpl(positionRepository, vehicleRepository, mapper, eventPublisher);
    }

    @Test
    void findCurrentPositionReturnsLatestMappedPosition() {
        VehiclePositionEntity entity = new VehiclePositionEntity();
        VehiclePositionDto dto = positionDto(1L, null);
        when(positionRepository.findTopByVehicleIdOrderByTimestampDesc(1L)).thenReturn(Optional.of(entity));
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(dto, service.findCurrentPosition(1L));
    }

    @Test
    void findCurrentPositionRejectsMissingPosition() {
        when(positionRepository.findTopByVehicleIdOrderByTimestampDesc(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findCurrentPosition(999L));
    }

    @Test
    void saveUsesCurrentTimestampAndPublishesPosition() {
        VehicleEntity vehicle = new VehicleEntity();
        vehicle.setId(1L);
        VehiclePositionDto dto = positionDto(1L, null);
        VehiclePositionDto savedDto = positionDto(1L, OffsetDateTime.now());
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(positionRepository.save(any(VehiclePositionEntity.class))).thenAnswer(invocation -> {
            VehiclePositionEntity entity = invocation.getArgument(0);
            assertEquals(vehicle, entity.getVehicle());
            assertNotNull(entity.getTimestamp());
            return entity;
        });
        when(mapper.toDto(any(VehiclePositionEntity.class))).thenReturn(savedDto);

        assertEquals(savedDto, service.save(1L, dto));

        ArgumentCaptor<VehiclePositionEntity> saved = ArgumentCaptor.forClass(VehiclePositionEntity.class);
        verify(positionRepository).save(saved.capture());
        assertEquals(38.0, saved.getValue().getLatitude());
        assertEquals(-0.9, saved.getValue().getLongitude());
        verify(eventPublisher).publishPosition(1L, savedDto);
    }

    @Test
    void savePreservesProvidedTimestamp() {
        VehicleEntity vehicle = new VehicleEntity();
        OffsetDateTime timestamp = OffsetDateTime.parse("2026-01-01T00:00:00Z");
        VehiclePositionDto dto = positionDto(1L, timestamp);
        VehiclePositionDto savedDto = positionDto(1L, timestamp);
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));
        when(positionRepository.save(any(VehiclePositionEntity.class))).thenAnswer(invocation -> {
            VehiclePositionEntity entity = invocation.getArgument(0);
            assertEquals(timestamp, entity.getTimestamp());
            return entity;
        });
        when(mapper.toDto(any(VehiclePositionEntity.class))).thenReturn(savedDto);

        assertEquals(savedDto, service.save(1L, dto));
    }

    @Test
    void saveRejectsUnknownVehicleWithoutPersisting() {
        when(vehicleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.save(999L, positionDto(999L, OffsetDateTime.now())));
        verify(positionRepository, never()).save(any());
        verify(eventPublisher, never()).publishPosition(any(), any());
    }

    private VehiclePositionDto positionDto(Long vehicleId, OffsetDateTime timestamp) {
        return new VehiclePositionDto(vehicleId, 38.0, -0.9, 50.0, 60.0, 0.5, 90.0, timestamp);
    }
}
