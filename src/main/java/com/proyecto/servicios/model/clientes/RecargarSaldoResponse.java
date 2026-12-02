package com.proyecto.servicios.model.clientes;

import java.math.BigDecimal;

public class RecargarSaldoResponse {

    private String numeroCuenta;
    private BigDecimal montoRecargado;
    private BigDecimal nuevoSaldo;
    private String ultimos4Tarjeta;
    private String folioRecarga;
    private boolean correoEnviado;
    private String mensaje;

    public RecargarSaldoResponse() {
    }

    public RecargarSaldoResponse(String numeroCuenta, BigDecimal montoRecargado, BigDecimal nuevoSaldo,
                                 String ultimos4Tarjeta, String folioRecarga, boolean correoEnviado, String mensaje) {
        this.numeroCuenta = numeroCuenta;
        this.montoRecargado = montoRecargado;
        this.nuevoSaldo = nuevoSaldo;
        this.ultimos4Tarjeta = ultimos4Tarjeta;
        this.folioRecarga = folioRecarga;
        this.correoEnviado = correoEnviado;
        this.mensaje = mensaje;
    }

    public String getNumeroCuenta() {
        return numeroCuenta;
    }

    public void setNumeroCuenta(String numeroCuenta) {
        this.numeroCuenta = numeroCuenta;
    }

    public BigDecimal getMontoRecargado() {
        return montoRecargado;
    }

    public void setMontoRecargado(BigDecimal montoRecargado) {
        this.montoRecargado = montoRecargado;
    }

    public BigDecimal getNuevoSaldo() {
        return nuevoSaldo;
    }

    public void setNuevoSaldo(BigDecimal nuevoSaldo) {
        this.nuevoSaldo = nuevoSaldo;
    }

    public String getUltimos4Tarjeta() {
        return ultimos4Tarjeta;
    }

    public void setUltimos4Tarjeta(String ultimos4Tarjeta) {
        this.ultimos4Tarjeta = ultimos4Tarjeta;
    }

    public String getFolioRecarga() {
        return folioRecarga;
    }

    public void setFolioRecarga(String folioRecarga) {
        this.folioRecarga = folioRecarga;
    }

    public boolean isCorreoEnviado() {
        return correoEnviado;
    }

    public void setCorreoEnviado(boolean correoEnviado) {
        this.correoEnviado = correoEnviado;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }
}
