package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum;
import com.ecargohub.backend.domain.enums.VehicleStatusEnum;
import com.ecargohub.backend.dto.vehicle.VehicleControlStateDto;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class SimulationRegistryTest {

    private final SimulationRegistry registry = new SimulationRegistry();

    @Test
    void controlsDefaultToIgnitionOnAndAccessoriesOff() {
        VehicleControlStateDto state = registry.getControls(7L);

        assertTrue(state.ignitionOn());
        assertFalse(state.headlightsOn());
        assertFalse(state.highBeamsOn());
        assertFalse(state.hazardLightsOn());
        assertEquals("OFF", state.turnSignal());
        assertFalse(state.wipersOn());
        assertFalse(state.climateOn());
        assertEquals(22.0, state.climateTemperatureC());
        assertEquals(0, state.climateFanSpeed());
        assertEquals("AUTO", state.climateMode());
    }

    @Test
    void controlUpdatesPreserveUnrelatedValues() {
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_HEADLIGHTS, 1.0);
        VehicleControlStateDto state = registry.updateControl(7L, VehicleCommandTypeEnum.SET_TURN_SIGNAL, 2.0);

        assertTrue(state.headlightsOn());
        assertEquals("RIGHT", state.turnSignal());
        assertTrue(state.ignitionOn());
        assertFalse(state.wipersOn());
    }

    @Test
    void climateControlUpdatesPreserveOtherControls() {
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_POWER, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_TEMPERATURE, 19.5);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_FAN_SPEED, 3.0);
        VehicleControlStateDto state = registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_MODE, 2.0);

        assertTrue(state.climateOn());
        assertEquals(19.5, state.climateTemperatureC());
        assertEquals(3, state.climateFanSpeed());
        assertEquals("HEAT", state.climateMode());
        assertTrue(state.ignitionOn());
    }

    @Test
    void routeCoordinatesAreCopiedWhenStoredAndReturned() {
        double[] coordinate = { 38.1, -0.4 };
        registry.setRouteCoordinates(7L, java.util.List.of(coordinate));
        coordinate[0] = 0.0;

        var firstRead = registry.getRouteCoordinates(7L);
        assertEquals(38.1, firstRead.get(0)[0]);
        assertNotSame(coordinate, firstRead.get(0));
        firstRead.get(0)[0] = 0.0;
        assertEquals(38.1, registry.getRouteCoordinates(7L).get(0)[0]);
    }

    @Test
    void everyControlCommandAndFallbackBranchIsCovered() {
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_IGNITION, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_IGNITION, 0.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_HEADLIGHTS, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_HEADLIGHTS, 0.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_HIGH_BEAMS, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_HIGH_BEAMS, 0.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_HAZARD_LIGHTS, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_HAZARD_LIGHTS, 0.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_TURN_SIGNAL, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_TURN_SIGNAL, 2.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_TURN_SIGNAL, 3.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_WIPERS, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_WIPERS, 0.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_POWER, 1.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_POWER, 0.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_TEMPERATURE, 19.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_FAN_SPEED, 2.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_MODE, 0.0);
        registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_MODE, 1.0);
        VehicleControlStateDto state =
                registry.updateControl(7L, VehicleCommandTypeEnum.SET_CLIMATE_MODE, 2.0);

        assertEquals("HEAT", state.climateMode());
        assertEquals("OFF", state.turnSignal());
        assertFalse(state.ignitionOn());
    }

    @Test
    void registryLifecycleAndHandleBranchesAreCovered() {
        assertFalse(registry.isRunning(7L));
        assertEquals(VehicleStatusEnum.IDLE, registry.getState(7L));
        registry.unregister(7L, null);
        registry.cancel(7L);

        FutureTask<Void> future = new FutureTask<>(() -> null);
        SimulationRegistry.SimulationHandle handle = registry.register(7L, future);
        assertTrue(registry.isRunning(7L));
        assertEquals(VehicleStatusEnum.EN_RUTA, registry.getState(7L));
        assertEquals(7L, handle.getVehicleId());
        assertEquals(future, handle.getFuture());
        assertFalse(handle.isPaused());
        assertFalse(handle.isStopped());
        assertFalse(handle.isFinished());

        handle.pause();
        assertTrue(handle.isPaused());
        assertEquals(VehicleStatusEnum.PAUSADO, handle.getState());
        handle.resume();
        assertFalse(handle.isPaused());
        handle.setState(VehicleStatusEnum.COMPLETADO);
        assertEquals(VehicleStatusEnum.COMPLETADO, handle.getState());
        handle.setTargetSpeedKmh(50.0);
        assertEquals(50.0, handle.getTargetSpeedKmh());
        handle.setCurrentSpeedKmh(25.0);
        assertEquals(25.0, handle.getCurrentSpeedKmh());
        handle.requestStop();
        assertTrue(handle.isStopped());

        registry.unregister(7L, handle);
        assertFalse(registry.isRunning(7L));
        registry.register(7L, future);
        registry.unregister(7L, new SimulationRegistry.SimulationHandle(7L, future));
        assertTrue(registry.isRunning(7L));
        registry.cancel(7L);
        assertFalse(registry.isRunning(7L));
        assertTrue(future.isCancelled());

        FutureTask<Void> completed = new FutureTask<>(() -> null);
        completed.run();
        registry.register(8L, completed);
        assertFalse(registry.isRunning(8L));
        assertTrue(registry.get(8L).isFinished());
        assertTrue(registry.getRouteCoordinates(8L).isEmpty());
    }

    @Test
    void invalidControlCommandThrows() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> registry.updateControl(7L, VehicleCommandTypeEnum.START, 1.0));
    }
}
