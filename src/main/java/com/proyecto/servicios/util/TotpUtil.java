package com.proyecto.servicios.util;

import lombok.extern.slf4j.Slf4j;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;

/**
 * Utilidad para autenticación de dos factores (2FA) basada en tiempo (TOTP - RFC 6238),
 * 100% compatible con Google Authenticator, Authy y Microsoft Authenticator.
 */
@Slf4j
public final class TotpUtil {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int TIME_STEP_SECONDS = 30;
    private static final int DIGITS = 6;
    private static final String HMAC_ALGORITHM = "HmacSHA1";
    private static final String SALT_DETERMINISTA = "BancoIntegradorGestoPagoTotpSalt2026";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private TotpUtil() {
        // Utility class
    }

    /**
     * Genera una clave secreta aleatoria en formato Base32 de 16 caracteres (80 bits).
     */
    public static String generarClaveSecretaAleatoria() {
        byte[] buffer = new byte[10];
        SECURE_RANDOM.nextBytes(buffer);
        return encodeBase32(buffer);
    }

    /**
     * Genera una clave secreta determinista estable para un cliente a partir de su ID y correo,
     * garantizando que el usuario conserve la misma clave en Google Authenticator entre sesiones.
     */
    public static String generarClaveDeterminista(Long clienteId, String correo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SALT_DETERMINISTA.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String input = (clienteId != null ? clienteId : 0L) + ":" + (correo != null ? correo.trim().toLowerCase(Locale.ROOT) : "");
            byte[] hash = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return encodeBase32(Arrays.copyOf(hash, 10));
        } catch (Exception e) {
            log.warn("Fallo al generar clave determinista TOTP: {}", e.getMessage());
            return "JBSWY3DPEHPK3PXP";
        }
    }

    /**
     * Genera el código OTP de 6 dígitos actual para la clave Base32 dada.
     */
    public static String generarCodigoActual(String base32Secret) {
        long currentSeconds = Instant.now().getEpochSecond();
        return generarCodigo(base32Secret, currentSeconds / TIME_STEP_SECONDS);
    }

    /**
     * Genera el código OTP para un paso de tiempo (counter) específico.
     */
    public static String generarCodigo(String base32Secret, long timeStep) {
        try {
            byte[] key = decodeBase32(base32Secret);
            byte[] data = new byte[8];
            long value = timeStep;
            for (int i = 7; i >= 0; i--) {
                data[i] = (byte) (value & 0xFF);
                value >>= 8;
            }

            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
            byte[] hash = mac.doFinal(data);

            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);

            int pin = binary % (int) Math.pow(10, DIGITS);
            return String.format("%0" + DIGITS + "d", pin);
        } catch (Exception e) {
            log.error("Error al calcular código TOTP: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Valida si un código de 6 dígitos ingresado por el usuario coincide con Google Authenticator.
     * Considera una ventana de tolerancia de pasos de tiempo (por defecto +-1 paso = +-30 seg).
     *
     * @param base32Secret Clave secreta Base32 del usuario
     * @param codigoIngresado Código de 6 dígitos ingresado
     * @param ventanaPasos Ventana de tolerancia (ej. 1 para +-30 segundos)
     * @return true si el código es válido
     */
    public static boolean validarCodigo(String base32Secret, String codigoIngresado, int ventanaPasos) {
        if (base32Secret == null || base32Secret.isBlank() || codigoIngresado == null || codigoIngresado.isBlank()) {
            return false;
        }

        String codigoLimpio = codigoIngresado.trim();
        if (!codigoLimpio.matches("^\\d{6}$")) {
            return false;
        }

        long currentStep = Instant.now().getEpochSecond() / TIME_STEP_SECONDS;
        for (int i = -ventanaPasos; i <= ventanaPasos; i++) {
            String codigoEsperado = generarCodigo(base32Secret, currentStep + i);
            if (codigoLimpio.equals(codigoEsperado)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Construye el URI de formato estándar 'otpauth://totp/...' compatible al 100% con Google Authenticator,
     * Microsoft Authenticator y Authy.
     */
    public static String generarOtpAuthUri(String issuer, String accountName, String base32Secret) {
        String iss = (issuer != null && !issuer.isBlank()) ? issuer.trim() : "BancoIntegrador";
        String acc = (accountName != null && !accountName.isBlank()) ? accountName.trim() : "usuario";
        String secretLimpio = base32Secret != null ? base32Secret.replaceAll("\\s+", "").toUpperCase(Locale.ROOT) : "";

        return String.format("otpauth://totp/%s:%s?secret=%s&issuer=%s",
                urlEncode(iss), acc, secretLimpio, urlEncode(iss));
    }

    /**
     * Retorna una URL pública de alta resolución con margen (quiet zone) para renderizar el código QR.
     */
    public static String generarQrUrl(String otpAuthUri) {
        return "https://api.qrserver.com/v1/create-qr-code/?size=260x260&margin=6&data=" + urlEncode(otpAuthUri);
    }

    // --- MÉTODOS AUXILIARES BASE32 ---

    public static String encodeBase32(byte[] data) {
        if (data == null || data.length == 0) return "";
        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int next = 0;
        int bitsLeft = 0;

        for (byte b : data) {
            buffer <<= 8;
            buffer |= (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                int index = (buffer >> (bitsLeft - 5)) & 0x1F;
                bitsLeft -= 5;
                sb.append(BASE32_ALPHABET.charAt(index));
            }
        }

        if (bitsLeft > 0) {
            int index = (buffer << (5 - bitsLeft)) & 0x1F;
            sb.append(BASE32_ALPHABET.charAt(index));
        }

        return sb.toString();
    }

    public static byte[] decodeBase32(String base32) {
        if (base32 == null) return new byte[0];
        String clean = base32.replaceAll("[^A-Z2-7]", "").toUpperCase(Locale.ROOT);
        int buffer = 0;
        int bitsLeft = 0;
        byte[] result = new byte[clean.length() * 5 / 8];
        int count = 0;

        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            int val = BASE32_ALPHABET.indexOf(c);
            if (val < 0) continue;

            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                result[count++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }

        return Arrays.copyOf(result, count);
    }

    private static String urlEncode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
