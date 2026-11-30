package com.proyecto.servicios.service.pagos;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.model.pagos.DatosCompraDetalle;
import com.proyecto.servicios.service.pagos.Impl.CifradoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CifradoServiceImplTest {

    private CifradoServiceImpl cifradoService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        cifradoService = new CifradoServiceImpl(objectMapper, "ClaveTestSegura12345678901234567890!");
    }

    @Test
    void testCifradoExitosoYMetodosAuxiliares() {
        DatosCompraDetalle datos = DatosCompraDetalle.builder()
                .idProducto(385)
                .idCliente(10L)
                .telefono("5512345678")
                .referencia("REF-1234")
                .horaLocal("2026-11-06 18:00:00")
                .monto(new BigDecimal("250.00"))
                .upc("1234567890")
                .unidad("1")
                .build();

        String resultadoCifrado = cifradoService.cifrar(datos);
        assertNotNull(resultadoCifrado);
        assertFalse(resultadoCifrado.isBlank());

        String upc = cifradoService.generarUpc();
        assertNotNull(upc);
        assertEquals(10, upc.length());
        assertTrue(upc.matches("^\\d{10}$"));

        String hora = cifradoService.obtenerHoraLocal();
        assertNotNull(hora);
        assertFalse(hora.isBlank());
    }

    @Test
    void testCifradoLanzaExcepcionSiFallaObjectMapper() throws Exception {
        ObjectMapper mockMapper = mock(ObjectMapper.class);
        when(mockMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("Error simulado") {});

        CifradoServiceImpl serviceConError = new CifradoServiceImpl(mockMapper, "ClaveTest123!");
        DatosCompraDetalle datos = DatosCompraDetalle.builder().idProducto(1).build();

        assertThrows(RuntimeException.class, () -> serviceConError.cifrar(datos));
    }
}

