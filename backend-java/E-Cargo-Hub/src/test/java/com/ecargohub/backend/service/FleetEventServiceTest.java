package com.ecargohub.backend.service;

import com.ecargohub.backend.domain.enums.FleetEventTypeEnum;
import com.ecargohub.backend.dto.fleet.FleetEventDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FleetEventServiceTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private FleetEventService service;

    @BeforeEach
    void setUp() {
        service = new FleetEventService(messagingTemplate);
    }

    @Test
    void vehicleStartedPublishesStartedEvent() {
        service.vehicleStarted(1L);

        FleetEventDto event = captureEvent();
        assertEquals(FleetEventTypeEnum.VEHICLE_STARTED, event.eventType());
        assertEquals("EN_RUTA", event.status());
    }

    @Test
    void vehiclePausedPublishesPausedEvent() {
        service.vehiclePaused(1L);

        assertEquals(FleetEventTypeEnum.VEHICLE_PAUSED, captureEvent().eventType());
    }

    @Test
    void vehicleResumedPublishesResumedEvent() {
        service.vehicleResumed(1L);

        assertEquals(FleetEventTypeEnum.VEHICLE_RESUMED, captureEvent().eventType());
    }

    @Test
    void vehicleStoppedPublishesStoppedEvent() {
        service.vehicleStopped(1L);

        assertEquals(FleetEventTypeEnum.VEHICLE_STOPPED, captureEvent().eventType());
    }

    @Test
    void vehicleCompletedPublishesCompletedEvent() {
        service.vehicleCompleted(1L);

        assertEquals(FleetEventTypeEnum.VEHICLE_COMPLETED, captureEvent().eventType());
    }

    private FleetEventDto captureEvent() {
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/fleet-status"), payload.capture());
        return (FleetEventDto) payload.getValue();
    }
}
