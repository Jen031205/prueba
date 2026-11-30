package com.proyecto.servicios.controller;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class HomeControllerTest {

    @Test
    void testIndexRedirectsToSwagger() {
        HomeController controller = new HomeController();
        String viewName = controller.index();
        assertEquals("redirect:/swagger-ui/index.html", viewName);
    }
}

