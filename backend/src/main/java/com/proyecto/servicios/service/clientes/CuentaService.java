package com.proyecto.servicios.service.clientes;

import com.proyecto.servicios.model.clientes.CuentaResponse;
import com.proyecto.servicios.model.clientes.GuardarTarjetaRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoResponse;
import com.proyecto.servicios.model.clientes.SaldoResponse;
import com.proyecto.servicios.model.clientes.TarjetaGuardadaResponse;

import java.util.List;

public interface CuentaService {
    CuentaResponse buscarPorNumeroCuenta(String numeroCuenta);
    SaldoResponse consultarSaldo(String numeroCuenta);
    List<CuentaResponse> listarCuentasActivas();
    RecargarSaldoResponse recargarSaldo(String numeroCuenta, RecargarSaldoRequest request);
    List<TarjetaGuardadaResponse> listarTarjetas(String numeroCuenta);
    TarjetaGuardadaResponse guardarTarjeta(String numeroCuenta, GuardarTarjetaRequest request);
    void eliminarTarjeta(String numeroCuenta, Long tarjetaId);
}
