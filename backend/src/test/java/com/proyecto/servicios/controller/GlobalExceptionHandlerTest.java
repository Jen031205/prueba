package com.proyecto.servicios.controller;

import com.proyecto.servicios.service.PuntoRedIntegrationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    void testHandlePuntoRedIntegrationException() {
        ResponseEntity<Map<String, Object>> resp = handler.handlePuntoRedIntegrationException(
                new PuntoRedIntegrationException("Fallo conexion"));
        assertEquals(HttpStatus.BAD_GATEWAY, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("Fallo conexion", resp.getBody().get("message"));
    }

    @Test
    void testHandleNoResourceFound() {
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "/ruta/inexistente");
        ResponseEntity<Map<String, Object>> resp = handler.handleNoResourceFound(ex);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        assertNotNull(resp.getBody());
    }

    @Test
    void testHandleGenericException() {
        ResponseEntity<Map<String, Object>> resp = handler.handleGenericException(new RuntimeException("Crash"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resp.getStatusCode());
        assertNotNull(resp.getBody());
    }
}

