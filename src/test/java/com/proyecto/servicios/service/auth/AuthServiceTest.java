package com.proyecto.servicios.service.auth;

import com.proyecto.servicios.entity.sf.SesionUsuario;
import com.proyecto.servicios.entity.sf.Usuario;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.LoginResponse;
import com.proyecto.servicios.model.auth.RegistroUsuarioRequest;
import com.proyecto.servicios.model.auth.SesionEstadoResponse;
import com.proyecto.servicios.repositorys.sf.SesionUsuarioRepository;
import com.proyecto.servicios.repositorys.sf.UsuarioRepository;
import com.proyecto.servicios.service.clientes.ErrorValidacionException;
import com.proyecto.servicios.service.pagos.DobleAutenticacionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private SesionUsuarioRepository sesionUsuarioRepository;

    @Mock
    private DobleAutenticacionService dobleAutenticacionService;

    @InjectMocks
    private AuthService authService;

    private Usuario usuarioPrueba;

    @BeforeEach
    void setUp() {
        authService.setDobleAutenticacionService(dobleAutenticacionService);
        usuarioPrueba = new Usuario();
        usuarioPrueba.setId(1L);
        usuarioPrueba.setCorreo("admin@banco.com");
        usuarioPrueba.setPassword("Admin123!");
        usuarioPrueba.setNombre("Administrador");
        usuarioPrueba.setActivo(true);
    }

    @Test
    void loginSolicitaCodigoYSoloCreaSesionTrasVerificarlo() {
        LoginRequest request = new LoginRequest();
        request.setCorreo("admin@banco.com");
        request.setPassword("Admin123!");

        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        when(dobleAutenticacionService.enviarCodigoAutenticacion(
                eq("admin@banco.com"), eq("Administrador"), anyString(), eq("Inicio de sesión"))).thenReturn(true);

        LoginResponse challenge = authService.login(request);

        assertNotNull(challenge);
        assertTrue(challenge.isRequiere2FA());
        assertEquals("CORREO", challenge.getPaso2FA());
        assertNull(challenge.getToken());
        assertNull(challenge.getTotpSecret());
        assertNull(challenge.getTotpQrUrl());
        verify(sesionUsuarioRepository, org.mockito.Mockito.never()).save(any(SesionUsuario.class));

        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(dobleAutenticacionService).enviarCodigoAutenticacion(
                eq("admin@banco.com"), eq("Administrador"), codigoCaptor.capture(), eq("Inicio de sesión"));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuarioPrueba));

        // Paso 1: Verificar código del correo -> solicita Paso 2 (Google Authenticator)
        LoginResponse paso2 = authService.verificarLogin2FA(challenge.getChallengeToken(), codigoCaptor.getValue());
        assertTrue(paso2.isRequiere2FA());
        assertEquals("GOOGLE_AUTH", paso2.getPaso2FA());
        assertNull(paso2.getToken());

        // Paso 2: Verificar token dinámico de Google Authenticator -> crea sesión
        String totpSecretUsuario = com.proyecto.servicios.util.TotpUtil.generarClaveDeterminista(1L, "admin@banco.com");
        String codigoTotp = com.proyecto.servicios.util.TotpUtil.generarCodigoActual(totpSecretUsuario);
        LoginResponse response = authService.verificarLogin2FA(paso2.getChallengeToken(), codigoTotp);
        assertNotNull(response.getToken());
        assertEquals("admin@banco.com", response.getCorreo());
        assertEquals(5, response.getTiempoInactividadMinutos());
        verify(sesionUsuarioRepository).desactivarSesionesPrevias(1L);
        verify(sesionUsuarioRepository).save(any(SesionUsuario.class));
    }

    @Test
    void loginNoPermiteSaltarPasoDeCorreoConGoogleAuthenticator() {
        LoginRequest request = new LoginRequest();
        request.setCorreo("admin@banco.com");
        request.setPassword("Admin123!");

        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        when(dobleAutenticacionService.enviarCodigoAutenticacion(
                eq("admin@banco.com"), eq("Administrador"), anyString(), eq("Inicio de sesión"))).thenReturn(true);

        LoginResponse challenge = authService.login(request);
        String totpSecretUsuario = com.proyecto.servicios.util.TotpUtil.generarClaveDeterminista(1L, "admin@banco.com");
        String codigoTotp = com.proyecto.servicios.util.TotpUtil.generarCodigoActual(totpSecretUsuario);

        assertThrows(ErrorValidacionException.class,
                () -> authService.verificarLogin2FA(challenge.getChallengeToken(), codigoTotp));
    }

    @Test
    void loginNoCreaSesionSiElCorreoNoSeEnvio() {
        LoginRequest request = new LoginRequest();
        request.setCorreo("admin@banco.com");
        request.setPassword("Admin123!");
        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        when(dobleAutenticacionService.enviarCodigoAutenticacion(
                eq("admin@banco.com"), eq("Administrador"), anyString(), eq("Inicio de sesión"))).thenReturn(false);

        assertThrows(ErrorValidacionException.class, () -> authService.login(request));
        verify(sesionUsuarioRepository, org.mockito.Mockito.never()).save(any(SesionUsuario.class));
    }

    @Test
    void codigoIncorrectoAgotaDesafioSinCrearSesion() {
        LoginRequest request = new LoginRequest();
        request.setCorreo("admin@banco.com");
        request.setPassword("Admin123!");
        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        when(dobleAutenticacionService.enviarCodigoAutenticacion(
                eq("admin@banco.com"), eq("Administrador"), anyString(), eq("Inicio de sesión"))).thenReturn(true);

        LoginResponse challenge = authService.login(request);
        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(dobleAutenticacionService).enviarCodigoAutenticacion(
                eq("admin@banco.com"), eq("Administrador"), codigoCaptor.capture(), eq("Inicio de sesión"));
        String codigoIncorrecto = "000000".equals(codigoCaptor.getValue()) ? "000001" : "000000";

        for (int intento = 0; intento < 3; intento++) {
            assertThrows(ErrorValidacionException.class,
                    () -> authService.verificarLogin2FA(challenge.getChallengeToken(), codigoIncorrecto));
        }
        assertThrows(ErrorValidacionException.class,
                () -> authService.verificarLogin2FA(challenge.getChallengeToken(), codigoIncorrecto));
        verify(sesionUsuarioRepository, org.mockito.Mockito.never()).save(any(SesionUsuario.class));
    }

    @Test
    void registroCreaCuentaSoloTrasVerificarCorreo() {
        RegistroUsuarioRequest request = new RegistroUsuarioRequest();
        request.setCorreo("nuevo@gmail.com");
        request.setPassword("Pass123!");
        request.setNombre("Nuevo Usuario");
        when(usuarioRepository.existsByCorreoIgnoreCase("nuevo@gmail.com")).thenReturn(false);
        when(dobleAutenticacionService.enviarCodigoAutenticacion(
                eq("nuevo@gmail.com"), eq("Nuevo Usuario"), anyString(), eq("Verificación de correo"))).thenReturn(true);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        java.util.Map<String, Object> challenge = authService.iniciarRegistro(request);
        verify(usuarioRepository, org.mockito.Mockito.never()).save(any(Usuario.class));

        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(dobleAutenticacionService).enviarCodigoAutenticacion(
                eq("nuevo@gmail.com"), eq("Nuevo Usuario"), codigoCaptor.capture(), eq("Verificación de correo"));
        Usuario usuario = authService.verificarRegistro((String) challenge.get("challengeToken"), codigoCaptor.getValue());

        assertEquals("nuevo@gmail.com", usuario.getCorreo());
        assertTrue(usuario.isActivo());
        verify(usuarioRepository).save(usuario);
    }
    @Test
    void loginFallaCuandoContrasenaOEmailSonDistintos() {
        LoginRequest request = new LoginRequest();
        request.setCorreo("admin@banco.com");
        request.setPassword("PasswordErronea123");

        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));

        CredencialesInvalidasException ex = assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(request));

        assertTrue(ex.getMessage().contains("Alerta: El correo y la contraseña son distintos a los registrados"));
    }

    @Test
    void loginFallaCuandoUsuarioNoExiste() {
        LoginRequest request = new LoginRequest();
        request.setCorreo("desconocido@banco.com");
        request.setPassword("Cualquiera123");

        when(usuarioRepository.findByCorreoIgnoreCase(anyString())).thenReturn(Optional.empty());

        CredencialesInvalidasException ex = assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(request));

        assertTrue(ex.getMessage().contains("Alerta: El correo y la contraseña son distintos a los registrados"));
    }

    @Test
    void validarSesionActivaReiniciaTemporizadorDeCincoMinutos() {
        SesionUsuario sesion = new SesionUsuario();
        sesion.setToken("token-activo-123");
        sesion.setCorreo("admin@banco.com");
        sesion.setActiva(true);
        sesion.setFechaInicio(LocalDateTime.now().minusMinutes(2));
        sesion.setUltimaActividad(LocalDateTime.now().minusMinutes(2));
        sesion.setFechaExpiracion(LocalDateTime.now().plusMinutes(3));

        when(sesionUsuarioRepository.findByToken("token-activo-123")).thenReturn(Optional.of(sesion));

        SesionEstadoResponse estado = authService.validarSesion("Bearer token-activo-123");

        assertNotNull(estado);
        assertTrue(estado.isActiva());
        assertTrue(estado.getMensaje().contains("reiniciado"));
        verify(sesionUsuarioRepository).save(sesion);
    }

    @Test
    void validarSesionLanzaAlertaCierreAutomaticoSiSuperoCincoMinutos() {
        SesionUsuario sesionExpirada = new SesionUsuario();
        sesionExpirada.setToken("token-expirado");
        sesionExpirada.setCorreo("admin@banco.com");
        sesionExpirada.setActiva(true);
        sesionExpirada.setFechaInicio(LocalDateTime.now().minusMinutes(10));
        sesionExpirada.setUltimaActividad(LocalDateTime.now().minusMinutes(6));
        sesionExpirada.setFechaExpiracion(LocalDateTime.now().minusMinutes(1)); // ya expiró

        when(sesionUsuarioRepository.findByToken("token-expirado")).thenReturn(Optional.of(sesionExpirada));

        SesionExpiradaException ex = assertThrows(SesionExpiradaException.class,
                () -> authService.validarSesion("token-expirado"));

        assertTrue(ex.getMessage().contains("Alerta: Sesión cerrada automáticamente por inactividad tras superar 5 minutos"));
    }

    @Test
    void logoutDesactivaLaSesion() {
        SesionUsuario sesion = new SesionUsuario();
        sesion.setToken("token-logout");
        sesion.setActiva(true);

        when(sesionUsuarioRepository.findByToken("token-logout")).thenReturn(Optional.of(sesion));

        authService.logout("token-logout");

        assertEquals(false, sesion.isActiva());
        verify(sesionUsuarioRepository).save(sesion);
    }

    @Test
    void registrarUsuarioFallaSiYaExisteElCorreo() {
        RegistroUsuarioRequest reg = new RegistroUsuarioRequest();
        reg.setCorreo("admin@banco.com");
        reg.setPassword("Pass123!");
        reg.setNombre("Otro");

        when(usuarioRepository.existsByCorreoIgnoreCase("admin@banco.com")).thenReturn(true);

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> authService.registrar(reg));

        assertTrue(ex.getMessage().contains("Ya existe un usuario registrado"));
    }

    @Test
    void solicitarRecuperacionPasswordExitosoGeneraTotpSecretYQrYEnviaCorreo() {
        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest req =
                new com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest("admin@banco.com");

        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        when(dobleAutenticacionService.enviarCodigoRecuperacionPassword(
                eq("admin@banco.com"), eq("Administrador"), anyString())).thenReturn(true);

        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordResponse res =
                authService.solicitarRecuperacionPassword(req);

        assertNotNull(res);
        assertEquals("admin@banco.com", res.getCorreo());
        assertNotNull(res.getTotpSecret());
        assertNotNull(res.getTotpQrUrl());
        assertTrue(res.getTotpUri().contains("otpauth://totp/"));
        assertTrue(res.isCodigoEnviadoCorreo());
        verify(dobleAutenticacionService).enviarCodigoRecuperacionPassword(
                eq("admin@banco.com"), eq("Administrador"), anyString());
    }

    @Test
    void solicitarRecuperacionPasswordContinuaConTotpSiFallaEnvioCorreo() {
        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest req =
                new com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest("admin@banco.com");
        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        doThrow(new IllegalStateException("email no disponible"))
                .when(dobleAutenticacionService)
                .enviarCodigoRecuperacionPassword(eq("admin@banco.com"), eq("Administrador"), anyString());

        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordResponse res =
                authService.solicitarRecuperacionPassword(req);

        assertNotNull(res);
        assertNotNull(res.getTotpSecret());
    }

    @Test
    void flujoCompletoRecuperacionPasswordConCodigoEnviadoPorCorreo() {
        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest req =
                new com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest("admin@banco.com");
        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        when(dobleAutenticacionService.enviarCodigoRecuperacionPassword(
                eq("admin@banco.com"), eq("Administrador"), anyString())).thenReturn(true);

        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordResponse res =
                authService.solicitarRecuperacionPassword(req);
        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(dobleAutenticacionService).enviarCodigoRecuperacionPassword(
                eq("admin@banco.com"), eq("Administrador"), codigoCaptor.capture());

        com.proyecto.servicios.model.auth.Verificar2FARecuperacionRequest verifyReq =
                new com.proyecto.servicios.model.auth.Verificar2FARecuperacionRequest("admin@banco.com", codigoCaptor.getValue());

        com.proyecto.servicios.model.auth.Verificar2FARecuperacionResponse verifyRes =
                authService.verificar2FARecuperacion(verifyReq);

        assertTrue(verifyRes.isValido());
        assertNotNull(verifyRes.getTokenRecuperacion());

        com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest changeReq =
                new com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest("admin@banco.com", verifyRes.getTokenRecuperacion(), "NuevaPasswordSegura2026!");

        java.util.Map<String, Object> changeRes = authService.cambiarPasswordRecuperacion(changeReq);
        assertEquals(true, changeRes.get("exito"));
        assertEquals("NuevaPasswordSegura2026!", usuarioPrueba.getPassword());
        verify(usuarioRepository).save(usuarioPrueba);
    }

    @Test
    void cambiarPasswordRecuperacionRechazaMismaContrasenaActual() {
        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest req =
                new com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest("admin@banco.com");
        when(usuarioRepository.findByCorreoIgnoreCase("admin@banco.com")).thenReturn(Optional.of(usuarioPrueba));
        when(dobleAutenticacionService.enviarCodigoRecuperacionPassword(
                eq("admin@banco.com"), eq("Administrador"), anyString())).thenReturn(true);

        authService.solicitarRecuperacionPassword(req);
        ArgumentCaptor<String> codigoCaptor = ArgumentCaptor.forClass(String.class);
        verify(dobleAutenticacionService).enviarCodigoRecuperacionPassword(
                eq("admin@banco.com"), eq("Administrador"), codigoCaptor.capture());

        com.proyecto.servicios.model.auth.Verificar2FARecuperacionResponse verifyRes =
                authService.verificar2FARecuperacion(
                        new com.proyecto.servicios.model.auth.Verificar2FARecuperacionRequest("admin@banco.com", codigoCaptor.getValue()));

        com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest mismaPassReq =
                new com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest("admin@banco.com", verifyRes.getTokenRecuperacion(), "Admin123!");

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> authService.cambiarPasswordRecuperacion(mismaPassReq));
        assertTrue(ex.getMessage().contains("no puede ser igual a tu contraseña actual"));
    }
}
