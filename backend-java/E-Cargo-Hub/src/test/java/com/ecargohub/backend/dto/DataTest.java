package com.ecargohub.backend.dto;

import com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum;
import com.ecargohub.backend.dto.command.VehicleCommandRequest;
import com.ecargohub.backend.dto.route.RouteResponseDto;
import com.ecargohub.backend.dto.status.VehicleStatusDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.RegexPatternTypeFilter;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class DataTest {

    @Test
    void everyDtoRecordCanBeConstructedAndRead() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(".*")));
        Set<BeanDefinition> definitions = scanner.findCandidateComponents("com.ecargohub.backend.dto");

        assertNotNull(definitions);
        for (BeanDefinition definition : definitions) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            if (type.isRecord()) {
                instantiateAndRead(type);
            }
        }
    }

    @Test
    void overloadedAndFactoryConstructorsAreCovered() {
        assertNotNull(new RouteResponseDto(null, 10.0, 20.0));
        assertNotNull(new VehicleCommandRequest(VehicleCommandTypeEnum.START, 10.0,
                null, null, null, null));
        assertNotNull(VehicleStatusDto.empty(1L));
    }

    private void instantiateAndRead(Class<?> type) throws Exception {
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] parameterTypes = new Class<?>[components.length];
        Object[] values = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            parameterTypes[i] = components[i].getType();
            values[i] = defaultValue(components[i].getType());
        }

        Constructor<?> constructor = type.getDeclaredConstructor(parameterTypes);
        constructor.setAccessible(true);
        Object record = constructor.newInstance(values);
        for (RecordComponent component : components) {
            component.getAccessor().invoke(record);
        }
        record.toString();
        record.hashCode();
    }

    private Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == float.class) {
            return 0.0f;
        }
        if (type == double.class) {
            return 0.0d;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }
}
