package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.client.BrevoEmailClient;
import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.model.pagos.Solicitar2FAResponse;
import com.proyecto.servicios.model.pagos.brevo.BrevoEmailRequest;
import com.proyecto.servicios.model.pagos.brevo.BrevoEmailResponse;
import com.proyecto.servicios.service.clientes.ErrorValidacionException;
import com.proyecto.servicios.service.pagos.Impl.DobleAutenticacionServiceImpl;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DobleAutenticacionServiceImplTest {

    @Mock
    private BrevoEmailClient brevoEmailClient;

    @Mock
    private JavaMailSender mailSender;

    private DobleAutenticacionServiceImpl dobleAutenticacionService;
    private Cliente cliente;

    @BeforeEach
    void setUp() {
        dobleAutenticacionService = new DobleAutenticacionServiceImpl();
        ReflectionTestUtils.setField(dobleAutenticacionService, "brevoEmailClient", brevoEmailClient);
        ReflectionTestUtils.setField(dobleAutenticacionService, "brevoApiKey", "test-key");
        ReflectionTestUtils.setField(dobleAutenticacionService, "brevoSenderName", "Banco");
        ReflectionTestUtils.setField(dobleAutenticacionService, "brevoSenderEmail", "banco@test.com");
        ReflectionTestUtils.setField(dobleAutenticacionService, "mailSender", mailSender);
        ReflectionTestUtils.setField(dobleAutenticacionService, "remitenteMail", "banco@test.com");

        cliente = new Cliente();
        cliente.setId(15L);
        cliente.setNombre("Ana");
        cliente.setCorreoElectronico("ana.test@gmail.com");
    }

    @Test
    void testGenerarYValidarCodigoExitoso() {
        when(brevoEmailClient.sendEmail(anyString(), any(BrevoEmailRequest.class)))
                .thenReturn(new BrevoEmailResponse("<msg-id>"));

        Solicitar2FAResponse resp = dobleAutenticacionService.generarYEnviarCodigo(cliente);
        assertNotNull(resp);
        assertTrue(resp.getEstado());
        assertEquals("an***@gmail.com", resp.getCorreoDestino());

        // Obtener el código generado desde la cache interna para probar validación
        Map<?, ?> cache = (Map<?, ?>) ReflectionTestUtils.getField(dobleAutenticacionService, "cacheCodigos");
        assertNotNull(cache);
        Object entry = cache.get(15L);
        assertNotNull(entry);
        String codigoGenerado = (String) ReflectionTestUtils.invokeMethod(entry, "codigo");

        boolean esValido = dobleAutenticacionService.validarCodigo(15L, codigoGenerado);
        assertTrue(esValido);
    }

    @Test
    void testValidarCodigoErrores() {
        // Código nulo o vacío
        assertThrows(ErrorValidacionException.class, () -> dobleAutenticacionService.validarCodigo(15L, ""));
        assertThrows(ErrorValidacionException.class, () -> dobleAutenticacionService.validarCodigo(15L, null));

        // Sin código activo en cache
        assertThrows(ErrorValidacionException.class, () -> dobleAutenticacionService.validarCodigo(99L, "123456"));

        // Código incorrecto
        when(brevoEmailClient.sendEmail(anyString(), any(BrevoEmailRequest.class))).thenReturn(new BrevoEmailResponse("<id>"));
        dobleAutenticacionService.generarYEnviarCodigo(cliente);

        assertThrows(ErrorValidacionException.class, () -> dobleAutenticacionService.validarCodigo(15L, "000000"));
    }

    @Test
    void testValidarCodigoExpirado() {
        when(brevoEmailClient.sendEmail(anyString(), any(BrevoEmailRequest.class))).thenReturn(new BrevoEmailResponse("<id>"));
        dobleAutenticacionService.generarYEnviarCodigo(cliente);

        // Modificar expiración a tiempo pasado
        Map<Long, Object> cache = (Map<Long, Object>) ReflectionTestUtils.getField(dobleAutenticacionService, "cacheCodigos");
        assertNotNull(cache);
        Object entry = cache.get(15L);
        String codigo = (String) ReflectionTestUtils.invokeMethod(entry, "codigo");

        // Simular expirado
        Class<?> entryClass = entry.getClass();
        try {
            var constructor = entryClass.getDeclaredConstructor(String.class, Instant.class, int.class);
            constructor.setAccessible(true);
            Object expiredEntry = constructor.newInstance(codigo, Instant.now().minusSeconds(10), 0);
            cache.put(15L, expiredEntry);
        } catch (Exception e) {
            fail("No se pudo reflejar expiración: " + e.getMessage());
        }

        assertThrows(ErrorValidacionException.class, () -> dobleAutenticacionService.validarCodigo(15L, codigo));
    }

    @Test
    void testEnviarComprobantePagoExitoso() {
        when(brevoEmailClient.sendEmail(anyString(), any(BrevoEmailRequest.class)))
                .thenReturn(new BrevoEmailResponse("<receipt-id>"));

        dobleAutenticacionService.enviarComprobantePago(cliente, "TX-TEST-001", new BigDecimal("500.00"),
                "PAGO SERVICIO", "4100000000000001", new BigDecimal("4500.00"));

        verify(brevoEmailClient, atLeastOnce()).sendEmail(anyString(), any(BrevoEmailRequest.class));

        // Cliente nulo o sin correo no debe lanzar error
        assertDoesNotThrow(() -> dobleAutenticacionService.enviarComprobantePago(null, "TX", BigDecimal.ONE, "REF", "123", BigDecimal.TEN));
        Cliente sinCorreo = new Cliente();
        sinCorreo.setCorreoElectronico("");
        assertDoesNotThrow(() -> dobleAutenticacionService.enviarComprobantePago(sinCorreo, "TX", BigDecimal.ONE, "REF", "123", BigDecimal.TEN));
    }

    @Test
    void testEnviarNotificacionRechazoPago() {
        when(brevoEmailClient.sendEmail(anyString(), any(BrevoEmailRequest.class)))
                .thenReturn(new BrevoEmailResponse("<reject-id>"));

        dobleAutenticacionService.enviarNotificacionRechazoPago(cliente, "ana.test@gmail.com", "TX-REJ-001",
                "Referencia inválida para recargas", "HTTP_400", "Telcel", "Recarga $100",
                new BigDecimal("100.00"), "5512345678", "4100000000000001");

        verify(brevoEmailClient, atLeastOnce()).sendEmail(anyString(), any(BrevoEmailRequest.class));

        // Validación con cliente sin correo
        assertDoesNotThrow(() -> dobleAutenticacionService.enviarNotificacionRechazoPago(null, null, "TX", "Motivo", "400", "Srv", "Prod", BigDecimal.TEN, "REF", "123"));
    }

    @Test
    void testFallbackSMTPCuandoBrevoFalla() {
        when(brevoEmailClient.sendEmail(anyString(), any(BrevoEmailRequest.class)))
                .thenThrow(new RuntimeException("Brevo API timeout"));

        dobleAutenticacionService.generarYEnviarCodigo(cliente);

        verify(mailSender, times(1)).send(any(org.springframework.mail.SimpleMailMessage.class));
    }

    @Test
    void noReportaCodigo2FAComoEnviadoCuandoFallanBrevoYsmtp() {
        when(brevoEmailClient.sendEmail(anyString(), any(BrevoEmailRequest.class)))
                .thenThrow(new RuntimeException("Brevo API timeout"));
        doThrow(new RuntimeException("SMTP no disponible"))
                .when(mailSender).send(any(org.springframework.mail.SimpleMailMessage.class));

        assertThrows(ErrorValidacionException.class,
                () -> dobleAutenticacionService.generarYEnviarCodigo(cliente));
    }

    @Test
    void testValidarCodigoConGoogleAuthenticatorTotpExitoso() {
        String totpSecret = dobleAutenticacionService.obtenerClaveTotpParaCliente(15L);
        assertNotNull(totpSecret);

        String codigoGoogleAuth = com.proyecto.servicios.util.TotpUtil.generarCodigoActual(totpSecret);
        assertNotNull(codigoGoogleAuth);

        // Validar directamente usando el código de Google Authenticator sin requerir correo previo
        boolean esValido = dobleAutenticacionService.validarCodigo(15L, codigoGoogleAuth);
        assertTrue(esValido);
    }
}
