package com.proyecto.servicios.service.clientes;

import com.proyecto.servicios.entity.sf.clientes.Cuenta;
import com.proyecto.servicios.entity.sf.clientes.TarjetaGuardada;
import com.proyecto.servicios.model.clientes.CuentaResponse;
import com.proyecto.servicios.model.clientes.GuardarTarjetaRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoRequest;
import com.proyecto.servicios.model.clientes.RecargarSaldoResponse;
import com.proyecto.servicios.model.clientes.SaldoResponse;
import com.proyecto.servicios.model.clientes.TarjetaGuardadaResponse;
import com.proyecto.servicios.repositorys.sf.clientes.CuentaRepository;
import com.proyecto.servicios.repositorys.sf.clientes.TarjetaGuardadaRepository;
import com.proyecto.servicios.service.pagos.DobleAutenticacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@Service
public class CuentaServiceImpl implements CuentaService {

    private static final String CUENTA_ACTIVA = "ACTIVA";
    private static final BigDecimal MONTO_MINIMO_RECARGA = new BigDecimal("10.00");
    private static final BigDecimal MONTO_MAXIMO_RECARGA = new BigDecimal("50000.00");
    private final CuentaRepository cuentaRepository;
    private final DobleAutenticacionService dobleAutenticacionService;
    private final TarjetaGuardadaRepository tarjetaGuardadaRepository;

    @Autowired
    public CuentaServiceImpl(CuentaRepository cuentaRepository,
                             @Autowired(required = false) DobleAutenticacionService dobleAutenticacionService,
                             @Autowired(required = false) TarjetaGuardadaRepository tarjetaGuardadaRepository) {
        this.cuentaRepository = cuentaRepository;
        this.dobleAutenticacionService = dobleAutenticacionService;
        this.tarjetaGuardadaRepository = tarjetaGuardadaRepository;
    }

    public CuentaServiceImpl(CuentaRepository cuentaRepository, DobleAutenticacionService dobleAutenticacionService) {
        this(cuentaRepository, dobleAutenticacionService, null);
    }

    public CuentaServiceImpl(CuentaRepository cuentaRepository) {
        this(cuentaRepository, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public CuentaResponse buscarPorNumeroCuenta(String numeroCuenta) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException(numeroCuenta));
        return toCuentaResponse(cuenta);
    }

