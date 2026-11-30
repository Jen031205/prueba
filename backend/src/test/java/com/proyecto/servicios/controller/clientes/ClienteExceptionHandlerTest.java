package com.proyecto.servicios.controller.clientes;

import com.proyecto.servicios.service.auth.CredencialesInvalidasException;
import com.proyecto.servicios.service.auth.SesionExpiradaException;
import com.proyecto.servicios.service.auth.SesionInvalidaException;
import com.proyecto.servicios.service.clientes.BiometriaNoEncontradaException;
import com.proyecto.servicios.service.clientes.ClienteNoEncontradoException;
import com.proyecto.servicios.service.clientes.ClienteYaRegistradoException;
import com.proyecto.servicios.service.clientes.CuentaNoEncontradaException;
import com.proyecto.servicios.service.clientes.ErrorValidacionException;
import com.proyecto.servicios.service.pagos.GestoPagoRechazoException;
import com.proyecto.servicios.service.pagos.OperacionDuplicadaException;
import com.proyecto.servicios.service.pagos.ProductoNoEncontradoException;
import com.proyecto.servicios.service.usuarios.UsuarioCorreoDuplicadoException;
import com.proyecto.servicios.service.usuarios.UsuarioInvalidoException;
import com.proyecto.servicios.service.usuarios.UsuarioNoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClienteExceptionHandlerTest {

    private ClienteExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ClienteExceptionHandler();
    }

    @Test
    void testAuthExceptions() {
        ResponseEntity<Map<String, Object>> respCred = handler.credencialesInvalidas(new CredencialesInvalidasException("cred invalidas"));
        assertEquals(HttpStatus.UNAUTHORIZED, respCred.getStatusCode());

        ResponseEntity<Map<String, Object>> respExp = handler.sesionExpirada(new SesionExpiradaException("expirada"));
        assertEquals(HttpStatus.UNAUTHORIZED, respExp.getStatusCode());

        ResponseEntity<Map<String, Object>> respInv = handler.sesionInvalida(new SesionInvalidaException("invalida"));
        assertEquals(HttpStatus.UNAUTHORIZED, respInv.getStatusCode());
    }

    @Test
    void testConflictExceptions() {
        ResponseEntity<Map<String, Object>> r1 = handler.clienteYaRegistrado(new ClienteYaRegistradoException("ya existe"));
        assertEquals(HttpStatus.CONFLICT, r1.getStatusCode());

        ResponseEntity<Map<String, Object>> r2 = handler.usuarioCorreoDuplicado(new UsuarioCorreoDuplicadoException("correo dup"));
        assertEquals(HttpStatus.CONFLICT, r2.getStatusCode());

        ResponseEntity<Map<String, Object>> r3 = handler.operacionDuplicada(new OperacionDuplicadaException("dup"));
        assertEquals(HttpStatus.CONFLICT, r3.getStatusCode());

        ResponseEntity<Map<String, Object>> r4 = handler.integridad(new DataIntegrityViolationException("fk violation"));
        assertEquals(HttpStatus.CONFLICT, r4.getStatusCode());
    }

    @Test
    void testNotFoundAndProviderExceptions() {
        ResponseEntity<Map<String, Object>> r1 = handler.noEncontrado(new ClienteNoEncontradoException("1"));
        assertEquals(HttpStatus.NOT_FOUND, r1.getStatusCode());

        ResponseEntity<Map<String, Object>> r2 = handler.noEncontrado(new CuentaNoEncontradaException("123"));
        assertEquals(HttpStatus.NOT_FOUND, r2.getStatusCode());

        ResponseEntity<Map<String, Object>> r3 = handler.noEncontrado(new BiometriaNoEncontradaException("1"));
        assertEquals(HttpStatus.NOT_FOUND, r3.getStatusCode());

        ResponseEntity<Map<String, Object>> r4 = handler.noEncontrado(new UsuarioNoEncontradoException("1"));
        assertEquals(HttpStatus.NOT_FOUND, r4.getStatusCode());

        ResponseEntity<Map<String, Object>> r5 = handler.noEncontrado(new ProductoNoEncontradoException("1"));
        assertEquals(HttpStatus.NOT_FOUND, r5.getStatusCode());

        ResponseEntity<Map<String, Object>> r6 = handler.rechazoProveedor(new GestoPagoRechazoException("rechazado"));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, r6.getStatusCode());
    }

    @Test
    void testValidationAndBadRequestExceptions() {
        ResponseEntity<Map<String, Object>> r1 = handler.usuarioInvalido(new UsuarioInvalidoException("invalido"));
        assertEquals(HttpStatus.BAD_REQUEST, r1.getStatusCode());

        ResponseEntity<Map<String, Object>> r2 = handler.errorValidacion(new ErrorValidacionException("error"));
        assertEquals(HttpStatus.BAD_REQUEST, r2.getStatusCode());

        ResponseEntity<Map<String, Object>> r3 = handler.argumentoInvalido(new IllegalArgumentException("arg"));
        assertEquals(HttpStatus.BAD_REQUEST, r3.getStatusCode());
    }

    @Test
    void testMensajeNoLegibleSubtypes() {
        HttpMessageNotReadableException exComillas = new HttpMessageNotReadableException("debe usar comillas", new RuntimeException("comillas requeridas"));
        ResponseEntity<Map<String, Object>> rComillas = handler.mensajeNoLegible(exComillas);
        assertEquals(HttpStatus.BAD_REQUEST, rComillas.getStatusCode());

        HttpMessageNotReadableException exDate = new HttpMessageNotReadableException("fecha", new RuntimeException("DateTimeParseException"));
        ResponseEntity<Map<String, Object>> rDate = handler.mensajeNoLegible(exDate);
        assertEquals(HttpStatus.BAD_REQUEST, rDate.getStatusCode());

        HttpMessageNotReadableException exNum = new HttpMessageNotReadableException("numero", new RuntimeException("NumberFormatException"));
        ResponseEntity<Map<String, Object>> rNum = handler.mensajeNoLegible(exNum);
        assertEquals(HttpStatus.BAD_REQUEST, rNum.getStatusCode());

        HttpMessageNotReadableException exGen = new HttpMessageNotReadableException("json", new RuntimeException("otro error"));
        ResponseEntity<Map<String, Object>> rGen = handler.mensajeNoLegible(exGen);
        assertEquals(HttpStatus.BAD_REQUEST, rGen.getStatusCode());
    }

    @Test
    void testTipoIncompatible() {
        MethodArgumentTypeMismatchException exDate = mock(MethodArgumentTypeMismatchException.class);
        when(exDate.getRequiredType()).thenReturn((Class) LocalDate.class);
        ResponseEntity<Map<String, Object>> rDate = handler.tipoIncompatible(exDate);
        assertEquals(HttpStatus.BAD_REQUEST, rDate.getStatusCode());

        MethodArgumentTypeMismatchException exOtro = mock(MethodArgumentTypeMismatchException.class);
        when(exOtro.getRequiredType()).thenReturn((Class) Long.class);
        when(exOtro.getName()).thenReturn("id");
        ResponseEntity<Map<String, Object>> rOtro = handler.tipoIncompatible(exOtro);
        assertEquals(HttpStatus.BAD_REQUEST, rOtro.getStatusCode());
    }

    @Test
    void testValidacionCampos() {
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);
        FieldError fe = new FieldError("obj", "campo1", "error mensaje");

        when(ex.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(fe));

        ResponseEntity<Map<String, Object>> resp = handler.validacionCampos(ex);
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("error mensaje", resp.getBody().get("alerta"));
    }
}

