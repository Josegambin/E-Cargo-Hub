package com.ecargohub.backend.controller;

import com.ecargohub.backend.domain.VehicleStatus;
import com.ecargohub.backend.domain.VehicleType;
import com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum;
import com.ecargohub.backend.dto.command.FleetCommandRequest;
import com.ecargohub.backend.dto.command.VehicleCommandDto;
import com.ecargohub.backend.dto.command.VehicleCommandRequest;
import com.ecargohub.backend.dto.device.VehicleDeviceClaimRequest;
import com.ecargohub.backend.dto.status.VehicleStatusDto;
import com.ecargohub.backend.dto.telemetry.AaosTelemetryRequest;
import com.ecargohub.backend.dto.vehicle.AaosNotificationRequest;
import com.ecargohub.backend.dto.vehicle.VehicleDto;
import com.ecargohub.backend.dto.vhal.VhalWriteRequest;
import com.ecargohub.backend.entity.VehicleCommandEntity;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.exception.VehicleAlreadyRunningException;
import com.ecargohub.backend.interfaces.AlertService;
import com.ecargohub.backend.interfaces.RouteService;
import com.ecargohub.backend.interfaces.SimulationService;
import com.ecargohub.backend.interfaces.VehicleCommandService;
import com.ecargohub.backend.interfaces.VehiclePositionService;
import com.ecargohub.backend.interfaces.VehicleService;
import com.ecargohub.backend.interfaces.WarehouseService;
import com.ecargohub.backend.mapper.VehicleCommandMapper;
import com.ecargohub.backend.repository.VehicleCommandRepository;
import com.ecargohub.backend.repository.VehicleRepository;
import com.ecargohub.backend.service.AaosTelemetryService;
import com.ecargohub.backend.service.SimulationRegistry;
import com.ecargohub.backend.service.VehicleDeviceService;
import com.ecargohub.backend.service.VehicleStatusService;
import com.ecargohub.backend.service.VehicleTelemetryService;
import com.ecargohub.backend.service.VhalBridgeService;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ControllerTest {

        @Test
        void vehicleControllerCoversCrudStatusAndTelemetryBranches() {
                VehicleService vehicles = mock(VehicleService.class);
                VehicleStatusService status = mock(VehicleStatusService.class);
                VehicleTelemetryService telemetry = mock(VehicleTelemetryService.class);
                VehicleController controller = new VehicleController(vehicles, status, telemetry);

                when(vehicles.findAll()).thenReturn(List.of());
                controller.getAll();
                controller.getOne(1L);
                controller.create(null);
                controller.update(1L, null);
                controller.delete(1L);

                when(status.getStatus(1L)).thenReturn(Optional.of(VehicleStatusDto.empty(1L)));
                when(status.getStatus(2L)).thenReturn(Optional.empty());
                controller.getStatus(1L);
                controller.getStatus(2L);

                when(telemetry.getAll(1L)).thenReturn(List.of());
                controller.getTelemetry(1L, null, null);
                controller.getTelemetry(1L, "2026-01-01T00:00:00Z", null);
                controller.getTelemetry(1L, null, "2026-01-02T00:00:00Z");
                controller.getTelemetry(1L, "2026-01-01T00:00:00Z", "2026-01-02T00:00:00Z");
                assertThrows(IllegalArgumentException.class,
                                () -> controller.getTelemetry(1L, "bad", null));
                assertThrows(IllegalArgumentException.class,
                                () -> controller.getTelemetry(1L, "2026-01-02T00:00:00Z",
                                                "2026-01-01T00:00:00Z"));

                controller.getLatestTelemetry(1L, 50);
                assertThrows(IllegalArgumentException.class,
                                () -> controller.getLatestTelemetry(1L, 0));
                assertThrows(IllegalArgumentException.class,
                                () -> controller.getLatestTelemetry(1L, 501));
                controller.clearTelemetry(1L);

                verify(vehicles).findAll();
                verify(vehicles, times(2)).findById(1L);
                verify(vehicles).create(null);
                verify(vehicles).update(1L, null);
                verify(vehicles).delete(1L);
                verify(telemetry).getAll(1L);
                verify(telemetry).getRange(eq(1L), any(), eq(null));
                verify(telemetry).getRange(eq(1L), eq(null), any());
                verify(telemetry, times(3)).getRange(eq(1L), any(), any());
                verify(telemetry).getLatest(1L, 50);
                verify(telemetry).deleteAll(1L);
        }

        @Test
        void vehicleCommandControllerCoversHistoryAndVhalBranches() {
                VehicleCommandService commands = mock(VehicleCommandService.class);
                VehicleCommandRepository repository = mock(VehicleCommandRepository.class);
                VehicleCommandMapper mapper = mock(VehicleCommandMapper.class);
                VehicleRepository vehicles = mock(VehicleRepository.class);
                VhalBridgeService vhal = mock(VhalBridgeService.class);
                VehicleCommandController controller = new VehicleCommandController(commands, repository, mapper,
                                vehicles,
                                vhal);

                controller.dispatchCommand(1L, null);
                VehicleCommandEntity entity = new VehicleCommandEntity();
                when(repository.findByVehicleIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(entity));
                controller.getVehicleCommandHistory(1L);

                VehicleEntity vehicle = new VehicleEntity();
                when(vehicles.findById(1L)).thenReturn(Optional.of(vehicle));
                when(vehicles.findById(2L)).thenReturn(Optional.empty());
                when(vhal.isEnabled()).thenReturn(false, true, true, true);
                when(vhal.inject(eq("PERF_VEHICLE_SPEED"), eq(0), eq(12.5)))
                                .thenReturn(new VhalBridgeService.VhalResult(true, "ok"),
                                                new VhalBridgeService.VhalResult(false, null),
                                                new VhalBridgeService.VhalResult(false, "failed"));
                when(vhal.getAdbPath()).thenReturn("/adb");
                when(vhal.getSerial()).thenReturn("device");
                when(vhal.getLastError()).thenReturn("error");
                when(vhal.getLastOutput()).thenReturn("output");

                VhalWriteRequest request = new VhalWriteRequest("perf_vehicle_speed", 0, 12.5);
                controller.writeVhal(1L, request);
                controller.writeVhal(1L, request);
                controller.writeVhal(1L, request);
                controller.writeVhal(1L, request);
                assertThrows(ResourceNotFoundException.class, () -> controller.writeVhal(2L, request));

                controller.vhalStatus(1L);
                assertThrows(ResourceNotFoundException.class, () -> controller.vhalStatus(2L));

                verify(commands).sendCommand(1L, null);
                verify(mapper).toDto(entity);
                verify(vhal, times(3)).inject("PERF_VEHICLE_SPEED", 0, 12.5);
        }

        @Test
        void aaosControllerCoversAllEndpointsAndMissingVehicle() {
                AaosTelemetryService telemetry = mock(AaosTelemetryService.class);
                VehicleRepository vehicles = mock(VehicleRepository.class);
                VehicleCommandService commands = mock(VehicleCommandService.class);
                SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
                SimulationRegistry registry = mock(SimulationRegistry.class);
                AaosIntegrationController controller = new AaosIntegrationController(telemetry, vehicles, commands,
                                messaging, registry);

                when(vehicles.existsById(1L)).thenReturn(true);
                when(vehicles.existsById(2L)).thenReturn(false);
                when(telemetry.latest(1L, 3)).thenReturn(List.of());
                VehicleCommandDto command = new VehicleCommandDto(1L, UUID.randomUUID(), 1L,
                                VehicleCommandTypeEnum.START, 10.0, null, null, null, null, OffsetDateTime.now());
                when(commands.sendCommand(eq(1L), any())).thenReturn(command);

                controller.receiveTelemetry(1L, new AaosTelemetryRequest(null, null, null, null, null));
                controller.latestTelemetry(1L, 3);
                controller.controlState(1L);
                controller.sendNotification(1L,
                                new AaosNotificationRequest("title", "message", null));
                controller.sendSimulatedCommand(1L, null);

                assertThrows(ResourceNotFoundException.class,
                                () -> controller.controlState(2L));
                assertThrows(ResourceNotFoundException.class,
                                () -> controller.sendNotification(2L,
                                                new AaosNotificationRequest("title", "message", null)));
                assertThrows(ResourceNotFoundException.class,
                                () -> controller.sendSimulatedCommand(2L, null));

                verify(telemetry).save(eq(1L), any());
                verify(telemetry).latest(1L, 3);
                verify(registry).getControls(1L);
                verify(commands).sendCommand(eq(1L), any());
        }

        @Test
        void fleetControllerCoversAcceptedAndRejectedVehicles() {
                VehicleService vehicles = mock(VehicleService.class);
                VehicleCommandService commands = mock(VehicleCommandService.class);
                FleetCommandController controller = new FleetCommandController(vehicles, commands);
                FleetCommandRequest request = new FleetCommandRequest(VehicleCommandTypeEnum.START, 10.0, 3L);
                VehicleDto accepted = vehicleDto(1L);
                VehicleDto rejected = vehicleDto(2L);
                when(vehicles.findAll()).thenReturn(List.of(accepted, rejected));
                when(commands.sendCommand(eq(1L), any())).thenReturn(commandDto(1L));
                when(commands.sendCommand(eq(2L), any())).thenThrow(new VehicleAlreadyRunningException(2L));

                assertEquals(207, controller.commandAll(request).getStatusCode().value());

                when(vehicles.findAll()).thenReturn(List.of(accepted));
                when(commands.sendCommand(eq(1L), any())).thenReturn(commandDto(1L));
                assertEquals(202, controller.commandAll(request).getStatusCode().value());

                when(commands.sendCommand(eq(1L), any())).thenThrow(new IllegalArgumentException("bad"));
                assertEquals(207, controller.commandAll(request).getStatusCode().value());
        }

        @Test
        void simpleControllersDelegateToServices() {
                RouteService routes = mock(RouteService.class);
                RouteController routeController = new RouteController(routes);
                routeController.getAll();
                routeController.getOne(1L);
                routeController.create(null);
                routeController.delete(1L);

                SimulationService simulations = mock(SimulationService.class);
                SimulationController simulationController = new SimulationController(simulations);
                simulationController.getAll();
                simulationController.getOne(1L);
                simulationController.create(null);
                simulationController.start(1L);
                simulationController.pause(1L);
                simulationController.resume(1L);
                simulationController.stop(1L);

                WarehouseService warehouses = mock(WarehouseService.class);
                WarehouseController warehouseController = new WarehouseController(warehouses);
                warehouseController.getAll();
                warehouseController.getOne(1L);
                warehouseController.create(null);
                warehouseController.update(1L, null);
                warehouseController.delete(1L);

                VehicleDeviceService devices = mock(VehicleDeviceService.class);
                VehicleDeviceController deviceController = new VehicleDeviceController(devices);
                deviceController.createEnrollment(1L);
                deviceController.listDevices(1L);
                deviceController.revokeDevice(UUID.randomUUID());
                deviceController.claim(new VehicleDeviceClaimRequest("code", "device"));
                deviceController.getState("token");

                VehiclePositionService positions = mock(VehiclePositionService.class);
                VehiclePositionController positionController = new VehiclePositionController(positions);
                positionController.getCurrent(1L);

                AlertService alerts = mock(AlertService.class);
                AlertController alertController = new AlertController(alerts);
                alertController.getAlerts(1L, 2L, null);

                verify(routes).findAll();
                verify(routes).findById(1L);
                verify(routes).create(null);
                verify(routes).delete(1L);
                verify(simulations).findAll();
                verify(simulations).findById(1L);
                verify(simulations).create(null);
                verify(simulations).start(1L);
                verify(simulations).pause(1L);
                verify(simulations).resume(1L);
                verify(simulations).stop(1L);
                verify(warehouses).findAll();
                verify(warehouses).findById(1L);
                verify(warehouses).create(null);
                verify(warehouses).update(1L, null);
                verify(warehouses).delete(1L);
                verify(devices).createEnrollment(1L);
                verify(devices).listForVehicle(1L);
                verify(devices).revoke(any(UUID.class));
                verify(devices).claim(any(VehicleDeviceClaimRequest.class));
                verify(devices).state("token");
                verify(positions).findCurrentPosition(1L);
                verify(alerts).findAlerts(1L, 2L, null);
        }

        private VehicleDto vehicleDto(Long id) {
                return new VehicleDto(id, "Vehicle " + id, VehicleType.CAR, 120.0, VehicleStatus.IDLE,
                                null, null, null, null, null);
        }

        private VehicleCommandDto commandDto(Long vehicleId) {
                return new VehicleCommandDto(1L, UUID.randomUUID(), vehicleId, VehicleCommandTypeEnum.START,
                                null, null, null, null, null, OffsetDateTime.now());
        }
}
