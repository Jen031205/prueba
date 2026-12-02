package com.proyecto.servicios.entity.sf.clientes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "tarjetas_guardadas")
@Getter
@Setter
@NoArgsConstructor
public class TarjetaGuardada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Column(name = "numero_cuenta", nullable = false, length = 16)
    private String numeroCuenta;

    @Column(name = "ultimos_4", nullable = false, length = 4)
    private String ultimos4;

    @Column(name = "marca", nullable = false, length = 20)
    private String marca;

    @Column(name = "nombre_titular", nullable = false, length = 120)
    private String nombreTitular;

    @Column(name = "fecha_vencimiento", nullable = false, length = 5)
    private String fechaVencimiento;

    @Column(name = "alias", length = 60)
    private String alias;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;
}
