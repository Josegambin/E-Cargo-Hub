package com.ecargohub.backend.kafka;

import com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum;
import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import com.ecargohub.backend.dto.command.VehicleCommandDto;
import com.ecargohub.backend.dto.route.RouteResponseDto;
import com.ecargohub.backend.dto.vehicle.VehicleControlStateDto;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaConsumerTest {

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

    @BeforeEach
    void setUp() {
        consumer = new KafkaConsumerService(graphHopperService, messagingTemplate, idempotencyService,
                simulationRegistry, vehicleStatusService, vehicleTelemetryService, fleetEventService,
                vehicleRepository, vehicleEnergyService, alertService, vhalBridgeService);
    }

    @Test
    void handlerGuardsCoverMissingAndInvalidState() {
        invoke("handlePause", 7L);
        SimulationRegistry.SimulationHandle paused = handle();
        paused.pause();
        SimulationRegistry.SimulationHandle active = handle();
        SimulationRegistry.SimulationHandle valueNullHandle = handle();
        doReturn(null).doReturn(paused).doReturn(null).doReturn(active).doReturn(null).doReturn(null)
                .doReturn(valueNullHandle).doReturn(null).when(simulationRegistry).get(7L);

        invoke("handlePause", 7L);
        invoke("handlePause", 7L);
        invoke("handleResume", 7L);
        invoke("handleResume", 7L);
        invoke("handleStop", 7L);
        invoke("handleSetSpeed", command(VehicleCommandTypeEnum.SET_SPEED, 50.0));
        invoke("handleSetSpeed", command(VehicleCommandTypeEnum.SET_SPEED, null));
        invoke("handleEmergencyBrake", 7L);
        invoke("handleVehicleControl", command(VehicleCommandTypeEnum.SET_HEADLIGHTS, null));

        verify(fleetEventService, never()).vehiclePaused(anyLong());
        verify(fleetEventService, never()).vehicleResumed(7L);
        verify(fleetEventService, never()).vehicleStopped(anyLong());
    }

    @Test
    void activeHandlersPublishEventsAndUpdateState() {
        SimulationRegistry.SimulationHandle pauseHandle = handle();
        when(vehicleEnergyService.getEnergyPercent(7L)).thenReturn(75.0);
        when(vehicleRepository.findById(7L)).thenReturn(Optional.of(vehicle()));

        SimulationRegistry.SimulationHandle resumeHandle = handle();
        resumeHandle.pause();

        SimulationRegistry.SimulationHandle stopHandle = handle();

        SimulationRegistry.SimulationHandle speedHandle = handle();

        SimulationRegistry.SimulationHandle brakeHandle = handle();

        VehicleControlStateDto state = controls(false);
        when(simulationRegistry.updateControl(7L, VehicleCommandTypeEnum.SET_IGNITION, 0.0))
                .thenReturn(state);
        SimulationRegistry.SimulationHandle controlHandle = handle();
        when(simulationRegistry.get(7L)).thenReturn(pauseHandle, resumeHandle, stopHandle, speedHandle,
                brakeHandle, controlHandle);

        invoke("handlePause", 7L);
        invoke("handleResume", 7L);
        invoke("handleStop", 7L);
        invoke("handleSetSpeed", command(VehicleCommandTypeEnum.SET_SPEED, 50.0));
        invoke("handleEmergencyBrake", 7L);
        invoke("handleVehicleControl", command(VehicleCommandTypeEnum.SET_IGNITION, 0.0));

        assertTrue(stopHandle.isStopped());
        assertTrue(brakeHandle.isStopped());
        assertTrue(controlHandle.isStopped());
        assertEquals(50.0, speedHandle.getTargetSpeedKmh());
        verify(fleetEventService).vehiclePaused(7L);
        verify(fleetEventService).vehicleResumed(7L);
        verify(fleetEventService).vehicleStopped(7L);
    }

    @Test
    void startGuardsCoverAlreadyRunningAndMissingVehicle() {
        when(simulationRegistry.getControls(7L)).thenReturn(controls(true));
        when(simulationRegistry.isRunning(7L)).thenReturn(true);
        invoke("handleStart", startCommand());

        when(simulationRegistry.isRunning(7L)).thenReturn(false);
        when(vehicleRepository.findById(7L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> invoke("handleStart", startCommand()));

        verify(vehicleRepository, never()).findById(8L);
    }

    @Test
    void routeBuilderRejectsIncompleteAndInvalidRoutes() {
        VehicleCommandDto missing = command(VehicleCommandTypeEnum.START, null);
        assertThrows(IllegalArgumentException.class,
                () -> invoke("buildRoute", missing, 100.0));

        VehicleCommandDto valid = startCommand();
        when(graphHopperService.calculateRoute(38.0, -0.9, 38.2, -1.1, 100.0))
                .thenReturn(new RouteResponseDto(null, 100.0, 10.0, List.of(50.0)),
                        new RouteResponseDto(List.of(new double[] { 38.0, -0.9 }), 100.0, 10.0,
                                List.of(50.0)),
                        new RouteResponseDto(List.of(new double[] { 38.0, -0.9 },
                                new double[] { 38.2, -1.1 }), 100.0, 10.0, null),
                        new RouteResponseDto(List.of(new double[] { 38.0, -0.9 },
                                new double[] { 38.2, -1.1 }), 100.0, 10.0, List.of(50.0, 60.0)),
                        route());

        assertThrows(IllegalStateException.class,
                () -> invoke("buildRoute", valid, 100.0));
        assertThrows(IllegalStateException.class,
                () -> invoke("buildRoute", valid, 100.0));
        assertThrows(IllegalStateException.class,
                () -> invoke("buildRoute", valid, 100.0));
        assertThrows(IllegalStateException.class,
                () -> invoke("buildRoute", valid, 100.0));
        RouteResponseDto built = (RouteResponseDto) invoke("buildRoute", valid, 100.0);
        assertEquals(2, built.coordinates().size());
        assertEquals(List.of(50.0), built.speedLimitsKmh());
    }

    @Test
    void movementHandlesStoppedPausedAndZeroSpeed() throws Exception {
        when(vehicleRepository.findById(7L)).thenReturn(Optional.empty());
        when(vehicleEnergyService.getEnergyPercent(7L)).thenReturn(75.0);
        doThrow(new RuntimeException("status")).when(vehicleStatusService)
                .updateStatus(anyLong(), anyDouble(), anyDouble(), any(), anyDouble(), any(), anyDouble(),
                        any(), any());
        doThrow(new RuntimeException("telemetry")).when(vehicleTelemetryService)
                .savePoint(anyLong(), anyDouble(), anyDouble(), any(), anyDouble(), any());

        SimulationRegistry.SimulationHandle stopped = handle();
        stopped.requestStop();
        invoke("simulateVehicleMovement", 7L, route(), stopped, 100.0);

        SimulationRegistry.SimulationHandle paused = handle();
        paused.pause();
        Thread resume = new Thread(() -> {
            sleep(250);
            paused.resume();
            paused.requestStop();
        });
        resume.start();
        invoke("simulateVehicleMovement", 7L, route(), paused, 100.0);
        resume.join();

        SimulationRegistry.SimulationHandle zero = handle();
        zero.setTargetSpeedKmh(0.0);
        Thread stop = new Thread(() -> {
            sleep(250);
            zero.requestStop();
        });
        stop.start();
        invoke("simulateVehicleMovement", 7L, route(), zero, 100.0);
        stop.join();

        assertTrue(stopped.isStopped());
        assertTrue(paused.isStopped());
        assertTrue(zero.isStopped());
    }

    @Test
    void movementCompletesAndCatchesPersistenceAndAlertFailures() {
        when(vehicleRepository.findById(7L)).thenReturn(Optional.empty());
        when(vehicleEnergyService.getEnergyPercent(7L)).thenReturn(5.0);
        when(vehicleEnergyService.consumeDistance(eq(7L), anyDouble())).thenReturn(5.0);
        doThrow(new RuntimeException("status")).when(vehicleStatusService)
                .updateStatus(anyLong(), anyDouble(), anyDouble(), any(), anyDouble(), any(), anyDouble(),
                        any(), any());
        doThrow(new RuntimeException("telemetry")).when(vehicleTelemetryService)
                .savePoint(anyLong(), anyDouble(), anyDouble(), any(), anyDouble(), any());
        doThrow(new RuntimeException("alert")).when(alertService).create(any());

        SimulationRegistry.SimulationHandle handle = handle();
        handle.setTargetSpeedKmh(-1.0);
        invoke("simulateVehicleMovement", 7L, route(), handle, 100.0);

        assertEquals(com.ecargohub.backend.domain.enums.VehicleStatusEnum.COMPLETADO, handle.getState());
    }

    @Test
    void movementStopsAtZeroEnergyAndUsesSuccessfulAlertAndPersistence() {
        when(vehicleEnergyService.getEnergyPercent(7L)).thenReturn(0.0);

        SimulationRegistry.SimulationHandle handle = handle();
        handle.setTargetSpeedKmh(-1.0);
        invoke("simulateVehicleMovement", 7L, route(), handle, 100.0);

        assertTrue(handle.isStopped());
        verify(alertService).create(any());
    }

    @Test
    void movementDelayAndMathHelpersCoverRemainingBranches() throws Exception {
        when(vehicleEnergyService.getEnergyPercent(7L)).thenReturn(75.0);

        SimulationRegistry.SimulationHandle targetNull = handle();
        Thread stopNull = new Thread(() -> {
            sleep(100);
            targetNull.requestStop();
        });
        stopNull.start();
        invoke("simulateVehicleMovement", 7L, route(), targetNull, 100.0);
        stopNull.join();

        SimulationRegistry.SimulationHandle targetPositive = handle();
        targetPositive.setTargetSpeedKmh(50.0);
        Thread stopPositive = new Thread(() -> {
            sleep(100);
            targetPositive.requestStop();
        });
        stopPositive.start();
        invoke("simulateVehicleMovement", 7L, route(), targetPositive, 100.0);
        stopPositive.join();

        assertEquals(5.0, (Double) invoke("approach", 0.0, 10.0, 5.0));
        assertEquals(5.0, (Double) invoke("approach", 10.0, 0.0, 5.0));
        assertEquals("P", invoke("gearForSpeed", 0.0));
        assertEquals("D1", invoke("gearForSpeed", 10.0));
        assertEquals("D2", invoke("gearForSpeed", 20.0));
        assertEquals("D3", invoke("gearForSpeed", 40.0));
        assertEquals("D4", invoke("gearForSpeed", 60.0));
        assertEquals("D5", invoke("gearForSpeed", 80.0));
        assertEquals("D6", invoke("gearForSpeed", 100.0));
        assertTrue((Double) invoke("distanceMeters",
                new double[] { 38.0, -0.9 }, new double[] { 38.2, -1.1 }) > 0);
        invoke("emitStatus", 7L, "EN_RUTA");
    }

    private Object invoke(String method, Object... args) {
        return ReflectionTestUtils.invokeMethod(consumer, method, args);
    }

    private VehicleCommandDto command(VehicleCommandTypeEnum command, Double value) {
        return new VehicleCommandDto(1L, UUID.randomUUID(), 7L, command, value,
                null, null, null, null, null);
    }

    private VehicleCommandDto startCommand() {
        return new VehicleCommandDto(1L, UUID.randomUUID(), 7L, VehicleCommandTypeEnum.START, null,
                38.0, -0.9, 38.2, -1.1, null);
    }

    private VehicleControlStateDto controls(boolean ignition) {
        return new VehicleControlStateDto(7L, ignition, false, false, false, "OFF",
                false, false, 22.0, 0, "AUTO");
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

    private SimulationRegistry.SimulationHandle handle() {
        return new SimulationRegistry.SimulationHandle(7L, new FutureTask<>(() -> null));
    }

    private RouteResponseDto route() {
        return new RouteResponseDto(List.of(new double[] { 38.0, -0.9 },
                new double[] { 38.2, -1.1 }), 1000.0, 100.0, List.of(50.0));
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
