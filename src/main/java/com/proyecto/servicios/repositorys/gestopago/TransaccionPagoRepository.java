package com.proyecto.servicios.repositorys.gestopago;

import com.proyecto.servicios.entity.gestopago.TransaccionPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TransaccionPagoRepository extends JpaRepository<TransaccionPago, Long> {

    List<TransaccionPago> findByClienteIdOrderByCreadoEnDesc(Long clienteId);

    List<TransaccionPago> findByNumeroCuentaOrderByCreadoEnDesc(String numeroCuenta);

    Optional<TransaccionPago> findByFolioTransaccion(String folioTransaccion);

    List<TransaccionPago> findAllByOrderByCreadoEnDesc();
}

