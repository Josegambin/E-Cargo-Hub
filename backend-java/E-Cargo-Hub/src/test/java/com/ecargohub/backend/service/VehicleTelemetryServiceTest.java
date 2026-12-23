package com.ecargohub.backend.service;

import com.ecargohub.backend.dto.telemetry.TelemetryPointDto;
import com.ecargohub.backend.entity.VehicleTelemetryEntity;
import com.ecargohub.backend.repository.VehicleTelemetryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleTelemetryServiceTest {

    @Mock
    private VehicleTelemetryRepository repository;

    private VehicleTelemetryService service;

    @BeforeEach
    void setUp() {
        service = new VehicleTelemetryService(repository);
    }

    @Test
    void savePointStoresVehicleAndTimestamp() {
        service.savePoint(1L, 38.0, -0.9, 25, 50.0, "RUNNING");

        ArgumentCaptor<VehicleTelemetryEntity> saved = ArgumentCaptor.forClass(VehicleTelemetryEntity.class);
        verify(repository).save(saved.capture());
        assertEquals(1L, saved.getValue().getVehicleId());
        assertEquals(38.0, saved.getValue().getLatitude());
        assertEquals(50.0, saved.getValue().getSpeedKmh());
        assertEquals("RUNNING", saved.getValue().getStatus());
    }

    @Test
    void getAllMapsStoredPoints() {
        VehicleTelemetryEntity entity = telemetry(1L, OffsetDateTime.now());
        when(repository.findByVehicleIdOrderByRecordedAtAsc(1L)).thenReturn(List.of(entity));

        List<TelemetryPointDto> result = service.getAll(1L);

        assertEquals(1, result.size());
        assertEquals(38.0, result.get(0).latitude());
    }

    @Test
    void getRangeUsesBothBoundariesWhenProvided() {
        OffsetDateTime from = OffsetDateTime.parse("2026-01-01T00:00:00Z");
        OffsetDateTime to = OffsetDateTime.parse("2026-01-02T00:00:00Z");
        when(repository.findByVehicleIdAndRecordedAtBetweenOrderByRecordedAtAsc(1L, from, to))
                .thenReturn(List.of(telemetry(1L, from)));

        assertEquals(1, service.getRange(1L, from, to).size());
    }

    @Test
    void getRangeUsesFromOrToOnlyWhenOneBoundaryIsMissing() {
        OffsetDateTime from = OffsetDateTime.parse("2026-01-01T00:00:00Z");
        OffsetDateTime to = OffsetDateTime.parse("2026-01-02T00:00:00Z");
        when(repository.findByVehicleIdAndRecordedAtGreaterThanEqualOrderByRecordedAtAsc(1L, from))
                .thenReturn(List.of(telemetry(1L, from)));
        when(repository.findByVehicleIdAndRecordedAtLessThanEqualOrderByRecordedAtAsc(1L, to))
                .thenReturn(List.of(telemetry(1L, to)));

        assertEquals(1, service.getRange(1L, from, null).size());
        assertEquals(1, service.getRange(1L, null, to).size());
    }

    @Test
    void getRangeRejectsMissingBoundaries() {
        assertThrows(IllegalArgumentException.class, () -> service.getRange(1L, null, null));
    }

    @Test
    void getLatestReturnsChronologicalOrder() {
        OffsetDateTime earlier = OffsetDateTime.parse("2026-01-01T00:00:00Z");
        OffsetDateTime later = earlier.plusHours(1);
        when(repository.findByVehicleIdOrderByRecordedAtDesc(eq(1L), any(Pageable.class)))
                .thenReturn(List.of(telemetry(1L, later), telemetry(1L, earlier)));

        List<TelemetryPointDto> result = service.getLatest(1L, 2);

        assertEquals(earlier, result.get(0).recordedAt());
        assertEquals(later, result.get(1).recordedAt());
    }

    @Test
    void deleteAllReturnsCountBeforeDeleting() {
        when(repository.findByVehicleIdOrderByRecordedAtAsc(1L))
                .thenReturn(List.of(telemetry(1L, OffsetDateTime.now()),
                        telemetry(1L, OffsetDateTime.now().plusSeconds(1))));

        assertEquals(2L, service.deleteAll(1L));
        verify(repository).deleteByVehicleId(1L);
    }

    private VehicleTelemetryEntity telemetry(Long vehicleId, OffsetDateTime timestamp) {
        VehicleTelemetryEntity entity = new VehicleTelemetryEntity();
        entity.setId(10L);
        entity.setVehicleId(vehicleId);
        entity.setLatitude(38.0);
        entity.setLongitude(-0.9);
        entity.setProgress(25);
        entity.setSpeedKmh(50.0);
        entity.setStatus("RUNNING");
        entity.setRecordedAt(timestamp);
        return entity;
    }
}
