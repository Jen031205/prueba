package com.proyecto.servicios.model.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VerificarCodigoAuthRequest {

    @NotBlank(message = "El token de verificación es obligatorio")
    @Size(max = 36, message = "El token de verificación no es válido")
    private String challengeToken;

    @NotBlank(message = "El código de verificación es obligatorio")
    @Pattern(regexp = "^\\d{6}$", message = "El código debe contener exactamente 6 dígitos")
    private String codigo;
}
