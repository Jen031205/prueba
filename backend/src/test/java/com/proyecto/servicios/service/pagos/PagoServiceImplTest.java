package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.client.GestoPagoTransactionClient;
import com.proyecto.servicios.entity.gestopago.Producto;
import com.proyecto.servicios.entity.gestopago.TransaccionPago;
import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.entity.sf.clientes.Cuenta;
import com.proyecto.servicios.model.pagos.CatalogoItemResponse;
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
import com.proyecto.servicios.service.pagos.Impl.PagoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PagoServiceImplTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CuentaRepository cuentaRepository;

    @Mock
    private DobleAutenticacionService dobleAutenticacionService;

    @Mock
    private CifradoService cifradoService;

    @Mock
    private PuntoRedAuthService puntoRedAuthService;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private GestoPagoTransactionClient gestoPagoTransactionClient;

    @Mock
    private TransaccionPagoRepository transaccionPagoRepository;

    @InjectMocks
    private PagoServiceImpl pagoService;

    private Cliente cliente;
    private Cuenta cuenta;
    private PagoCompraRequest request;

    @BeforeEach
    void setUp() {
        pagoService.limpiarIdempotencia();
        cliente = new Cliente();
        cliente.setId(10L);
        cliente.setNombre("Carlos");
        cliente.setApellidoPaterno("Sanchez");
        cliente.setCorreoElectronico("carlos@empresa.com");
        cliente.setTelefonoMovil("5512345678");
        cliente.setActivo(true);

        cuenta = new Cuenta();
        cuenta.setId(20L);
        cuenta.setNumeroCuenta("4000123456789012");
        cuenta.setSaldo(new BigDecimal("1500.00"));
        cuenta.setEstatus("ACTIVA");
        cuenta.setCliente(cliente);

        request = new PagoCompraRequest();
        request.setIdCliente(10L);
        request.setNumCuenta("4000123456789012");
        request.setIdProducto(823);
        request.setMonto(new BigDecimal("250.00"));
        request.setTelefono("5512345678");
        request.setReferencia("FAC-998811");
        request.setDobleAutentificacion("123456");
        request.setUnidad("1");
    }

    @Test
    void procesarPagoExitoso() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.validarCodigo(10L, "123456")).thenReturn(true);
        when(cifradoService.obtenerHoraLocal()).thenReturn("2026-10-23 18:00:00");
        when(cifradoService.generarUpc()).thenReturn("1234567890");
        when(cifradoService.cifrar(any())).thenReturn("cifradoBase64Fake");
        when(puntoRedAuthService.obtenerToken()).thenReturn("jwt-token-fake");

        PagoCompraResponse response = pagoService.procesarPago(request);

        assertNotNull(response);
        assertTrue(response.getEstado());
        assertEquals("00", response.getCodigo());
        assertNotNull(response.getNumeroAutorizacion());
        assertTrue(response.getNumeroAutorizacion().matches("^\\d{6}$"));
        assertNotNull(response.getNumeroVerificacion());
        assertTrue(response.getNumeroVerificacion().matches("^\\d{8}$"));
        assertEquals(new BigDecimal("1500.00"), response.getSaldoAnterior());
        assertEquals(new BigDecimal("1250.00"), response.getNuevoSaldo());
        assertEquals("jwt-token-fake", response.getToken());
        assertEquals("cifradoBase64Fake", response.getPeticionCifrada());
        assertNotNull(response.getDatosCompra());
        assertEquals("1234567890", response.getDatosCompra().getUpc());
        assertEquals("10", response.getDatosCompra().getIdCliente().toString());

        verify(cuentaRepository).save(cuenta);
        assertEquals(new BigDecimal("1250.00"), cuenta.getSaldo());
    }

    @Test
    void procesarPagoSin2FAEnviaCodigoAlCorreo() {
        request.setDobleAutentificacion(null);

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.generarYEnviarCodigo(cliente)).thenReturn(
                Solicitar2FAResponse.builder()
                        .estado(true)
                        .mensaje("Código generado")
                        .correoDestino("ca***@empresa.com")
                        .expiraEnMinutos(10)
                        .build()
        );

        PagoCompraResponse response = pagoService.procesarPago(request);

        assertNotNull(response);
        assertTrue(response.getEstado());
        assertEquals("2FA_REQUERIDO", response.getCodigo());
        assertTrue(response.getMensaje().contains("ca***@empresa.com"));
    }

    @Test
    void procesarPagoFallaClienteNoExiste() {
        when(clienteRepository.findById(99L)).thenReturn(Optional.empty());
        request.setIdCliente(99L);

        assertThrows(ClienteNoEncontradoException.class, () -> pagoService.procesarPago(request));
    }

    @Test
    void procesarPagoFallaClienteInactivo() {
        cliente.setActivo(false);
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("no se encuentra activo"));
    }

    @Test
    void procesarPagoFallaCuentaNoExiste() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.empty());

        assertThrows(CuentaNoEncontradaException.class, () -> pagoService.procesarPago(request));
    }

    @Test
    void procesarPagoFallaCuentaNoPerteneceAlCliente() {
        Cliente otroCliente = new Cliente();
        otroCliente.setId(99L);
        cuenta.setCliente(otroCliente);

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("no pertenece al cliente"));
    }

    @Test
    void procesarPagoFallaCuentaInactiva() {
        cuenta.setEstatus("BLOQUEADA");
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("no se encuentra activa"));
    }

    @Test
    void procesarPagoFallaSaldoInsuficiente() {
        cuenta.setSaldo(new BigDecimal("100.00"));
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("Saldo insuficiente"));
    }

    @Test
    void procesarPagoFalla2FAInvalido() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.validarCodigo(10L, "123456"))
                .thenThrow(new ErrorValidacionException("El código de doble autenticación ingresado es incorrecto"));

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("doble autenticación"));
    }

    @Test
    void solicitar2FAExitoso() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(dobleAutenticacionService.generarYEnviarCodigo(cliente)).thenReturn(
                Solicitar2FAResponse.builder()
                        .estado(true)
                        .mensaje("Código enviado")
                        .correoDestino("ca***@empresa.com")
                        .expiraEnMinutos(10)
                        .build()
        );

        Solicitar2FARequest req2fa = new Solicitar2FARequest(10L, null);
        Solicitar2FAResponse resp = pagoService.solicitarDobleAutenticacion(req2fa);

        assertNotNull(resp);
        assertTrue(resp.getEstado());
        assertEquals("ca***@empresa.com", resp.getCorreoDestino());
    }

    @Test
    void procesarPagoFallaMontoNoCoincideConPrecioEnCatalogo() {
        Producto producto = new Producto();
        producto.setIdProducto(823);
        producto.setIdServicio(50);
        producto.setProducto("Paquete Datos 100");
        producto.setPrecio(new BigDecimal("100.00"));

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findByIdProducto(823)).thenReturn(Optional.of(producto));

        request.setMonto(new BigDecimal("99.00"));
        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("no coincide con el precio autorizado"));
    }

    @Test
    void procesarPagoFallaServicioNoCoincide() {
        Producto producto = new Producto();
        producto.setIdProducto(823);
        producto.setIdServicio(50);
        producto.setProducto("Paquete Datos 100");
        producto.setPrecio(new BigDecimal("250.00"));

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findByIdProducto(823)).thenReturn(Optional.of(producto));

        request.setIdServicio(99);
        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("no corresponde al servicio con ID 99"));
    }

    @Test
    void procesarPagoFallaOperacionDuplicada() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.validarCodigo(10L, "123456")).thenReturn(true);
        when(cifradoService.obtenerHoraLocal()).thenReturn("2026-10-23 18:00:00");
        when(cifradoService.generarUpc()).thenReturn("1234567890");
        when(cifradoService.cifrar(any())).thenReturn("cifradoBase64Fake");
        when(puntoRedAuthService.obtenerToken()).thenReturn("jwt-token-fake");

        // Primera ejecución exitosa
        pagoService.procesarPago(request);

        // Segunda ejecución inmediata con la misma referencia debe fallar por duplicada
        OperacionDuplicadaException ex = assertThrows(OperacionDuplicadaException.class,
                () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("Se previene cargo duplicado"));
    }

    @Test
    void procesarPagoConGestoPagoClientExitosoYConComprobante() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.validarCodigo(10L, "123456")).thenReturn(true);
        when(cifradoService.obtenerHoraLocal()).thenReturn("2026-10-23 18:00:00");
        when(cifradoService.generarUpc()).thenReturn("1234567890");
        when(cifradoService.cifrar(any())).thenReturn("cifradoBase64Fake");
        when(puntoRedAuthService.obtenerToken()).thenReturn("jwt-token-fake");
        when(gestoPagoTransactionClient.sendTx(any())).thenReturn(org.springframework.http.ResponseEntity.ok("OK"));

        PagoCompraResponse response = pagoService.procesarPago(request);
        assertNotNull(response);
        assertEquals("00", response.getCodigo());
        verify(gestoPagoTransactionClient).sendTx("cifradoBase64Fake");
        verify(dobleAutenticacionService).enviarComprobantePago(eq(cliente), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void procesarPagoConTimeoutDeGestoPagoNoHaceReverso() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.validarCodigo(10L, "123456")).thenReturn(true);
        when(cifradoService.obtenerHoraLocal()).thenReturn("2026-10-23 18:00:00");
        when(cifradoService.generarUpc()).thenReturn("1234567890");
        when(cifradoService.cifrar(any())).thenReturn("cifradoBase64Fake");
        when(puntoRedAuthService.obtenerToken()).thenReturn("jwt-token-fake");

        feign.Request feignReq = feign.Request.create(feign.Request.HttpMethod.POST, "/tx", java.util.Collections.emptyMap(), null, java.nio.charset.StandardCharsets.UTF_8, null);
        when(gestoPagoTransactionClient.sendTx(any())).thenThrow(new feign.RetryableException(504, "Gateway Timeout", feign.Request.HttpMethod.POST, (Long) null, feignReq));

        PagoCompraResponse response = pagoService.procesarPago(request);
        assertNotNull(response);
        assertEquals(Boolean.FALSE, response.getEstado());
        assertEquals("TIMEOUT_GESTOPAGO", response.getCodigo());
        assertNotNull(response.getMotivoRechazo());
    }

    @Test
    void procesarPagoConRechazo4xxGestoPagoLanzaExcepcion() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.validarCodigo(10L, "123456")).thenReturn(true);
        when(cifradoService.obtenerHoraLocal()).thenReturn("2026-10-23 18:00:00");
        when(cifradoService.generarUpc()).thenReturn("1234567890");
        when(cifradoService.cifrar(any())).thenReturn("cifradoBase64Fake");
        when(puntoRedAuthService.obtenerToken()).thenReturn("jwt-token-fake");

        feign.Request feignReq = feign.Request.create(feign.Request.HttpMethod.POST, "/tx", java.util.Collections.emptyMap(), null, java.nio.charset.StandardCharsets.UTF_8, null);
        when(gestoPagoTransactionClient.sendTx(any())).thenThrow(new feign.FeignException.BadRequest("Rechazo", feignReq, null, null));

        PagoCompraResponse response = pagoService.procesarPago(request);
        assertNotNull(response);
        assertEquals(Boolean.FALSE, response.getEstado());
        assertEquals("HTTP_400", response.getCodigo());
        assertNotNull(response.getMotivoRechazo());
    }

    @Test
    void procesarPagoProductoNoEncontradoEnCatalogo() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findByIdProducto(823)).thenReturn(Optional.empty());
        when(productoRepository.findById(823)).thenReturn(Optional.empty());
        when(productoRepository.count()).thenReturn(10L);

        assertThrows(ProductoNoEncontradoException.class, () -> pagoService.procesarPago(request));
    }

    @Test
    void solicitar2FAConNumeroCuenta() {
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.generarYEnviarCodigo(cliente)).thenReturn(
                Solicitar2FAResponse.builder().estado(true).mensaje("OK").build()
        );

        Solicitar2FARequest req = new Solicitar2FARequest(null, "4000123456789012");
        Solicitar2FAResponse resp = pagoService.solicitarDobleAutenticacion(req);
        assertTrue(resp.getEstado());
    }

    @Test
    void solicitar2FAValidacionesFalla() {
        Solicitar2FARequest reqVacio = new Solicitar2FARequest(null, "");
        assertThrows(ErrorValidacionException.class, () -> pagoService.solicitarDobleAutenticacion(reqVacio));

        cliente.setActivo(false);
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        Solicitar2FARequest reqInactivo = new Solicitar2FARequest(10L, null);
        assertThrows(ErrorValidacionException.class, () -> pagoService.solicitarDobleAutenticacion(reqInactivo));
    }

    @Test
    void validarReferenciaVacia() {
        ValidacionReferenciaRequest req = new ValidacionReferenciaRequest(823, 1, "");
        ValidacionReferenciaResponse resp = pagoService.validarReferencia(req);
        org.junit.jupiter.api.Assertions.assertFalse(resp.isValida());
        org.junit.jupiter.api.Assertions.assertTrue(resp.getMensaje().contains("vacía"));
    }

    @Test
    void validarReferenciaCelularTelcel() {
        Producto prodTelcel = new Producto();
        prodTelcel.setId(1);
        prodTelcel.setIdProducto(823);
        prodTelcel.setServicio("Telcel");
        prodTelcel.setProducto("Paquete Amigo 100");
        prodTelcel.setIdCatTipoServicio(1);

        when(productoRepository.findByIdProducto(823)).thenReturn(Optional.of(prodTelcel));

        ValidacionReferenciaRequest reqValida = new ValidacionReferenciaRequest(823, 1, "5512345678");
        ValidacionReferenciaResponse respValida = pagoService.validarReferencia(reqValida);
        assertTrue(respValida.isValida());

        ValidacionReferenciaRequest reqInvalida = new ValidacionReferenciaRequest(823, 1, "55123");
        ValidacionReferenciaResponse respInvalida = pagoService.validarReferencia(reqInvalida);
        org.junit.jupiter.api.Assertions.assertFalse(respInvalida.isValida());
    }

    @Test
    void validarReferenciaCFE() {
        Producto prodCFE = new Producto();
        prodCFE.setId(2);
        prodCFE.setIdProducto(901);
        prodCFE.setServicio("CFE");
        prodCFE.setProducto("CFE Electricidad");

        when(productoRepository.findByIdProducto(901)).thenReturn(Optional.of(prodCFE));

        ValidacionReferenciaRequest reqValida = new ValidacionReferenciaRequest(901, 2, "12345678901234");
        ValidacionReferenciaResponse respValida = pagoService.validarReferencia(reqValida);
        assertTrue(respValida.isValida());

        ValidacionReferenciaRequest reqInvalida = new ValidacionReferenciaRequest(901, 2, "123");
        ValidacionReferenciaResponse respInvalida = pagoService.validarReferencia(reqInvalida);
        org.junit.jupiter.api.Assertions.assertFalse(respInvalida.isValida());
    }

    @Test
    void validarReferenciaTelmex() {
        Producto prodTelmex = new Producto();
        prodTelmex.setId(3);
        prodTelmex.setIdProducto(902);
        prodTelmex.setServicio("Telmex");
        prodTelmex.setProducto("Telmex Recibo");

        when(productoRepository.findByIdProducto(902)).thenReturn(Optional.of(prodTelmex));

        ValidacionReferenciaRequest req10 = new ValidacionReferenciaRequest(902, 3, "5512345678");
        assertTrue(pagoService.validarReferencia(req10).isValida());

        ValidacionReferenciaRequest req16 = new ValidacionReferenciaRequest(902, 3, "1234567890123456");
        assertTrue(pagoService.validarReferencia(req16).isValida());

        ValidacionReferenciaRequest reqInvalida = new ValidacionReferenciaRequest(902, 3, "123");
        org.junit.jupiter.api.Assertions.assertFalse(pagoService.validarReferencia(reqInvalida).isValida());
    }

    @Test
    void validarReferenciaSky() {
        Producto prodSky = new Producto();
        prodSky.setId(4);
        prodSky.setIdProducto(903);
        prodSky.setServicio("Sky");
        prodSky.setProducto("Sky prepago");

        when(productoRepository.findByIdProducto(903)).thenReturn(Optional.of(prodSky));

        ValidacionReferenciaRequest reqValida = new ValidacionReferenciaRequest(903, 4, "123456789012");
        assertTrue(pagoService.validarReferencia(reqValida).isValida());

        ValidacionReferenciaRequest reqInvalida = new ValidacionReferenciaRequest(903, 4, "12345");
        org.junit.jupiter.api.Assertions.assertFalse(pagoService.validarReferencia(reqInvalida).isValida());
    }

    @Test
    void validarReferenciaGeneral() {
        ValidacionReferenciaRequest reqValida = new ValidacionReferenciaRequest(999, 9, "REF-12345");
        assertTrue(pagoService.validarReferencia(reqValida).isValida());

        ValidacionReferenciaRequest reqInvalida = new ValidacionReferenciaRequest(999, 9, "AB");
        org.junit.jupiter.api.Assertions.assertFalse(pagoService.validarReferencia(reqInvalida).isValida());
    }

    @Test
    void obtenerHistorial() {
        TransaccionPago tx = TransaccionPago.builder()
                .id(1L)
                .folioTransaccion("TX-123456789012")
                .clienteId(10L)
                .numeroCuenta("4000123456789012")
                .idProducto(823)
                .monto(new BigDecimal("100.00"))
                .referencia("5512345678")
                .estado("EXITOSA")
                .servicio("Telcel")
                .producto("Amigo 100")
                .creadoEn(java.time.LocalDateTime.now())
                .build();

        when(transaccionPagoRepository.findByClienteIdOrderByCreadoEnDesc(10L)).thenReturn(java.util.List.of(tx));
        when(transaccionPagoRepository.findByNumeroCuentaOrderByCreadoEnDesc("4000123456789012")).thenReturn(java.util.List.of(tx));
        when(transaccionPagoRepository.findAllByOrderByCreadoEnDesc()).thenReturn(java.util.List.of(tx));

        java.util.List<TransaccionPagoResponse> list1 = pagoService.obtenerHistorial(10L, null);
        assertEquals(1, list1.size());
        assertEquals("TX-123456789012", list1.get(0).getFolioTransaccion());

        java.util.List<TransaccionPagoResponse> list2 = pagoService.obtenerHistorial(null, "4000123456789012");
        assertEquals(1, list2.size());

        java.util.List<TransaccionPagoResponse> list3 = pagoService.obtenerHistorial(null, null);
        assertEquals(1, list3.size());
    }

    @Test
    void obtenerDetalleTransaccion() {
        TransaccionPago tx = TransaccionPago.builder()
                .id(1L)
                .folioTransaccion("TX-ABC123456789")
                .monto(new BigDecimal("200.00"))
                .estado("EXITOSA")
                .servicio("CFE")
                .producto("CFE Electricidad")
                .referencia("12345678901234")
                .numeroCuenta("4000123456789012")
                .creadoEn(java.time.LocalDateTime.now())
                .build();

        when(transaccionPagoRepository.findByFolioTransaccion("TX-ABC123456789")).thenReturn(Optional.of(tx));
        when(transaccionPagoRepository.findByFolioTransaccion("TX-INEXISTENTE")).thenReturn(Optional.empty());

        TransaccionPagoResponse detalle = pagoService.obtenerDetalleTransaccion("TX-ABC123456789");
        assertNotNull(detalle);
        assertEquals("TX-ABC123456789", detalle.getFolioTransaccion());
        assertNotNull(detalle.getNumeroAutorizacion());
        assertTrue(detalle.getNumeroAutorizacion().matches("^\\d{6}$"));
        assertNotNull(detalle.getNumeroVerificacion());
        assertTrue(detalle.getNumeroVerificacion().matches("^\\d{8}$"));

        assertThrows(ErrorValidacionException.class, () -> pagoService.obtenerDetalleTransaccion("TX-INEXISTENTE"));
    }

    @Test
    void obtenerCatalogoEnriquecido() {
        Producto p1 = new Producto();
        p1.setId(1);
        p1.setIdProducto(823);
        p1.setIdServicio(1);
        p1.setServicio("Telcel");
        p1.setProducto("Amigo 100");
        p1.setPrecio(new BigDecimal("100.00"));

        Producto p2 = new Producto();
        p2.setId(2);
        p2.setIdProducto(901);
        p2.setIdServicio(2);
        p2.setServicio("CFE");
        p2.setProducto("Luz CFE");

        when(productoRepository.findAll()).thenReturn(java.util.List.of(p1, p2));

        java.util.List<CatalogoItemResponse> cat = pagoService.obtenerCatalogoEnriquecido();
        assertEquals(2, cat.size());
        assertEquals("Recargas Telefónicas", cat.get(0).getCategoria());
        assertEquals(10, cat.get(0).getLongitudMinima());
        assertEquals(10, cat.get(0).getLongitudMaxima());
        assertEquals("Luz y Energía", cat.get(1).getCategoria());
        assertEquals(30, cat.get(1).getLongitudMaxima());
        assertNotNull(cat.get(0).getLogoUrl());
        assertNotNull(cat.get(1).getLogoUrl());
    }

    @Test
    void procesarPagoConTelefonoInvalidoLanzaErrorValidacion() {
        request.setTelefono("9999"); // Ni '1' ni 10 dígitos

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));

        ErrorValidacionException ex = assertThrows(ErrorValidacionException.class, () -> pagoService.procesarPago(request));
        assertTrue(ex.getMessage().contains("no es válido según la documentación de GestoPago"));
    }

    @Test
    void procesarPagoServicioGeneralConTelefonoUnoExitoso() {
        request.setTelefono("1"); // GestoPago standard para servicios generales

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByNumeroCuenta("4000123456789012")).thenReturn(Optional.of(cuenta));
        when(dobleAutenticacionService.validarCodigo(10L, "123456")).thenReturn(true);
        when(cifradoService.obtenerHoraLocal()).thenReturn("2026-10-23 18:00:00");
        when(cifradoService.generarUpc()).thenReturn("1234567890");
        when(cifradoService.cifrar(any())).thenReturn("cifradoBase64Fake");
        when(puntoRedAuthService.obtenerToken()).thenReturn("jwt-token-fake");

        PagoCompraResponse response = pagoService.procesarPago(request);
        assertNotNull(response);
        assertEquals("00", response.getCodigo());
        assertEquals("1", response.getDatosCompra().getTelefono());
    }
}
