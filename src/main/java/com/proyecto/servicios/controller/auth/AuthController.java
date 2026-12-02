package com.proyecto.servicios.controller.auth;

import com.proyecto.servicios.entity.sf.Usuario;
import com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.LoginResponse;
import com.proyecto.servicios.model.auth.RegistroUsuarioRequest;
import com.proyecto.servicios.model.auth.SesionEstadoResponse;
import com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest;
import com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordResponse;
import com.proyecto.servicios.model.auth.Verificar2FARecuperacionRequest;
import com.proyecto.servicios.model.auth.Verificar2FARecuperacionResponse;
import com.proyecto.servicios.model.auth.VerificarCodigoAuthRequest;
import com.proyecto.servicios.service.auth.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticación y Login", description = "Inicio de sesión con validación de credenciales y timeout de inactividad de 5 minutos en base de datos")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión (Login)",
               description = "Valida correo y contraseña y envía un código de verificación. La sesión se crea únicamente después de validar ese código.")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/login/verificar-2fa")
    @Operation(summary = "Completar el inicio de sesión con un código enviado por correo")
    public ResponseEntity<LoginResponse> verificarLogin2FA(@Valid @RequestBody VerificarCodigoAuthRequest request) {
        return ResponseEntity.ok(authService.verificarLogin2FA(request.getChallengeToken(), request.getCodigo()));
    }

    @GetMapping("/validar-sesion")
    @Operation(summary = "Validar estado de sesión y reiniciar timeout de 5 minutos",
               description = "Verifica si la sesión sigue activa. Si han transcurrido más de 5 minutos sin actividad, se cierra automáticamente y retorna alerta HTTP 401. Si está activa, reinicia el temporizador de 5 minutos.")
    public ResponseEntity<SesionEstadoResponse> validarSesion(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(value = "token", required = false) String tokenParam) {
        String token = (authHeader != null && !authHeader.isBlank()) ? authHeader : tokenParam;
        return ResponseEntity.ok(authService.validarSesion(token));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión manualmente",
               description = "Invalida la sesión activa en la base de datos.")
    public ResponseEntity<Map<String, String>> logout(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(value = "token", required = false) String tokenParam) {
        String token = (authHeader != null && !authHeader.isBlank()) ? authHeader : tokenParam;
        authService.logout(token);
        return ResponseEntity.ok(Map.of("mensaje", "Sesión cerrada correctamente"));
    }

    @GetMapping("/verificar-correo")
    @Operation(summary = "Verificar disponibilidad y validez del dominio de correo electrónico",
               description = "Retorna alerta si un correo tiene dominio inválido (letras/números al azar) o si ya está registrado en uso.")
    public ResponseEntity<Map<String, Object>> verificarCorreo(@RequestParam("correo") String correo) {
        String normalizado = correo != null ? correo.trim() : "";
        boolean dominioValido = com.proyecto.servicios.util.EmailValidator.esDominioValido(normalizado);
        if (!dominioValido) {
            String errorMsg = com.proyecto.servicios.util.EmailValidator.obtenerMensajeError(normalizado);
            return ResponseEntity.ok(Map.of(
                    "correo", normalizado,
                    "enUso", false,
                    "valido", false,
                    "mensaje", "Alerta: " + errorMsg
            ));
        }

        boolean enUso = authService.correoEnUso(normalizado);
        return ResponseEntity.ok(Map.of(
                "correo", normalizado,
                "enUso", enUso,
                "valido", true,
                "mensaje", enUso ? "Alerta: Ya existe un usuario registrado con el correo: " + normalizado : "Correo disponible y dominio válido"
        ));
    }

    @PostMapping("/registro")
    @Operation(summary = "Registrar nuevo usuario",
               description = "Envía un código al correo indicado. La cuenta se crea solamente después de verificarlo.")
    public ResponseEntity<Map<String, Object>> registrar(@Valid @RequestBody RegistroUsuarioRequest request) {
        return ResponseEntity.accepted().body(authService.iniciarRegistro(request));
    }

    @PostMapping("/registro/verificar")
    @Operation(summary = "Verificar el correo y activar la cuenta (retorna QR único para Google Authenticator)")
    public ResponseEntity<Map<String, Object>> verificarRegistro(@Valid @RequestBody VerificarCodigoAuthRequest request) {
        Usuario usuario = authService.verificarRegistro(request.getChallengeToken(), request.getCodigo());
        Map<String, String> totp = authService.obtenerDatosEnrolamientoTotp(usuario);
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("mensaje", "Correo verificado y usuario registrado exitosamente. Vincula Google Authenticator con el QR único.");
        body.put("id", usuario.getId());
        body.put("correo", usuario.getCorreo());
        body.put("nombre", usuario.getNombre());
        if (totp != null && !totp.isEmpty()) {
            body.putAll(totp);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PostMapping("/recuperar-password/solicitar")
    @Operation(summary = "Solicitar recuperación de contraseña (2FA)",
               description = "Inicia el proceso de recuperación de contraseña. Genera clave secreta y código QR para Google Authenticator y despacha código alternativo por correo.")
    public ResponseEntity<SolicitarRecuperacionPasswordResponse> solicitarRecuperacionPassword(
            @Valid @RequestBody SolicitarRecuperacionPasswordRequest request) {
        return ResponseEntity.ok(authService.solicitarRecuperacionPassword(request));
    }

    @PostMapping("/recuperar-password/verificar")
    @Operation(summary = "Verificar código 2FA para recuperación de contraseña",
               description = "Valida el código de 6 dígitos ingresado contra Google Authenticator (TOTP) o código de correo. Si es válido, genera un token temporal de restablecimiento.")
    public ResponseEntity<Verificar2FARecuperacionResponse> verificar2FARecuperacion(
            @Valid @RequestBody Verificar2FARecuperacionRequest request) {
        return ResponseEntity.ok(authService.verificar2FARecuperacion(request));
    }

    @PostMapping("/recuperar-password/cambiar")
    @Operation(summary = "Cambiar contraseña con token de recuperación verificado con 2FA",
               description = "Actualiza la contraseña del usuario tras haber validado exitosamente el código de Google Authenticator.")
    public ResponseEntity<Map<String, Object>> cambiarPasswordRecuperacion(
            @Valid @RequestBody CambiarPasswordRecuperacionRequest request) {
        return ResponseEntity.ok(authService.cambiarPasswordRecuperacion(request));
    }
}
