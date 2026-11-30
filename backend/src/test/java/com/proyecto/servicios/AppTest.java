package com.proyecto.servicios;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mockStatic;

class AppTest {

    @Test
    void testAppInstanciacionYMain() {
        App app = new App();
        assertNotNull(app);

        try (MockedStatic<SpringApplication> mockedSpringApplication = mockStatic(SpringApplication.class)) {
            mockedSpringApplication.when(() -> SpringApplication.run(App.class, new String[]{}))
                    .thenReturn(null);
            App.main(new String[]{});
            mockedSpringApplication.verify(() -> SpringApplication.run(App.class, new String[]{}));
        }
    }
}

