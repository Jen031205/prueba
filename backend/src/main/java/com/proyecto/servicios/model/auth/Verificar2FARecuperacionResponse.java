package com.proyecto.servicios.model.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Verificar2FARecuperacionResponse {
    private boolean valido;
    private String tokenRecuperacion;
    private String correo;
    private String mensaje;
}
