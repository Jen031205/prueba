package com.proyecto.servicios.model.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SolicitarRecuperacionPasswordResponse {
    private String correo;
    private String totpSecret;
    private String totpQrUrl;
    private String totpUri;
    private boolean codigoEnviadoCorreo;
    private String mensaje;
}
