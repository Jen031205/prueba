package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.model.pagos.Solicitar2FAResponse;

import java.math.BigDecimal;

public interface DobleAutenticacionService {

    Solicitar2FAResponse generarYEnviarCodigo(Cliente cliente);

    boolean validarCodigo(Long clienteId, String codigo);

    java.util.Map<String, String> obtenerConfiguracionGoogleAuth(Cliente cliente);

    void enviarComprobantePago(Cliente cliente, String folioTransaccion, BigDecimal monto,
                               String referencia, String numeroCuenta, BigDecimal nuevoSaldo);

    void enviarComprobantePago(Cliente cliente, String correoAlternativo, String folioTransaccion,
                               String numeroAutorizacion, String numeroVerificacion,
                               String servicio, String producto,
                               BigDecimal monto, String referencia, String numeroCuenta, BigDecimal nuevoSaldo);

    void enviarNotificacionRechazoPago(Cliente cliente, String correoAlternativo, String folioTransaccion,
                                       String motivoRechazo, String codigoError,
                                       String servicio, String producto,
                                       BigDecimal monto, String referencia, String numeroCuenta);

    void enviarNotificacionRechazoPago(Cliente cliente, String correoAlternativo, String folioTransaccion,
                                       String numeroAutorizacion, String numeroVerificacion,
                                       String motivoRechazo, String codigoError,
                                       String servicio, String producto,
                                       BigDecimal monto, String referencia, String numeroCuenta,
                                       String upc, String leyenda);

    boolean enviarCodigoRecuperacionPassword(String correo, String nombre, String codigo);

    boolean enviarCodigoAutenticacion(String correo, String nombre, String codigo, String proposito);

    boolean enviarConfirmacionRecargaSaldo(Cliente cliente, String correoAlternativo, String folioRecarga,
                                           BigDecimal montoRecargado, String ultimos4Tarjeta,
                                           String numeroCuenta, BigDecimal nuevoSaldo);
}
