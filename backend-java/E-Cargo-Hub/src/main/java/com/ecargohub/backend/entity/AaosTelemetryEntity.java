package com.ecargohub.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "aaos_telemetry", indexes = @Index(name = "idx_aaos_telemetry_vehicle_time", columnList = "vehicle_id, received_at DESC"))
public class AaosTelemetryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    @Column(nullable = false, length = 100)
    private String source;

    @Column(name = "captured_at", nullable = false)
    private OffsetDateTime capturedAt;

    @Column(name = "received_at", nullable = false)
    private OffsetDateTime receivedAt;

    @Column(name = "sensor_values", nullable = false, columnDefinition = "text")
    private String valuesJson;

    @Column(name = "available_properties", nullable = false, columnDefinition = "text")
    private String availablePropertiesJson;

    @Column(name = "read_errors", nullable = false, columnDefinition = "text")
    private String readErrorsJson;

    @PrePersist
    void prePersist() {
        if (receivedAt == null) {
            receivedAt = OffsetDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId) {
        this.vehicleId = vehicleId;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public OffsetDateTime getCapturedAt() {
        return capturedAt;
    }

    public void setCapturedAt(OffsetDateTime capturedAt) {
        this.capturedAt = capturedAt;
    }

    public OffsetDateTime getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(OffsetDateTime receivedAt) {
        this.receivedAt = receivedAt;
    }

    public String getValuesJson() {
        return valuesJson;
    }

    public void setValuesJson(String valuesJson) {
        this.valuesJson = valuesJson;
    }

    public String getAvailablePropertiesJson() {
        return availablePropertiesJson;
    }

    public void setAvailablePropertiesJson(String availablePropertiesJson) {
        this.availablePropertiesJson = availablePropertiesJson;
    }

    public String getReadErrorsJson() {
        return readErrorsJson;
    }

    public void setReadErrorsJson(String readErrorsJson) {
        this.readErrorsJson = readErrorsJson;
    }

}
