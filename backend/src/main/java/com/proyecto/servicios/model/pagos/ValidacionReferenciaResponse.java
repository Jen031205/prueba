package com.proyecto.servicios.model.pagos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValidacionReferenciaResponse {

    private boolean valida;
    private String mensaje;
    private String servicio;
    private String producto;
    private String tipoReferenciaEsperada;
    private String formatoRequerido;
    private String referenciaIngresada;
}

