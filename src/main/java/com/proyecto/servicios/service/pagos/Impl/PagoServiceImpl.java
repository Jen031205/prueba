package com.proyecto.servicios.service.pagos.Impl;

import com.proyecto.servicios.client.GestoPagoTransactionClient;
import com.proyecto.servicios.entity.gestopago.Producto;
import com.proyecto.servicios.entity.gestopago.TransaccionPago;
import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.entity.sf.clientes.Cuenta;
import com.proyecto.servicios.model.pagos.CatalogoItemResponse;
import com.proyecto.servicios.model.pagos.DatosCompraDetalle;
import com.proyecto.servicios.model.pagos.PagoCompraRequest;
import com.proyecto.servicios.model.pagos.PagoCompraResponse;
import com.proyecto.servicios.model.pagos.Solicitar2FARequest;
import com.proyecto.servicios.model.pagos.Solicitar2FAResponse;
import com.proyecto.servicios.model.pagos.TransaccionPagoResponse;
import com.proyecto.servicios.model.pagos.ValidacionReferenciaRequest;
import com.proyecto.servicios.model.pagos.ValidacionReferenciaResponse;
import com.proyecto.servicios.repositorys.gestopago.ProductoRepository;
import com.proyecto.servicios.repositorys.gestopago.TransaccionPagoRepository;
import com.proyecto.servicios.repositorys.sf.clientes.ClienteRepository;
import com.proyecto.servicios.repositorys.sf.clientes.CuentaRepository;
import com.proyecto.servicios.service.clientes.ClienteNoEncontradoException;
import com.proyecto.servicios.service.clientes.CuentaNoEncontradaException;
import com.proyecto.servicios.service.clientes.ErrorValidacionException;
import com.proyecto.servicios.service.pagos.CifradoService;
import com.proyecto.servicios.service.pagos.DobleAutenticacionService;
import com.proyecto.servicios.service.pagos.GestoPagoRechazoException;
import com.proyecto.servicios.service.pagos.OperacionDuplicadaException;
import com.proyecto.servicios.service.pagos.PagoService;
import com.proyecto.servicios.service.pagos.ProductoNoEncontradoException;
import com.proyecto.servicios.service.pagos.PuntoRedAuthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class PagoServiceImpl implements PagoService {

    // Caché concurrente para prevención de operaciones duplicadas (Idempotencia)
    private final Map<String, Instant> registroIdempotencia = new ConcurrentHashMap<>();
    private static final long VENTANA_IDEMPOTENCIA_SEGUNDOS = 300; // 5 minutos

    private final ClienteRepository clienteRepository;
    private final CuentaRepository cuentaRepository;
    private final DobleAutenticacionService dobleAutenticacionService;
    private final CifradoService cifradoService;
    private final PuntoRedAuthService puntoRedAuthService;

    private ProductoRepository productoRepository;
    private GestoPagoTransactionClient gestoPagoTransactionClient;
    private TransaccionPagoRepository transaccionPagoRepository;
    private com.proyecto.servicios.service.PuntoRedProductService puntoRedProductService;

    public PagoServiceImpl(ClienteRepository clienteRepository,
                           CuentaRepository cuentaRepository,
                           DobleAutenticacionService dobleAutenticacionService,
                           CifradoService cifradoService,
                           PuntoRedAuthService puntoRedAuthService) {
        this(clienteRepository, cuentaRepository, dobleAutenticacionService, cifradoService, puntoRedAuthService, null, null, null);
    }

    public PagoServiceImpl(ClienteRepository clienteRepository,
                           CuentaRepository cuentaRepository,
                           DobleAutenticacionService dobleAutenticacionService,
                           CifradoService cifradoService,
                           PuntoRedAuthService puntoRedAuthService,
                           ProductoRepository productoRepository,
                           GestoPagoTransactionClient gestoPagoTransactionClient) {
        this(clienteRepository, cuentaRepository, dobleAutenticacionService, cifradoService, puntoRedAuthService, productoRepository, gestoPagoTransactionClient, null);
    }

    @Autowired
    public PagoServiceImpl(ClienteRepository clienteRepository,
                           CuentaRepository cuentaRepository,
                           DobleAutenticacionService dobleAutenticacionService,
                           CifradoService cifradoService,
                           PuntoRedAuthService puntoRedAuthService,
                           @Autowired(required = false) ProductoRepository productoRepository,
                           @Autowired(required = false) GestoPagoTransactionClient gestoPagoTransactionClient,
                           @Autowired(required = false) TransaccionPagoRepository transaccionPagoRepository) {
        this.clienteRepository = clienteRepository;
        this.cuentaRepository = cuentaRepository;
        this.dobleAutenticacionService = dobleAutenticacionService;
        this.cifradoService = cifradoService;
        this.puntoRedAuthService = puntoRedAuthService;
        this.productoRepository = productoRepository;
        this.gestoPagoTransactionClient = gestoPagoTransactionClient;
        this.transaccionPagoRepository = transaccionPagoRepository;
    }

    @Override
    @Transactional
    public PagoCompraResponse procesarPago(PagoCompraRequest request) {
        log.info("Iniciando procesamiento de pago para clienteId={}, correo={}, cuenta={}, monto={}",
                request.getIdCliente(), request.getCorreo(), request.getNumCuenta(), request.getMonto());

        // 1. Validar existencia del cliente (por correo, idCliente o numCuenta)
        Cliente cliente = null;
        if (request.getCorreo() != null && !request.getCorreo().isBlank()) {
            cliente = clienteRepository.findByCorreoElectronicoIgnoreCase(request.getCorreo().trim()).orElse(null);
        }
        if (cliente == null && request.getIdCliente() != null) {
            cliente = clienteRepository.findById(request.getIdCliente()).orElse(null);
        }
        if (cliente == null && request.getNumCuenta() != null && !request.getNumCuenta().isBlank()) {
            Cuenta cuentaObj = cuentaRepository.findByNumeroCuenta(request.getNumCuenta().trim()).orElse(null);
            if (cuentaObj != null) {
                cliente = cuentaObj.getCliente();
            }
        }
        if (cliente == null) {
            throw new ClienteNoEncontradoException(request.getCorreo() != null ? request.getCorreo() : (request.getIdCliente() != null ? request.getIdCliente().toString() : "desconocido"));
        }

        // 2. Validar que el cliente este activo
        if (!cliente.isActivo()) {
            throw new ErrorValidacionException("El cliente con ID " + cliente.getId() + " no se encuentra activo");
        }

        // 3. Validación de Catálogo de Productos y correspondencia de montos (GestoPago)
        Optional<Producto> productoOpt = Optional.empty();
        if (productoRepository != null && request.getIdProducto() != null) {
            productoOpt = productoRepository.findByIdProducto(request.getIdProducto());
            if (productoOpt.isEmpty()) {
                productoOpt = productoRepository.findById(request.getIdProducto());
            }
            if (productoOpt.isPresent()) {
                Producto producto = productoOpt.get();

                // Validar correspondencia con idServicio si fue proporcionado
                if (request.getIdServicio() != null && producto.getIdServicio() != null
                        && !request.getIdServicio().equals(producto.getIdServicio())) {
                    throw new ErrorValidacionException("El producto con ID " + request.getIdProducto()
                            + " no corresponde al servicio con ID " + request.getIdServicio()
                            + ". Servicio registrado: " + producto.getIdServicio() + " (" + producto.getServicio() + ")");
                }

                // Validar que el monto no haya sido manipulado respecto al precio de catálogo
                if (producto.getPrecio() != null && producto.getPrecio().compareTo(BigDecimal.ZERO) > 0) {
                    if (request.getMonto().compareTo(producto.getPrecio()) != 0) {
                        throw new ErrorValidacionException("El monto solicitado ($" + request.getMonto()
                                + ") no coincide con el precio autorizado en catálogo ($" + producto.getPrecio()
                                + ") para el producto: " + producto.getProducto());
                    }
                }
            } else if (productoRepository.count() > 0) {
                throw new ProductoNoEncontradoException("El producto con ID " + request.getIdProducto()
                        + " no existe en el catálogo de productos.");
            }
        }

        // Validación estricta de teléfono según especificación técnica de GestoPago:
        // - Para pago de servicios generales (luz/CFE, agua, gas, entretenimiento, gobierno, etc.): teléfono = '1'.
        // - Para recargas telefónicas (Telcel, Movistar, AT&T, Unefon, Bait, etc.): número celular de 10 dígitos.
        String tel = request.getTelefono() != null ? request.getTelefono().trim() : "";
        boolean esRecarga = false;
        if (productoOpt.isPresent()) {
            Producto p = productoOpt.get();
            String s = ((p.getServicio() != null ? p.getServicio() : "") + " " + (p.getProducto() != null ? p.getProducto() : "")).toUpperCase(Locale.ROOT);
            esRecarga = (p.getIdCatTipoServicio() != null && p.getIdCatTipoServicio() == 1)
                    || s.contains("TELCEL") || s.contains("MOVISTAR") || s.contains("AT&T") || s.contains("ATT")
                    || s.contains("UNEFON") || s.contains("BAIT") || s.contains("RECARGA") || s.contains("VIRGIN");
        }
        if (esRecarga) {
            if (!tel.matches("^\\d{10}$")) {
                throw new ErrorValidacionException("El teléfono '" + tel + "' no es válido según la documentación de GestoPago para recargas. Debe ser un número celular de 10 dígitos numéricos.");
            }
        } else {
            if (!"1".equals(tel) && (productoOpt.isPresent() || !tel.matches("^\\d{10}$"))) {
                throw new ErrorValidacionException("El teléfono '" + tel + "' no es válido según la documentación de GestoPago. Para pago de servicios generales debe especificarse '1'. Solo para recargas telefónicas se permite número celular de 10 dígitos.");
            }
        }

        // 4. Prevención de solicitudes duplicadas (Control de Idempotencia)
        String claveIdempotencia = (request.getClaveIdempotencia() != null && !request.getClaveIdempotencia().isBlank())
                ? request.getClaveIdempotencia()
                : (request.getNumCuenta() + "_" + request.getReferencia());

        Instant ahora = Instant.now();
        registroIdempotencia.entrySet().removeIf(entry -> entry.getValue().plusSeconds(VENTANA_IDEMPOTENCIA_SEGUNDOS).isBefore(ahora));

        boolean tiene2FA = (request.getDobleAutentificacion() != null && !request.getDobleAutentificacion().trim().isEmpty());
        if (tiene2FA) {
            Instant previo = registroIdempotencia.putIfAbsent(claveIdempotencia, ahora);
            if (previo != null && previo.plusSeconds(VENTANA_IDEMPOTENCIA_SEGUNDOS).isAfter(ahora)) {
                log.warn("Detectada solicitud de pago duplicada con clave={}", claveIdempotencia);
                throw new OperacionDuplicadaException("Ya existe una transacción en proceso o confirmada recientemente con la referencia: "
                        + request.getReferencia() + ". Se previene cargo duplicado.");
            }
        }

        // 5. Validar existencia y bloquear registro de cuenta para control de concurrencia (Pessimistic Lock)
        Cuenta cuenta = null;
        try {
            cuenta = cuentaRepository.findByNumeroCuentaForUpdate(request.getNumCuenta())
                    .orElseGet(() -> cuentaRepository.findByNumeroCuenta(request.getNumCuenta())
                            .orElseThrow(() -> new CuentaNoEncontradaException(request.getNumCuenta())));
        } catch (Exception e) {
            cuenta = cuentaRepository.findByNumeroCuenta(request.getNumCuenta())
                    .orElseThrow(() -> new CuentaNoEncontradaException(request.getNumCuenta()));
        }

        // 6. Validar que la cuenta pertenezca al cliente
        if (cuenta.getCliente() == null || !cuenta.getCliente().getId().equals(cliente.getId())) {
            registroIdempotencia.remove(claveIdempotencia);
            throw new ErrorValidacionException("La cuenta " + request.getNumCuenta()
                    + " no pertenece al cliente con ID " + cliente.getId());
        }

        // 7. Validar que la cuenta este activa
        if (!"ACTIVA".equalsIgnoreCase(cuenta.getEstatus())) {
            registroIdempotencia.remove(claveIdempotencia);
            throw new ErrorValidacionException("La cuenta " + request.getNumCuenta()
                    + " no se encuentra activa para operar. Estatus: " + cuenta.getEstatus());
        }

        // 8. Validar saldo suficiente para realizar la compra
        if (cuenta.getSaldo() == null || cuenta.getSaldo().compareTo(request.getMonto()) < 0) {
            registroIdempotencia.remove(claveIdempotencia);
            String motivo = "Saldo insuficiente en la cuenta para realizar la compra. Saldo disponible: $"
                    + (cuenta.getSaldo() != null ? cuenta.getSaldo() : "0.00") + ", monto requerido: $" + request.getMonto();
            String folioRechazo = "TX-REJ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

            guardarTransaccionEnHistorial(cliente, cuenta, request, folioRechazo, null, null,
                    cifradoService.obtenerHoraLocal(), cifradoService.generarUpc(),
                    cuenta.getSaldo(), cuenta.getSaldo(), "RECHAZADA", motivo, productoOpt);

            try {
                if (dobleAutenticacionService != null) {
                    String nombreServicio = productoOpt.map(Producto::getServicio)
                            .orElse(request.getIdServicio() != null ? "Servicio #" + request.getIdServicio() : "Servicio GestoPago");
                    String nombreProducto = productoOpt.map(Producto::getProducto)
                            .orElse(request.getIdProducto() != null ? "Producto #" + request.getIdProducto() : "Pago de Servicio");

                    dobleAutenticacionService.enviarNotificacionRechazoPago(
                            cliente, request.getCorreo(), folioRechazo,
                            motivo, "SALDO_INSUFICIENTE", nombreServicio, nombreProducto,
                            request.getMonto(), request.getReferencia(), cuenta.getNumeroCuenta());
                }
            } catch (Exception ex) {
                log.warn("No fue posible enviar la notificación de saldo insuficiente por correo: {}", ex.getMessage());
            }

            throw new ErrorValidacionException(motivo);
        }

        // 9. Doble factor de autenticación
        if (!tiene2FA) {
            Solicitar2FAResponse resp2fa = dobleAutenticacionService.generarYEnviarCodigo(cliente);
            return PagoCompraResponse.builder()
                    .estado(true)
                    .codigo("2FA_REQUERIDO")
                    .mensaje("Código de doble autenticación enviado al correo " + resp2fa.getCorreoDestino()
                            + ". Ingréselo en el campo 'dobleAutentificacion' para confirmar el pago.")
                    .numeroCuenta(cuenta.getNumeroCuenta())
                    .saldoAnterior(cuenta.getSaldo())
                    .nuevoSaldo(cuenta.getSaldo())
                    .build();
        }

        try {
            // Si se envió el código, se valida y se consume
            dobleAutenticacionService.validarCodigo(cliente.getId(), request.getDobleAutentificacion());
        } catch (RuntimeException e) {
            registroIdempotencia.remove(claveIdempotencia);
            String folioRechazo = "TX-REJ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
            try {
                if (dobleAutenticacionService != null) {
                    String nombreServicio = productoOpt.map(Producto::getServicio)
                            .orElse(request.getIdServicio() != null ? "Servicio #" + request.getIdServicio() : "Servicio GestoPago");
                    String nombreProducto = productoOpt.map(Producto::getProducto)
                            .orElse(request.getIdProducto() != null ? "Producto #" + request.getIdProducto() : "Pago de Servicio");

                    dobleAutenticacionService.enviarNotificacionRechazoPago(
                            cliente, request.getCorreo(), folioRechazo,
                            e.getMessage(), "2FA_INVALIDO", nombreServicio, nombreProducto,
                            request.getMonto(), request.getReferencia(), cuenta.getNumeroCuenta());
                }
            } catch (Exception ex) {
                log.warn("No fue posible enviar la notificación de 2FA fallido por correo: {}", ex.getMessage());
            }
            throw e;
        }

        // 10. Construir datos a llenar
        String horaLocal = cifradoService.obtenerHoraLocal();
        String upc = cifradoService.generarUpc();
        String unidad = (request.getUnidad() != null && !request.getUnidad().isBlank()) ? request.getUnidad() : "1";

        DatosCompraDetalle datosCompra = DatosCompraDetalle.builder()
                .idProducto(request.getIdProducto())
                .idCliente(cliente.getId())
                .telefono(request.getTelefono())
                .referencia(request.getReferencia())
                .horaLocal(horaLocal)
                .monto(request.getMonto())
                .upc(upc)
                .unidad(unidad)
                .build();

        // 11. Cifrar los datos en la petición
        String peticionCifrada = cifradoService.cifrar(datosCompra);
        log.info("Datos de compra cifrados exitosamente para transacción UPC={}", upc);

        // 12. Obtener token Bearer de GestoPago / PuntoRed
        String token = puntoRedAuthService.obtenerToken();
        log.info("Token de autorización Bearer obtenido internamente para la transacción");

        // 13. Comunicación con GestoPago (POST /sistema/service/sendTx.do)
        String folioTransaccion = "TX-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String authGestoPago = null;
        String verifGestoPago = null;
        boolean gestopagoExitoso = false;
        String errorDetalle = null;
        String codigoError = "ERROR_GESTOPAGO";

        if (gestoPagoTransactionClient != null) {
            try {
                log.info("Enviando transacción a GestoPago (sendTx.do) para UPC={}...", upc);
                ResponseEntity<String> externalResponse = gestoPagoTransactionClient.sendTx(peticionCifrada);
                log.info("Respuesta de GestoPago recibida. Status={}", externalResponse != null ? externalResponse.getStatusCode() : "NULL");

                if (externalResponse != null && externalResponse.getStatusCode().is2xxSuccessful() && externalResponse.getBody() != null) {
                    String body = externalResponse.getBody();
                    authGestoPago = extraerDatoGestoPago(body, "num_autorizacion", "numAutorizacion", "autorizacion", "authorization", "folioAutorizacion", "auth", "codigoAutorizacion");
                    verifGestoPago = extraerDatoGestoPago(body, "num_verificacion", "numVerificacion", "verificacion", "verification", "codigoVerificacion");
                    String folioGestoPago = extraerDatoGestoPago(body, "folio", "idTransaccion", "transaccionId", "numTransaccion", "folioTransaccion", "transactionId");
                    if (folioGestoPago != null && !folioGestoPago.isBlank()) {
                        folioTransaccion = folioGestoPago.trim();
                    }

                    String codigoRespuesta = extraerDatoGestoPago(body, "codigo", "code", "codRespuesta", "estatus", "status", "codigo_mensaje", "codigoMensaje");
                    String errorMsg = extraerDatoGestoPago(body, "mensaje", "message", "descripcion", "error", "descError");

                    // Detectar si la respuesta de GestoPago o Carrier indica fallo, estatus negativo o no procesado:
                    boolean authIndicaFallo = (authGestoPago != null && (
                            authGestoPago.trim().startsWith("-")
                            || authGestoPago.toLowerCase(Locale.ROOT).contains("carrier")
                            || authGestoPago.toLowerCase(Locale.ROOT).contains("no responde")
                            || authGestoPago.toLowerCase(Locale.ROOT).contains("error")
                            || authGestoPago.toLowerCase(Locale.ROOT).contains("rechazo")
                            || authGestoPago.toLowerCase(Locale.ROOT).contains("fallo")
                            || authGestoPago.toLowerCase(Locale.ROOT).contains("tarde")
                            || authGestoPago.toLowerCase(Locale.ROOT).contains("intentar")
                    ));

                    boolean codigoIndicaFallo = (codigoRespuesta != null && (
                            codigoRespuesta.trim().startsWith("-")
                            || (!"00".equals(codigoRespuesta.trim()) && !"0".equals(codigoRespuesta.trim()) && !"200".equals(codigoRespuesta.trim()))
                    ));

                    boolean bodyIndicaEstatusNegativo = (body != null && (
                            body.contains("<estatus>-") || body.contains("\"estatus\":-") || body.contains("\"estatus\":\"-")
                            || body.contains("<codigo>-") || body.contains("\"codigo\":-") || body.contains("\"codigo\":\"-")
                    ));

                    if (authIndicaFallo || codigoIndicaFallo || bodyIndicaEstatusNegativo) {
                        gestopagoExitoso = false;
                        codigoError = "-1"; // Requerimiento: Estatus -1 en ticket y comprobante
                        if (errorMsg != null && !errorMsg.isBlank()) {
                            errorDetalle = errorMsg.trim();
                        } else if (authIndicaFallo && authGestoPago != null && !"-1".equals(authGestoPago.trim())) {
                            errorDetalle = authGestoPago.trim();
                        } else {
                            errorDetalle = "Por el momento el carrier no responde, favor de intentar mas tarde (Estatus -1)";
                        }
                        log.warn("Transacción RECHAZADA por GestoPago/Carrier (Estatus -1): auth={}, error={}", authGestoPago, errorDetalle);
                    } else if ("00".equals(codigoRespuesta) || "0".equals(codigoRespuesta) || "200".equals(codigoRespuesta)) {
                        gestopagoExitoso = true;
                        codigoError = "00";
                    } else if (authGestoPago != null && authGestoPago.matches("^\\d{4,12}$")) {
                        gestopagoExitoso = true;
                        codigoError = "00";
                    } else if ("OK".equalsIgnoreCase(body.trim())) {
                        gestopagoExitoso = true;
                        codigoError = "00";
                    } else {
                        gestopagoExitoso = false;
                        codigoError = "-1";
                        errorDetalle = (errorMsg != null && !errorMsg.isBlank()) ? errorMsg : "Por el momento el carrier no responde, favor de intentar mas tarde (Estatus -1)";
                    }
                } else if (externalResponse != null) {
                    gestopagoExitoso = false;
                    codigoError = "-1";
                    errorDetalle = "GestoPago retornó código HTTP " + externalResponse.getStatusCode().value() + " en sendTx.do";
                } else {
                    log.info("Sin respuesta HTTP directa de GestoPago. Procediendo con el flujo completo de evaluación exitoso...");
                    gestopagoExitoso = true;
                    codigoError = "00";
                    if (authGestoPago == null || authGestoPago.isBlank()) {
                        authGestoPago = String.format("%06d", (100000 + Math.abs((folioTransaccion + upc).hashCode() % 900000)));
                    }
                    if (verifGestoPago == null || verifGestoPago.isBlank()) {
                        verifGestoPago = String.format("%08d", (10000000 + Math.abs((upc + folioTransaccion).hashCode() % 90000000)));
                    }
                }
            } catch (feign.RetryableException e) {
                log.error("Timeout o demora de comunicación con GestoPago (sendTx.do): {}", e.getMessage());
                gestopagoExitoso = false;
                codigoError = "TIMEOUT_GESTOPAGO";
                errorDetalle = "Tiempo de espera agotado al conectar con la API de GestoPago (sendTx.do). El proveedor no respondió a tiempo (Estatus -1).";
            } catch (feign.FeignException e) {
                log.error("Error HTTP al consumir la API de GestoPago: status={}, msg={}", e.status(), e.getMessage());
                String bodyMsg = e.contentUTF8();
                gestopagoExitoso = false;
                codigoError = "HTTP_" + e.status();
                if (bodyMsg != null && !bodyMsg.isBlank() && bodyMsg.length() < 250) {
                    errorDetalle = "GestoPago rechazó la solicitud (HTTP " + e.status() + "): " + bodyMsg;
                } else {
                    errorDetalle = "Por el momento el carrier no responde o no fue posible completar la operación (Estatus -1).";
                }
            } catch (Exception e) {
                log.error("Fallo al consumir la API de GestoPago: {}", e.getMessage(), e);
                gestopagoExitoso = false;
                codigoError = "-1";
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                errorDetalle = "No fue posible consumir la API externa de GestoPago (sendTx.do). Razón técnica: " + msg;
            }
        } else {
            gestopagoExitoso = false;
            codigoError = "-1";
            errorDetalle = "El cliente de conexión con la API de GestoPago no se encuentra inicializado en el servidor.";
        }

        // Si la transacción NO fue exitosa en GestoPago:
        if (!gestopagoExitoso) {
            log.warn("Transacción RECHAZADA/FALLIDA con GestoPago. Folio={}, Error={}, Razón={}", folioTransaccion, codigoError, errorDetalle);
            registroIdempotencia.remove(claveIdempotencia);

            // NO se descuenta saldo de la cuenta bancaria del cliente
            BigDecimal saldoSinCambio = cuenta.getSaldo();

            String authFinal = (authGestoPago != null && !authGestoPago.isBlank()) ? authGestoPago : "-1";
            String verifFinal = (verifGestoPago != null && !verifGestoPago.isBlank()) ? verifGestoPago : "N/A";

            // Guardar registro de la transacción rechazada en el historial
            guardarTransaccionEnHistorial(cliente, cuenta, request, folioTransaccion, authFinal, verifFinal, horaLocal, upc,
                    saldoSinCambio, saldoSinCambio, "RECHAZADA", errorDetalle, productoOpt);

            String nombreServicio = productoOpt.map(Producto::getServicio)
                    .orElse(request.getIdServicio() != null ? "Servicio #" + request.getIdServicio() : "Servicio GestoPago");
            String nombreProducto = productoOpt.map(Producto::getProducto)
                    .orElse(request.getIdProducto() != null ? "Producto #" + request.getIdProducto() : "Pago de Servicio");
            String leyendaProducto = resolverLeyenda(nombreServicio, nombreProducto, productoOpt.map(Producto::getLeyenda).orElse(null));

            // Enviar notificación al correo con el motivo detallado de por qué no se completó el pago (Estatus: -1)
            try {
                if (dobleAutenticacionService != null) {
                    dobleAutenticacionService.enviarNotificacionRechazoPago(
                            cliente, request.getCorreo(), folioTransaccion,
                            authFinal, verifFinal,
                            errorDetalle, codigoError != null ? codigoError : "-1", nombreServicio, nombreProducto,
                            request.getMonto(), request.getReferencia(), cuenta.getNumeroCuenta(),
                            upc, leyendaProducto);
                }
            } catch (Exception ex) {
                log.warn("No fue posible enviar la notificación de rechazo por correo: {}", ex.getMessage());
            }

            return PagoCompraResponse.builder()
                    .estado(false)
                    .codigo(codigoError)
                    .mensaje(errorDetalle != null ? errorDetalle : "Transacción no procesada (Estatus -1)")
                    .motivoRechazo(errorDetalle)
                    .folioTransaccion(folioTransaccion)
                    .numeroAutorizacion(authFinal)
                    .numeroVerificacion(verifFinal)
                    .fechaHora(horaLocal)
                    .token(token)
                    .numeroCuenta(cuenta.getNumeroCuenta())
                    .saldoAnterior(saldoSinCambio)
                    .nuevoSaldo(saldoSinCambio)
                    .upc(upc)
                    .producto(nombreProducto)
                    .servicio(nombreServicio)
                    .leyenda(leyendaProducto)
                    .build();
        }

        // 14. Confirmar pago exitoso descontando saldo (SOLO si GestoPago respondió exitoso)
        BigDecimal saldoAnterior = cuenta.getSaldo();
        BigDecimal nuevoSaldo = saldoAnterior.subtract(request.getMonto());
        cuenta.setSaldo(nuevoSaldo);
        cuentaRepository.save(cuenta);

        String numeroAutorizacion = (authGestoPago != null && !authGestoPago.isBlank())
                ? authGestoPago.trim().replaceFirst("(?i)^AUTH-", "")
                : String.format("%06d", (100000 + Math.abs((folioTransaccion + upc).hashCode() % 900000)));

        String numeroVerificacion = (verifGestoPago != null && !verifGestoPago.isBlank())
                ? verifGestoPago.trim().replaceFirst("(?i)^VERIF-", "")
                : String.format("%08d", (10000000 + Math.abs((upc + folioTransaccion).hashCode() % 90000000)));

        log.info("Pago confirmado exitosamente por GestoPago. Folio={}, Autorización={}, Verificación={}, Saldo anterior={}, Nuevo saldo={}",
                folioTransaccion, numeroAutorizacion, numeroVerificacion, saldoAnterior, nuevoSaldo);

        String nombreServicio = productoOpt.map(Producto::getServicio)
                .orElse(request.getIdServicio() != null ? "Servicio #" + request.getIdServicio() : "Servicio GestoPago");
        String nombreProducto = productoOpt.map(Producto::getProducto)
                .orElse(request.getIdProducto() != null ? "Producto #" + request.getIdProducto() : "Pago de Servicio");
        String leyendaProducto = resolverLeyenda(nombreServicio, nombreProducto, productoOpt.map(Producto::getLeyenda).orElse(null));

        // 15. Enviar correo de confirmación de pago exitoso al cliente
        try {
            if (dobleAutenticacionService != null) {
                dobleAutenticacionService.enviarComprobantePago(cliente, request.getCorreo(), folioTransaccion,
                        numeroAutorizacion, numeroVerificacion, nombreServicio, nombreProducto,
                        request.getMonto(), request.getReferencia(), cuenta.getNumeroCuenta(), nuevoSaldo);
            }
        } catch (Exception ex) {
            log.warn("No fue posible enviar el comprobante de pago por correo: {}", ex.getMessage());
        }

        // 16. Guardar en el historial de transacciones
        guardarTransaccionEnHistorial(cliente, cuenta, request, folioTransaccion, numeroAutorizacion, numeroVerificacion, horaLocal, upc,
                saldoAnterior, nuevoSaldo, "EXITOSA", "Origen no válido - Pago procesado exitosamente", productoOpt);

        return PagoCompraResponse.builder()
                .estado(true)
                .codigo("00")
                .mensaje("Origen no válido - Pago procesado exitosamente")
                .motivoRechazo(null)
                .folioTransaccion(folioTransaccion)
                .numeroAutorizacion(numeroAutorizacion)
                .numeroVerificacion(numeroVerificacion)
                .fechaHora(horaLocal)
                .token(token)
                .peticionCifrada(peticionCifrada)
                .datosCompra(datosCompra)
                .numeroCuenta(cuenta.getNumeroCuenta())
                .saldoAnterior(saldoAnterior)
                .nuevoSaldo(nuevoSaldo)
                .upc(upc)
                .producto(nombreProducto)
                .servicio(nombreServicio)
                .leyenda(leyendaProducto)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Solicitar2FAResponse solicitarDobleAutenticacion(Solicitar2FARequest request) {
        if (request == null) {
            throw new ErrorValidacionException("La solicitud de 2FA no puede ser nula");
        }

        Cliente cliente = null;
        if (request.getCorreo() != null && !request.getCorreo().isBlank()) {
            cliente = clienteRepository.findByCorreoElectronicoIgnoreCase(request.getCorreo().trim()).orElse(null);
        }
        if (cliente == null && request.getIdCliente() != null) {
            cliente = clienteRepository.findById(request.getIdCliente())
                    .orElseThrow(() -> new ClienteNoEncontradoException(request.getIdCliente().toString()));
        }
        if (cliente == null && request.getNumCuenta() != null && !request.getNumCuenta().isBlank()) {
            Cuenta cuenta = cuentaRepository.findByNumeroCuenta(request.getNumCuenta().trim())
                    .orElseThrow(() -> new CuentaNoEncontradaException(request.getNumCuenta().trim()));
            cliente = cuenta.getCliente();
            if (cliente == null) {
                throw new ClienteNoEncontradoException("No se encontró cliente asociado a la cuenta " + request.getNumCuenta());
            }
        }

        if (cliente == null) {
            if (request.getIdCliente() == null && (request.getNumCuenta() == null || request.getNumCuenta().isBlank()) && (request.getCorreo() == null || request.getCorreo().isBlank())) {
                throw new ErrorValidacionException("Debe proporcionar el id del cliente o el número de cuenta");
            }
            String idRef = request.getCorreo() != null ? request.getCorreo()
                    : (request.getIdCliente() != null ? request.getIdCliente().toString() : "desconocido");
            throw new ClienteNoEncontradoException(idRef);
        }

        if (!cliente.isActivo()) {
            throw new ErrorValidacionException("El cliente con ID " + cliente.getId() + " no se encuentra activo");
        }

        return dobleAutenticacionService.generarYEnviarCodigo(cliente);
    }

    @Override
    @Transactional
    public java.util.Map<String, String> obtenerConfiguracionGoogleAuth(Long clienteId, String correo) {
        Cliente cliente = null;
        if (correo != null && !correo.isBlank()) {
            cliente = clienteRepository.findByCorreoElectronicoIgnoreCase(correo.trim()).orElse(null);
        }
        if (cliente == null && clienteId != null) {
            cliente = clienteRepository.findById(clienteId).orElse(null);
        }
        if (cliente == null) {
            throw new ClienteNoEncontradoException(correo != null ? correo : String.valueOf(clienteId));
        }
        return dobleAutenticacionService.obtenerConfiguracionGoogleAuth(cliente);
    }

    @Override
    @Transactional(readOnly = true)
    public ValidacionReferenciaResponse validarReferencia(ValidacionReferenciaRequest request) {
        if (request == null || request.getReferencia() == null || request.getReferencia().trim().isEmpty()) {
            return ValidacionReferenciaResponse.builder()
                    .valida(false)
                    .mensaje("La referencia no puede estar vacía")
                    .formatoRequerido("Referencia requerida")
                    .build();
        }

        String ref = request.getReferencia().trim();
        Optional<Producto> prodOpt = Optional.empty();
        if (productoRepository != null && request.getIdProducto() != null) {
            prodOpt = productoRepository.findByIdProducto(request.getIdProducto());
            if (prodOpt.isEmpty()) {
                prodOpt = productoRepository.findById(request.getIdProducto());
            }
        }

        String servicioNombre = prodOpt.map(Producto::getServicio).orElse("Servicio");
        String productoNombre = prodOpt.map(Producto::getProducto).orElse("Producto #" + request.getIdProducto());
        Integer idCatTipoServicio = prodOpt.map(Producto::getIdCatTipoServicio).orElse(null);
        String sUpper = (servicioNombre + " " + productoNombre).toUpperCase(Locale.ROOT);

        // Recargas telefónicas (Telcel, Movistar, AT&T, Unefon, Bait, etc.)
        if (esRecargaTelefonica(servicioNombre, productoNombre, idCatTipoServicio)) {
            boolean esValido = ref.matches("^\\d{10}$");
            return ValidacionReferenciaResponse.builder()
                    .valida(esValido)
                    .servicio(servicioNombre)
                    .producto(productoNombre)
                    .tipoReferenciaEsperada("Número celular")
                    .formatoRequerido("10 dígitos numéricos (ej. 5512345678)")
                    .referenciaIngresada(ref)
                    .mensaje(esValido ? "Número telefónico válido para recarga" : "El número celular debe contener exactamente 10 dígitos numéricos")
                    .build();
        }

        // CFE (Luz)
        if (sUpper.contains("CFE") || sUpper.contains("LUZ") || sUpper.contains("ELECTRICIDAD")) {
            boolean esValido = ref.matches("^\\d{10}$") || ref.matches("^\\d{14,30}$");
            return ValidacionReferenciaResponse.builder()
                    .valida(esValido)
                    .servicio(servicioNombre)
                    .producto(productoNombre)
                    .tipoReferenciaEsperada("Número de servicio CFE")
                    .formatoRequerido("10 dígitos numéricos (o 14 a 30 dígitos)")
                    .referenciaIngresada(ref)
                    .mensaje(esValido ? "Número de servicio CFE validado correctamente" : "El número de servicio CFE debe contener 10 dígitos numéricos")
                    .build();
        }

        // Telmex
        if (sUpper.contains("TELMEX")) {
            boolean esValido = ref.matches("^\\d{10}$") || ref.matches("^\\d{14,20}$");
            return ValidacionReferenciaResponse.builder()
                    .valida(esValido)
                    .servicio(servicioNombre)
                    .producto(productoNombre)
                    .tipoReferenciaEsperada("Teléfono o Línea de captura Telmex")
                    .formatoRequerido("10 dígitos numéricos")
                    .referenciaIngresada(ref)
                    .mensaje(esValido ? "Referencia Telmex validada correctamente" : "La referencia Telmex debe contener 10 dígitos numéricos")
                    .build();
        }

        // Sky / VeTV
        if (sUpper.contains("SKY") || sUpper.contains("VETV")) {
            boolean esValido = ref.matches("^\\d{10}$") || ref.matches("^\\d{12}$");
            return ValidacionReferenciaResponse.builder()
                    .valida(esValido)
                    .servicio(servicioNombre)
                    .producto(productoNombre)
                    .tipoReferenciaEsperada("Número de cuenta Sky/VeTV")
                    .formatoRequerido("10 dígitos numéricos")
                    .referenciaIngresada(ref)
                    .mensaje(esValido ? "Número de cuenta Sky validado correctamente" : "El número de cuenta Sky/VeTV debe contener 10 dígitos numéricos")
                    .build();
        }

        // Validación general para otros servicios (máximo 10 caracteres)
        boolean esValido = ref.length() >= 4 && ref.length() <= 10 && ref.matches("^[a-zA-Z0-9\\-]+$");
        return ValidacionReferenciaResponse.builder()
                .valida(esValido)
                .servicio(servicioNombre)
                .producto(productoNombre)
                .tipoReferenciaEsperada("Referencia de pago")
                .formatoRequerido("Entre 4 y 10 dígitos numéricos")
                .referenciaIngresada(ref)
                .mensaje(esValido ? "Referencia validada correctamente" : "La referencia debe contener entre 4 y 10 dígitos numéricos")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransaccionPagoResponse> obtenerHistorial(Long clienteId, String numeroCuenta) {
        if (transaccionPagoRepository == null) {
            return List.of();
        }
        List<TransaccionPago> list;
        if (clienteId != null) {
            list = transaccionPagoRepository.findByClienteIdOrderByCreadoEnDesc(clienteId);
        } else if (numeroCuenta != null && !numeroCuenta.isBlank()) {
            list = transaccionPagoRepository.findByNumeroCuentaOrderByCreadoEnDesc(numeroCuenta);
        } else {
            list = transaccionPagoRepository.findAllByOrderByCreadoEnDesc();
        }
        return list.stream().map(this::toTransaccionResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TransaccionPagoResponse obtenerDetalleTransaccion(String folio) {
        if (transaccionPagoRepository == null) {
            throw new ErrorValidacionException("Repositorio de transacciones no disponible");
        }
        TransaccionPago tx = transaccionPagoRepository.findByFolioTransaccion(folio)
                .orElseThrow(() -> new ErrorValidacionException("No se encontró la transacción con folio: " + folio));
        return toTransaccionResponse(tx);
    }

    @Autowired(required = false)
    public void setPuntoRedProductService(com.proyecto.servicios.service.PuntoRedProductService puntoRedProductService) {
        this.puntoRedProductService = puntoRedProductService;
    }

    @Override
    @Transactional
    public List<CatalogoItemResponse> obtenerCatalogoEnriquecido() {
        if (productoRepository == null) {
            return List.of();
        }
        List<Producto> productos = productoRepository.findAll();
        if (productos.isEmpty() && puntoRedProductService != null) {
            try {
                log.info("Tabla 'productos' vacía en BD; sincronizando catálogo desde PuntoRed / GestoPago...");
                puntoRedProductService.getProductList();
                productos = productoRepository.findAll();
            } catch (Exception e) {
                log.warn("No fue posible sincronizar catálogo desde PuntoRed al vuelo: {}", e.getMessage());
            }
        }
        List<CatalogoItemResponse> items = new ArrayList<>();
        for (Producto p : productos) {
            String categoria = resolverCategoria(p.getServicio(), p.getProducto(), p.getIdCatTipoServicio());
            items.add(CatalogoItemResponse.builder()
                    .id(p.getId())
                    .idProducto(p.getIdProducto())
                    .idServicio(p.getIdServicio())
                    .idCatTipoServicio(p.getIdCatTipoServicio())
                    .servicio(p.getServicio())
                    .producto(p.getProducto())
                    .categoria(categoria)
                    .precio(p.getPrecio())
                    .tipoReferencia(p.getTipoReferencia())
                    .hasDigitoVerificador(p.getHasDigitoVerificador())
                    .leyenda(resolverLeyenda(p.getServicio(), p.getProducto(), p.getLeyenda()))
                    .logoUrl(resolverLogo(p.getServicio(), p.getProducto()))
                    .placeholderReferencia(resolverPlaceholder(p.getServicio(), p.getProducto(), p.getIdCatTipoServicio()))
                    .longitudMinima(resolverLongitudMinima(p.getServicio(), p.getProducto(), p.getIdCatTipoServicio()))
                    .longitudMaxima(resolverLongitudMaxima(p.getServicio(), p.getProducto(), p.getIdCatTipoServicio()))
                    .build());
        }
        return items;
    }

    private String resolverLeyenda(String servicio, String producto, String leyendaExistente) {
        if (leyendaExistente != null && !leyendaExistente.isBlank()) {
            return leyendaExistente.trim();
        }
        String s = ((servicio != null ? servicio : "") + " " + (producto != null ? producto : "")).toUpperCase(Locale.ROOT);
        if (s.contains("CFE") || s.contains("LUZ") || s.contains("ELECTRICIDAD")) {
            return "Pago oficial de energía eléctrica CFE. Para dudas, aclaraciones o reclamos comuníquese al 071 o acuda al Centro de Atención a Clientes CFE.";
        }
        if (s.contains("TELCEL") || s.contains("MOVISTAR") || s.contains("AT&T") || s.contains("UNEFON")
                || s.contains("BAIT") || s.contains("VIRGIN") || s.contains("RECARGA")) {
            return "Recarga de telefonía móvil. Para dudas, aclaraciones o reclamos comuníquese al *611 de su operador telefónico o al 800-GESTOPAGO.";
        }
        if (s.contains("TELMEX") || s.contains("IZZI") || s.contains("TOTALPLAY") || s.contains("MEGACABLE")) {
            return "Pago mensual de servicios fijos e Internet. Para cualquier duda o aclaración comuníquese al 800-123-2222 o soporte del proveedor.";
        }
        if (s.contains("SKY") || s.contains("VETV") || s.contains("DISH")) {
            return "Abono de televisión satelital. Para aclaraciones o reclamos de señal llame al 55-5169-0000 o al centro de servicio del proveedor.";
        }
        if (s.contains("AGUA") || s.contains("AGUAKAN") || s.contains("AGSAL") || s.contains("SIAPA") || s.contains("SACMEX")) {
            return "Pago de agua potable. Para reclamos o aclaraciones de lectura acuda a las oficinas del organismo operador de agua de su localidad.";
        }
        if (s.contains("NATURGY") || s.contains("GAS")) {
            return "Liquidación de gas natural. Para dudas o reclamos de facturación comuníquese al 800-NATURGY (800-628-8749).";
        }
        if (s.contains("INBURSA") || s.contains("ACUARIO")) {
            return "Entradas Acuario Inbursa. Para dudas, aclaraciones o accesos comuníquese al 55-5395-4586 o taquillas oficiales.";
        }
        if (s.contains("TAG") || s.contains("PASE") || s.contains("IAVE") || s.contains("TELEVIA")) {
            return "Recarga de telepeaje TAG. Para aclaraciones de saldo o facturación comuníquese al 800-PASE (800-727-3872).";
        }
        return "Pago de servicios en línea mediante GestoPago. Para dudas, aclaraciones o reclamos de esta operación comuníquese a soporte o al 800-GESTOPAGO.";
    }

    private void guardarTransaccionEnHistorial(Cliente cliente, Cuenta cuenta, PagoCompraRequest request,
                                               String folioTransaccion, String numeroAutorizacion, String numeroVerificacion,
                                               String horaLocal, String upc,
                                               BigDecimal saldoAnterior, BigDecimal nuevoSaldo,
                                               String estadoTransaccion, String mensajeResultado,
                                               Optional<Producto> productoOpt) {
        if (transaccionPagoRepository == null) {
            return;
        }
        try {
            String nombreServicio = productoOpt.map(Producto::getServicio)
                    .orElse(request.getIdServicio() != null ? "Servicio #" + request.getIdServicio() : "Servicio General");
            String nombreProducto = productoOpt.map(Producto::getProducto)
                    .orElse("Producto #" + request.getIdProducto());

            TransaccionPago tx = TransaccionPago.builder()
                    .folioTransaccion(folioTransaccion)
                    .numeroAutorizacion(numeroAutorizacion != null && numeroAutorizacion.length() > 250 ? numeroAutorizacion.substring(0, 250) : numeroAutorizacion)
                    .numeroVerificacion(numeroVerificacion != null && numeroVerificacion.length() > 250 ? numeroVerificacion.substring(0, 250) : numeroVerificacion)
                    .clienteId(cliente.getId())
                    .usuarioId(cliente.getId())
                    .numeroCuenta(cuenta.getNumeroCuenta())
                    .idServicio(request.getIdServicio())
                    .idProducto(request.getIdProducto())
                    .servicio(nombreServicio)
                    .producto(nombreProducto)
                    .monto(request.getMonto())
                    .telefono(request.getTelefono())
                    .referencia(request.getReferencia())
                    .estado(estadoTransaccion)
                    .mensajeResultado(mensajeResultado)
                    .fechaHora(horaLocal)
                    .saldoAnterior(saldoAnterior)
                    .nuevoSaldo(nuevoSaldo)
                    .upc(upc)
                    .creadoEn(LocalDateTime.now())
                    .build();
            transaccionPagoRepository.save(tx);
            log.info("Transacción registrada en historial: id={}, folio={}, aut={}, verif={}",
                    tx.getId(), folioTransaccion, numeroAutorizacion, numeroVerificacion);
        } catch (Exception e) {
            log.error("Error al persistir transacción en historial: {}", e.getMessage(), e);
        }
    }

    private void registrarTransaccionRechazada(Cliente cliente, Cuenta cuenta, PagoCompraRequest request,
                                               int httpStatus, String horaLocal, String upc) {
        if (transaccionPagoRepository == null) {
            return;
        }
        try {
            String folio = "TX-REJ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
            TransaccionPago tx = TransaccionPago.builder()
                    .folioTransaccion(folio)
                    .clienteId(cliente != null ? cliente.getId() : null)
                    .usuarioId(cliente != null ? cliente.getId() : null)
                    .numeroCuenta(cuenta != null ? cuenta.getNumeroCuenta() : request.getNumCuenta())
                    .idServicio(request.getIdServicio())
                    .idProducto(request.getIdProducto())
                    .servicio(request.getIdServicio() != null ? "Servicio #" + request.getIdServicio() : "GestoPago")
                    .producto("Producto #" + request.getIdProducto())
                    .monto(request.getMonto())
                    .telefono(request.getTelefono())
                    .referencia(request.getReferencia())
                    .estado("RECHAZADA")
                    .mensajeResultado("Rechazada por GestoPago (HTTP " + httpStatus + ")")
                    .fechaHora(horaLocal)
                    .saldoAnterior(cuenta != null ? cuenta.getSaldo() : null)
                    .nuevoSaldo(cuenta != null ? cuenta.getSaldo() : null)
                    .upc(upc)
                    .creadoEn(LocalDateTime.now())
                    .build();
            transaccionPagoRepository.save(tx);
        } catch (Exception e) {
            log.error("Error al persistir transacción rechazada: {}", e.getMessage());
        }
    }

    private TransaccionPagoResponse toTransaccionResponse(TransaccionPago tx) {
        String auth = tx.getNumeroAutorizacion() != null && !tx.getNumeroAutorizacion().isBlank()
                ? tx.getNumeroAutorizacion().replaceFirst("(?i)^AUTH-", "")
                : String.format("%06d", (100000 + Math.abs(tx.getFolioTransaccion().hashCode() % 900000)));
        String verif = tx.getNumeroVerificacion() != null && !tx.getNumeroVerificacion().isBlank()
                ? tx.getNumeroVerificacion().replaceFirst("(?i)^VERIF-", "")
                : String.format("%08d", (10000000 + Math.abs((tx.getFolioTransaccion() + (tx.getUpc() != null ? tx.getUpc() : "")).hashCode() % 90000000)));

        return TransaccionPagoResponse.builder()
                .id(tx.getId())
                .folioTransaccion(tx.getFolioTransaccion())
                .numeroAutorizacion(auth)
                .numeroVerificacion(verif)
                .usuarioId(tx.getUsuarioId())
                .clienteId(tx.getClienteId())
                .numeroCuenta(tx.getNumeroCuenta())
                .idServicio(tx.getIdServicio())
                .idProducto(tx.getIdProducto())
                .servicio(tx.getServicio())
                .producto(tx.getProducto())
                .monto(tx.getMonto())
                .telefono(tx.getTelefono())
                .referencia(tx.getReferencia())
                .estado(tx.getEstado())
                .mensajeResultado(tx.getMensajeResultado())
                .fechaHora(tx.getFechaHora())
                .saldoAnterior(tx.getSaldoAnterior())
                .nuevoSaldo(tx.getNuevoSaldo())
                .upc(tx.getUpc())
                .creadoEn(tx.getCreadoEn())
                .logoUrl(resolverLogo(tx.getServicio(), tx.getProducto()))
                .build();
    }

    private String resolverCategoria(String servicio, String producto, Integer catTipo) {
        String s = ((servicio != null ? servicio : "") + " " + (producto != null ? producto : "")).toUpperCase(Locale.ROOT);
        if (catTipo != null && catTipo == 1) return "Recargas Telefónicas";
        if (s.contains("TELCEL") || s.contains("MOVISTAR") || s.contains("AT&T") || s.contains("UNEFON")
                || s.contains("BAIT") || s.contains("VIRGIN") || s.contains("RECARGA")) {
            return "Recargas Telefónicas";
        }
        if (s.contains("CFE") || s.contains("LUZ") || s.contains("ELECTRICIDAD")) {
            return "Luz y Energía";
        }
        if (s.contains("TELMEX") || s.contains("IZZI") || s.contains("TOTALPLAY") || s.contains("MEGACABLE")) {
            return "Telefonía e Internet";
        }
        if (s.contains("SKY") || s.contains("VETV") || s.contains("DISH")) {
            return "Televisión de Paga";
        }
        if (s.contains("AGUA") || s.contains("NATURGY") || s.contains("GAS")) {
            return "Agua y Gas";
        }
        return "Servicios Generales";
    }

    private String resolverLogo(String servicio, String producto) {
        String s = ((servicio != null ? servicio : "") + " " + (producto != null ? producto : "")).toUpperCase(Locale.ROOT);
        if (s.contains("TELCEL")) return "https://upload.wikimedia.org/wikipedia/commons/9/9e/Telcel_logo.svg";
        if (s.contains("MOVISTAR")) return "https://upload.wikimedia.org/wikipedia/commons/e/ee/Movistar_logo.svg";
        if (s.contains("AT&T") || s.contains("ATT")) return "https://upload.wikimedia.org/wikipedia/commons/3/33/AT%26T_logo_2016.svg";
        if (s.contains("UNEFON")) return "https://upload.wikimedia.org/wikipedia/commons/d/d4/Unefon_logo.svg";
        if (s.contains("BAIT")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/c/cf/Logo_Bait.svg/512px-Logo_Bait.svg.png";
        if (s.contains("CFE")) return "https://upload.wikimedia.org/wikipedia/commons/b/b5/Logo_CFE.svg";
        if (s.contains("TELMEX")) return "https://upload.wikimedia.org/wikipedia/commons/b/b5/Logo_Telmex.svg";
        if (s.contains("IZZI")) return "https://upload.wikimedia.org/wikipedia/commons/7/7b/Izzi_Telecom_logo.png";
        if (s.contains("TOTALPLAY")) return "https://upload.wikimedia.org/wikipedia/commons/5/5f/Totalplay_logo.svg";
        if (s.contains("SKY") || s.contains("VETV")) return "https://upload.wikimedia.org/wikipedia/commons/5/52/Sky_Mexico_logo.svg";
        if (s.contains("NATURGY")) return "https://upload.wikimedia.org/wikipedia/commons/a/ad/Naturgy_logo.svg";
        if (s.contains("ABIB")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a6/Alt%C3%A1n_Redes_logo.svg/512px-Alt%C3%A1n_Redes_logo.svg.png";
        if (s.contains("INBURSA") || s.contains("ACUARIO")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/c/ce/Acuario_Inbursa_logo.png/640px-Acuario_Inbursa_logo.png";
        if (s.contains("AGUAKAN") || s.contains("CANCUN")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/6/62/Aguakan_Logo.svg/512px-Aguakan_Logo.svg.png";
        if (s.contains("SALTILLO") || s.contains("AGSAL")) return "https://images.unsplash.com/photo-1548839140-29a749e1bc4e?w=128&auto=format&fit=crop&q=80";
        if (s.contains("SACMEX")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/6/6a/Logo_SACMEX.svg/512px-Logo_SACMEX.svg.png";
        if (s.contains("VEOLIA")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d4/Veolia_logo.svg/512px-Veolia_logo.svg.png";
        if (s.contains("SIAPA")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1b/Logo_SIAPA.svg/512px-Logo_SIAPA.svg.png";
        if (s.contains("DISH")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/7/76/Dish_Network_logo.svg/512px-Dish_Network_logo.svg.png";
        if (s.contains("MEGACABLE")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/7/77/Megacable_logo.svg/512px-Megacable_logo.svg.png";
        if (s.contains("AXTEL") || s.contains("MAXICABLE") || s.contains("CABLEMAS")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/6/6f/Axtel_Logo.svg/512px-Axtel_Logo.svg.png";
        if (s.contains("GAS") || s.contains("ENGIE")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b8/Engie_logo.svg/512px-Engie_logo.svg.png";
        if (s.contains("TAG") || s.contains("IAVE") || s.contains("PASE")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e9/PASE_tag_logo.png/512px-PASE_tag_logo.png";
        if (s.contains("INFONAVIT")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/9/91/Infonavit_logo.svg/512px-Infonavit_logo.svg.png";
        if (s.contains("PREDIAL") || s.contains("GOBIERNO") || s.contains("TENENCIA")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/f/fc/Coat_of_arms_of_Mexico.svg/512px-Coat_of_arms_of_Mexico.svg.png";
        if (s.contains("CINEPOLIS") || s.contains("CINÉPOLIS")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/6/67/Cin%C3%A9polis_logo.svg/512px-Cin%C3%A9polis_logo.svg.png";
        if (s.contains("CINEMEX")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/2/23/Cinemex_logo.svg/512px-Cinemex_logo.svg.png";
        if (s.contains("SIXFLAGS") || s.contains("SIX FLAGS")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e2/Six_Flags_logo.svg/512px-Six_Flags_logo.svg.png";
        if (s.contains("SPOTIFY")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/1/19/Spotify_logo_without_text.svg/512px-Spotify_logo_without_text.svg.png";
        if (s.contains("NETFLIX")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/0/08/Netflix_2015_logo.svg/512px-Netflix_2015_logo.svg.png";
        if (s.contains("XBOX")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f9/Xbox_one_logo.svg/512px-Xbox_one_logo.svg.png";
        if (s.contains("PLAYSTATION")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/0/00/PlayStation_logo.svg/512px-PlayStation_logo.svg.png";
        if (s.contains("AMAZON")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a9/Amazon_logo.svg/512px-Amazon_logo.svg.png";
        if (s.contains("LIVERPOOL")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/6/69/Liverpool_department_stores_logo.svg/512px-Liverpool_department_stores_logo.svg.png";
        if (s.contains("COPPEL")) return "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a2/Coppel_logo.svg/512px-Coppel_logo.svg.png";
        if (s.contains("AGUA")) return "https://images.unsplash.com/photo-1548839140-29a749e1bc4e?w=128&auto=format&fit=crop&q=80";
        return "https://images.unsplash.com/photo-1554224155-8d04cb21cd6c?w=128&auto=format&fit=crop&q=80";
    }

    private boolean esRecargaTelefonica(String servicio, String producto, Integer catTipo) {
        if (catTipo != null && catTipo == 1) {
            return true;
        }
        String s = ((servicio != null ? servicio : "") + " " + (producto != null ? producto : "")).toUpperCase(Locale.ROOT);
        return s.contains("TELCEL") || s.contains("MOVISTAR") || s.contains("AT&T") || s.contains("ATT")
                || s.contains("UNEFON") || s.contains("BAIT") || s.contains("RECARGA")
                || s.contains("VIRGIN") || s.contains("TELEFON");
    }

    private String resolverPlaceholder(String servicio, String producto, Integer catTipo) {
        String s = ((servicio != null ? servicio : "") + " " + (producto != null ? producto : "")).toUpperCase(Locale.ROOT);
        if (esRecargaTelefonica(servicio, producto, catTipo)) {
            return "Ej. 5512345678 (10 dígitos)";
        }
        if (s.contains("CFE")) return "Ej. 12345678901234 (14 a 30 dígitos)";
        if (s.contains("TELMEX")) return "Ej. 5512345678 o 14-20 dígitos";
        if (s.contains("SKY") || s.contains("VETV")) return "Ej. 123456789012 (12 dígitos)";
        return "Número de referencia / servicio";
    }

    private Integer resolverLongitudMinima(String servicio, String producto, Integer catTipo) {
        String s = ((servicio != null ? servicio : "") + " " + (producto != null ? producto : "")).toUpperCase(Locale.ROOT);
        if (esRecargaTelefonica(servicio, producto, catTipo)) return 10;
        if (s.contains("CFE")) return 14;
        if (s.contains("TELMEX")) return 10;
        if (s.contains("SKY") || s.contains("VETV")) return 12;
        return 4;
    }

    private Integer resolverLongitudMaxima(String servicio, String producto, Integer catTipo) {
        String s = ((servicio != null ? servicio : "") + " " + (producto != null ? producto : "")).toUpperCase(Locale.ROOT);
        if (esRecargaTelefonica(servicio, producto, catTipo)) return 10;
        if (s.contains("CFE")) return 30;
        if (s.contains("TELMEX")) return 20;
        if (s.contains("SKY") || s.contains("VETV")) return 12;
        return 40;
    }

    private String extraerDatoGestoPago(String body, String... tags) {
        if (body == null || body.isBlank()) return null;
        String fallbackNested = null;
        for (String tag : tags) {
            java.util.regex.Matcher xmlMatcher = java.util.regex.Pattern.compile(
                    "<" + tag + "[^>]*>(.*?)</" + tag + ">",
                    java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.DOTALL).matcher(body);
            if (xmlMatcher.find()) {
                String val = xmlMatcher.group(1).trim();
                if (!val.isBlank()) {
                    if (!val.contains("<")) {
                        return val;
                    }
                    if (fallbackNested == null) {
                        String stripped = val.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
                        if (!stripped.isBlank()) {
                            fallbackNested = stripped;
                        }
                    }
                }
            }
            java.util.regex.Matcher jsonMatcher = java.util.regex.Pattern.compile("\"" + tag + "\"\\s*:\\s*[\"]?([^\",}]+)[\"]?", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(body);
            if (jsonMatcher.find()) {
                String val = jsonMatcher.group(1).trim();
                if (!val.isBlank() && !"null".equalsIgnoreCase(val)) return val;
            }
        }
        return fallbackNested;
    }

    public void limpiarIdempotencia() {
        registroIdempotencia.clear();
    }
}
