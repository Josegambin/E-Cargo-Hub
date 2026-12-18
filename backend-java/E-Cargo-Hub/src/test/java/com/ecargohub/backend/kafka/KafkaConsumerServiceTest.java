package com.ecargohub.backend.kafka;

import com.ecargohub.backend.dto.command.VehicleCommandDto;
import com.ecargohub.backend.dto.route.RouteResponseDto;
import com.ecargohub.backend.dto.vehicle.VehicleControlStateDto;
import com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum;
import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.interfaces.AlertService;
import com.ecargohub.backend.repository.VehicleRepository;
import com.ecargohub.backend.service.FleetEventService;
import com.ecargohub.backend.service.IdempotencyService;
import com.ecargohub.backend.service.SimulationRegistry;
import com.ecargohub.backend.service.VhalBridgeService;
import com.ecargohub.backend.service.VehicleEnergyService;
import com.ecargohub.backend.service.VehicleStatusService;
import com.ecargohub.backend.service.VehicleTelemetryService;
import com.ecargohub.backend.service.geo.GraphHopperService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.util.concurrent.FutureTask;

import static com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum.START;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaConsumerServiceTest {

    @Mock
    private GraphHopperService graphHopperService;
    @Mock
    private SimpMessagingTemplate messagingTemplate;
    @Mock
    private IdempotencyService idempotencyService;
    @Mock
    private SimulationRegistry simulationRegistry;
    @Mock
    private VehicleStatusService vehicleStatusService;
    @Mock
    private VehicleTelemetryService vehicleTelemetryService;
    @Mock
    private FleetEventService fleetEventService;
    @Mock
    private VehicleRepository vehicleRepository;
    @Mock
    private VehicleEnergyService vehicleEnergyService;
    @Mock
    private AlertService alertService;
    @Mock
    private VhalBridgeService vhalBridgeService;

    private KafkaConsumerService consumer;
    private JsonMapper jsonMapper;

    @BeforeEach
    void setUp() {
        consumer = new KafkaConsumerService(graphHopperService, messagingTemplate, idempotencyService,
                simulationRegistry, vehicleStatusService, vehicleTelemetryService, fleetEventService,
                vehicleRepository, vehicleEnergyService, alertService, vhalBridgeService);
        jsonMapper = JsonMapper.builder().build();
    }

    @AfterEach
    void tearDown() {
        consumer.shutdownSimulationExecutor();
    }

    @Test
    void duplicateCommandIsDiscarded() throws Exception {
        VehicleCommandDto command = command(START);
        when(idempotencyService.tryMarkAsProcessed(command.commandId())).thenReturn(false);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command));

        verify(simulationRegistry, never()).getControls(any());
    }

    @Test
    void nullCommandIsIgnoredAfterIdempotencyCheck() throws Exception {
        VehicleCommandDto command = command(null);
        when(idempotencyService.tryMarkAsProcessed(command.commandId())).thenReturn(true);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command));

        verify(simulationRegistry, never()).getControls(any());
    }

    @Test
    void malformedMessageIsWrappedAsProcessingError() {
        assertThrows(RuntimeException.class, () -> consumer.listenVehicleCommands("{not-json"));
    }

    @Test
    void startWithIgnitionOffIsIgnored() throws Exception {
        VehicleCommandDto command = command(START);
        when(idempotencyService.tryMarkAsProcessed(command.commandId())).thenReturn(true);
        when(simulationRegistry.getControls(7L)).thenReturn(
                new VehicleControlStateDto(7L, false, false, false, false, "OFF",
                        false, false, 22.0, 0, "AUTO"));

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command));

        verify(vehicleRepository, never()).findById(any());
        verify(fleetEventService, never()).vehicleStarted(any());
    }

    @Test
    void startWithMissingRouteIsRejected() throws Exception {
        VehicleCommandDto command = command(START);
        VehicleEntity vehicle = vehicle();
        when(idempotencyService.tryMarkAsProcessed(command.commandId())).thenReturn(true);
        when(simulationRegistry.getControls(7L)).thenReturn(enabledControls());
        when(simulationRegistry.isRunning(7L)).thenReturn(false);
        when(vehicleRepository.findById(7L)).thenReturn(Optional.of(vehicle));

        assertThrows(RuntimeException.class,
                () -> consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command)));
        verify(simulationRegistry, never()).register(any(), any());
    }

    @Test
    void validStartRegistersAndRunsStoppedSimulation() throws Exception {
        VehicleCommandDto command = startCommand();
        VehicleEntity vehicle = vehicle();
        SimulationRegistry.SimulationHandle handle = handle();
        handle.requestStop();
        when(idempotencyService.tryMarkAsProcessed(command.commandId())).thenReturn(true);
        when(simulationRegistry.getControls(7L)).thenReturn(enabledControls());
        when(simulationRegistry.isRunning(7L)).thenReturn(false);
        when(vehicleRepository.findById(7L)).thenReturn(Optional.of(vehicle));
        when(graphHopperService.calculateRoute(38.0, -0.9, 38.2, -1.1, 100.0))
                .thenReturn(new RouteResponseDto(List.of(new double[] { 38.0, -0.9 },
                        new double[] { 38.2, -1.1 }), 1000.0, 100.0, List.of(50.0)));
        when(simulationRegistry.register(eq(7L), any())).thenReturn(handle);
        when(vehicleEnergyService.getEnergyPercent(7L)).thenReturn(75.0);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command));

        verify(fleetEventService).vehicleStarted(7L);
        verify(vehicleStatusService, timeout(1000)).updateStatus(eq(7L), anyDouble(), anyDouble(), anyInt(),
                anyDouble(), eq("STOPPED"), anyDouble(), any(VehicleEnergyTypeEnum.class), eq("P"));
    }

    @Test
    void pauseUpdatesHandleAndPublishesPausedState() throws Exception {
        SimulationRegistry.SimulationHandle handle = handle();
        VehicleEntity vehicle = vehicle();
        when(idempotencyService.tryMarkAsProcessed(any())).thenReturn(true);
        when(simulationRegistry.get(7L)).thenReturn(handle);
        when(vehicleEnergyService.getEnergyPercent(7L)).thenReturn(75.0);
        when(vehicleRepository.findById(7L)).thenReturn(Optional.of(vehicle));

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command(
                VehicleCommandTypeEnum.PAUSE)));

        verify(fleetEventService).vehiclePaused(7L);
        verify(messagingTemplate).convertAndSend(eq("/topic/vehicle-status/7"), any(Object.class));
    }

    @Test
    void resumeUpdatesHandleAndPublishesResumedState() throws Exception {
        SimulationRegistry.SimulationHandle handle = handle();
        handle.pause();
        when(idempotencyService.tryMarkAsProcessed(any())).thenReturn(true);
        when(simulationRegistry.get(7L)).thenReturn(handle);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command(
                VehicleCommandTypeEnum.RESUME)));

        verify(fleetEventService).vehicleResumed(7L);
        verify(messagingTemplate).convertAndSend(eq("/topic/vehicle-status/7"), any(Object.class));
    }

    @Test
    void stopRequestsStopAndPublishesFleetEvent() throws Exception {
        SimulationRegistry.SimulationHandle handle = handle();
        when(idempotencyService.tryMarkAsProcessed(any())).thenReturn(true);
        when(simulationRegistry.get(7L)).thenReturn(handle);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command(
                VehicleCommandTypeEnum.STOP)));

        verify(fleetEventService).vehicleStopped(7L);
    }

    @Test
    void setSpeedUpdatesActiveHandleAndPublishesCommand() throws Exception {
        SimulationRegistry.SimulationHandle handle = handle();
        when(idempotencyService.tryMarkAsProcessed(any())).thenReturn(true);
        when(simulationRegistry.get(7L)).thenReturn(handle);
        VehicleCommandDto command = command(VehicleCommandTypeEnum.SET_SPEED, 50.0);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command));

        assert(handle.getTargetSpeedKmh() == 50.0);
        verify(messagingTemplate).convertAndSend(eq("/topic/vehicles/7/commands"), any(Object.class));
    }

    @Test
    void emergencyBrakeStopsActiveHandle() throws Exception {
        SimulationRegistry.SimulationHandle handle = handle();
        when(idempotencyService.tryMarkAsProcessed(any())).thenReturn(true);
        when(simulationRegistry.get(7L)).thenReturn(handle);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command(
                VehicleCommandTypeEnum.EMERGENCY_BRAKE)));

        assert(handle.isStopped());
        verify(messagingTemplate).convertAndSend(eq("/topic/vehicles/7/commands"), any(Object.class));
    }

    @Test
    void ignitionOffStopsActiveHandleAndPublishesControlState() throws Exception {
        SimulationRegistry.SimulationHandle handle = handle();
        VehicleControlStateDto state = new VehicleControlStateDto(7L, false, false, false, false,
                "OFF", false, false, 22.0, 0, "AUTO");
        when(idempotencyService.tryMarkAsProcessed(any())).thenReturn(true);
        when(simulationRegistry.updateControl(7L, VehicleCommandTypeEnum.SET_IGNITION, 0.0)).thenReturn(state);
        when(simulationRegistry.get(7L)).thenReturn(handle);
        VehicleCommandDto command = command(VehicleCommandTypeEnum.SET_IGNITION, 0.0);

        consumer.listenVehicleCommands(jsonMapper.writeValueAsString(command));

        assert(handle.isStopped());
        verify(messagingTemplate).convertAndSend(eq("/topic/vehicles/7/control-state"), eq(state));
        verify(messagingTemplate).convertAndSend(eq("/topic/vehicles/7/commands"), any(Object.class));
    }

    private VehicleCommandDto command(com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum command) {
        return command(command, null);
    }

    private VehicleCommandDto command(com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum command,
            Double value) {
        return new VehicleCommandDto(1L, UUID.randomUUID(), 7L, command, value,
                null, null, null, null, null);
    }

    private VehicleCommandDto startCommand() {
        return new VehicleCommandDto(1L, UUID.randomUUID(), 7L, START, null,
                38.0, -0.9, 38.2, -1.1, null);
    }

    private VehicleControlStateDto enabledControls() {
        return new VehicleControlStateDto(7L, true, false, false, false, "OFF",
                false, false, 22.0, 0, "AUTO");
    }

    private SimulationRegistry.SimulationHandle handle() {
        return new SimulationRegistry.SimulationHandle(7L,
                new FutureTask<>(() -> {
                }, null));
    }

    private VehicleEntity vehicle() {
        VehicleEntity vehicle = new VehicleEntity();
        vehicle.setId(7L);
        vehicle.setMaxSpeed(100.0);
        vehicle.setEnergyType(VehicleEnergyTypeEnum.BATTERY_ELECTRIC);
        vehicle.setEnergyCapacity(75.0);
        vehicle.setEnergyConsumptionPer100(18.0);
        return vehicle;
    }
}
