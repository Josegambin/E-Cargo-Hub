package com.ecargohub.backend.domain;

import com.ecargohub.backend.domain.enums.AlertSeverityEnum;
import com.ecargohub.backend.domain.enums.AlertTypeEnum;
import com.ecargohub.backend.domain.enums.FleetEventTypeEnum;
import com.ecargohub.backend.domain.enums.RouteStatusEnum;
import com.ecargohub.backend.domain.enums.SimulationStatusEnum;
import com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum;
import com.ecargohub.backend.domain.enums.VehicleEnergyTypeEnum;
import com.ecargohub.backend.domain.enums.VehicleStatusEnum;
import com.ecargohub.backend.domain.enums.VehicleTypeEnum;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnumTest {

    @Test
    void everyEnumValueCanBeReadAndResolved() {
        assertEnumRoundTrip(AlertSeverityEnum.class);
        assertEnumRoundTrip(AlertTypeEnum.class);
        assertEnumRoundTrip(FleetEventTypeEnum.class);
        assertEnumRoundTrip(RouteStatusEnum.class);
        assertEnumRoundTrip(SimulationStatusEnum.class);
        assertEnumRoundTrip(VehicleCommandTypeEnum.class);
        assertEnumRoundTrip(VehicleEnergyTypeEnum.class);
        assertEnumRoundTrip(VehicleStatusEnum.class);
        assertEnumRoundTrip(VehicleTypeEnum.class);
    }

    private <E extends Enum<E>> void assertEnumRoundTrip(Class<E> type) {
        for (E value : type.getEnumConstants()) {
            assertEquals(value, Enum.valueOf(type, value.name()));
        }
    }
}
