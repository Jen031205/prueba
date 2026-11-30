package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoToken;
import com.proyecto.servicios.mapper.GestoPagoTokenMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GestoPagoTokenServiceImplTest {

    @Mock
    private GestoPagoAuthClient gestoPagoAuthClient;

    @Mock
    private GestoPagoTokenRepository tokenRepository;

    @Mock
    private GestoPagoTokenMapper tokenMapper;

    @InjectMocks
    private GestoPagoTokenServiceImpl tokenService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(tokenService, "idDistribuidor", 83);
        ReflectionTestUtils.setField(tokenService, "codigoDispositivo", "DEV-01");
        ReflectionTestUtils.setField(tokenService, "password", "pass123");
    }

    @Test
    void testRenovarTokenNuevo() {
        GestoPagoAuthResponse response = new GestoPagoAuthResponse();
        response.setToken("nuevo-token-123");

        when(gestoPagoAuthClient.authenticate(83, "DEV-01", "pass123")).thenReturn(response);
        when(tokenRepository.findByIdDistribuidorAndCodigoDispositivo(83, "DEV-01")).thenReturn(Optional.empty());

        GestoPagoToken nuevoToken = new GestoPagoToken();
        when(tokenMapper.toEntity(response)).thenReturn(nuevoToken);

        tokenService.renovarToken();

        verify(tokenRepository, times(1)).save(nuevoToken);
        assertEquals(83, nuevoToken.getIdDistribuidor());
        assertEquals("DEV-01", nuevoToken.getCodigoDispositivo());
        assertTrue(nuevoToken.getActivo());
    }

    @Test
    void testRenovarTokenExistente() {
        GestoPagoAuthResponse response = new GestoPagoAuthResponse();
        response.setToken("token-actualizado");

        GestoPagoToken existing = new GestoPagoToken();
        existing.setId(1);

        when(gestoPagoAuthClient.authenticate(83, "DEV-01", "pass123")).thenReturn(response);
        when(tokenRepository.findByIdDistribuidorAndCodigoDispositivo(83, "DEV-01")).thenReturn(Optional.of(existing));

        tokenService.renovarToken();

        verify(tokenMapper, times(1)).updateEntity(response, existing);
        verify(tokenRepository, times(1)).save(existing);
    }

    @Test
    void testRenovarTokenConErrorORespuestaNula() {
        when(gestoPagoAuthClient.authenticate(anyInt(), anyString(), anyString())).thenReturn(null);
        assertDoesNotThrow(() -> tokenService.renovarToken());
        verify(tokenRepository, never()).save(any());

        when(gestoPagoAuthClient.authenticate(anyInt(), anyString(), anyString())).thenThrow(new RuntimeException("Error red"));
        assertDoesNotThrow(() -> tokenService.renovarToken());
    }

    @Test
    void testObtenerTokenActivo() {
        GestoPagoToken token = new GestoPagoToken();
        when(tokenRepository.findByIdDistribuidorAndCodigoDispositivo(83, "DEV-01")).thenReturn(Optional.of(token));

        Optional<GestoPagoToken> resultado = tokenService.obtenerTokenActivo(83, "DEV-01");
        assertTrue(resultado.isPresent());
        assertSame(token, resultado.get());
    }
}
