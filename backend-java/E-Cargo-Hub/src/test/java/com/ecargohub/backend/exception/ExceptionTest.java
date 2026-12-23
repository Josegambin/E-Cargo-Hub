package com.ecargohub.backend.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ExceptionTest {

        @Test
        void exceptionConstructorsPreserveMessagesAndCauses() {
                RuntimeException cause = new RuntimeException("cause");
                ExternalServiceUnavailableException withCause = new ExternalServiceUnavailableException("message",
                                cause);
                ExternalServiceUnavailableException withoutCause = new ExternalServiceUnavailableException("message");
                ResourceNotFoundException missing = new ResourceNotFoundException("missing");
                VehicleNotFoundException vehicle = new VehicleNotFoundException(7L);
                VehicleAlreadyRunningException running = new VehicleAlreadyRunningException(8L);

                assertEquals("message", withCause.getMessage());
                assertSame(cause, withCause.getCause());
                assertEquals("message", withoutCause.getMessage());
                assertEquals("missing", missing.getMessage());
                assertEquals("Vehicle not found: 7", vehicle.getMessage());
                assertEquals("Vehicle 8 is already running. Wait for it to finish or send STOP first.",
                                running.getMessage());
        }
}
