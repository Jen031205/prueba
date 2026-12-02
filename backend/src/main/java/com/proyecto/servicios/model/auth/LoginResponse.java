package com.proyecto.servicios.model.auth;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class LoginResponse {
    private String token;
    private String correo;
    private String nombre;
    private Long clienteId;
    private String numeroCuenta;
    private BigDecimal saldo;
    private LocalDateTime fechaInicio;
    private LocalDateTime fechaExpiracion;
    private int tiempoInactividadMinutos;
    private String mensaje;
    private boolean requiere2FA;
    private String paso2FA;
    private String challengeToken;
    private String correoDestino;
    private String totpSecret;
    private String totpQrUrl;
    private String totpUri;

    public LoginResponse() {
    }

    public LoginResponse(String token, String correo, String nombre, LocalDateTime fechaInicio,
                         LocalDateTime fechaExpiracion, int tiempoInactividadMinutos, String mensaje) {
        this.token = token;
        this.correo = correo;
        this.nombre = nombre;
        this.fechaInicio = fechaInicio;
        this.fechaExpiracion = fechaExpiracion;
        this.tiempoInactividadMinutos = tiempoInactividadMinutos;
        this.mensaje = mensaje;
    }

    public LoginResponse(String token, String correo, String nombre, Long clienteId,
                         String numeroCuenta, BigDecimal saldo, LocalDateTime fechaInicio,
                         LocalDateTime fechaExpiracion, int tiempoInactividadMinutos, String mensaje) {
        this.token = token;
        this.correo = correo;
        this.nombre = nombre;
        this.clienteId = clienteId;
        this.numeroCuenta = numeroCuenta;
        this.saldo = saldo;
        this.fechaInicio = fechaInicio;
        this.fechaExpiracion = fechaExpiracion;
        this.tiempoInactividadMinutos = tiempoInactividadMinutos;
        this.mensaje = mensaje;
    }

    public static LoginResponseBuilder builder() {
        return new LoginResponseBuilder();
    }

    public static class LoginResponseBuilder {
        private String token;
        private String correo;
        private String nombre;
        private Long clienteId;
        private String numeroCuenta;
        private BigDecimal saldo;
        private LocalDateTime fechaInicio;
        private LocalDateTime fechaExpiracion;
        private int tiempoInactividadMinutos;
        private String mensaje;
        private boolean requiere2FA;
        private String paso2FA;
        private String challengeToken;
        private String correoDestino;
        private String totpSecret;
        private String totpQrUrl;
        private String totpUri;

        public LoginResponseBuilder token(String token) {
            this.token = token;
            return this;
        }

        public LoginResponseBuilder correo(String correo) {
            this.correo = correo;
            return this;
        }

        public LoginResponseBuilder nombre(String nombre) {
            this.nombre = nombre;
            return this;
        }

        public LoginResponseBuilder clienteId(Long clienteId) {
            this.clienteId = clienteId;
            return this;
        }

        public LoginResponseBuilder numeroCuenta(String numeroCuenta) {
            this.numeroCuenta = numeroCuenta;
            return this;
        }

        public LoginResponseBuilder saldo(BigDecimal saldo) {
            this.saldo = saldo;
            return this;
        }

        public LoginResponseBuilder fechaInicio(LocalDateTime fechaInicio) {
            this.fechaInicio = fechaInicio;
            return this;
        }

        public LoginResponseBuilder fechaExpiracion(LocalDateTime fechaExpiracion) {
            this.fechaExpiracion = fechaExpiracion;
            return this;
        }

        public LoginResponseBuilder tiempoInactividadMinutos(int tiempoInactividadMinutos) {
            this.tiempoInactividadMinutos = tiempoInactividadMinutos;
            return this;
        }

        public LoginResponseBuilder mensaje(String mensaje) {
            this.mensaje = mensaje;
            return this;
        }

        public LoginResponseBuilder requiere2FA(boolean requiere2FA) {
            this.requiere2FA = requiere2FA;
            return this;
        }

        public LoginResponseBuilder paso2FA(String paso2FA) {
            this.paso2FA = paso2FA;
            return this;
        }

        public LoginResponseBuilder challengeToken(String challengeToken) {
            this.challengeToken = challengeToken;
            return this;
        }

        public LoginResponseBuilder correoDestino(String correoDestino) {
            this.correoDestino = correoDestino;
            return this;
        }

        public LoginResponseBuilder totpSecret(String totpSecret) {
            this.totpSecret = totpSecret;
            return this;
        }

        public LoginResponseBuilder totpQrUrl(String totpQrUrl) {
            this.totpQrUrl = totpQrUrl;
            return this;
        }

        public LoginResponseBuilder totpUri(String totpUri) {
            this.totpUri = totpUri;
            return this;
        }

        public LoginResponse build() {
            LoginResponse response = new LoginResponse(token, correo, nombre, clienteId, numeroCuenta, saldo, fechaInicio, fechaExpiracion, tiempoInactividadMinutos, mensaje);
            response.setRequiere2FA(requiere2FA);
            response.setPaso2FA(paso2FA);
            response.setChallengeToken(challengeToken);
            response.setCorreoDestino(correoDestino);
            response.setTotpSecret(totpSecret);
            response.setTotpQrUrl(totpQrUrl);
            response.setTotpUri(totpUri);
            return response;
        }
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public LocalDateTime getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(LocalDateTime fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public LocalDateTime getFechaExpiracion() {
        return fechaExpiracion;
    }

    public void setFechaExpiracion(LocalDateTime fechaExpiracion) {
        this.fechaExpiracion = fechaExpiracion;
    }

    public int getTiempoInactividadMinutos() {
        return tiempoInactividadMinutos;
    }

    public void setTiempoInactividadMinutos(int tiempoInactividadMinutos) {
        this.tiempoInactividadMinutos = tiempoInactividadMinutos;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }

    public Long getClienteId() {
        return clienteId;
    }

    public void setClienteId(Long clienteId) {
        this.clienteId = clienteId;
    }

    public String getNumeroCuenta() {
        return numeroCuenta;
    }

    public void setNumeroCuenta(String numeroCuenta) {
        this.numeroCuenta = numeroCuenta;
    }

    public BigDecimal getSaldo() {
        return saldo;
    }

    public void setSaldo(BigDecimal saldo) {
        this.saldo = saldo;
    }
}
