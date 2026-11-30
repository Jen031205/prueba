package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.client.PuntoRedAuthClient;
import com.proyecto.servicios.config.PuntoRedTokenProvider;
import com.proyecto.servicios.model.pagos.PuntoredAuthRequest;
import com.proyecto.servicios.model.pagos.PuntoredAuthResponse;
import com.proyecto.servicios.service.pagos.Impl.PuntoRedAuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PuntoRedAuthServiceImplTest {

    @Mock
    private PuntoRedAuthClient puntoRedAuthClient;

    @Mock
    private PuntoRedTokenProvider tokenProvider;

    private PuntoRedAuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new PuntoRedAuthServiceImpl(puntoRedAuthClient);
    }

    @Test
    void testObtenerTokenExitosoDesdePuntoRed() {
        PuntoredAuthResponse response = new PuntoredAuthResponse();
        PuntoredAuthResponse.DataToken data = new PuntoredAuthResponse.DataToken();
        data.setToken("token-puntored-test");
        response.setData(data);

        when(puntoRedAuthClient.authenticate(any(PuntoredAuthRequest.class))).thenReturn(response);

        String token = authService.obtenerToken();
        assertEquals("token-puntored-test", token);

        // Segunda llamada aprovecha cache
        String tokenCached = authService.obtenerToken();
        assertEquals("token-puntored-test", tokenCached);
    }

    @Test
    void testFallbackTokenProviderCuandoFallaCliente() {
        when(puntoRedAuthClient.authenticate(any(PuntoredAuthRequest.class)))
                .thenThrow(new RuntimeException("Error red"));

        ReflectionTestUtils.setField(authService, "tokenProvider", tokenProvider);
        when(tokenProvider.getBearerToken()).thenReturn("Bearer token-desde-provider");

        String token = authService.obtenerToken();
        assertEquals("token-desde-provider", token);
    }

    @Test
    void testFallbackDefaultOfflineCuandoTodoFalla() {
        when(puntoRedAuthClient.authenticate(any(PuntoredAuthRequest.class)))
                .thenThrow(new RuntimeException("Error red total"));

        String token = authService.obtenerToken();
        assertNotNull(token);
        assertEquals("eyJhbGciOiJIUzUxMiJ9.DEFAULT_OFFLINE_PUNTORED_TOKEN", token);
    }
}
