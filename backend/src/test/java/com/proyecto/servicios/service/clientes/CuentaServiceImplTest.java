package com.proyecto.servicios.service.clientes;

import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.entity.sf.clientes.Cuenta;
import com.proyecto.servicios.entity.sf.clientes.TarjetaGuardada;
import com.proyecto.servicios.model.clientes.GuardarTarjetaRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoResponse;
import com.proyecto.servicios.model.clientes.TarjetaGuardadaResponse;
import com.proyecto.servicios.repositorys.sf.clientes.CuentaRepository;
import com.proyecto.servicios.repositorys.sf.clientes.TarjetaGuardadaRepository;
import com.proyecto.servicios.service.pagos.DobleAutenticacionService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CuentaServiceImplTest {

    @Test
    void recargarSaldoActualizaSaldoYEnviaCorreoConfirmacion() {
        CuentaRepository cuentaRepository = mock(CuentaRepository.class);
        DobleAutenticacionService dobleAuth = mock(DobleAutenticacionService.class);
        CuentaServiceImpl service = new CuentaServiceImpl(cuentaRepository, dobleAuth);

        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setNombre("Ana");
        cliente.setCorreoElectronico("ana@gmail.com");

        Cuenta cuenta = new Cuenta();
        cuenta.setNumeroCuenta("4000123456789012");
        cuenta.setSaldo(new BigDecimal("0.00"));
        cuenta.setEstatus("ACTIVA");
        cuenta.setCliente(cliente);

        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(cuentaRepository.save(any(Cuenta.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dobleAuth.enviarConfirmacionRecargaSaldo(
                eq(cliente), any(), anyString(), eq(new BigDecimal("500.00")),
                eq("4242"), eq("4000123456789012"), eq(new BigDecimal("500.00"))))
                .thenReturn(true);

        RecargarSaldoRequest req = new RecargarSaldoRequest();
        req.setMonto(new BigDecimal("500"));
        req.setNumeroTarjeta("4242 4242 4242 4242");
        req.setNombreTitular("Ana Lopez");
        req.setFechaVencimiento("12/29");
        req.setCvv("123");

        RecargarSaldoResponse resp = service.recargarSaldo("4000123456789012", req);

        assertEquals(new BigDecimal("500.00"), resp.getMontoRecargado());
        assertEquals(new BigDecimal("500.00"), resp.getNuevoSaldo());
        assertEquals("4242", resp.getUltimos4Tarjeta());
        assertTrue(resp.isCorreoEnviado());
        assertEquals(new BigDecimal("500.00"), cuenta.getSaldo());
        verify(dobleAuth).enviarConfirmacionRecargaSaldo(
                eq(cliente), any(), anyString(), eq(new BigDecimal("500.00")),
                eq("4242"), eq("4000123456789012"), eq(new BigDecimal("500.00")));
    }

    @Test
    void recargarSaldoRechazaTarjetaInvalida() {
        CuentaRepository cuentaRepository = mock(CuentaRepository.class);
        CuentaServiceImpl service = new CuentaServiceImpl(cuentaRepository);

        Cuenta cuenta = new Cuenta();
        cuenta.setNumeroCuenta("4000123456789012");
        cuenta.setSaldo(new BigDecimal("0.00"));
        cuenta.setEstatus("ACTIVA");

        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));

        RecargarSaldoRequest req = new RecargarSaldoRequest();
        req.setMonto(new BigDecimal("200"));
        req.setNumeroTarjeta("1234");
        req.setNombreTitular("Ana Lopez");
        req.setFechaVencimiento("12/29");
        req.setCvv("123");

        assertThrows(ErrorValidacionException.class, () -> service.recargarSaldo("4000123456789012", req));
    }

    @Test
    void recargarSaldoRechazaMesInvalidoOTarjetaVencidaYSumaSaldoExistente() {
        CuentaRepository cuentaRepository = mock(CuentaRepository.class);
        CuentaServiceImpl service = new CuentaServiceImpl(cuentaRepository);

        Cuenta cuenta = new Cuenta();
        cuenta.setNumeroCuenta("4000123456789012");
        cuenta.setSaldo(new BigDecimal("500.00"));
        cuenta.setEstatus("ACTIVA");

        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(cuentaRepository.save(any(Cuenta.class))).thenAnswer(inv -> inv.getArgument(0));

        RecargarSaldoRequest mesInvalido = new RecargarSaldoRequest();
        mesInvalido.setMonto(new BigDecimal("250"));
        mesInvalido.setNumeroTarjeta("4242424242424242");
        mesInvalido.setNombreTitular("Ana Lopez");
        mesInvalido.setFechaVencimiento("22/35");
        mesInvalido.setCvv("123");
        assertThrows(ErrorValidacionException.class, () -> service.recargarSaldo("4000123456789012", mesInvalido));

        RecargarSaldoRequest vencida = new RecargarSaldoRequest();
        vencida.setMonto(new BigDecimal("250"));
        vencida.setNumeroTarjeta("4242424242424242");
        vencida.setNombreTitular("Ana Lopez");
        vencida.setFechaVencimiento("01/20");
        vencida.setCvv("123");
        assertThrows(ErrorValidacionException.class, () -> service.recargarSaldo("4000123456789012", vencida));

        RecargarSaldoRequest valida = new RecargarSaldoRequest();
        valida.setMonto(new BigDecimal("250"));
        valida.setNumeroTarjeta("4242424242424242");
        valida.setNombreTitular("Ana Lopez");
        valida.setFechaVencimiento("12/29");
        valida.setCvv("1234");
        RecargarSaldoResponse resp = service.recargarSaldo("4000123456789012", valida);
        assertEquals(new BigDecimal("750.00"), resp.getNuevoSaldo());
        assertEquals(new BigDecimal("750.00"), cuenta.getSaldo());
    }

    @Test
    void guardaTarjetaAutomaticamenteYPermiteRecargarConTarjetaGuardada() {
        CuentaRepository cuentaRepository = mock(CuentaRepository.class);
        DobleAutenticacionService dobleAuth = mock(DobleAutenticacionService.class);
        TarjetaGuardadaRepository tarjetaRepo = mock(TarjetaGuardadaRepository.class);
        CuentaServiceImpl service = new CuentaServiceImpl(cuentaRepository, dobleAuth, tarjetaRepo);

        Cliente cliente = new Cliente();
        cliente.setId(5L);
        cliente.setNombre("Ana");
        cliente.setCorreoElectronico("ana@gmail.com");

        Cuenta cuenta = new Cuenta();
        cuenta.setNumeroCuenta("4000123456789012");
        cuenta.setSaldo(new BigDecimal("100.00"));
        cuenta.setEstatus("ACTIVA");
        cuenta.setCliente(cliente);

        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(cuentaRepository.save(any(Cuenta.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tarjetaRepo.findFirstByNumeroCuentaAndUltimos4AndFechaVencimiento("4000123456789012", "5598", "12/29"))
                .thenReturn(Optional.empty());
        when(tarjetaRepo.save(any(TarjetaGuardada.class))).thenAnswer(inv -> {
            TarjetaGuardada t = inv.getArgument(0);
            t.setId(77L);
            return t;
        });

        GuardarTarjetaRequest guardarReq = new GuardarTarjetaRequest();
        guardarReq.setNumeroTarjeta("4152 3133 4510 5598");
        guardarReq.setNombreTitular("Ana Lopez");
        guardarReq.setFechaVencimiento("12/29");
        guardarReq.setAlias("Débito Principal");

        TarjetaGuardadaResponse saved = service.guardarTarjeta("4000123456789012", guardarReq);
        assertEquals(77L, saved.getId());
        assertEquals("Visa", saved.getMarca());
        assertEquals("5598", saved.getUltimos4());

        TarjetaGuardada entityGuardada = new TarjetaGuardada();
        entityGuardada.setId(77L);
        entityGuardada.setNumeroCuenta("4000123456789012");
        entityGuardada.setUltimos4("5598");
        entityGuardada.setMarca("Visa");
        entityGuardada.setNombreTitular("Ana Lopez");
        entityGuardada.setFechaVencimiento("12/29");
        when(tarjetaRepo.findByIdAndNumeroCuenta(77L, "4000123456789012")).thenReturn(Optional.of(entityGuardada));

        RecargarSaldoRequest recargaConGuardada = new RecargarSaldoRequest();
        recargaConGuardada.setTarjetaId(77L);
        recargaConGuardada.setMonto(new BigDecimal("300.00"));
        recargaConGuardada.setCvv("123");

        RecargarSaldoResponse resp = service.recargarSaldo("4000123456789012", recargaConGuardada);
        assertEquals(new BigDecimal("400.00"), resp.getNuevoSaldo());
        assertEquals("5598", resp.getUltimos4Tarjeta());
    }
}
