package com.proyecto.servicios.model.pagos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransaccionPagoResponse {

    private Long id;
    private String folioTransaccion;
    private String numeroAutorizacion;
    private String numeroVerificacion;
    private Long usuarioId;
    private Long clienteId;
    private String numeroCuenta;
    private Integer idServicio;
    private Integer idProducto;
    private String servicio;
    private String producto;
    private BigDecimal monto;
    private String telefono;
    private String referencia;
    private String estado; // 'EXITOSA', 'RECHAZADA', 'PENDIENTE_CONCILIACION'
    private String mensajeResultado;
    private String fechaHora;
    private BigDecimal saldoAnterior;
    private BigDecimal nuevoSaldo;
    private String upc;
    private LocalDateTime creadoEn;
    private String logoUrl;
}
