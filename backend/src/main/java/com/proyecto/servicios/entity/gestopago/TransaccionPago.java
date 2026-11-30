package com.proyecto.servicios.entity.gestopago;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transacciones_pagos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransaccionPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "folio_transaccion", nullable = false, length = 60)
    private String folioTransaccion;

    @Column(name = "numero_autorizacion", length = 255)
    private String numeroAutorizacion;

    @Column(name = "numero_verificacion", length = 255)
    private String numeroVerificacion;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "numero_cuenta", nullable = false, length = 30)
    private String numeroCuenta;

    @Column(name = "id_servicio")
    private Integer idServicio;

    @Column(name = "id_producto", nullable = false)
    private Integer idProducto;

    @Column(name = "servicio", length = 100)
    private String servicio;

    @Column(name = "producto", length = 255)
    private String producto;

    @Column(name = "monto", nullable = false, precision = 15, scale = 2)
    private BigDecimal monto;

    @Column(name = "telefono", length = 30)
    private String telefono;

    @Column(name = "referencia", nullable = false, length = 120)
    private String referencia;

    @Column(name = "estado", nullable = false, length = 40)
    private String estado; // 'EXITOSA', 'RECHAZADA', 'PENDIENTE_CONCILIACION'

    @Column(name = "mensaje_resultado", length = 255)
    private String mensajeResultado;

    @Column(name = "fecha_hora", length = 50)
    private String fechaHora;

    @Column(name = "saldo_anterior", precision = 15, scale = 2)
    private BigDecimal saldoAnterior;

    @Column(name = "nuevo_saldo", precision = 15, scale = 2)
    private BigDecimal nuevoSaldo;

    @Column(name = "upc", length = 30)
    private String upc;

    @Column(name = "creado_en")
    @Builder.Default
    private LocalDateTime creadoEn = LocalDateTime.now();
}

