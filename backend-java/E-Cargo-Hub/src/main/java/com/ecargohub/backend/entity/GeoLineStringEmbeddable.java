package com.ecargohub.backend.entity;

import jakarta.persistence.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Embeddable
public class GeoLineStringEmbeddable {

    @Column(name = "geometry_type")
    private String type; // "LineString"

    @Convert(converter = CoordinatesConverter.class)
    @Column(name = "coordinates", columnDefinition = "TEXT")
    private List<List<Double>> coordinates;

    @Converter
    public static class CoordinatesConverter implements AttributeConverter<List<List<Double>>, String> {

        private static final ObjectMapper MAPPER = new ObjectMapper();

        @Override
        public String convertToDatabaseColumn(List<List<Double>> attribute) {
            try {
                return attribute == null ? null : MAPPER.writeValueAsString(attribute);
            } catch (Exception e) {
                throw new IllegalStateException("Error serializando coordinates", e);
            }
        }

        @Override
        public List<List<Double>> convertToEntityAttribute(String dbData) {
            try {
                return dbData == null ? null : MAPPER.readValue(dbData, new TypeReference<>() {
                });
            } catch (Exception e) {
                throw new IllegalStateException("Error deserializando coordinates", e);
            }
        }
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public List<List<Double>> getCoordinates() {
        return coordinates;
    }

    public void setCoordinates(List<List<Double>> coordinates) {
        this.coordinates = coordinates;
    }

}
