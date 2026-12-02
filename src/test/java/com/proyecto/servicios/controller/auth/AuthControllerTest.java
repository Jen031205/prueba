package com.proyecto.servicios.controller.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.controller.clientes.ClienteExceptionHandler;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.LoginResponse;
import com.proyecto.servicios.model.auth.SesionEstadoResponse;
import com.proyecto.servicios.service.auth.AuthService;
import com.proyecto.servicios.service.auth.CredencialesInvalidasException;
import com.proyecto.servicios.service.auth.SesionExpiradaException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(ClienteExceptionHandler.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @Test
    void loginRetornaChallengeSinCrearSesionAntesDelCodigo() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setCorreo("admin@banco.com");
        req.setPassword("Admin123!");

        LoginResponse resp = LoginResponse.builder()
                .correo("admin@banco.com")
                .nombre("Administrador")
                .requiere2FA(true)
                .challengeToken("challenge-token")
                .correoDestino("ad***@banco.com")
                .mensaje("Se envió un código de verificación.")
                .build();

        when(authService.login(any(LoginRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiere2FA").value(true))
                .andExpect(jsonPath("$.challengeToken").value("challenge-token"))
                .andExpect(jsonPath("$.correo").value("admin@banco.com"))
                .andExpect(jsonPath("$.correoDestino").value("ad***@banco.com"));
    }

    @Test
    void verificarLogin2FARetornaSesionSoloTrasCodigoValido() throws Exception {
        LoginResponse response = LoginResponse.builder()
                .token("session-token")
                .correo("admin@banco.com")
                .nombre("Administrador")
                .tiempoInactividadMinutos(5)
                .build();
        when(authService.verificarLogin2FA("challenge-token", "123456")).thenReturn(response);

        mockMvc.perform(post("/auth/login/verificar-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeToken\":\"challenge-token\",\"codigo\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("session-token"));
    }

    @Test
    void loginRetorna401ConAlertaCuandoCorreoYPasswordSonDistintos() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setCorreo("admin@banco.com");
        req.setPassword("Erronea!");

        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new CredencialesInvalidasException(
                        "Alerta: El correo y la contraseña son distintos a los registrados. Verifique sus credenciales."));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value(
                        "Alerta: El correo y la contraseña son distintos a los registrados. Verifique sus credenciales."));
    }

    @Test
    void validarSesionRetorna200CuandoSesionEstaActiva() throws Exception {
        SesionEstadoResponse resp = SesionEstadoResponse.builder()
                .activa(true)
                .correo("admin@banco.com")
                .segundosRestantes(300L)
                .mensaje("Sesión activa. Temporizador de inactividad de 5 minutos reiniciado.")
                .build();

        when(authService.validarSesion("Bearer token-valido")).thenReturn(resp);

        mockMvc.perform(get("/auth/validar-sesion")
                        .header("Authorization", "Bearer token-valido"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activa").value(true))
                .andExpect(jsonPath("$.segundosRestantes").value(300));
    }

    @Test
    void validarSesionRetorna401ConAlertaCierreAutomaticoTrasSuperarCincoMinutos() throws Exception {
        when(authService.validarSesion(eq("token-expirado")))
                .thenThrow(new SesionExpiradaException(
                        "Alerta: Sesión cerrada automáticamente por inactividad tras superar 5 minutos. Inicie sesión nuevamente."));

        mockMvc.perform(get("/auth/validar-sesion")
                        .header("Authorization", "token-expirado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value(
                        "Alerta: Sesión cerrada automáticamente por inactividad tras superar 5 minutos. Inicie sesión nuevamente."));
    }

    @Test
    void logoutRetorna200() throws Exception {
        doNothing().when(authService).logout(any());

        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer token-logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Sesión cerrada correctamente"));
    }

    @Test
    void solicitarRecuperacionPasswordRetornaTotpSecretYQrUrl() throws Exception {
        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest req =
                new com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest("usuario@gmail.com");

        com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordResponse resp =
                com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordResponse.builder()
                        .correo("usuario@gmail.com")
                        .totpSecret("JBSWY3DPEHPK3PXP")
                        .totpQrUrl("https://api.qrserver.com/v1/create-qr-code/?size=200x200&data=otpauth")
                        .totpUri("otpauth://totp/BancoIntegrador:usuario@gmail.com?secret=JBSWY3DPEHPK3PXP")
                        .codigoEnviadoCorreo(true)
                        .mensaje("Doble Factor de Autenticación listo.")
                        .build();

        when(authService.solicitarRecuperacionPassword(any())).thenReturn(resp);

        mockMvc.perform(post("/auth/recuperar-password/solicitar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("usuario@gmail.com"))
                .andExpect(jsonPath("$.totpSecret").value("JBSWY3DPEHPK3PXP"))
                .andExpect(jsonPath("$.codigoEnviadoCorreo").value(true));
    }

    @Test
    void verificar2FARecuperacionRetornaToken() throws Exception {
        com.proyecto.servicios.model.auth.Verificar2FARecuperacionRequest req =
                new com.proyecto.servicios.model.auth.Verificar2FARecuperacionRequest("usuario@gmail.com", "123456");

        com.proyecto.servicios.model.auth.Verificar2FARecuperacionResponse resp =
                com.proyecto.servicios.model.auth.Verificar2FARecuperacionResponse.builder()
                        .valido(true)
                        .tokenRecuperacion("token-uuid-recuperacion")
                        .correo("usuario@gmail.com")
                        .mensaje("Doble factor 2FA verificado exitosamente.")
                        .build();

        when(authService.verificar2FARecuperacion(any())).thenReturn(resp);

        mockMvc.perform(post("/auth/recuperar-password/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valido").value(true))
                .andExpect(jsonPath("$.tokenRecuperacion").value("token-uuid-recuperacion"));
    }

    @Test
    void cambiarPasswordRecuperacionActualizaContrasena() throws Exception {
        com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest req =
                new com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest("usuario@gmail.com", "token-uuid-recuperacion", "NuevaPass123!");

        when(authService.cambiarPasswordRecuperacion(any()))
                .thenReturn(java.util.Map.of("exito", true, "mensaje", "Tu contraseña ha sido restablecida exitosamente."));

        mockMvc.perform(post("/auth/recuperar-password/cambiar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exito").value(true));
    }
}
