package com.proyecto.servicios.model.clientes;

import java.time.LocalDateTime;

public class TarjetaGuardadaResponse {

    private Long id;
    private String numeroCuenta;
    private String ultimos4;
    private String marca;
    private String nombreTitular;
    private String fechaVencimiento;
    private String alias;
    private LocalDateTime fechaCreacion;

    public TarjetaGuardadaResponse() {
    }

    public TarjetaGuardadaResponse(Long id, String numeroCuenta, String ultimos4, String marca,
                                   String nombreTitular, String fechaVencimiento, String alias,
                                   LocalDateTime fechaCreacion) {
        this.id = id;
        this.numeroCuenta = numeroCuenta;
        this.ultimos4 = ultimos4;
        this.marca = marca;
        this.nombreTitular = nombreTitular;
        this.fechaVencimiento = fechaVencimiento;
        this.alias = alias;
        this.fechaCreacion = fechaCreacion;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNumeroCuenta() {
        return numeroCuenta;
    }

    public void setNumeroCuenta(String numeroCuenta) {
        this.numeroCuenta = numeroCuenta;
    }

    public String getUltimos4() {
        return ultimos4;
    }

    public void setUltimos4(String ultimos4) {
        this.ultimos4 = ultimos4;
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = marca;
    }

    public String getNombreTitular() {
        return nombreTitular;
    }

    public void setNombreTitular(String nombreTitular) {
        this.nombreTitular = nombreTitular;
    }

    public String getFechaVencimiento() {
        return fechaVencimiento;
    }

    public void setFechaVencimiento(String fechaVencimiento) {
        this.fechaVencimiento = fechaVencimiento;
    }

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }
}
