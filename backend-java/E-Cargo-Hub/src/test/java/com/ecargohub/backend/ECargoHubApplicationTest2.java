package com.ecargohub.backend;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ECargoHubApplicationTest2 {

    @Test
    void mainStartsSpringApplication() {
        String[] args = { "--spring.main.banner-mode=off" };
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        try (MockedStatic<SpringApplication> application = Mockito.mockStatic(SpringApplication.class)) {
            when(SpringApplication.run(ECargoHubApplication.class, args)).thenReturn(context);

            ECargoHubApplication.main(args);

            application.verify(() -> SpringApplication.run(ECargoHubApplication.class, args));
        }
    }
}
