package com.ecargohub.backend.service;

import com.ecargohub.backend.dto.telemetry.AaosTelemetryRequest;
import com.ecargohub.backend.entity.AaosTelemetryEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.repository.AaosTelemetryRepository;
import com.ecargohub.backend.repository.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AaosTelemetryServiceTest {

    @Mock
    private AaosTelemetryRepository telemetryRepository;
    @Mock
    private VehicleRepository vehicleRepository;

    @Test
    void savesAndRestoresFlexibleSensorValuesAndReadMetadata() {
        when(vehicleRepository.existsById(7L)).thenReturn(true);
        when(telemetryRepository.save(any(AaosTelemetryEntity.class))).thenAnswer(invocation -> {
            AaosTelemetryEntity entity = invocation.getArgument(0);
            entity.setId(12L);
            return entity;
        });

        AaosTelemetryService service = new AaosTelemetryService(
                telemetryRepository, vehicleRepository, JsonMapper.builder().build());
        AaosTelemetryRequest request = new AaosTelemetryRequest("aaos-emulator",
                OffsetDateTime.parse("2026-10-06T17:30:00Z"),
                Map.of("PERF_VEHICLE_SPEED", 12.5, "SEAT_BELT_BUCKLED@1", true),
                List.of("PERF_VEHICLE_SPEED", "SEAT_BELT_BUCKLED"), List.of());

        var saved = service.save(7L, request);

        assertEquals(12L, saved.id());
        assertEquals(12.5, saved.values().get("PERF_VEHICLE_SPEED"));
        assertEquals(true, saved.values().get("SEAT_BELT_BUCKLED@1"));
        assertEquals(List.of("PERF_VEHICLE_SPEED", "SEAT_BELT_BUCKLED"), saved.availableProperties());

        ArgumentCaptor<AaosTelemetryEntity> entity = ArgumentCaptor.forClass(AaosTelemetryEntity.class);
        verify(telemetryRepository).save(entity.capture());
        assertEquals("aaos-emulator", entity.getValue().getSource());
        verify(vehicleRepository).existsById(7L);
    }

    @Test
    void rejectsTelemetryForUnknownVehicle() {
        when(vehicleRepository.existsById(999L)).thenReturn(false);
        AaosTelemetryService service = new AaosTelemetryService(
                telemetryRepository, vehicleRepository, JsonMapper.builder().build());

        assertThrows(ResourceNotFoundException.class, () -> service.save(999L,
                new AaosTelemetryRequest("aaos-emulator", OffsetDateTime.now(),
                        Map.of("speed", 10), List.of(), List.of())));
        verify(telemetryRepository, never()).save(any());
    }

    @Test
    void latestRejectsUnknownVehicleAndInvalidLimits() {
        when(vehicleRepository.existsById(999L)).thenReturn(false);
        AaosTelemetryService service = new AaosTelemetryService(
                telemetryRepository, vehicleRepository, JsonMapper.builder().build());

        assertThrows(ResourceNotFoundException.class, () -> service.latest(999L, 10));
        when(vehicleRepository.existsById(7L)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.latest(7L, 0));
        assertThrows(IllegalArgumentException.class, () -> service.latest(7L, 501));
    }

    @Test
    void latestReadsStoredJsonAndWrapsInvalidMetadata() {
        when(vehicleRepository.existsById(7L)).thenReturn(true);
        AaosTelemetryEntity valid = telemetryEntity("{\"speed\":10}", "[\"speed\"]", "[\"warning\"]");
        AaosTelemetryEntity invalidMap = telemetryEntity("{bad", "[\"speed\"]", "[\"warning\"]");
        AaosTelemetryEntity invalidAvailable = telemetryEntity("{\"speed\":10}", "{bad", "[\"warning\"]");
        AaosTelemetryEntity invalidReadErrors = telemetryEntity("{\"speed\":10}", "[\"speed\"]", "{bad");
        when(telemetryRepository.findByVehicleIdOrderByReceivedAtDesc(eq(7L), any(PageRequest.class)))
                .thenReturn(List.of(valid), List.of(invalidMap), List.of(invalidAvailable),
                        List.of(invalidReadErrors));
        AaosTelemetryService service = new AaosTelemetryService(
                telemetryRepository, vehicleRepository, JsonMapper.builder().build());

        assertEquals(10, service.latest(7L, 10).get(0).values().get("speed"));
        assertThrows(IllegalStateException.class, () -> service.latest(7L, 10));
        assertThrows(IllegalStateException.class, () -> service.latest(7L, 10));
        assertThrows(IllegalStateException.class, () -> service.latest(7L, 10));
    }

    @Test
    void saveHandlesNullMetadataAndWrapsSerializationFailures() {
        when(vehicleRepository.existsById(7L)).thenReturn(true);
        when(telemetryRepository.save(any(AaosTelemetryEntity.class))).thenAnswer(invocation -> {
            AaosTelemetryEntity entity = invocation.getArgument(0);
            entity.setId(12L);
            return entity;
        });
        AaosTelemetryService service = new AaosTelemetryService(
                telemetryRepository, vehicleRepository, JsonMapper.builder().build());
        AaosTelemetryRequest request = new AaosTelemetryRequest("aaos-emulator",
                OffsetDateTime.now(), Map.of("speed", 10), null, null);

        assertEquals(List.of(), service.save(7L, request).availableProperties());

        JsonMapper failingMapper = mock(JsonMapper.class);
        when(failingMapper.writeValueAsString(any())).thenThrow(mock(JacksonException.class));
        AaosTelemetryService failingService = new AaosTelemetryService(
                telemetryRepository, vehicleRepository, failingMapper);
        assertThrows(IllegalArgumentException.class, () -> failingService.save(7L, request));
    }

    private AaosTelemetryEntity telemetryEntity(String values, String available, String readErrors) {
        AaosTelemetryEntity entity = new AaosTelemetryEntity();
        entity.setId(12L);
        entity.setVehicleId(7L);
        entity.setSource("aaos-emulator");
        entity.setCapturedAt(OffsetDateTime.now());
        entity.setReceivedAt(OffsetDateTime.now());
        entity.setValuesJson(values);
        entity.setAvailablePropertiesJson(available);
        entity.setReadErrorsJson(readErrors);
        return entity;
    }
}
