package com.ecargohub.backend.dto.alert;

import com.ecargohub.backend.domain.enums.AlertSeverityEnum;
import com.ecargohub.backend.domain.enums.AlertTypeEnum;

import java.time.OffsetDateTime;

public record VehicleAlertDto(Long id, Long vehicleId, Long simulationId, AlertTypeEnum type,
        AlertSeverityEnum severity, String message, Double currentSpeed, Double speedLimit, OffsetDateTime timestamp) {
}
