package com.proyecto.servicios.util;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validador estricto de correos electrónicos y dominios válidos.
 * Bloquea números y combinaciones de letras al azar después del '@'.
 */
public final class EmailValidator {

    private EmailValidator() {
        // Utility class
    }

    // Catálogo de dominios reconocidos, populares e institucionales
    private static final Set<String> DOMINIOS_RECONOCIDOS = Set.of(
            // Proveedores populares globales
            "gmail.com", "googlemail.com",
            "outlook.com", "outlook.es",
            "hotmail.com", "hotmail.es",
            "yahoo.com", "yahoo.com.mx", "yahoo.es",
            "icloud.com", "me.com", "mac.com",
            "live.com", "live.com.mx",
            "msn.com",
            "proton.me", "protonmail.com",
            "zoho.com",
            "aol.com",
            "gmx.com", "gmx.es",
            "mail.com",

            // Universidades e Instituciones Educativas (México y Global)
            "unam.mx", "comunidad.unam.mx",
            "ipn.mx", "alumno.ipn.mx",
            "itesm.mx", "tec.mx",
            "uam.mx", "uanl.mx", "udg.mx", "uv.mx",
            "ibero.mx", "anahuac.mx", "buap.mx",

            // Gobierno y Entidades Oficiales
            "gob.mx", "sat.gob.mx", "imss.gob.mx", "profeco.gob.mx", "cfe.mx", "pemex.com",

            // Entornos corporativos y de prueba controlados
            "banco.com", "empresa.com", "test.com", "example.com"
    );

    // TLDs válidos permitidos (solo letras, de 2 a 6 caracteres)
    private static final Set<String> TLDS_VALIDOS = Set.of(
            "com", "net", "org", "edu", "gob", "mil", "mx", "es", "co", "io", "me", "app", "info", "biz", "tv", "dev"
    );

    // Patrones de teclado / combinaciones al azar frecuentes (keyboard mash)
    private static final Pattern PATRON_TECLADO_AZAR = Pattern.compile(
            "(?i)(asdf|qwer|zxcv|hjkl|jklñ|poiu|mnbvc|1234|qazwsx|wsxedc)"
    );

    // Patrón para verificar que la parte local antes del @ sea válida
    private static final Pattern PATRON_LOCAL = Pattern.compile("^[a-zA-Z0-9_.-]+$");

    /**
     * Valida si un correo electrónico posee un dominio válido,
     * rechazando números o secuencias de letras al azar después del '@'.
     *
     * @param correo correo a validar
     * @return true si el dominio es válido y no contiene números ni letras al azar
     */
    public static boolean esDominioValido(String correo) {
        if (correo == null || correo.isBlank()) {
            return false;
        }

        String email = correo.trim().toLowerCase(Locale.ROOT);
        int atIndex = email.indexOf('@');
        int lastAtIndex = email.lastIndexOf('@');

        // Debe contener exactamente un '@' y tener texto antes y después
        if (atIndex <= 0 || atIndex != lastAtIndex || atIndex == email.length() - 1) {
            return false;
        }

        String localPart = email.substring(0, atIndex);
        String domainPart = email.substring(atIndex + 1);

        // Validar parte local básica
        if (!PATRON_LOCAL.matcher(localPart).matches()) {
            return false;
        }

        // Si el dominio está en el catálogo de dominios reconocidos, es 100% válido
        if (DOMINIOS_RECONOCIDOS.contains(domainPart)) {
            return true;
        }

        // 1. REGLA ESTRICTA: NO permitir números después del '@' en el dominio
        // (los números al azar como 12345, asdf123, etc., quedan estrictamente bloqueados)
        if (domainPart.matches(".*\\d.*")) {
            return false;
        }

        // 2. El dominio debe tener al menos un punto separador (ej. dominio.com)
        if (!domainPart.contains(".")) {
            return false;
        }

        String[] parts = domainPart.split("\\.");
        if (parts.length < 2) {
            return false;
        }

        // Validar TLD principal (última parte) y TLD compuesto (ej. com.mx, edu.mx, gob.mx)
        String tld = parts[parts.length - 1];
        if (!TLDS_VALIDOS.contains(tld)) {
            return false;
        }

        if (parts.length >= 3) {
            String secondTld = parts[parts.length - 2];
            // Si es un dominio compuesto .mx (ej. algo.com.mx, algo.edu.mx, algo.gob.mx)
            if ("mx".equals(tld) && !TLDS_VALIDOS.contains(secondTld)) {
                return false;
            }
        }

        // Validar el nombre del dominio (primera etiqueta antes del TLD)
        String domainName = parts[0];

        // Longitud del nombre del dominio: entre 3 y 30 caracteres
        if (domainName.length() < 3 || domainName.length() > 30) {
            return false;
        }

        // Solo letras y guiones (sin números, ya validado arriba)
        if (!domainName.matches("^[a-z]+(-[a-z]+)*$")) {
            return false;
        }

        // Debe contener al menos una vocal (a, e, i, o, u) para evitar palabras sin sentido al azar (ej: sdfghj, bcdfgh)
        if (!domainName.matches(".*[aeiou].*")) {
            return false;
        }

        // No permitir letras repetidas excesivas al azar (ej: aaaaa, zzzzz)
        if (domainName.matches(".*([a-z])\\1{3,}.*")) {
            return false;
        }

        // No permitir patrones de teclado al azar (qwerty, asdf, etc.)
        if (PATRON_TECLADO_AZAR.matcher(domainName).find()) {
            return false;
        }

        return true;
    }

    /**
     * Retorna el mensaje descriptivo de error si el correo o su dominio no son válidos.
     */
    public static String obtenerMensajeError(String correo) {
        if (correo == null || correo.isBlank()) {
            return "El correo electrónico es obligatorio.";
        }
        String email = correo.trim().toLowerCase(Locale.ROOT);
        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex != email.lastIndexOf('@')) {
            return "El correo debe contener un '@' válido.";
        }
        String domainPart = email.substring(atIndex + 1);
        if (domainPart.isBlank()) {
            return "Debe ingresar un dominio después del '@'.";
        }
        if (domainPart.matches(".*\\d.*")) {
            return "El dominio del correo no puede contener números después del '@'. Utilice un dominio válido (ej. @gmail.com, @outlook.com).";
        }
        if (!domainPart.contains(".")) {
            return "El dominio después del '@' debe incluir una extensión válida (ej. .com, .mx).";
        }
        if (!domainPart.matches(".*[aeiou].*")) {
            return "El dominio del correo no es válido. No se permiten letras al azar sin vocales después del '@'.";
        }
        return "El dominio del correo no es válido. Utilice un dominio reconocido (ej. @gmail.com, @outlook.com, @hotmail.com), no letras o números al azar.";
    }
}
