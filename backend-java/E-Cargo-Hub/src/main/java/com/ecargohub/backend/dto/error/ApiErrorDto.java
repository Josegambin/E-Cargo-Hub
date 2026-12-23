package com.ecargohub.backend.dto.error;

import java.time.OffsetDateTime;

public record ApiErrorDto(OffsetDateTime timestamp, Integer status, String error, String message, String path) {
}
