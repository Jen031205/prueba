package com.proyecto.servicios.controller;

import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestoPagoControllerTest {

    @Mock
    private GestoPagoAuthClient gestoPagoAuthClient;

    @InjectMocks
    private GestoPagoController controller;

    @Test
    void testAutenticarYRenovarToken() {
        GestoPagoAuthRequest request = new GestoPagoAuthRequest();
        request.setIdDistribuidor(83);
        request.setCodigoDispositivo("GPS83-TPV-17");
        request.setPassword("12345678");

        GestoPagoAuthResponse response = new GestoPagoAuthResponse();
        response.setToken("token-jwt-gestopago");

        when(gestoPagoAuthClient.authenticate(83, "GPS83-TPV-17", "12345678")).thenReturn(response);

        ResponseEntity<GestoPagoAuthResponse> respAutenticar = controller.autenticar(request);
        assertNotNull(respAutenticar.getBody());
        assertEquals("token-jwt-gestopago", respAutenticar.getBody().getToken());

        ResponseEntity<GestoPagoAuthResponse> respRenovar = controller.renovarToken(request);
        assertNotNull(respRenovar.getBody());
        assertEquals("token-jwt-gestopago", respRenovar.getBody().getToken());

        ResponseEntity<Map<String, String>> echoResp = controller.echo();
        assertNotNull(echoResp.getBody());
        assertEquals("ok", echoResp.getBody().get("status"));
    }
}

