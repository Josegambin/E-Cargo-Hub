package com.ecargohub.backend.entity;

import com.ecargohub.backend.domain.enums.RouteStatusEnum;
import jakarta.persistence.*;

@Entity
@Table(name = "routes")
public class RouteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "latitude", column = @Column(name = "origin_lat", nullable = false)),
            @AttributeOverride(name = "longitude", column = @Column(name = "origin_lon", nullable = false)) })
    private GeoPointEmbeddable origin;

    @Embedded
    @AttributeOverrides({ @AttributeOverride(name = "latitude", column = @Column(name = "dest_lat", nullable = false)),
            @AttributeOverride(name = "longitude", column = @Column(name = "dest_lon", nullable = false)) })
    private GeoPointEmbeddable destination;

    @Column(name = "distance_meters", nullable = false)
    private Double distanceMeters;

    @Column(name = "duration_seconds", nullable = false)
    private Long durationSeconds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RouteStatusEnum status;

    @Embedded
    private GeoLineStringEmbeddable geometry;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public GeoPointEmbeddable getOrigin() {
        return origin;
    }

    public void setOrigin(GeoPointEmbeddable origin) {
        this.origin = origin;
    }

    public GeoPointEmbeddable getDestination() {
        return destination;
    }

    public void setDestination(GeoPointEmbeddable destination) {
        this.destination = destination;
    }

    public Double getDistanceMeters() {
        return distanceMeters;
    }

    public void setDistanceMeters(Double distanceMeters) {
        this.distanceMeters = distanceMeters;
    }

    public Long getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Long durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public RouteStatusEnum getStatus() {
        return status;
    }

    public void setStatus(RouteStatusEnum status) {
        this.status = status;
    }

    public GeoLineStringEmbeddable getGeometry() {
        return geometry;
    }

    public void setGeometry(GeoLineStringEmbeddable geometry) {
        this.geometry = geometry;
    }

}
