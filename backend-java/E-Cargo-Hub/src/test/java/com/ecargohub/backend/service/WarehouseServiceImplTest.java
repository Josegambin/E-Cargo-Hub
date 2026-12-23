package com.ecargohub.backend.service;

import com.ecargohub.backend.dto.geo.GeoPointDto;
import com.ecargohub.backend.dto.warehouse.CreateWarehouseRequest;
import com.ecargohub.backend.dto.warehouse.UpdateWarehouseRequest;
import com.ecargohub.backend.dto.warehouse.WarehouseDto;
import com.ecargohub.backend.entity.WarehouseEntity;
import com.ecargohub.backend.exception.ResourceNotFoundException;
import com.ecargohub.backend.mapper.WarehouseMapper;
import com.ecargohub.backend.repository.WarehouseRepository;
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
class WarehouseServiceImplTest {

    @Mock
    private WarehouseRepository repository;
    @Mock
    private WarehouseMapper mapper;

    private WarehouseServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new WarehouseServiceImpl(repository, mapper);
    }

    @Test
    void findAllMapsRepositories() {
        WarehouseEntity entity = new WarehouseEntity();
        WarehouseDto dto = warehouseDto(1L);
        when(repository.findAll()).thenReturn(List.of(entity));
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(List.of(dto), service.findAll());
    }

    @Test
    void findByIdRejectsUnknownWarehouse() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(999L));
    }

    @Test
    void findByIdMapsExistingWarehouse() {
        WarehouseEntity entity = new WarehouseEntity();
        WarehouseDto dto = warehouseDto(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(dto, service.findById(1L));
    }

    @Test
    void createMapsAndSavesWarehouse() {
        CreateWarehouseRequest request = new CreateWarehouseRequest("Central", "Street 1", point());
        WarehouseEntity entity = new WarehouseEntity();
        WarehouseDto dto = warehouseDto(1L);
        when(mapper.toEntity(request)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(dto, service.create(request));
        verify(repository).save(entity);
    }

    @Test
    void updateRejectsUnknownWarehouse() {
        UpdateWarehouseRequest request = new UpdateWarehouseRequest("Central", "Street 1", point());
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.update(999L, request));
        verify(repository, never()).save(any());
    }

    @Test
    void updateMapsAndSavesExistingWarehouse() {
        UpdateWarehouseRequest request = new UpdateWarehouseRequest("Central", "Street 1", point());
        WarehouseEntity entity = new WarehouseEntity();
        WarehouseDto dto = warehouseDto(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto);

        assertEquals(dto, service.update(1L, request));
        verify(mapper).updateEntity(entity, request);
        verify(repository).save(entity);
    }

    @Test
    void deleteRemovesExistingWarehouse() {
        when(repository.existsById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void deleteRejectsUnknownWarehouse() {
        when(repository.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.delete(999L));
        verify(repository, never()).deleteById(any());
    }

    private GeoPointDto point() {
        return new GeoPointDto(38.0, -0.9);
    }

    private WarehouseDto warehouseDto(Long id) {
        return new WarehouseDto(id, "Central", "Street 1", point());
    }
}
