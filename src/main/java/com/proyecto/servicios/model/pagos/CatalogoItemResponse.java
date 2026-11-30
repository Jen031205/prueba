package com.proyecto.servicios.model.pagos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CatalogoItemResponse {

    private Integer id;
    private Integer idProducto;
    private Integer idServicio;
    private Integer idCatTipoServicio;
    private String servicio;
    private String producto;
    private String categoria;
    private BigDecimal precio;
    private String tipoReferencia;
    private Boolean hasDigitoVerificador;
    private String leyenda;
    private String logoUrl;
    private String placeholderReferencia;
    private Integer longitudMinima;
    private Integer longitudMaxima;
}

