package com.ecargohub.backend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "warehouses")
public class WarehouseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 250)
    private String address;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "latitude", column = @Column(name = "location_lat", nullable = false)),
            @AttributeOverride(name = "longitude", column = @Column(name = "location_lon", nullable = false)) })
    private GeoPointEmbeddable location;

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

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public GeoPointEmbeddable getLocation() {
        return location;
    }

    public void setLocation(GeoPointEmbeddable location) {
        this.location = location;
    }

}