    @Override
    @Transactional(readOnly = true)
    public SaldoResponse consultarSaldo(String numeroCuenta) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException(numeroCuenta));
        return new SaldoResponse(cuenta.getNumeroCuenta(), cuenta.getSaldo());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CuentaResponse> listarCuentasActivas() {
        return cuentaRepository.findByEstatus(CUENTA_ACTIVA).stream()
                .map(this::toCuentaResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TarjetaGuardadaResponse> listarTarjetas(String numeroCuenta) {
        cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException(numeroCuenta));
        if (tarjetaGuardadaRepository == null) {
            return List.of();
        }
        return tarjetaGuardadaRepository.findByNumeroCuentaOrderByFechaCreacionDesc(numeroCuenta).stream()
                .map(this::toTarjetaResponse)
                .toList();
    }

    @Override
    @Transactional
    public TarjetaGuardadaResponse guardarTarjeta(String numeroCuenta, GuardarTarjetaRequest request) {
        if (request == null) {
            throw new ErrorValidacionException("Los datos de la tarjeta son obligatorios.");
        }
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException(numeroCuenta));
        if (tarjetaGuardadaRepository == null) {
            throw new ErrorValidacionException("El almacenamiento de tarjetas no está disponible.");
        }

        String tarjetaLimpia = validarNumeroTarjeta(request.getNumeroTarjeta());
        String titular = validarTitular(request.getNombreTitular());
        String vencimiento = validarFechaVencimiento(request.getFechaVencimiento());
        String alias = request.getAlias() != null && !request.getAlias().isBlank()
                ? request.getAlias().trim()
                : null;

        TarjetaGuardada guardada = registrarOActualizarTarjeta(cuenta, tarjetaLimpia, titular, vencimiento, alias);
        return toTarjetaResponse(guardada);
    }

    @Override
    @Transactional
    public void eliminarTarjeta(String numeroCuenta, Long tarjetaId) {
        if (tarjetaGuardadaRepository == null || tarjetaId == null) {
            throw new ErrorValidacionException("Tarjeta no encontrada.");
        }
        TarjetaGuardada tarjeta = tarjetaGuardadaRepository.findByIdAndNumeroCuenta(tarjetaId, numeroCuenta)
                .orElseThrow(() -> new ErrorValidacionException("No se encontró la tarjeta seleccionada para esta cuenta."));
        tarjetaGuardadaRepository.delete(tarjeta);
    }

    @Override
    @Transactional
    public RecargarSaldoResponse recargarSaldo(String numeroCuenta, RecargarSaldoRequest request) {
        if (request == null) {
            throw new ErrorValidacionException("Los datos de la recarga son obligatorios.");
        }
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException(numeroCuenta));
        if (!CUENTA_ACTIVA.equalsIgnoreCase(cuenta.getEstatus())) {
            throw new ErrorValidacionException("La cuenta bancaria no se encuentra activa para recibir recargas.");
        }

        BigDecimal monto = request.getMonto();
        if (monto == null || monto.compareTo(MONTO_MINIMO_RECARGA) < 0 || monto.compareTo(MONTO_MAXIMO_RECARGA) > 0) {
            throw new ErrorValidacionException("El monto a recargar debe ser entre $10.00 y $50,000.00 MXN.");
        }
        monto = monto.setScale(2, RoundingMode.HALF_UP);

        String cvvLimpio = request.getCvv() == null ? "" : request.getCvv().replaceAll("\\D", "");
        if (!cvvLimpio.matches("^\\d{3,4}$")) {
            throw new ErrorValidacionException("El CVV debe contener 3 o 4 dígitos numéricos.");
        }

        String ultimos4;
        if (request.getTarjetaId() != null) {
            if (tarjetaGuardadaRepository == null) {
                throw new ErrorValidacionException("El almacenamiento de tarjetas no está disponible.");
            }
            TarjetaGuardada tarjetaGuardada = tarjetaGuardadaRepository
                    .findByIdAndNumeroCuenta(request.getTarjetaId(), numeroCuenta)
                    .orElseThrow(() -> new ErrorValidacionException("La tarjeta seleccionada no pertenece a esta cuenta o fue eliminada."));
            validarFechaVencimiento(tarjetaGuardada.getFechaVencimiento());
            ultimos4 = tarjetaGuardada.getUltimos4();
        } else {
            String tarjetaLimpia = validarNumeroTarjeta(request.getNumeroTarjeta());
            String titular = validarTitular(request.getNombreTitular());
            String vencimiento = validarFechaVencimiento(request.getFechaVencimiento());
            ultimos4 = tarjetaLimpia.substring(12);

            // Guardar automáticamente la tarjeta nueva en BD para futuras recargas
            if (tarjetaGuardadaRepository != null && cuenta.getCliente() != null) {
                String alias = request.getAlias() != null && !request.getAlias().isBlank()
                        ? request.getAlias().trim()
                        : null;
                registrarOActualizarTarjeta(cuenta, tarjetaLimpia, titular, vencimiento, alias);
            }
        }

        BigDecimal saldoActual = cuenta.getSaldo() != null ? cuenta.getSaldo() : BigDecimal.ZERO;
        BigDecimal nuevoSaldo = saldoActual.add(monto).setScale(2, RoundingMode.HALF_UP);
        cuenta.setSaldo(nuevoSaldo);
        cuentaRepository.save(cuenta);

        String folioRecarga = "REC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        boolean correoEnviado = false;
        if (dobleAutenticacionService != null) {
            try {
                correoEnviado = dobleAutenticacionService.enviarConfirmacionRecargaSaldo(
                        cuenta.getCliente(),
                        request.getCorreo(),
                        folioRecarga,
                        monto,
                        ultimos4,
                        cuenta.getNumeroCuenta(),
                        nuevoSaldo
                );
            } catch (Exception ignored) {
                correoEnviado = false;
            }
        }

        String mensaje = correoEnviado
                ? "Recarga exitosa de $" + monto + " MXN. Se envió un correo de confirmación."
                : "Recarga exitosa de $" + monto + " MXN. Tu saldo ya está disponible.";

        return new RecargarSaldoResponse(
                cuenta.getNumeroCuenta(),
                monto,
                nuevoSaldo,
                ultimos4,
                folioRecarga,
                correoEnviado,
                mensaje
        );
    }

    private TarjetaGuardada registrarOActualizarTarjeta(Cuenta cuenta, String tarjetaLimpia,
                                                        String titular, String vencimiento, String alias) {
        String ultimos4 = tarjetaLimpia.substring(12);
        String marca = detectarMarcaTarjeta(tarjetaLimpia);

        TarjetaGuardada existente = tarjetaGuardadaRepository
                .findFirstByNumeroCuentaAndUltimos4AndFechaVencimiento(cuenta.getNumeroCuenta(), ultimos4, vencimiento)
                .orElse(null);
        if (existente != null) {
            existente.setNombreTitular(titular);
            existente.setMarca(marca);
            if (alias != null) {
                existente.setAlias(alias);
            }
            return tarjetaGuardadaRepository.save(existente);
        }

        TarjetaGuardada nueva = new TarjetaGuardada();
        nueva.setCliente(cuenta.getCliente());
        nueva.setNumeroCuenta(cuenta.getNumeroCuenta());
        nueva.setUltimos4(ultimos4);
        nueva.setMarca(marca);
        nueva.setNombreTitular(titular);
        nueva.setFechaVencimiento(vencimiento);
        nueva.setAlias(alias);
        nueva.setFechaCreacion(LocalDateTime.now());
        return tarjetaGuardadaRepository.save(nueva);
    }

    private String validarNumeroTarjeta(String numeroTarjeta) {
        String tarjetaLimpia = numeroTarjeta == null ? "" : numeroTarjeta.replaceAll("\\D", "");
        if (!tarjetaLimpia.matches("^\\d{16}$")) {
            throw new ErrorValidacionException("El número de tarjeta debe contener exactamente 16 dígitos numéricos.");
        }
        return tarjetaLimpia;
    }

    private String validarTitular(String nombreTitular) {
        String titular = nombreTitular == null ? "" : nombreTitular.trim();
        if (titular.length() < 3) {
            throw new ErrorValidacionException("Ingresa el nombre del titular de la tarjeta.");
        }
        return titular;
    }

    private String validarFechaVencimiento(String fechaVencimiento) {
        String vencimiento = fechaVencimiento == null ? "" : fechaVencimiento.trim();
        if (!vencimiento.matches("^\\d{2}/\\d{2}$")) {
            throw new ErrorValidacionException("La fecha de vencimiento debe tener formato MM/AA (ej. 08/28).");
        }
        String[] partesFecha = vencimiento.split("/");
        int mes = Integer.parseInt(partesFecha[0]);
        int anio = 2000 + Integer.parseInt(partesFecha[1]);
        if (mes < 1 || mes > 12) {
            throw new ErrorValidacionException("El mes de vencimiento debe estar entre 01 y 12.");
        }
        YearMonth ahora = YearMonth.now();
        YearMonth fechaTarjeta = YearMonth.of(anio, mes);
        if (fechaTarjeta.isBefore(ahora)) {
            throw new ErrorValidacionException("La tarjeta ingresada ya está vencida. Ingresa un mes y año vigentes.");
        }
        if (anio > ahora.getYear() + 15) {
            throw new ErrorValidacionException("El año de vencimiento no es válido (máximo " + (ahora.getYear() + 15) + ").");
        }
        return vencimiento;
    }

    private String detectarMarcaTarjeta(String tarjeta16) {
        if (tarjeta16.startsWith("4")) {
            return "Visa";
        }
        int prefix2 = Integer.parseInt(tarjeta16.substring(0, 2));
        int prefix4 = Integer.parseInt(tarjeta16.substring(0, 4));
        if ((prefix2 >= 51 && prefix2 <= 55) || (prefix4 >= 2221 && prefix4 <= 2720)) {
            return "Mastercard";
        }
        if (prefix2 == 34 || prefix2 == 37) {
            return "Amex";
        }
        return "Tarjeta";
    }

    private TarjetaGuardadaResponse toTarjetaResponse(TarjetaGuardada t) {
        return new TarjetaGuardadaResponse(
                t.getId(),
                t.getNumeroCuenta(),
                t.getUltimos4(),
                t.getMarca(),
                t.getNombreTitular(),
                t.getFechaVencimiento(),
                t.getAlias(),
                t.getFechaCreacion()
        );
    }

    private CuentaResponse toCuentaResponse(Cuenta cuenta) {
        CuentaResponse respuesta = new CuentaResponse();
        respuesta.setNumeroCuenta(cuenta.getNumeroCuenta());
        respuesta.setClienteId(cuenta.getCliente() != null ? cuenta.getCliente().getId() : null);
        respuesta.setSaldo(cuenta.getSaldo());
        respuesta.setEstatus(cuenta.getEstatus());
        respuesta.setFechaCreacion(cuenta.getFechaCreacion());
        return respuesta;
    }
}
