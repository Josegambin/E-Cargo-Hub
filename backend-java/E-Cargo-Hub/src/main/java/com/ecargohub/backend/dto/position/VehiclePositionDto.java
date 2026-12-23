package com.ecargohub.backend.dto.position;

import java.time.OffsetDateTime;

public record VehiclePositionDto(Long vehicleId, Double latitude, Double longitude, Double speed, Double speedLimit,
        Double acceleration, Double heading, OffsetDateTime timestamp) {
}
