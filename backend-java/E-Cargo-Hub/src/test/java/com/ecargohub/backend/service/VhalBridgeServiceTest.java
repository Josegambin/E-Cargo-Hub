package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VhalBridgeServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void disabledBridgeDoesNotExecuteAdb() {
        VhalBridgeService service = new VhalBridgeService(false, "adb", "${configured}", 5);

        assertFalse(service.isEnabled());
        assertTrue(service.getSerial().equals("emulator-5554"));
        assertFalse(service.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        service.pushSimulationStep(50.0, 75.0, 75.0, 18.0,
                VehicleEnergyTypeEnum.BATTERY_ELECTRIC, "D3");
        service.pushStopped(75.0, 75.0, 18.0);
    }

    @Test
    void configuredAdbPathAndSerialArePreserved() {
        VhalBridgeService service = new VhalBridgeService(false, "/custom/adb", "device-7", 5);

        assertTrue(service.getAdbPath().equals("/custom/adb"));
        assertTrue(service.getSerial().equals("device-7"));
    }

    @Test
    void injectRejectsInvalidPropertyBeforeStartingAdb() throws Exception {
        Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        VhalBridgeService service = new VhalBridgeService(true, adb.toString(), "device-7", 5);

        VhalBridgeService.VhalResult result = service.inject("bad-property", 0, 10.0);

        assertFalse(result.ok());
        assertTrue(result.output().contains("Invalid property"));
        service.shutdown();
    }

    @Test
    void enabledBridgeInjectsTypedValueThroughFakeAdb() throws Exception {
        Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        VhalBridgeService service = new VhalBridgeService(true, adb.toString(), "device-7", 5);

        VhalBridgeService.VhalResult result = service.inject("PERF_VEHICLE_SPEED", 0, 12.5);

        assertTrue(result.ok());
        assertTrue(result.output().contains("12.500"));
        service.shutdown();
    }

    @Test
    void unsupportedBuildFallsBackAndDisablesFurtherAttempts() throws Exception {
        Path adb = createFakeAdb("printf '%s\\n' 'requires non-user build'\\nexit 1\\n");
        VhalBridgeService service = new VhalBridgeService(true, adb.toString(), "device-7", 5);

        assertFalse(service.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        assertFalse(service.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        assertTrue(service.getLastError().contains("requires non-user build"));
        service.shutdown();
    }

    @Test
    void simulationStepRunsWithFakeAdb() throws Exception {
        Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        VhalBridgeService service = new VhalBridgeService(true, adb.toString(), "device-7", 5);

        service.pushSimulationStep(50.0, 75.0, 75.0, 18.0,
                VehicleEnergyTypeEnum.BATTERY_ELECTRIC, "D3");
        waitForOutput(service, "50.000");
        service.pushStopped(75.0, 75.0, 18.0);
        waitForOutput(service, "RANGE_REMAINING");
        service.shutdown();
    }

    private Path createFakeAdb(String body) throws Exception {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        Path script = tempDir.resolve(windows ? "fake-adb.cmd" : "fake-adb.sh");
        String content = windows
                ? body.contains("exit 1")
                        ? "@echo off\r\n@echo requires non-user build\r\n@exit /b 1\r\n"
                        : "@echo off\r\n@echo %*\r\n@exit /b 0\r\n"
                : "#!/bin/sh\n" + body;
        Files.writeString(script, content, StandardCharsets.UTF_8);
        if (!windows) {
            Files.setPosixFilePermissions(script,
                    PosixFilePermissions.fromString("rwx------"));
        }
        return script;
    }

    private void waitForOutput(VhalBridgeService service, String expected) throws InterruptedException {
        for (int i = 0; i < 40; i++) {
            if (service.getLastOutput() != null && service.getLastOutput().contains(expected)) {
                return;
            }
            Thread.sleep(25);
        }
        throw new AssertionError("Fake adb did not produce output containing " + expected);
    }
}
