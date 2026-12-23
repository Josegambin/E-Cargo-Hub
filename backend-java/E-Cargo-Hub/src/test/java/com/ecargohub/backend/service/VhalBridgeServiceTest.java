package com.ecargohub.backend.service;

// import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
// import org.junit.jupiter.api.Test;
// import org.junit.jupiter.api.io.TempDir;
// import org.springframework.test.util.ReflectionTestUtils;

// import java.nio.charset.StandardCharsets;
// import java.nio.file.Files;
// import java.nio.file.Path;
// import java.nio.file.attribute.PosixFilePermissions;

// import static org.junit.jupiter.api.Assertions.assertEquals;
// import static org.junit.jupiter.api.Assertions.assertFalse;
// import static org.junit.jupiter.api.Assertions.assertNotNull;
// import static org.junit.jupiter.api.Assertions.assertTrue;

class VhalBridgeServiceTest {

        // @TempDir
        // Path tempDir;

        // @Test
        // void disabledBridgeDoesNotExecuteAdb() {
        // VhalBridgeService service = new VhalBridgeService(false, "adb",
        // "${configured}", 5);

        // assertFalse(service.isEnabled());
        // assertTrue(service.getSerial().equals("emulator-5554"));
        // assertFalse(service.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        // service.pushSimulationStep(50.0, 75.0, 75.0, 18.0,
        // VehicleEnergyTypeEnum.BATTERY_ELECTRIC, "D3");
        // service.pushStopped(75.0, 75.0, 18.0);
        // }

        // @Test
        // void configuredAdbPathAndSerialArePreserved() {
        // VhalBridgeService service = new VhalBridgeService(false, "/custom/adb",
        // "device-7", 5);

        // assertTrue(service.getAdbPath().equals("/custom/adb"));
        // assertTrue(service.getSerial().equals("device-7"));
        // }

        // @Test
        // void injectRejectsInvalidPropertyBeforeStartingAdb() throws Exception {
        // Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);

        // VhalBridgeService.VhalResult result = service.inject("bad-property", 0,
        // 10.0);

        // assertFalse(result.ok());
        // assertTrue(result.output().contains("Invalid property"));
        // service.shutdown();
        // }

        // @Test
        // void enabledBridgeInjectsTypedValueThroughFakeAdb() throws Exception {
        // Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);

        // VhalBridgeService.VhalResult result = service.inject("PERF_VEHICLE_SPEED", 0,
        // 12.5);

        // assertTrue(result.ok());
        // assertTrue(result.output().contains("12.500"));
        // service.shutdown();
        // }

        // @Test
        // void unsupportedBuildFallsBackAndDisablesFurtherAttempts() throws Exception {
        // Path adb = createFakeAdb("printf '%s\\n' 'requires non-user build'\\nexit
        // 1\\n");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);

        // assertFalse(service.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        // assertFalse(service.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        // assertTrue(service.getLastError().contains("requires non-user build"));
        // service.shutdown();
        // }

        // @Test
        // void simulationStepRunsWithFakeAdb() throws Exception {
        // Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        // Path log = tempDir.resolve("adb.log");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);

        // service.pushSimulationStep(50.0, 75.0, 75.0, 18.0,
        // VehicleEnergyTypeEnum.BATTERY_ELECTRIC, "D3");
        // waitForLogOutput(log, "PERF_VEHICLE_SPEED_DISPLAY 0 50.000", 1);
        // service.pushStopped(75.0, 75.0, 18.0);
        // waitForLogOutput(log, "RANGE_REMAINING 0 312500.000", 2);
        // service.shutdown();
        // }

        // @Test
        // void fuelAndParkingBranchesRunThroughFakeAdb() throws Exception {
        // Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        // Path log = tempDir.resolve("adb.log");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);

        // service.pushSimulationStep(50.0, 75.0, 75.0, 18.0,
        // VehicleEnergyTypeEnum.FUEL, "P");
        // waitForLogOutput(log, "FUEL_LEVEL 0 56250.000", 1);
        // waitForLogOutput(log, "PARKING_BRAKE 0 1.000", 1);
        // service.shutdown();
        // }

        // @Test
        // void zeroRangeAndTimeoutBranchesAreHandled() throws Exception {
        // Path adb = createFakeAdb("printf '%s\\n' \"$*\"\\n");
        // Path log = tempDir.resolve("adb.log");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);
        // service.pushSimulationStep(50.0, 75.0, 0.0, 0.0,
        // VehicleEnergyTypeEnum.BATTERY_ELECTRIC, "D3");
        // waitForLogOutput(log, "RANGE_REMAINING 0 0.000", 1);
        // service.shutdown();

        // Path slowAdb = createFakeAdb("sleep");
        // VhalBridgeService slow = new VhalBridgeService(true, slowAdb.toString(),
        // "device-7", 1);
        // assertFalse(slow.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        // assertTrue(slow.getLastError().contains("timeout"));
        // slow.shutdown();
        // }

        // @Test
        // void genericFailureAndExecutionExceptionAreReturned() throws Exception {
        // Path adb = createFakeAdb("generic");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);

        // VhalBridgeService.VhalResult failure = service.inject("PERF_VEHICLE_SPEED",
        // 0, 10.0);
        // assertFalse(failure.ok());
        // assertTrue(failure.output().contains("not available"));
        // assertTrue(service.getLastOutput().contains("not available"));
        // service.shutdown();

