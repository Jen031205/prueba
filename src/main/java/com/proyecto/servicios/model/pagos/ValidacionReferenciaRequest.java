package com.proyecto.servicios.model.pagos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class ValidacionReferenciaRequest {

    @NotNull(message = "El id del producto es obligatorio")
    private Integer idProducto;

    private Integer idServicio;

    @NotBlank(message = "La referencia a validar es obligatoria")
    private String referencia;
}

