package com.proyecto.servicios.controller.pagos;

import com.proyecto.servicios.model.pagos.CatalogoItemResponse;
import com.proyecto.servicios.model.pagos.PagoCompraRequest;
import com.proyecto.servicios.model.pagos.PagoCompraResponse;
import com.proyecto.servicios.model.pagos.Solicitar2FARequest;
import com.proyecto.servicios.model.pagos.Solicitar2FAResponse;
import com.proyecto.servicios.model.pagos.TransaccionPagoResponse;
import com.proyecto.servicios.model.pagos.ValidacionReferenciaRequest;
import com.proyecto.servicios.model.pagos.ValidacionReferenciaResponse;
import com.proyecto.servicios.service.pagos.PagoService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/pagos")
public class PagoController {

    private final PagoService pagoService;

    public PagoController(PagoService pagoService) {
        this.pagoService = pagoService;
    }

    @PostMapping
    public ResponseEntity<PagoCompraResponse> procesarPago(@Valid @RequestBody PagoCompraRequest request) {
        PagoCompraResponse response = pagoService.procesarPago(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/solicitar-2fa")
    public ResponseEntity<Solicitar2FAResponse> solicitar2FA(@Valid @RequestBody Solicitar2FARequest request) {
        Solicitar2FAResponse response = pagoService.solicitarDobleAutenticacion(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/configuracion-2fa")
    public ResponseEntity<java.util.Map<String, String>> obtenerConfiguracion2FA(
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) String correo) {
        return ResponseEntity.ok(pagoService.obtenerConfiguracionGoogleAuth(clienteId, correo));
    }

    @PostMapping("/validar-referencia")
    public ResponseEntity<ValidacionReferenciaResponse> validarReferencia(@Valid @RequestBody ValidacionReferenciaRequest request) {
        ValidacionReferenciaResponse response = pagoService.validarReferencia(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/historial")
    public ResponseEntity<List<TransaccionPagoResponse>> obtenerHistorial(
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) String numeroCuenta) {
        List<TransaccionPagoResponse> historial = pagoService.obtenerHistorial(clienteId, numeroCuenta);
        return ResponseEntity.ok(historial);
    }

    @GetMapping("/historial/{folio}")
    public ResponseEntity<TransaccionPagoResponse> obtenerDetalleTransaccion(@PathVariable String folio) {
        TransaccionPagoResponse detalle = pagoService.obtenerDetalleTransaccion(folio);
        return ResponseEntity.ok(detalle);
    }

    @GetMapping("/catalogo")
    public ResponseEntity<List<CatalogoItemResponse>> obtenerCatalogo() {
        List<CatalogoItemResponse> catalogo = pagoService.obtenerCatalogoEnriquecido();
        return ResponseEntity.ok(catalogo);
    }
}
