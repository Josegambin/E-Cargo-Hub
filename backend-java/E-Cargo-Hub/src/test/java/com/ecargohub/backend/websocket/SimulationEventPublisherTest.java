package com.ecargohub.backend.websocket;

import com.ecargohub.backend.dto.alert.VehicleAlertDto;
import com.ecargohub.backend.dto.position.VehiclePositionDto;
import com.ecargohub.backend.dto.simulation.SimulationDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SimulationEventPublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private SimulationEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new SimulationEventPublisher(messagingTemplate);
    }

    @Test
    void publishesPositionToVehicleTopic() {
        VehiclePositionDto position = new VehiclePositionDto(1L, 38.0, -0.9, 50.0, 60.0,
                0.5, 90.0, null);

        publisher.publishPosition(1L, position);

        verify(messagingTemplate).convertAndSend("/topic/vehicles/1/position", position);
    }

    @Test
    void publishesAlertToVehicleAndSimulationTopics() {
        VehicleAlertDto alert = new VehicleAlertDto(1L, 2L, 3L, null, null,
                "message", null, null, null);

        publisher.publishAlert(alert);

        verify(messagingTemplate).convertAndSend("/topic/vehicles/2/alerts", alert);
        verify(messagingTemplate).convertAndSend("/topic/simulations/3/alerts", alert);
    }

    @Test
    void publishesAlertOnlyToVehicleWhenSimulationIsMissing() {
        VehicleAlertDto alert = new VehicleAlertDto(1L, 2L, null, null, null,
                "message", null, null, null);

        publisher.publishAlert(alert);

        verify(messagingTemplate).convertAndSend("/topic/vehicles/2/alerts", alert);
    }

    @Test
    void publishesSimulationStatus() {
        SimulationDto simulation = new SimulationDto(1L, "Simulation", 2L, 3L,
                null, null, null, 1.0);

        publisher.publishSimulationStatus(1L, simulation);

        verify(messagingTemplate).convertAndSend("/topic/simulations/1/status", simulation);
    }
}
