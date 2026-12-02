package com.proyecto.servicios.controller.clientes;

import com.proyecto.servicios.model.clientes.CuentaResponse;
import com.proyecto.servicios.model.clientes.GuardarTarjetaRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoResponse;
import com.proyecto.servicios.model.clientes.SaldoResponse;
import com.proyecto.servicios.model.clientes.TarjetaGuardadaResponse;
import com.proyecto.servicios.service.clientes.CuentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/cuentas")
@Tag(name = "Cuentas", description = "Operaciones de consulta y recarga sobre cuentas bancarias")
public class CuentaController {

    private final CuentaService cuentaService;

    public CuentaController(CuentaService cuentaService) {
        this.cuentaService = cuentaService;
    }

    @GetMapping("/{numeroCuenta}")
    @Operation(summary = "Consultar cuenta por número de cuenta",
               description = "Retorna la información bancaria asociada al número de cuenta especificado.")
    public CuentaResponse buscarPorNumeroCuenta(@PathVariable String numeroCuenta) {
        return cuentaService.buscarPorNumeroCuenta(numeroCuenta);
    }

    @GetMapping("/{numeroCuenta}/saldo")
    @Operation(summary = "Consultar saldo de una cuenta",
               description = "Retorna el saldo disponible y número de la cuenta bancaria.")
    public SaldoResponse consultarSaldo(@PathVariable String numeroCuenta) {
        return cuentaService.consultarSaldo(numeroCuenta);
    }

    @PostMapping("/{numeroCuenta}/recargar")
    @Operation(summary = "Recargar saldo con tarjeta",
               description = "Acredita saldo a la cuenta bancaria con tarjeta nueva o guardada y envía confirmación por correo.")
    public RecargarSaldoResponse recargarSaldo(@PathVariable String numeroCuenta,
                                               @RequestBody RecargarSaldoRequest request) {
        return cuentaService.recargarSaldo(numeroCuenta, request);
    }

    @GetMapping("/{numeroCuenta}/tarjetas")
    @Operation(summary = "Listar tarjetas guardadas de una cuenta",
               description = "Retorna las tarjetas guardadas vinculadas a la cuenta bancaria.")
    public List<TarjetaGuardadaResponse> listarTarjetas(@PathVariable String numeroCuenta) {
        return cuentaService.listarTarjetas(numeroCuenta);
    }

    @PostMapping("/{numeroCuenta}/tarjetas")
    @Operation(summary = "Guardar una tarjeta nueva",
               description = "Valida y registra una tarjeta para futuras recargas de saldo.")
    public TarjetaGuardadaResponse guardarTarjeta(@PathVariable String numeroCuenta,
                                                  @RequestBody GuardarTarjetaRequest request) {
        return cuentaService.guardarTarjeta(numeroCuenta, request);
    }

    @DeleteMapping("/{numeroCuenta}/tarjetas/{tarjetaId}")
    @Operation(summary = "Eliminar una tarjeta guardada",
               description = "Elimina la tarjeta guardada especificada de la cuenta bancaria.")
    public ResponseEntity<Map<String, Object>> eliminarTarjeta(@PathVariable String numeroCuenta,
                                                               @PathVariable Long tarjetaId) {
        cuentaService.eliminarTarjeta(numeroCuenta, tarjetaId);
        return ResponseEntity.ok(Map.of("eliminada", true, "mensaje", "Tarjeta eliminada correctamente."));
    }

    @GetMapping("/activas")
    @Operation(summary = "Consultar cuentas activas",
               description = "Lista todas las cuentas bancarias con estatus ACTIVA.")
    public List<CuentaResponse> listarCuentasActivas() {
        return cuentaService.listarCuentasActivas();
    }
}
