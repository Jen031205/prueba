package com.proyecto.servicios.service.clientes;

import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.entity.sf.clientes.Cuenta;
import com.proyecto.servicios.entity.sf.clientes.Domicilio;
import com.proyecto.servicios.model.clientes.ClienteActualizacionRequest;
import com.proyecto.servicios.model.clientes.ClienteBusquedaRequest;
import com.proyecto.servicios.model.clientes.ClienteConsultaRequest;
import com.proyecto.servicios.model.clientes.ClientePatchRequest;
import com.proyecto.servicios.model.clientes.ClienteRequest;
import com.proyecto.servicios.model.clientes.ClienteResponse;
import com.proyecto.servicios.model.clientes.DomicilioRequest;
import com.proyecto.servicios.repositorys.sf.clientes.ClienteRepository;
import com.proyecto.servicios.repositorys.sf.clientes.CuentaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CuentaRepository cuentaRepository;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private ClienteService clienteService;

    @Test
    void crearGuardaClienteYCuentaActivaConSaldoCero() {
        when(clienteRepository.existsByCurp("GALA900101MDFRNN09")).thenReturn(false);
        when(clienteRepository.existsByRfc("GALA900101ABC")).thenReturn(false);
        when(clienteRepository.existsByCorreoElectronicoIgnoreCase("ana@example.com")).thenReturn(false);
        when(clienteRepository.saveAndFlush(any(Cliente.class))).thenAnswer(invocation -> {
            Cliente cliente = invocation.getArgument(0);
            cliente.setId(12L);
            return cliente;
        });
        when(cuentaRepository.saveAndFlush(any(Cuenta.class))).thenAnswer(invocation -> invocation.getArgument(0));
        org.mockito.Mockito.doAnswer(invocation -> {
            Cuenta cuenta = invocation.getArgument(0);
            cuenta.setNumeroCuenta("4100000000000001");
            return null;
        }).when(entityManager).refresh(any(Cuenta.class));

        ClienteResponse response = clienteService.crear(solicitudValida());

        assertEquals(12L, response.getId());
        assertEquals(1, response.getCuentas().size());
        assertEquals("4100000000000001", response.getCuentas().get(0).getNumeroCuenta());
        assertEquals("ACTIVA", response.getCuentas().get(0).getEstatus());
        assertEquals(BigDecimal.ZERO, response.getCuentas().get(0).getSaldo());
        verify(clienteRepository).saveAndFlush(any(Cliente.class));
        verify(cuentaRepository).saveAndFlush(any(Cuenta.class));
    }

    @Test
    void crearRechazaCurpDuplicada() {
        when(clienteRepository.existsByCurp("GALA900101MDFRNN09")).thenReturn(true);

        assertThrows(CurpDuplicadaException.class, () -> clienteService.crear(solicitudValida()));

        verify(clienteRepository, never()).saveAndFlush(any(Cliente.class));
        verify(cuentaRepository, never()).saveAndFlush(any(Cuenta.class));
    }

    @Test
    void crearRechazaRfcDuplicado() {
        when(clienteRepository.existsByCurp("GALA900101MDFRNN09")).thenReturn(false);
        when(clienteRepository.existsByRfc("GALA900101ABC")).thenReturn(true);

        assertThrows(RfcDuplicadoException.class, () -> clienteService.crear(solicitudValida()));

        verify(clienteRepository, never()).saveAndFlush(any(Cliente.class));
    }

    @Test
    void crearRechazaCorreoDuplicado() {
        when(clienteRepository.existsByCurp("GALA900101MDFRNN09")).thenReturn(false);
        when(clienteRepository.existsByRfc("GALA900101ABC")).thenReturn(false);
        when(clienteRepository.existsByCorreoElectronicoIgnoreCase("ana@example.com")).thenReturn(true);

        assertThrows(CorreoDuplicadoException.class, () -> clienteService.crear(solicitudValida()));

        verify(clienteRepository, never()).saveAndFlush(any(Cliente.class));
    }

    @Test
    void buscarPorIdRetornaClienteCuandoExiste() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setNombre("Ana");
        cliente.setApellidoPaterno("Lopez");
        cliente.setApellidoMaterno("Garcia");
        cliente.setCurp("GALA900101MDFRNN09");
        cliente.setRfc("GALA900101ABC");
        cliente.setCorreoElectronico("ana@example.com");
        cliente.setActivo(true);

        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));

        ClienteResponse response = clienteService.buscarPorId(1L);
        assertNotNull(response);
        assertEquals("Ana", response.getNombre());
    }

    @Test
    void buscarPorIdLanzaExcepcionCuandoNoExiste() {
        when(clienteRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ClienteNoEncontradoException.class, () -> clienteService.buscarPorId(99L));
    }

    @Test
    void buscarPorCuentaRetornaTitular() {
        Cliente cliente = new Cliente();
        cliente.setId(5L);
        cliente.setNombre("Carlos");
        cliente.setApellidoPaterno("Perez");
        cliente.setApellidoMaterno("Diaz");
        cliente.setCurp("PEDC900101HDFRNN01");
        cliente.setRfc("PEDC900101XYZ");
        cliente.setCorreoElectronico("carlos@example.com");

        Cuenta cuenta = new Cuenta();
        cuenta.setNumeroCuenta("4100000000000005");
        cuenta.setCliente(cliente);

        when(cuentaRepository.findByNumeroCuenta("4100000000000005")).thenReturn(Optional.of(cuenta));

        ClienteResponse response = clienteService.buscarPorCuenta("4100000000000005");
        assertNotNull(response);
        assertEquals("Carlos", response.getNombre());
    }

    @Test
    void desactivarRealizaBajaLogicaYDesactivaCuentasActivas() {
        Cliente cliente = new Cliente();
        cliente.setId(10L);
        cliente.setActivo(true);

        Cuenta cuenta1 = new Cuenta();
        cuenta1.setNumeroCuenta("4100000000000010");
        cuenta1.setEstatus("ACTIVA");

        Cuenta cuenta2 = new Cuenta();
        cuenta2.setNumeroCuenta("4100000000000011");
        cuenta2.setEstatus("INACTIVA");

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente));
        when(cuentaRepository.findByClienteId(10L)).thenReturn(List.of(cuenta1, cuenta2));

        clienteService.desactivar(10L);

        assertFalse(cliente.isActivo());
        assertEquals("INACTIVA", cuenta1.getEstatus());
        assertEquals("INACTIVA", cuenta2.getEstatus());
        verify(clienteRepository).save(cliente);
    }

    @Test
    void actualizarModificaDatosPermitidos() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setCurp("GALA900101MDFRNN09");
        cliente.setRfc("GALA900101ABC");
        cliente.setCorreoElectronico("antiguo@example.com");
        cliente.setDomicilio(new Domicilio());

        ClienteActualizacionRequest actualizacion = new ClienteActualizacionRequest();
        actualizacion.setNombre("Ana Maria");
        actualizacion.setApellidoPaterno("Lopez");
        actualizacion.setApellidoMaterno("Garcia");
        actualizacion.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        actualizacion.setSexo("Masculino");
        actualizacion.setNacionalidad("Mexicana");
        actualizacion.setEstadoCivil("Casado");
        actualizacion.setCorreoElectronico("nuevo@example.com");
        actualizacion.setTelefonoMovil("5587654321");
        actualizacion.setOcupacion("Gerente");
        actualizacion.setEmpresa("Nueva Empresa");
        actualizacion.setIngresoMensual(new BigDecimal("35000.00"));

        DomicilioRequest dom = new DomicilioRequest();
        dom.setCalle("Insurgentes Sur");
        dom.setNumeroExterior("100");
        dom.setColonia("Del Valle");
        dom.setMunicipio("Benito Juarez");
        dom.setEstado("CDMX");
        dom.setCodigoPostal("03100");
        dom.setPais("Mexico");
        actualizacion.setDomicilio(dom);

        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("nuevo@example.com")).thenReturn(Optional.empty());
        when(clienteRepository.saveAndFlush(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ClienteResponse response = clienteService.actualizar(1L, actualizacion);

        assertEquals("Ana Maria", response.getNombre());
        assertEquals("nuevo@example.com", response.getCorreoElectronico());
        assertEquals("GALA900101MDFRNN09", response.getCurp());
        assertEquals("GALA900101ABC", response.getRfc());
    }

    @Test
    void registradosEntreRechazaRangoInvalido() {
        LocalDate desde = LocalDate.of(2026, 12, 31);
        LocalDate hasta = LocalDate.of(2026, 1, 1);

        assertThrows(ErrorValidacionException.class, () -> clienteService.registradosEntre(desde, hasta));
    }

    private static ClienteRequest solicitudValida() {
        ClienteRequest request = new ClienteRequest();
        request.setNombre("Ana");
        request.setApellidoPaterno("Lopez");
        request.setApellidoMaterno("Garcia");
        request.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        request.setCurp("GALA900101MDFRNN09");
        request.setRfc("GALA900101ABC");
        request.setSexo("Masculino");
        request.setNacionalidad("Mexicana");
        request.setEstadoCivil("Soltero");
        request.setCorreoElectronico("ana@example.com");
        request.setTelefonoMovil("5512345678");
        request.setOcupacion("Analista");
        request.setEmpresa("Empresa SA");
        request.setIngresoMensual(new BigDecimal("25000.00"));

        DomicilioRequest domicilio = new DomicilioRequest();
        domicilio.setCalle("Reforma");
        domicilio.setNumeroExterior("10");
        domicilio.setColonia("Centro");
        domicilio.setMunicipio("Cuauhtemoc");
        domicilio.setEstado("CDMX");
        domicilio.setCodigoPostal("06000");
        domicilio.setPais("Mexico");
        request.setDomicilio(domicilio);
        return request;
    }

    @Test
    void patchActualizaSoloCamposProporcionados() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setNombre("Original");
        cliente.setApellidoPaterno("Paterno");
        cliente.setApellidoMaterno("Materno");
        cliente.setTelefonoMovil("5511223344");
        cliente.setOcupacion("Analista");
        cliente.setActivo(true);

        when(clienteRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(clienteRepository.saveAndFlush(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ClientePatchRequest patchRequest = new ClientePatchRequest();
        patchRequest.setTelefonoMovil("5599887766");
        patchRequest.setOcupacion("Gerente");

        ClienteResponse response = clienteService.patch(1L, patchRequest);

        assertNotNull(response);
        assertEquals("Original", cliente.getNombre());
        assertEquals("5599887766", cliente.getTelefonoMovil());
        assertEquals("Gerente", cliente.getOcupacion());
    }

    @Test
    void consultarRetornaClientePorCurp() {
        Cliente cliente = new Cliente();
        cliente.setCurp("GALA900101MDFRNN09");
        cliente.setNombre("Ana");

        when(clienteRepository.findByCurp("GALA900101MDFRNN09")).thenReturn(Optional.of(cliente));

        ClienteConsultaRequest req = new ClienteConsultaRequest();
        req.setCurp("GALA900101MDFRNN09");

        ClienteResponse resp = clienteService.consultar(req);
        assertNotNull(resp);
        assertEquals("Ana", resp.getNombre());
    }

    @Test
    void consultarRetornaClientePorRfc() {
        Cliente cliente = new Cliente();
        cliente.setRfc("GALA900101ABC");
        cliente.setNombre("Ana");

        when(clienteRepository.findByRfc("GALA900101ABC")).thenReturn(Optional.of(cliente));

        ClienteConsultaRequest req = new ClienteConsultaRequest();
        req.setRfc("GALA900101ABC");

        ClienteResponse resp = clienteService.consultar(req);
        assertNotNull(resp);
        assertEquals("Ana", resp.getNombre());
    }

    @Test
    void consultarRetornaClientePorCorreo() {
        Cliente cliente = new Cliente();
        cliente.setCorreoElectronico("ana@example.com");
        cliente.setNombre("Ana");

        when(clienteRepository.findByCorreoElectronicoIgnoreCase("ana@example.com")).thenReturn(Optional.of(cliente));

        ClienteConsultaRequest req = new ClienteConsultaRequest();
        req.setCorreoElectronico("ana@example.com");

        ClienteResponse resp = clienteService.consultar(req);
        assertNotNull(resp);
        assertEquals("Ana", resp.getNombre());
    }

    @Test
    void consultarLanzaErrorValidacionSiNoEnviaCriterio() {
        ClienteConsultaRequest req = new ClienteConsultaRequest();
        assertThrows(ErrorValidacionException.class, () -> clienteService.consultar(req));
    }

    @Test
    void buscarConFiltrosRetornaLista() {
        Cliente cliente = new Cliente();
        cliente.setNombre("Ana");

        when(clienteRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class)))
                .thenReturn(List.of(cliente));

        ClienteBusquedaRequest req = new ClienteBusquedaRequest();
        req.setNombre("Ana");

        List<ClienteResponse> resp = clienteService.buscar(req);
        assertEquals(1, resp.size());
        assertEquals("Ana", resp.get(0).getNombre());
    }

    @Test
    void actualizarSinIdPorCurpModificaDatos() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setCurp("GALA900101MDFRNN09");
        cliente.setCorreoElectronico("antiguo@example.com");
        cliente.setDomicilio(new Domicilio());

        when(clienteRepository.findByCurp("GALA900101MDFRNN09")).thenReturn(Optional.of(cliente));
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("nuevo@example.com")).thenReturn(Optional.empty());
        when(clienteRepository.saveAndFlush(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ClienteActualizacionRequest actualizacion = new ClienteActualizacionRequest();
        actualizacion.setCurp("GALA900101MDFRNN09");
        actualizacion.setNombre("Ana Modificada");
        actualizacion.setApellidoPaterno("Lopez");
        actualizacion.setApellidoMaterno("Garcia");
        actualizacion.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        actualizacion.setSexo("Masculino");
        actualizacion.setNacionalidad("Mexicana");
        actualizacion.setEstadoCivil("Soltero");
        actualizacion.setCorreoElectronico("nuevo@example.com");
        actualizacion.setTelefonoMovil("5512345678");
        actualizacion.setOcupacion("Analista");
        actualizacion.setEmpresa("Empresa SA");
        actualizacion.setIngresoMensual(new BigDecimal("32000.00"));

        DomicilioRequest dom = new DomicilioRequest();
        dom.setCalle("Reforma");
        dom.setNumeroExterior("10");
        dom.setColonia("Centro");
        dom.setMunicipio("Cuauhtemoc");
        dom.setEstado("CDMX");
        dom.setCodigoPostal("06000");
        dom.setPais("Mexico");
        actualizacion.setDomicilio(dom);

        ClienteResponse resp = clienteService.actualizar(actualizacion);
        assertNotNull(resp);
        assertEquals("Ana Modificada", resp.getNombre());
        assertEquals("nuevo@example.com", resp.getCorreoElectronico());
    }

    @Test
    void patchSinIdPorCurpActualizaCampos() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setCurp("GALA900101MDFRNN09");
        cliente.setNombre("Original");
        cliente.setTelefonoMovil("5511223344");

        when(clienteRepository.findByCurp("GALA900101MDFRNN09")).thenReturn(Optional.of(cliente));
        when(clienteRepository.saveAndFlush(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ClientePatchRequest patchRequest = new ClientePatchRequest();
        patchRequest.setCurp("GALA900101MDFRNN09");
        patchRequest.setTelefonoMovil("5599887766");

        ClienteResponse resp = clienteService.patch(patchRequest);
        assertNotNull(resp);
        assertEquals("5599887766", resp.getTelefonoMovil());
    }

    @Test
    void testListarYListarActivos() {
        Cliente c = new Cliente();
        c.setId(1L);
        c.setActivo(true);
        c.setDomicilio(new Domicilio());
        when(clienteRepository.findAll()).thenReturn(List.of(c));
        when(clienteRepository.findByActivoTrue()).thenReturn(List.of(c));

        List<ClienteResponse> todos = clienteService.listar();
        assertEquals(1, todos.size());

        List<ClienteResponse> activos = clienteService.listarActivos();
        assertEquals(1, activos.size());
    }

    @Test
    void testRegistradosEntre() {
        LocalDate hoy = LocalDate.now();
        Cliente c = new Cliente();
        c.setId(1L);
        c.setDomicilio(new Domicilio());
        when(clienteRepository.findByFechaRegistroBetween(any(), any())).thenReturn(List.of(c));

        List<ClienteResponse> res = clienteService.registradosEntre(hoy.minusDays(5), hoy);
        assertEquals(1, res.size());

        assertThrows(ErrorValidacionException.class, () -> clienteService.registradosEntre(hoy, hoy.minusDays(1)));
        assertThrows(ErrorValidacionException.class, () -> clienteService.registradosEntre(null, hoy));
    }

    @Test
    void testBusquedasPorCamposIndividuales() {
        Cliente c = new Cliente();
        c.setId(10L);
        c.setCurp("GALA900101MDFRNN09");
        c.setRfc("GALA900101ABC");
        c.setCorreoElectronico("carlos@test.com");
        c.setDomicilio(new Domicilio());

        Cuenta cta = new Cuenta();
        cta.setNumeroCuenta("4100000000000001");
        cta.setCliente(c);

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(c));
        when(clienteRepository.findByCurp("GALA900101MDFRNN09")).thenReturn(Optional.of(c));
        when(clienteRepository.findByRfc("GALA900101ABC")).thenReturn(Optional.of(c));
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("carlos@test.com")).thenReturn(Optional.of(c));
        when(cuentaRepository.findByNumeroCuenta("4100000000000001")).thenReturn(Optional.of(cta));

        assertNotNull(clienteService.buscarPorId(10L));
        assertNotNull(clienteService.buscarPorCurp("GALA900101MDFRNN09"));
        assertNotNull(clienteService.buscarPorRfc("GALA900101ABC"));
        assertNotNull(clienteService.buscarPorCorreo("carlos@test.com"));
        assertNotNull(clienteService.buscarPorCuenta("4100000000000001"));

        when(clienteRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ClienteNoEncontradoException.class, () -> clienteService.buscarPorId(99L));
    }

    @Test
    void testConsultarConVariosIdentificadores() {
        Cliente c = new Cliente();
        c.setId(10L);
        c.setDomicilio(new Domicilio());

        when(clienteRepository.findByCurp("CURP123")).thenReturn(Optional.of(c));
        when(clienteRepository.findByRfc("RFC123")).thenReturn(Optional.of(c));
        when(clienteRepository.findByCorreoElectronicoIgnoreCase("test@test.com")).thenReturn(Optional.of(c));

        Cuenta cta = new Cuenta();
        cta.setCliente(c);
        when(cuentaRepository.findByNumeroCuenta("1234567890123456")).thenReturn(Optional.of(cta));

        ClienteConsultaRequest reqCurp = new ClienteConsultaRequest();
        reqCurp.setCurp("CURP123");
        assertNotNull(clienteService.consultar(reqCurp));

        ClienteConsultaRequest reqRfc = new ClienteConsultaRequest();
        reqRfc.setRfc("RFC123");
        assertNotNull(clienteService.consultar(reqRfc));

        ClienteConsultaRequest reqCorreo = new ClienteConsultaRequest();
        reqCorreo.setCorreoElectronico("test@test.com");
        assertNotNull(clienteService.consultar(reqCorreo));

        ClienteConsultaRequest reqCuenta = new ClienteConsultaRequest();
        reqCuenta.setNumeroCuenta("1234567890123456");
        assertNotNull(clienteService.consultar(reqCuenta));

        assertThrows(ErrorValidacionException.class, () -> clienteService.consultar(new ClienteConsultaRequest()));
    }

    @Test
    void testDesactivarClienteYCuentas() {
        Cliente c = new Cliente();
        c.setId(10L);
        c.setActivo(true);

        Cuenta cta = new Cuenta();
        cta.setEstatus("ACTIVA");

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(c));
        when(cuentaRepository.findByClienteId(10L)).thenReturn(List.of(cta));

        clienteService.desactivar(10L);

        assertFalse(c.isActivo());
        assertEquals("INACTIVA", cta.getEstatus());
        verify(clienteRepository).save(c);
    }

    @Test
    void testOperacionesCuentaEnClienteService() {
        Cuenta cta = new Cuenta();
        cta.setNumeroCuenta("4100000000000001");
        cta.setSaldo(new BigDecimal("2000.00"));
        cta.setEstatus("ACTIVA");
        cta.setCliente(new Cliente());

        when(cuentaRepository.findByNumeroCuenta("4100000000000001")).thenReturn(Optional.of(cta));
        when(cuentaRepository.findByEstatus("ACTIVA")).thenReturn(List.of(cta));

        assertNotNull(clienteService.buscarCuenta("4100000000000001"));
        assertNotNull(clienteService.consultarSaldo("4100000000000001"));
        assertEquals(1, clienteService.listarCuentasActivas().size());
    }

    @Test
    void testPatchConIdYValidaciones() {
        Cliente c = new Cliente();
        c.setId(5L);
        c.setNombre("Original");
        c.setDomicilio(new Domicilio());

        when(clienteRepository.findById(5L)).thenReturn(Optional.of(c));
        when(clienteRepository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        ClientePatchRequest patch = new ClientePatchRequest();
        patch.setSegundoNombre("Alberto");
        patch.setApellidoPaterno("Perez");
        patch.setApellidoMaterno("Lopez");
        patch.setSexo("Masculino");
        patch.setNacionalidad("Mexicana");
        patch.setEstadoCivil("Casado");
        patch.setOcupacion("Doctor");
        patch.setEmpresa("Clinica");
        patch.setIngresoMensual(new BigDecimal("45000.00"));
        patch.setActivo(false);

        var domPatch = new com.proyecto.servicios.model.clientes.DomicilioPatchRequest();
        domPatch.setCalle("Calle Nueva");
        domPatch.setNumeroExterior("12");
        domPatch.setNumeroInterior("3");
        domPatch.setColonia("Nva Colonia");
        domPatch.setMunicipio("Toluca");
        domPatch.setEstado("MEX");
        domPatch.setCodigoPostal("50000");
        domPatch.setPais("Mexico");
        patch.setDomicilio(domPatch);

        ClienteResponse resp = clienteService.patch(5L, patch);
        assertNotNull(resp);
        assertEquals("Alberto", resp.getSegundoNombre());
        assertEquals("Perez", resp.getApellidoPaterno());
        assertEquals("Calle Nueva", resp.getDomicilio().getCalle());

        // Error menor de edad
        ClientePatchRequest patchMenor = new ClientePatchRequest();
        patchMenor.setFechaNacimiento(LocalDate.now().minusYears(15));
        assertThrows(ErrorValidacionException.class, () -> clienteService.patch(5L, patchMenor));
    }
}