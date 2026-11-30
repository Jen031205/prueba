package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.model.pagos.CatalogoItemResponse;
import com.proyecto.servicios.model.pagos.PagoCompraRequest;
import com.proyecto.servicios.model.pagos.PagoCompraResponse;
import com.proyecto.servicios.model.pagos.Solicitar2FARequest;
import com.proyecto.servicios.model.pagos.Solicitar2FAResponse;
import com.proyecto.servicios.model.pagos.TransaccionPagoResponse;
import com.proyecto.servicios.model.pagos.ValidacionReferenciaRequest;
import com.proyecto.servicios.model.pagos.ValidacionReferenciaResponse;

import java.util.List;

public interface PagoService {

    PagoCompraResponse procesarPago(PagoCompraRequest request);

    Solicitar2FAResponse solicitarDobleAutenticacion(Solicitar2FARequest request);

    java.util.Map<String, String> obtenerConfiguracionGoogleAuth(Long clienteId, String correo);

    ValidacionReferenciaResponse validarReferencia(ValidacionReferenciaRequest request);

    List<TransaccionPagoResponse> obtenerHistorial(Long clienteId, String numeroCuenta);

    TransaccionPagoResponse obtenerDetalleTransaccion(String folio);

    List<CatalogoItemResponse> obtenerCatalogoEnriquecido();
}
