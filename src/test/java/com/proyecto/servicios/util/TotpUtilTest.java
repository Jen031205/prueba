package com.proyecto.servicios.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TotpUtilTest {

    @Test
    void generarClaveSecretaRetornaCadenaBase32Valida() {
        String secret = TotpUtil.generarClaveSecretaAleatoria();
        assertNotNull(secret);
        assertEquals(16, secret.length());
        assertTrue(secret.matches("^[A-Z2-7]+$"));
    }

    @Test
    void generarClaveDeterministaEsEstableParaMismoUsuario() {
        String secret1 = TotpUtil.generarClaveDeterminista(1L, "usuario@gmail.com");
        String secret2 = TotpUtil.generarClaveDeterminista(1L, "usuario@gmail.com");
        assertEquals(secret1, secret2);

        String secretDistinto = TotpUtil.generarClaveDeterminista(2L, "otro@gmail.com");
        assertFalse(secret1.equals(secretDistinto));
    }

    @Test
    void codigoTotpGeneradoEsDeSeisDigitosYValidaCorrectamente() {
        String secret = "JBSWY3DPEHPK3PXP";
        String codigo = TotpUtil.generarCodigoActual(secret);

        assertNotNull(codigo);
        assertEquals(6, codigo.length());
        assertTrue(codigo.matches("^\\d{6}$"));

        // Validar que el código recién generado sea aceptado
        assertTrue(TotpUtil.validarCodigo(secret, codigo, 1));

        // Código erróneo debe fallar
        assertFalse(TotpUtil.validarCodigo(secret, "000000".equals(codigo) ? "999999" : "000000", 1));
        assertFalse(TotpUtil.validarCodigo(secret, "123", 1));
        assertFalse(TotpUtil.validarCodigo(secret, "abc123", 1));
        assertFalse(TotpUtil.validarCodigo(secret, null, 1));
    }

    @Test
    void uriYQrGoogleAuthenticatorSeConstruyenCorrectamente() {
        String secret = "JBSWY3DPEHPK3PXP";
        String uri = TotpUtil.generarOtpAuthUri("BancoIntegrador", "carlos@gmail.com", secret);

        assertNotNull(uri);
        assertTrue(uri.startsWith("otpauth://totp/"));
        assertTrue(uri.contains("secret=JBSWY3DPEHPK3PXP"));
        assertTrue(uri.contains("issuer=BancoIntegrador"));

        String qrUrl = TotpUtil.generarQrUrl(uri);
        assertNotNull(qrUrl);
        assertTrue(qrUrl.startsWith("https://api.qrserver.com/"));
    }

    @Test
    void base32EncodeAndDecodeSonInversos() {
        byte[] original = "Prueba2FA123".getBytes();
        String encoded = TotpUtil.encodeBase32(original);
        byte[] decoded = TotpUtil.decodeBase32(encoded);
        assertEquals(new String(original), new String(decoded));
    }
}
