package com.ecargohub.backend.mapper;

import com.ecargohub.backend.domain.VehicleStatus;
import com.ecargohub.backend.domain.VehicleType;
import com.ecargohub.backend.domain.enums.AlertSeverityEnum;
import com.ecargohub.backend.domain.enums.AlertTypeEnum;
import com.ecargohub.backend.domain.enums.RouteStatusEnum;
import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import com.ecargohub.backend.dto.geo.GeoLineStringDto;
import com.ecargohub.backend.dto.geo.GeoPointDto;
import com.ecargohub.backend.dto.route.CreateRouteRequest;
import com.ecargohub.backend.dto.simulation.CreateSimulationRequest;
import com.ecargohub.backend.dto.vehicle.CreateVehicleRequest;
import com.ecargohub.backend.dto.vehicle.UpdateVehicleRequest;
import com.ecargohub.backend.dto.warehouse.CreateWarehouseRequest;
import com.ecargohub.backend.dto.warehouse.UpdateWarehouseRequest;
import com.ecargohub.backend.entity.GeoLineStringEmbeddable;
import com.ecargohub.backend.entity.GeoPointEmbeddable;
import com.ecargohub.backend.entity.RouteEntity;
import com.ecargohub.backend.entity.SimulationEntity;
import com.ecargohub.backend.entity.VehicleAlertEntity;
import com.ecargohub.backend.entity.VehicleCommandEntity;
import com.ecargohub.backend.entity.VehicleEntity;
import com.ecargohub.backend.entity.VehiclePositionEntity;
import com.ecargohub.backend.entity.WarehouseEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.AbstractList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MapperTest {

    @Test
    void vehicleAndSimulationMappersCoverNullAndNonNullPaths() {
        VehicleMapper vehicleMapper = Mappers.getMapper(VehicleMapper.class);
        VehicleEntity vehicle = vehicle();
        assertNotNull(vehicleMapper.toDto(vehicle));
        assertNull(vehicleMapper.toDto(null));
        assertNotNull(vehicleMapper.toEntity(new CreateVehicleRequest("Vehicle", VehicleType.CAR, 120.0,
                VehicleEnergyTypeEnum.BATTERY_ELECTRIC, 75.0, 18.0)));
        assertNull(vehicleMapper.toEntity(null));

        VehicleEntity target = new VehicleEntity();
        vehicleMapper.updateEntity(target, null);
        vehicleMapper.updateEntity(target,
                new UpdateVehicleRequest(null, null, null, null, null, null, null));
        vehicleMapper.updateEntity(target,
                new UpdateVehicleRequest("Updated", VehicleType.TRUCK, 140.0,
                        VehicleEnergyTypeEnum.FUEL, 60.0, 8.0, 30.0));

        SimulationMapper simulationMapper = Mappers.getMapper(SimulationMapper.class);
        SimulationEntity simulation = new SimulationEntity();
        simulation.setVehicle(vehicle);
        simulation.setRoute(route());
        assertNotNull(simulationMapper.toDto(simulation));
        simulation.setVehicle(null);
        simulation.setRoute(null);
        assertNull(simulationMapper.toDto(new SimulationEntity()).vehicleId());
        assertNull(simulationMapper.toDto(null));

        CreateSimulationRequest request = new CreateSimulationRequest("Simulation", 1L, 2L, null);
        assertEquals(1.0, simulationMapper.toEntity(request, vehicle, route()).getSimulationSpeed());
        assertEquals(2.0,
                simulationMapper.toEntity(new CreateSimulationRequest("Simulation", 1L, 2L, 2.0),
                        vehicle, route()).getSimulationSpeed());
        assertNull(simulationMapper.toEntity(null, null, null));
        assertNull(simulationMapper.toEntity(null, vehicle, null).getName());
        assertNull(simulationMapper.toEntity(null, null, route()).getName());
    }

    @Test
    void commandAlertAndPositionMappersCoverNestedNullPaths() {
        VehicleCommandMapper vehicleCommandMapper = Mappers.getMapper(VehicleCommandMapper.class);
        CommandMapper commandMapper = Mappers.getMapper(CommandMapper.class);
        VehicleCommandEntity command = new VehicleCommandEntity();
        command.setVehicle(vehicle());
        assertNotNull(vehicleCommandMapper.toDto(command));
        assertNotNull(commandMapper.toDto(command));
        command.setVehicle(null);
        assertNull(vehicleCommandMapper.toDto(command).vehicleId());
        assertNull(commandMapper.toDto(command).vehicleId());
        assertNull(vehicleCommandMapper.toDto(null));
        assertNull(commandMapper.toDto(null));

        AlertMapper alertMapper = Mappers.getMapper(AlertMapper.class);
        VehicleAlertEntity alert = new VehicleAlertEntity();
        alert.setVehicle(vehicle());
        alert.setSimulation(new SimulationEntity());
        alert.getSimulation().setId(2L);
        alert.setType(AlertTypeEnum.SPEED_LIMIT_EXCEEDED);
        alert.setSeverity(AlertSeverityEnum.WARNING);
        assertNotNull(alertMapper.toDto(alert));
        alert.setVehicle(null);
        alert.setSimulation(null);
        assertNull(alertMapper.toDto(alert).vehicleId());
        assertNull(alertMapper.toDto(alert).simulationId());
        assertNull(alertMapper.toDto(null));

        PositionMapper positionMapper = Mappers.getMapper(PositionMapper.class);
        VehiclePositionEntity position = new VehiclePositionEntity();
        position.setVehicle(vehicle());
        assertNotNull(positionMapper.toDto(position));
        position.setVehicle(null);
        assertNull(positionMapper.toDto(position).vehicleId());
        assertNull(positionMapper.toDto(null));
    }

    @Test
    void geoMapperCoversNullAndCoordinatePaths() {
        GeoMapper mapper = Mappers.getMapper(GeoMapper.class);
        GeoPointDto point = new GeoPointDto(40.0, -3.0);
        assertNotNull(mapper.toDto(mapper.toEntity(point)));
        assertNull(mapper.toDto((GeoPointEmbeddable) null));
        assertNull(mapper.toEntity((GeoPointDto) null));

        GeoLineStringDto line = new GeoLineStringDto("LineString",
                List.of(List.of(40.0, -3.0), List.of(41.0, -4.0)));
        GeoLineStringEmbeddable entity = mapper.toEntity(line);
        assertEquals(2, mapper.toDto(entity).coordinates().size());
        assertNull(mapper.toDto((GeoLineStringEmbeddable) null));
        assertNull(mapper.toEntity((GeoLineStringDto) null));

        GeoLineStringEmbeddable empty = new GeoLineStringEmbeddable();
        assertNull(mapper.toDto(empty).coordinates());
        GeoLineStringDto emptyDto = new GeoLineStringDto("LineString", null);
        assertNull(mapper.toEntity(emptyDto).getCoordinates());
    }

    @Test
    void geoConverterCoversNullValidAndFailurePaths() {
        GeoLineStringEmbeddable.CoordinatesConverter converter = new GeoLineStringEmbeddable.CoordinatesConverter();
        assertNull(converter.convertToDatabaseColumn(null));
        assertNotNull(converter.convertToDatabaseColumn(List.of(List.of(40.0, -3.0))));
        assertNull(converter.convertToEntityAttribute(null));
        assertEquals(1, converter.convertToEntityAttribute("[[40.0,-3.0]]").size());
        assertThrows(IllegalStateException.class,
                () -> converter.convertToEntityAttribute("{bad"));

        List<List<Double>> broken = new AbstractList<>() {
            @Override
            public List<Double> get(int index) {
                throw new IllegalStateException("broken");
            }

            @Override
            public int size() {
                return 1;
            }
        };
        assertThrows(IllegalStateException.class,
                () -> converter.convertToDatabaseColumn(broken));
    }

    @Test
    void warehouseAndRouteMappersCoverNullAndMappingBranches() {
        GeoMapper geoMapper = Mappers.getMapper(GeoMapper.class);
        WarehouseMapper warehouseMapper = new WarehouseMapperImpl();
        ReflectionTestUtils.setField(warehouseMapper, "geoMapper", geoMapper);
        WarehouseEntity warehouse = new WarehouseEntity();
        warehouse.setLocation(point());
        assertNotNull(warehouseMapper.toDto(warehouse));
        warehouse.setLocation(null);
        assertNull(warehouseMapper.toDto(warehouse).location());
        assertNull(warehouseMapper.toDto(null));
        assertNotNull(warehouseMapper.toEntity(
                new CreateWarehouseRequest("Warehouse", "Address", new GeoPointDto(40.0, -3.0))));
        assertNull(warehouseMapper.toEntity(null));

        WarehouseEntity target = new WarehouseEntity();
        warehouseMapper.updateEntity(target, null);
        warehouseMapper.updateEntity(target,
                new UpdateWarehouseRequest(null, null, null));
        warehouseMapper.updateEntity(target,
                new UpdateWarehouseRequest("Updated", "Address", new GeoPointDto(41.0, -4.0)));

        RouteMapper routeMapper = new RouteMapperImpl();
        ReflectionTestUtils.setField(routeMapper, "geoMapper", geoMapper);
        RouteEntity route = route();
        assertNotNull(routeMapper.toDto(route));
        route.setOrigin(null);
        route.setDestination(null);
        route.setGeometry(null);
        assertNull(routeMapper.toDto(route).origin());
        assertNull(routeMapper.toDto(route).destination());
        assertNull(routeMapper.toDto(route).geometry());
        assertNull(routeMapper.toDto(null));
        assertNotNull(routeMapper.toEntity(
                new CreateRouteRequest("Route", new GeoPointDto(40.0, -3.0),
                        new GeoPointDto(41.0, -4.0))));
        assertNull(routeMapper.toEntity(null));

        assertNotNull(geoMapper.toEntity(new GeoPointDto(40.0, -3.0)));
    }

    private VehicleEntity vehicle() {
        VehicleEntity vehicle = new VehicleEntity();
        vehicle.setId(1L);
        vehicle.setName("Vehicle");
        vehicle.setType(VehicleType.CAR);
        vehicle.setMaxSpeed(120.0);
        vehicle.setEnergyType(VehicleEnergyTypeEnum.BATTERY_ELECTRIC);
        vehicle.setEnergyCapacity(75.0);
        vehicle.setEnergyConsumptionPer100(18.0);
        vehicle.setRemainingEnergy(50.0);
        vehicle.setStatus(VehicleStatus.RUNNING);
        return vehicle;
    }

    private RouteEntity route() {
        RouteEntity route = new RouteEntity();
        route.setId(2L);
        route.setName("Route");
        route.setOrigin(point());
        route.setDestination(point());
        route.setDistanceMeters(10.0);
        route.setDurationSeconds(20L);
        route.setStatus(RouteStatusEnum.CREATED);
        GeoLineStringEmbeddable geometry = new GeoLineStringEmbeddable();
        geometry.setType("LineString");
        geometry.setCoordinates(List.of(List.of(40.0, -3.0), List.of(41.0, -4.0)));
        route.setGeometry(geometry);
        return route;
    }

    private GeoPointEmbeddable point() {
        GeoPointEmbeddable point = new GeoPointEmbeddable();
        point.setLatitude(40.0);
        point.setLongitude(-3.0);
        return point;
    }
}
