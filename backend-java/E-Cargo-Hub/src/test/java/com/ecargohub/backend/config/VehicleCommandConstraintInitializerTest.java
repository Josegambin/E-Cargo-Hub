package com.ecargohub.backend.config;

import com.ecargohub.backend.domain.enums.VehicleCommandTypeEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;

import java.util.Arrays;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class VehicleCommandConstraintInitializerTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private ApplicationArguments applicationArguments;

    @Test
    void skipsConstraintRebuildWhenAllCommandsAreSupported() {
        String definition = Arrays.stream(VehicleCommandTypeEnum.values())
                .map(command -> "'" + command.name() + "'")
                .collect(Collectors.joining(", "));
        doReturn(definition).when(jdbcTemplate).query(anyString(), any(ResultSetExtractor.class),
                eq("vehicle_commands_command_check"));
        VehicleCommandConstraintInitializer initializer =
                new VehicleCommandConstraintInitializer(jdbcTemplate);

        initializer.run(applicationArguments);

        verify(jdbcTemplate, never()).execute(anyString());
    }

    @Test
    void rebuildsConstraintWhenDefinitionIsMissing() {
        doReturn(null).when(jdbcTemplate).query(anyString(), any(ResultSetExtractor.class),
                eq("vehicle_commands_command_check"));
        VehicleCommandConstraintInitializer initializer =
                new VehicleCommandConstraintInitializer(jdbcTemplate);

        initializer.run(applicationArguments);

        verify(jdbcTemplate, times(2)).execute(anyString());
    }

    @Test
    void rebuildsConstraintWhenDefinitionIsIncomplete() {
        doReturn("CHECK (command IN ('START', 'PAUSE'))").when(jdbcTemplate)
                .query(anyString(), any(ResultSetExtractor.class),
                        eq("vehicle_commands_command_check"));
        VehicleCommandConstraintInitializer initializer =
                new VehicleCommandConstraintInitializer(jdbcTemplate);

        initializer.run(applicationArguments);

        verify(jdbcTemplate, times(2)).execute(anyString());
    }
}
