package com.proyecto.servicios.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailValidatorTest {

    @Test
    void correosConDominiosValidosYPpopularesSonAceptados() {
        assertTrue(EmailValidator.esDominioValido("usuario@gmail.com"));
        assertTrue(EmailValidator.esDominioValido("usuario@outlook.com"));
        assertTrue(EmailValidator.esDominioValido("usuario@hotmail.com"));
        assertTrue(EmailValidator.esDominioValido("usuario@yahoo.com"));
        assertTrue(EmailValidator.esDominioValido("usuario@yahoo.com.mx"));
        assertTrue(EmailValidator.esDominioValido("usuario@icloud.com"));
        assertTrue(EmailValidator.esDominioValido("usuario@live.com"));
        assertTrue(EmailValidator.esDominioValido("usuario@proton.me"));
        assertTrue(EmailValidator.esDominioValido("usuario@unam.mx"));
        assertTrue(EmailValidator.esDominioValido("usuario@ipn.mx"));
        assertTrue(EmailValidator.esDominioValido("usuario@gob.mx"));
        assertTrue(EmailValidator.esDominioValido("admin@banco.com"));
        assertTrue(EmailValidator.esDominioValido("empleado@empresa.com"));
    }

    @Test
    void correosConNumerosDespuesDelArrobaSonRechazados() {
        // No se permiten números al azar después del @
        assertFalse(EmailValidator.esDominioValido("usuario@12345.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@asdf123.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@correo99.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@123.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@test1.net"));
    }

    @Test
    void correosConLetrasAlAzarDespuesDelArrobaSonRechazados() {
        // Sin vocales / consonantes al azar
        assertFalse(EmailValidator.esDominioValido("usuario@sdfghj.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@bcdfgh.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@zxcvbn.com"));

        // Patrones de teclado (keyboard mash)
        assertFalse(EmailValidator.esDominioValido("usuario@qwerty.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@asdfghjk.com"));

        // Letras repetidas
        assertFalse(EmailValidator.esDominioValido("usuario@aaaaaa.com"));
        assertFalse(EmailValidator.esDominioValido("usuario@zzzzzz.com"));
    }

    @Test
    void correosSinDominioOSinTldSonRechazados() {
        assertFalse(EmailValidator.esDominioValido("usuario@"));
        assertFalse(EmailValidator.esDominioValido("usuario@gmail"));
        assertFalse(EmailValidator.esDominioValido("usuario@dominio.123"));
        assertFalse(EmailValidator.esDominioValido("usuario@dominio.c1m"));
        assertFalse(EmailValidator.esDominioValido("@gmail.com"));
        assertFalse(EmailValidator.esDominioValido(""));
        assertFalse(EmailValidator.esDominioValido(null));
    }
}
