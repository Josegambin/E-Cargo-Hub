package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import com.ecargohub.backend.dto.device.VehicleDeviceClaimRequest;
import com.ecargohub.backend.dto.status.VehicleStatusDto;
import com.ecargohub.backend.dto.vehicle.VehicleControlStateDto;
import com.ecargohub.backend.entity.VehicleDeviceEnrollmentEntity;
import com.ecargohub.backend.entity.VehicleDeviceEntity;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.repository.VehicleDeviceEnrollmentRepository;
import com.ecargohub.backend.repository.VehicleDeviceRepository;
import com.ecargohub.backend.repository.VehicleRepository;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleDeviceServiceTest {

        @Mock
        private VehicleDeviceEnrollmentRepository enrollmentRepository;
        @Mock
        private VehicleDeviceRepository deviceRepository;
        @Mock
        private VehicleRepository vehicleRepository;
        @Mock
        private VehicleStatusService statusService;
        @Mock
        private SimulationRegistry simulationRegistry;

        private VehicleDeviceService service;
        private VehicleEntity vehicle;

        @BeforeEach
        void setUp() {
                service = new VehicleDeviceService(
                                enrollmentRepository,
                                deviceRepository,
                                vehicleRepository,
                                statusService,
                                simulationRegistry,
                                "https://display.example/vehicle-display");

                vehicle = new VehicleEntity();
                vehicle.setId(4L);
                vehicle.setEnergyType(VehicleEnergyTypeEnum.BATTERY_ELECTRIC);
        }

        @Test
        void enrollmentReturnsAWorkingLocalQrAndStoresOnlyTheCodeHash() {
                when(vehicleRepository.findById(4L)).thenReturn(Optional.of(vehicle));

                var response = service.createEnrollment(4L);

                assertEquals(4L, response.vehicleId());
                assertTrue(response.pairingUrl().startsWith("https://display.example/vehicle-display?pairingCode="));
                assertTrue(response.qrSvg().startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\""));
                assertTrue(response.qrSvg().contains("<path d=\"M"));
                assertTrue(response.expiresAt().isAfter(OffsetDateTime.now()));

                ArgumentCaptor<VehicleDeviceEnrollmentEntity> enrollment = ArgumentCaptor
                                .forClass(VehicleDeviceEnrollmentEntity.class);
                verify(enrollmentRepository).save(enrollment.capture());

                assertFalse(enrollment.getValue().getCodeHash().contains(response.pairingCode()));
                long enrollmentLifetime = Duration
                                .between(enrollment.getValue().getCreatedAt(), enrollment.getValue().getExpiresAt())
                                .toSeconds();
                assertTrue(enrollmentLifetime >= 599 && enrollmentLifetime <= 600);
        }

        @Test
        void deviceStateIncludesRouteAndEstimatedDrivingMetrics() {
                vehicle.setEnergyCapacity(75.0);
                vehicle.setEnergyConsumptionPer100(18.0);

                VehicleDeviceEntity device = new VehicleDeviceEntity();
                device.setVehicle(vehicle);

                when(deviceRepository.findByCredentialHashAndEnabledTrue(anyString()))
                                .thenReturn(Optional.of(device));
                when(statusService.getStatus(4L))
                                .thenReturn(Optional.of(new VehicleStatusDto(
                                                4L, 38.1, -0.4, 25, 60.0, 50.0,
                                                VehicleEnergyTypeEnum.BATTERY_ELECTRIC,
                                                "D3", "EN_RUTA", OffsetDateTime.now())));
                when(simulationRegistry.getRouteCoordinates(4L))
                                .thenReturn(List.of(
                                                new double[] { 38.1, -0.4 },
                                                new double[] { 38.2, -0.5 }));

                var state = service.state("read-only-token");

                assertEquals(2, state.routeCoordinates().size());
                assertEquals(38.2, state.routeCoordinates().get(1)[0]);
                assertEquals(208.33, state.estimatedRangeKm(), 0.01);
                assertEquals(2625, state.estimatedRpm());
        }

        @Test
        void revokingDeviceDisablesItsCredential() {
                UUID deviceId = UUID.randomUUID();
                VehicleDeviceEntity device = new VehicleDeviceEntity();
                device.setId(deviceId);
                device.setEnabled(true);
                when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));

                service.revoke(deviceId);

                assertFalse(device.isEnabled());
                verify(deviceRepository).save(device);
        }

        @Test
        void enrollmentRejectsMissingVehicleAndSupportsQueryStringUrls() {
                when(vehicleRepository.findById(4L)).thenReturn(Optional.empty());
                assertThrows(ResourceNotFoundException.class, () -> service.createEnrollment(4L));

                service = new VehicleDeviceService(enrollmentRepository, deviceRepository, vehicleRepository,
                                statusService, simulationRegistry,
                                "https://display.example/vehicle-display?mode=test");
                when(vehicleRepository.findById(4L)).thenReturn(Optional.of(vehicle));

                var response = service.createEnrollment(4L);

                assertTrue(response.pairingUrl().contains("&pairingCode="));
        }

        @Test
        void claimRejectsMissingExpiredAndAlreadyClaimedCodes() {
                when(enrollmentRepository.lockByCodeHash(anyString())).thenReturn(Optional.empty());
                assertThrows(ResponseStatusException.class,
                                () -> service.claim(new VehicleDeviceClaimRequest("code", "device")));

                VehicleDeviceEnrollmentEntity claimed = enrollment();
                claimed.setClaimedAt(OffsetDateTime.now());
                when(enrollmentRepository.lockByCodeHash(anyString())).thenReturn(Optional.of(claimed));
                assertThrows(ResponseStatusException.class,
                                () -> service.claim(new VehicleDeviceClaimRequest("code", "device")));

                VehicleDeviceEnrollmentEntity expired = enrollment();
                expired.setExpiresAt(OffsetDateTime.now().minusMinutes(1));
                when(enrollmentRepository.lockByCodeHash(anyString())).thenReturn(Optional.of(expired));
                assertThrows(ResponseStatusException.class,
                                () -> service.claim(new VehicleDeviceClaimRequest("code", "device")));
        }

        @Test
        void claimCreatesDeviceAndMarksEnrollmentAsUsed() {
                VehicleDeviceEnrollmentEntity enrollment = enrollment();
                when(enrollmentRepository.lockByCodeHash(anyString())).thenReturn(Optional.of(enrollment));

                var result = service.claim(new VehicleDeviceClaimRequest("code", "  phone  "));

                assertEquals(4L, result.vehicleId());
                assertTrue(result.deviceToken().length() > 0);
                assertTrue(enrollment.getClaimedAt().isBefore(OffsetDateTime.now().plusSeconds(1)));
                verify(deviceRepository).save(any(VehicleDeviceEntity.class));
                verify(enrollmentRepository).save(enrollment);
        }

        @Test
        void listForVehicleRejectsUnknownVehicleAndMapsDevices() {
                when(vehicleRepository.existsById(4L)).thenReturn(false);
                assertThrows(ResourceNotFoundException.class, () -> service.listForVehicle(4L));

                VehicleDeviceEntity device = new VehicleDeviceEntity();
                device.setId(UUID.randomUUID());
                device.setName("phone");
                device.setEnabled(true);
                device.setCreatedAt(OffsetDateTime.now());
                when(vehicleRepository.existsById(4L)).thenReturn(true);
                when(deviceRepository.findByVehicleIdOrderByCreatedAtDesc(4L)).thenReturn(List.of(device));

                var response = service.listForVehicle(4L);

                assertEquals(1, response.size());
                assertEquals("phone", response.get(0).name());
        }

        @Test
        void revokeRejectsMissingDeviceAndKeepsDisabledDevicesUnchanged() {
                UUID missing = UUID.randomUUID();
                when(deviceRepository.findById(missing)).thenReturn(Optional.empty());
                assertThrows(ResourceNotFoundException.class, () -> service.revoke(missing));

                UUID disabled = UUID.randomUUID();
                VehicleDeviceEntity device = new VehicleDeviceEntity();
                device.setEnabled(false);
                when(deviceRepository.findById(disabled)).thenReturn(Optional.of(device));

                service.revoke(disabled);

                verify(deviceRepository, never()).save(device);
        }

        @Test
        void stateRejectsMissingOrInvalidTokens() {
                assertThrows(ResponseStatusException.class, () -> service.state(null));
                assertThrows(ResponseStatusException.class, () -> service.state(" "));
                when(deviceRepository.findByCredentialHashAndEnabledTrue(anyString()))
                                .thenReturn(Optional.empty());
                assertThrows(ResponseStatusException.class, () -> service.state("invalid"));
        }

        @Test
        void stateUsesEmptyStatusAndHandlesEveryRangeFallback() {
                VehicleDeviceEntity device = deviceFor(vehicle);
                when(deviceRepository.findByCredentialHashAndEnabledTrue(anyString()))
                                .thenReturn(Optional.of(device));
                when(statusService.getStatus(4L)).thenReturn(Optional.empty());
                when(simulationRegistry.getControls(4L))
                                .thenReturn(new VehicleControlStateDto(4L, true, false, false, false,
                                                "OFF", false, false, 22.0, 0, "AUTO"));
                when(simulationRegistry.getRouteCoordinates(4L)).thenReturn(List.of());

                var empty = service.state("token");
                assertEquals(0, empty.estimatedRpm());
                assertTrue(empty.parkingBrakeOn());
                assertEquals(null, empty.estimatedRangeKm());

                VehicleStatusDto status = status(50.0, "D3", 60.0);
                when(statusService.getStatus(4L)).thenReturn(Optional.of(status));
                vehicle.setEnergyCapacity(null);
                assertEquals(null, service.state("token").estimatedRangeKm());
                vehicle.setEnergyCapacity(0.0);
                assertEquals(null, service.state("token").estimatedRangeKm());
                vehicle.setEnergyCapacity(75.0);
                vehicle.setEnergyConsumptionPer100(null);
                assertEquals(null, service.state("token").estimatedRangeKm());
                vehicle.setEnergyConsumptionPer100(0.0);
                assertEquals(null, service.state("token").estimatedRangeKm());

                VehicleEntity mockVehicle = mock(VehicleEntity.class);
                when(mockVehicle.getId()).thenReturn(4L);
                when(mockVehicle.getEnergyType()).thenReturn(VehicleEnergyTypeEnum.BATTERY_ELECTRIC);
                when(mockVehicle.getEnergyCapacity()).thenReturn(75.0);
                when(mockVehicle.getEnergyConsumptionPer100()).thenReturn(18.0);
                when(mockVehicle.getEnergyPercent()).thenReturn(null);
                device.setVehicle(mockVehicle);
                when(statusService.getStatus(4L)).thenReturn(Optional.of(status(null, "D3", 60.0)));
                assertEquals(null, service.state("token").estimatedRangeKm());
        }

        @Test
        void stateCoversGearAndParkingBrakeBranches() {
                VehicleDeviceEntity device = deviceFor(vehicle);
                vehicle.setEnergyCapacity(75.0);
                vehicle.setEnergyConsumptionPer100(18.0);
                when(deviceRepository.findByCredentialHashAndEnabledTrue(anyString()))
                                .thenReturn(Optional.of(device));
                when(statusService.getStatus(4L)).thenReturn(
                                Optional.of(status(50.0, "D6", 60.0)),
                                Optional.of(status(50.0, "P", 60.0)),
                                Optional.of(status(50.0, "N", 60.0)),
                                Optional.of(status(50.0, "X", 60.0)),
                                Optional.of(status(50.0, null, null)));
                when(simulationRegistry.getControls(4L))
                                .thenReturn(new VehicleControlStateDto(4L, true, false, false, false,
                                                "OFF", false, false, 22.0, 0, "AUTO"));
                when(simulationRegistry.getRouteCoordinates(4L)).thenReturn(List.of());

                assertFalse(service.state("token").parkingBrakeOn());
                assertTrue(service.state("token").parkingBrakeOn());
                assertTrue(service.state("token").parkingBrakeOn());
                assertFalse(service.state("token").parkingBrakeOn());
                assertEquals(0, service.state("token").estimatedRpm());
        }

        @Test
        void hashAndQrFailuresAreWrapped() throws Exception {
                when(vehicleRepository.findById(4L)).thenReturn(Optional.of(vehicle));
                try (MockedStatic<MessageDigest> digest = Mockito.mockStatic(MessageDigest.class)) {
                        when(MessageDigest.getInstance("SHA-256")).thenThrow(new NoSuchAlgorithmException());
                        assertThrows(IllegalStateException.class, () -> service.createEnrollment(4L));
                }

                try (MockedConstruction<QRCodeWriter> qr = Mockito.mockConstruction(QRCodeWriter.class,
                                (mock, context) -> when(mock.encode(anyString(), any(BarcodeFormat.class),
                                                anyInt(), anyInt(), anyMap())).thenThrow(new WriterException("bad")))) {
                        assertThrows(ResponseStatusException.class, () -> service.createEnrollment(4L));
                }
        }

        private VehicleDeviceEnrollmentEntity enrollment() {
                VehicleDeviceEnrollmentEntity enrollment = new VehicleDeviceEnrollmentEntity();
                enrollment.setVehicle(vehicle);
                enrollment.setExpiresAt(OffsetDateTime.now().plusMinutes(10));
                return enrollment;
        }

        private VehicleDeviceEntity deviceFor(VehicleEntity vehicle) {
                VehicleDeviceEntity device = new VehicleDeviceEntity();
                device.setVehicle(vehicle);
                return device;
        }

        private VehicleStatusDto status(Double energyPercent, String gear, Double speed) {
                return new VehicleStatusDto(4L, 38.1, -0.4, 25, speed, energyPercent,
                                VehicleEnergyTypeEnum.BATTERY_ELECTRIC, gear, "EN_RUTA",
                                OffsetDateTime.now());
        }
}