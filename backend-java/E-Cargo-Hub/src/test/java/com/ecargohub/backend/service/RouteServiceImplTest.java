package com.ecargohub.backend.service;

import com.ecargohub.backend.client.GraphHopperClient;
import com.ecargohub.backend.domain.enums.RouteStatusEnum;
import com.ecargohub.backend.dto.geo.GeoLineStringDto;
import com.ecargohub.backend.dto.geo.GeoPointDto;
import com.ecargohub.backend.dto.route.CreateRouteRequest;
import com.ecargohub.backend.dto.route.RouteDto;
import com.ecargohub.backend.entity.RouteEntity;
import com.ecargohub.backend.exception.ExternalServiceUnavailableException;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.mapper.GeoMapper;
import com.ecargohub.backend.mapper.RouteMapper;
import com.ecargohub.backend.repository.RouteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RouteServiceImplTest {

    @Mock
    private RouteRepository repository;
    @Mock
    private RouteMapper routeMapper;
    @Mock
    private GraphHopperClient graphHopperClient;
    @Mock
    private GeoMapper geoMapper;

    private RouteServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RouteServiceImpl(repository, routeMapper, graphHopperClient, geoMapper);
    }

    @Test
    void createMapsAndSavesRoute() {
        CreateRouteRequest request = new CreateRouteRequest("Route", point(38.0, -0.9), point(38.2, -1.1));
        RouteEntity entity = new RouteEntity();
        RouteDto dto = routeDto(1L);
        when(routeMapper.toEntity(request)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(entity);
        when(routeMapper.toDto(entity)).thenReturn(dto);

        assertEquals(dto, service.create(request));
    }

    @Test
    void findAllAndFindByIdMapExistingRoutes() {
        RouteEntity entity = new RouteEntity();
        RouteDto dto = routeDto(1L);
        when(repository.findAll()).thenReturn(List.of(entity));
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(routeMapper.toDto(entity)).thenReturn(dto);

        assertEquals(List.of(dto), service.findAll());
        assertEquals(dto, service.findById(1L));
    }

    @Test
    void findByIdRejectsUnknownRoute() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(999L));
    }

    @Test
    void calculateRouteStoresGraphHopperResult() {
        RouteEntity entity = new RouteEntity();
        RouteDto dto = routeDto(1L);
        GeoLineStringDto geometry = new GeoLineStringDto("LineString", List.of(List.of(38.0, -0.9)));
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(routeMapper.toDto(entity)).thenReturn(dto);
        when(graphHopperClient.calculateRoute(dto.origin(), dto.destination()))
                .thenReturn(new GraphHopperClient.GraphHopperRouteResult(1500.0, 120L, geometry));
        when(geoMapper.toEntity(geometry)).thenReturn(new com.ecargohub.backend.entity.GeoLineStringEmbeddable());
        when(repository.save(entity)).thenReturn(entity);

        service.calculateRoute(1L);

        assertEquals(RouteStatusEnum.READY, entity.getStatus());
        assertEquals(1500.0, entity.getDistanceMeters());
        assertEquals(120L, entity.getDurationSeconds());
        verify(repository, org.mockito.Mockito.times(2)).save(entity);
    }

    @Test
    void calculateRouteRejectsUnknownRoute() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.calculateRoute(999L));
    }

    @Test
    void calculateRouteMarksErrorWhenGraphHopperIsUnavailable() {
        RouteEntity entity = new RouteEntity();
        RouteDto dto = routeDto(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(routeMapper.toDto(entity)).thenReturn(dto);
        when(graphHopperClient.calculateRoute(dto.origin(), dto.destination()))
                .thenThrow(new ExternalServiceUnavailableException("offline"));

        assertThrows(ExternalServiceUnavailableException.class, () -> service.calculateRoute(1L));
        assertEquals(RouteStatusEnum.ERROR, entity.getStatus());
    }

    @Test
    void calculateRouteWrapsUnexpectedFailures() {
        RouteEntity entity = new RouteEntity();
        RouteDto dto = routeDto(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(routeMapper.toDto(entity)).thenReturn(dto);
        when(graphHopperClient.calculateRoute(dto.origin(), dto.destination())).thenThrow(new RuntimeException("boom"));

        assertThrows(IllegalStateException.class, () -> service.calculateRoute(1L));
        assertEquals(RouteStatusEnum.ERROR, entity.getStatus());
    }

    @Test
    void deleteRejectsUnknownRoute() {
        when(repository.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.delete(999L));
        verify(repository, never()).deleteById(any());
    }

    @Test
    void deleteRemovesExistingRoute() {
        when(repository.existsById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    private GeoPointDto point(double latitude, double longitude) {
        return new GeoPointDto(latitude, longitude);
    }

    private RouteDto routeDto(Long id) {
        return new RouteDto(id, "Route", point(38.0, -0.9), point(38.2, -1.1),
                null, null, RouteStatusEnum.CREATED, null);
    }
}
