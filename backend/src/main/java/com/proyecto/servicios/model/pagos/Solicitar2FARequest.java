package com.proyecto.servicios.model.pagos;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class Solicitar2FARequest {

    @NotNull(message = "El id del cliente es obligatorio")
    @JsonAlias({ "clienteId", "id_cliente", "cliente_id" })
    private Long idCliente;

    @JsonAlias({ "numCuenta", "numeroCuenta", "num_cuenta", "numero_cuenta" })
    private String numCuenta;

    @JsonAlias({ "correo", "correo_electronico", "correoElectronico", "email" })
    private String correo;

    public Solicitar2FARequest() {
    }

    public Solicitar2FARequest(Long idCliente, String numCuenta) {
        this.idCliente = idCliente;
        this.numCuenta = numCuenta;
    }

    public Solicitar2FARequest(Long idCliente, String numCuenta, String correo) {
        this.idCliente = idCliente;
        this.numCuenta = numCuenta;
        this.correo = correo;
    }
}
