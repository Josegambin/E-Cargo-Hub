package com.ecargohub.backend.kafka;

import com.ecargohub.backend.dto.command.VehicleCommandDto;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.SendResult;
import org.springframework.messaging.Message;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaProducerServiceTest {

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Test
    void sendVehicleCommandPublishesCommandMessage() {
        when(kafkaTemplate.send(any(Message.class))).thenReturn(new CompletableFuture<>());
        KafkaProducerService service = new KafkaProducerService(kafkaTemplate);
        VehicleCommandDto command = new VehicleCommandDto(1L, UUID.randomUUID(), 7L, null,
                null, null, null, null, null, null);

        service.sendVehicleCommand(command);

        ArgumentCaptor<Message<?>> message = ArgumentCaptor.forClass(Message.class);
        verify(kafkaTemplate).send(message.capture());
        assertEquals(command, message.getValue().getPayload());
        assertEquals("vehicle-commands", message.getValue().getHeaders().get(KafkaHeaders.TOPIC));
        assertEquals("7", message.getValue().getHeaders().get(KafkaHeaders.KEY));
        assertEquals("VEHICLE_COMMAND", message.getValue().getHeaders().get("eventType"));
    }

    @Test
    void successfulAndFailedKafkaCallbacksAreHandled() {
        CompletableFuture<SendResult<String, Object>> success = new CompletableFuture<>();
        when(kafkaTemplate.send(any(Message.class))).thenReturn(success);
        KafkaProducerService service = new KafkaProducerService(kafkaTemplate);
        VehicleCommandDto command = command();

        service.sendVehicleCommand(command);
        SendResult<String, Object> sendResult = mock(SendResult.class);
        RecordMetadata metadata = mock(RecordMetadata.class);
        when(sendResult.getRecordMetadata()).thenReturn(metadata);
        when(metadata.offset()).thenReturn(42L);
        success.complete(sendResult);

        CompletableFuture<SendResult<String, Object>> failure = new CompletableFuture<>();
        failure.completeExceptionally(new RuntimeException("Kafka unavailable"));
        when(kafkaTemplate.send(any(Message.class))).thenReturn(failure);
        service.sendVehicleCommand(command);

        verify(kafkaTemplate, org.mockito.Mockito.times(2)).send(any(Message.class));
    }

    private VehicleCommandDto command() {
        return new VehicleCommandDto(1L, UUID.randomUUID(), 7L, null,
                null, null, null, null, null, null);
    }
}