        // Path missing = tempDir.resolve("missing-adb");
        // VhalBridgeService missingService = new VhalBridgeService(true,
        // missing.toString(), "device-7", 5);
        // assertFalse(missingService.inject("PERF_VEHICLE_SPEED", 0, 10.0).ok());
        // assertTrue(missingService.getLastError().contains("Cannot run"));
        // missingService.shutdown();
        // }

        // @Test
        // void dumpsysFallbackSucceedsForUserBuild() throws Exception {
        // Path adb = createFakeAdb("dumpsys");
        // VhalBridgeService service = new VhalBridgeService(true, adb.toString(),
        // "device-7", 5);

        // VhalBridgeService.VhalResult result = service.inject("PERF_VEHICLE_SPEED", 0,
        // 10.0);

        // assertTrue(result.ok());
        // assertTrue(service.getLastOutput().contains("dumpsys"));
        // service.shutdown();
        // }

        // @Test
        // void privateHelpersCoverDefaultsAndAllGearPaths() {
        // assertEquals("emulator-5554",
        // ReflectionTestUtils.invokeMethod(VhalBridgeService.class, "sanitizeSerial",
        // (Object) null));
        // assertEquals("emulator-5554",
        // ReflectionTestUtils.invokeMethod(VhalBridgeService.class, "sanitizeSerial",
        // ""));
        // assertEquals("emulator-5554",
        // ReflectionTestUtils.invokeMethod(VhalBridgeService.class, "sanitizeSerial",
        // "${serial}"));
        // assertNotNull(ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "resolveAdbPath", (Object) null));
        // assertNotNull(ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "resolveAdbPath", ""));
        // assertEquals("/custom/adb",
        // ReflectionTestUtils.invokeMethod(VhalBridgeService.class, "resolveAdbPath",
        // "/custom/adb"));

        // assertEquals(0.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "estimatedRpm", 0.0, "D3"));
        // assertEquals(5541.666, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "estimatedRpm", 50.0, "P"), 0.01);
        // assertEquals(5541.666, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "estimatedRpm", 50.0, (Object) null), 0.01);
        // assertEquals(2.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "gearSelection", "R"));
        // assertEquals(1.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "gearSelection", "N"));
        // assertEquals(8.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "gearSelection", "D3"));
        // assertEquals(4.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "gearSelection", "P"));
        // assertEquals(4.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "gearSelection", (Object) null));
        // assertEquals(16.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "currentGear", "D1"));
        // assertEquals(512.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "currentGear", "D6"));
        // assertEquals(-1.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "currentGear", "R"));
        // assertEquals(0.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "currentGear", "P"));
        // assertEquals(0.0, (Double) ReflectionTestUtils.invokeMethod(
        // VhalBridgeService.class, "currentGear", (Object) null));
        // }

        // private Path createFakeAdb(String body) throws Exception {
        // boolean windows =
        // System.getProperty("os.name").toLowerCase().contains("win");
        // Path script = tempDir.resolve(windows ? "fake-adb.cmd" : "fake-adb.sh");
        // Path log = tempDir.resolve("adb.log");
        // String content = windows
        // ? body.contains("exit 1")
        // ? "@echo off\r\n@echo requires non-user build\r\n@exit /b 1\r\n"
        // : body.contains("dumpsys")
        // ? "@echo off\r\n@echo %*>> \"" + log + "\"\r\n"
        // + "@echo %* | findstr /i \"dumpsys\" >nul\r\n"
        // + "@if errorlevel 1 (@echo requires non-user build & @exit /b 1)\r\n"
        // + "@echo dumpsys success\r\n@exit /b 0\r\n"
        // : body.contains("sleep")
        // ? "@echo off\r\n@ping -n 6 127.0.0.1 >nul\r\n@exit /b 0\r\n"
        // : body.contains("generic")
        // ? "@echo off\r\n@echo not available\r\n@exit /b 1\r\n"
        // : "@echo off\r\n@echo %*>> \"" + log + "\"\r\n"
        // + "@echo %*\r\n@exit /b 0\r\n"
        // : body.contains("dumpsys")
        // ? "#!/bin/sh\ncase \"$*\" in *dumpsys*) printf 'dumpsys success\\n'; exit 0;;
        // "
        // + "*) printf 'requires non-user build\\n'; exit 1;; esac\n"
        // : body.contains("sleep")
        // ? "#!/bin/sh\nsleep 2\n"
        // : body.contains("generic")
        // ? "#!/bin/sh\nprintf 'not available\\n'; exit 1\n"
        // : "#!/bin/sh\nprintf '%s\\n' \"$*\" >> \"" + log + "\"\n" + body;
        // Files.writeString(script, content, StandardCharsets.UTF_8);
        // if (!windows) {
        // Files.setPosixFilePermissions(script,
        // PosixFilePermissions.fromString("rwx------"));
        // }
        // return script;
        // }

        // private void waitForLogOutput(Path log, String expected, int expectedCount)
        // throws Exception {
        // for (int i = 0; i < 200; i++) {
        // if (Files.exists(log)
        // && countOccurrences(Files.readString(log), expected) >= expectedCount) {
        // return;
        // }
        // Thread.sleep(25);
        // }
        // throw new AssertionError("Fake adb log did not contain " + expected);
        // }

        // private int countOccurrences(String text, String expected) {
        // int count = 0;
        // int index = 0;
        // while ((index = text.indexOf(expected, index)) >= 0) {
        // count++;
        // index += expected.length();
        // }
        // return count;
        // }
}
