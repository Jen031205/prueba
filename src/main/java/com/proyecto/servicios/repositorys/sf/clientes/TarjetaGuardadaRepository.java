package com.proyecto.servicios.repositorys.sf.clientes;

import com.proyecto.servicios.entity.sf.clientes.TarjetaGuardada;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TarjetaGuardadaRepository extends JpaRepository<TarjetaGuardada, Long> {

    List<TarjetaGuardada> findByNumeroCuentaOrderByFechaCreacionDesc(String numeroCuenta);

    Optional<TarjetaGuardada> findFirstByNumeroCuentaAndUltimos4AndFechaVencimiento(
            String numeroCuenta, String ultimos4, String fechaVencimiento);

    Optional<TarjetaGuardada> findByIdAndNumeroCuenta(Long id, String numeroCuenta);
}
