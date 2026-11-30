package com.proyecto.servicios.service.auth;

import com.proyecto.servicios.entity.sf.SesionUsuario;
import com.proyecto.servicios.entity.sf.Usuario;
import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.entity.sf.clientes.Cuenta;
import com.proyecto.servicios.entity.sf.clientes.Domicilio;
import com.proyecto.servicios.model.auth.CambiarPasswordRecuperacionRequest;
import com.proyecto.servicios.model.auth.LoginRequest;
import com.proyecto.servicios.model.auth.LoginResponse;
import com.proyecto.servicios.model.auth.RegistroUsuarioRequest;
import com.proyecto.servicios.model.auth.SesionEstadoResponse;
import com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordRequest;
import com.proyecto.servicios.model.auth.SolicitarRecuperacionPasswordResponse;
import com.proyecto.servicios.model.auth.Verificar2FARecuperacionRequest;
import com.proyecto.servicios.model.auth.Verificar2FARecuperacionResponse;
import com.proyecto.servicios.repositorys.sf.SesionUsuarioRepository;
import com.proyecto.servicios.repositorys.sf.UsuarioRepository;
import com.proyecto.servicios.repositorys.sf.clientes.ClienteRepository;
import com.proyecto.servicios.repositorys.sf.clientes.CuentaRepository;
import com.proyecto.servicios.repositorys.sf.clientes.DomicilioRepository;
import com.proyecto.servicios.service.clientes.ErrorValidacionException;
import com.proyecto.servicios.service.pagos.DobleAutenticacionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class AuthService {

    public static final int TIEMPO_INACTIVIDAD_MINUTOS = 5;
    public static final int EXPIRACION_RECUPERACION_MINUTOS = 10;

    private final UsuarioRepository usuarioRepository;
    private final SesionUsuarioRepository sesionUsuarioRepository;
    private ClienteRepository clienteRepository;
    private CuentaRepository cuentaRepository;
    private DomicilioRepository domicilioRepository;
    private DobleAutenticacionService dobleAutenticacionService;

    private final Map<String, CodigoRecuperacionEntry> cacheRecuperacion = new ConcurrentHashMap<>();
    private final Map<String, TokenRecuperacionEntry> tokensRecuperacion = new ConcurrentHashMap<>();
    private static final SecureRandom RANDOM_AUTH = new SecureRandom();

    @lombok.Data
    @lombok.AllArgsConstructor
    private static class CodigoRecuperacionEntry {
        private String codigo;
        private LocalDateTime expiracion;
    }

    @lombok.Data
    @lombok.AllArgsConstructor
    private static class TokenRecuperacionEntry {
        private String token;
        private LocalDateTime expiracion;
    }

    public AuthService(UsuarioRepository usuarioRepository,
                       SesionUsuarioRepository sesionUsuarioRepository) {
        this.usuarioRepository = usuarioRepository;
        this.sesionUsuarioRepository = sesionUsuarioRepository;
    }

    @Autowired(required = false)
    public void setClienteRepository(ClienteRepository clienteRepository) {
        this.clienteRepository = clienteRepository;
    }

    @Autowired(required = false)
    public void setCuentaRepository(CuentaRepository cuentaRepository) {
        this.cuentaRepository = cuentaRepository;
    }

    @Autowired(required = false)
    public void setDomicilioRepository(DomicilioRepository domicilioRepository) {
        this.domicilioRepository = domicilioRepository;
    }

    @Autowired(required = false)
    public void setDobleAutenticacionService(DobleAutenticacionService dobleAutenticacionService) {
        this.dobleAutenticacionService = dobleAutenticacionService;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String correo = request.getCorreo().trim();
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correo)
                .orElse(null);

        if (usuario == null && clienteRepository != null) {
            Cliente clienteExistente = clienteRepository.findByCorreoElectronicoIgnoreCase(correo).orElse(null);
            if (clienteExistente != null) {
                usuario = new Usuario();
                usuario.setCorreo(clienteExistente.getCorreoElectronico());
                usuario.setPassword("Admin123!");
                String nombreCompleto = ((clienteExistente.getNombre() != null ? clienteExistente.getNombre() : "Usuario") + " "
                        + (clienteExistente.getApellidoPaterno() != null ? clienteExistente.getApellidoPaterno() : "")).trim();
                usuario.setNombre(nombreCompleto.isEmpty() ? "Usuario" : nombreCompleto);
                usuario.setActivo(true);
                usuario.setFechaCreacion(LocalDateTime.now());
                usuario = usuarioRepository.save(usuario);
            }
        }

        if (usuario == null || !usuario.getPassword().equals(request.getPassword())) {
            log.warn("Intento de login fallido: credenciales distintas para correo='{}'", correo);
            throw new CredencialesInvalidasException(
                    "Alerta: El correo y la contraseña son distintos a los registrados. Verifique sus credenciales.");
        }

        if (!usuario.isActivo()) {
            throw new ErrorValidacionException("Alerta: El usuario se encuentra inactivo.");
        }

        sesionUsuarioRepository.desactivarSesionesPrevias(usuario.getId());

        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime expiracion = ahora.plusMinutes(TIEMPO_INACTIVIDAD_MINUTOS);

        SesionUsuario sesion = new SesionUsuario();
        sesion.setUsuario(usuario);
        sesion.setCorreo(usuario.getCorreo());
        sesion.setToken(UUID.randomUUID().toString());
        sesion.setFechaInicio(ahora);
        sesion.setUltimaActividad(ahora);
        sesion.setFechaExpiracion(expiracion);
        sesion.setActiva(true);

        sesionUsuarioRepository.save(sesion);
        log.info("Sesión iniciada exitosamente para '{}'.", usuario.getCorreo());

        Long clienteId = null;
        String numeroCuenta = null;
        BigDecimal saldo = null;

        if (clienteRepository != null) {
            try {
                Cliente cliente = clienteRepository.findByCorreoElectronicoIgnoreCase(usuario.getCorreo()).orElse(null);
                if (cliente == null) {
                    cliente = autoProvisionarClienteYCuenta(usuario);
                }
                if (cliente != null) {
                    clienteId = cliente.getId();
                    if (cuentaRepository != null) {
                        List<Cuenta> cuentas = cuentaRepository.findByClienteId(cliente.getId());
                        if (cuentas != null && !cuentas.isEmpty()) {
                            Cuenta c = cuentas.get(0);
                            numeroCuenta = c.getNumeroCuenta();
                            saldo = c.getSaldo();
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("No se pudo obtener/provisionar cuenta para usuario '{}': {}", usuario.getCorreo(), e.getMessage());
            }
        }

        return LoginResponse.builder()
                .token(sesion.getToken())
                .correo(usuario.getCorreo())
                .nombre(usuario.getNombre())
                .clienteId(clienteId)
                .numeroCuenta(numeroCuenta)
                .saldo(saldo)
                .fechaInicio(ahora)
                .fechaExpiracion(expiracion)
                .tiempoInactividadMinutos(TIEMPO_INACTIVIDAD_MINUTOS)
                .mensaje("Inicio de sesión exitoso. Su sesión se cerrará automáticamente tras 5 minutos de inactividad.")
                .build();
    }

    @Transactional
    public Cliente autoProvisionarClienteYCuenta(Usuario usuario) {
        if (clienteRepository == null) return null;
        String correo = usuario.getCorreo().trim().toLowerCase();
        Cliente existente = clienteRepository.findByCorreoElectronicoIgnoreCase(correo).orElse(null);
        if (existente != null) {
            return existente;
        }

        Domicilio dom = new Domicilio();
        dom.setCalle("Av. Paseo de la Reforma");
        dom.setNumeroExterior("100");
        dom.setNumeroInterior("Piso 1");
        dom.setColonia("Centro");
        dom.setMunicipio("Cuauhtemoc");
        dom.setEstado("CDMX");
        dom.setCodigoPostal("06000");
        dom.setPais("Mexico");
        if (domicilioRepository != null) {
            dom = domicilioRepository.save(dom);
        }

        String[] parts = usuario.getNombre().trim().split("\\s+");
        String nombre = parts.length > 0 ? parts[0] : "Usuario";
        String apPaterno = parts.length > 1 ? parts[1] : "Perez";
        String apMaterno = parts.length > 2 ? parts[2] : "Lopez";

        long salt = Math.abs(usuario.getId() != null ? usuario.getId() : (long) correo.hashCode());
        char letraUnica = (char) ('A' + (int) (salt % 26));
        int digitoUnico = (int) (salt % 10);
        String curp = String.format("USER950101MDFPLM%c%d", letraUnica, digitoUnico);
        String rfc = String.format("USER950101%c%d%d", letraUnica, digitoUnico, (digitoUnico + 1) % 10);

        int retry = 0;
        while (clienteRepository.existsByCurp(curp) && retry < 25) {
            retry++;
            char c = (char) ('A' + ((salt + retry) % 26));
            curp = String.format("USER950101MDFPLM%c%d", c, (digitoUnico + retry) % 10);
        }
        retry = 0;
        while (clienteRepository.existsByRfc(rfc) && retry < 25) {
            retry++;
            char c = (char) ('A' + ((salt + retry) % 26));
            rfc = String.format("USER950101%c%d%d", c, (digitoUnico + retry) % 10, (digitoUnico + retry + 1) % 10);
        }

        Cliente cliente = new Cliente();
        cliente.setNombre(nombre);
        cliente.setSegundoNombre(parts.length > 3 ? parts[3] : null);
        cliente.setApellidoPaterno(apPaterno);
        cliente.setApellidoMaterno(apMaterno);
        cliente.setFechaNacimiento(LocalDate.of(1995, 1, 1));
        cliente.setCurp(curp);
        cliente.setRfc(rfc);
        cliente.setSexo("Femenino");
        cliente.setNacionalidad("Mexicana");
        cliente.setEstadoCivil("Soltero");
        cliente.setCorreoElectronico(correo);
        cliente.setTelefonoMovil("5512345678");
        cliente.setOcupacion("Profesionista");
        cliente.setEmpresa("GestoPago");
        cliente.setIngresoMensual(new BigDecimal("25000.00"));
        cliente.setActivo(true);
        cliente.setFechaRegistro(LocalDateTime.now());
        cliente.setDomicilio(dom);

        Cliente guardado = clienteRepository.save(cliente);

        if (cuentaRepository != null) {
            String numCuenta = "4000" + String.format("%012d", Math.abs((correo + salt).hashCode() % 1000000000000L));
            if (cuentaRepository.findByNumeroCuenta(numCuenta).isEmpty()) {
                Cuenta c = new Cuenta();
                c.setCliente(guardado);
                c.setNumeroCuenta(numCuenta);
                c.setSaldo(new BigDecimal("10000.00"));
                c.setEstatus("ACTIVA");
                c.setFechaCreacion(LocalDateTime.now());
                cuentaRepository.save(c);
            }
        }
        return guardado;
    }

    @Transactional
    public SesionEstadoResponse validarSesion(String token) {
        if (token == null || token.isBlank()) {
            throw new SesionInvalidaException("Alerta: Se requiere un token de sesión para validar.");
        }

        String limpio = token.startsWith("Bearer ") ? token.substring(7).trim() : token.trim();
        SesionUsuario sesion = sesionUsuarioRepository.findByToken(limpio)
                .orElseThrow(() -> new SesionInvalidaException("Alerta: Token de sesión inexistente o inválido."));

        LocalDateTime ahora = LocalDateTime.now();

        if (!sesion.isActiva() || sesion.getFechaExpiracion().isBefore(ahora)) {
            if (sesion.isActiva()) {
                sesion.setActiva(false);
                sesionUsuarioRepository.save(sesion);
                log.info("Sesión '{}' cerrada automáticamente por inactividad (> 5 minutos).", sesion.getToken());
            }
            throw new SesionExpiradaException(
                    "Alerta: Sesión cerrada automáticamente por inactividad tras superar 5 minutos. Inicie sesión nuevamente.");
        }

        sesion.setUltimaActividad(ahora);
        sesion.setFechaExpiracion(ahora.plusMinutes(TIEMPO_INACTIVIDAD_MINUTOS));
        sesionUsuarioRepository.save(sesion);

        long segundosRestantes = Duration.between(ahora, sesion.getFechaExpiracion()).getSeconds();

        return SesionEstadoResponse.builder()
                .activa(true)
                .correo(sesion.getCorreo())
                .fechaInicio(sesion.getFechaInicio())
                .ultimaActividad(ahora)
                .fechaExpiracion(sesion.getFechaExpiracion())
                .segundosRestantes(Math.max(0, segundosRestantes))
                .mensaje("Sesión activa. Temporizador de inactividad de 5 minutos reiniciado.")
                .build();
    }

    @Transactional
    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String limpio = token.startsWith("Bearer ") ? token.substring(7).trim() : token.trim();
        sesionUsuarioRepository.findByToken(limpio).ifPresent(sesion -> {
            sesion.setActiva(false);
            sesionUsuarioRepository.save(sesion);
            log.info("Sesión '{}' cerrada manualmente por logout.", limpio);
        });
    }

    public boolean correoEnUso(String correo) {
        if (correo == null || correo.isBlank()) {
            return false;
        }
        String normalizado = correo.trim().toLowerCase(Locale.ROOT);
        boolean existeEnUsuarios = usuarioRepository.existsByCorreoIgnoreCase(normalizado);
        boolean existeEnClientes = clienteRepository != null && clienteRepository.existsByCorreoElectronicoIgnoreCase(normalizado);
        return existeEnUsuarios || existeEnClientes;
    }

    @Transactional
    public Usuario registrar(RegistroUsuarioRequest request) {
        String correo = request.getCorreo().trim().toLowerCase(Locale.ROOT);
        if (!com.proyecto.servicios.util.EmailValidator.esDominioValido(correo)) {
            throw new ErrorValidacionException("Alerta: " + com.proyecto.servicios.util.EmailValidator.obtenerMensajeError(correo));
        }
        if (correoEnUso(correo)) {
            throw new ErrorValidacionException("Alerta: Ya existe un usuario registrado con el correo: " + correo + ". Por favor ingresa otro correo o inicia sesión.");
        }

        Usuario usuario = new Usuario();
        usuario.setCorreo(correo);
        usuario.setPassword(request.getPassword());
        usuario.setNombre(request.getNombre().trim());
        usuario.setActivo(true);
        usuario.setFechaCreacion(LocalDateTime.now());

        Usuario guardado = usuarioRepository.save(usuario);
        if (clienteRepository != null) {
            try {
                if (request.getCurp() != null && !request.getCurp().isBlank()) {
                    registrarClienteCompleto(guardado, request);
                } else {
                    autoProvisionarClienteYCuenta(guardado);
                }
            } catch (Exception e) {
                log.warn("No se pudo registrar cliente para {}: {}", correo, e.getMessage());
                if (e instanceof ErrorValidacionException) {
                    throw (ErrorValidacionException) e;
                }
            }
        }
        return guardado;
    }

    @Transactional
    public Cliente registrarClienteCompleto(Usuario usuario, RegistroUsuarioRequest request) {
        if (clienteRepository == null) return null;
        String correo = usuario.getCorreo().trim().toLowerCase();
        Cliente existentePorCorreo = clienteRepository.findByCorreoElectronicoIgnoreCase(correo).orElse(null);
        if (existentePorCorreo != null) {
            return existentePorCorreo;
        }
        String curp = request.getCurp().trim().toUpperCase(Locale.ROOT);
        if (clienteRepository.existsByCurp(curp)) {
            throw new ErrorValidacionException("Alerta: Ya existe un cliente registrado con la CURP: " + curp);
        }

        String rfc = (request.getRfc() != null && !request.getRfc().isBlank())
                ? request.getRfc().trim().toUpperCase(Locale.ROOT)
                : curp.substring(0, Math.min(10, curp.length())) + "001";
        if (clienteRepository.existsByRfc(rfc)) {
            throw new ErrorValidacionException("Alerta: Ya existe un cliente registrado con el RFC: " + rfc);
        }

        Domicilio dom = new Domicilio();
        dom.setCalle(request.getCalle() != null && !request.getCalle().isBlank() ? request.getCalle().trim() : "Av. Principal");
        dom.setNumeroExterior(request.getNumeroExterior() != null && !request.getNumeroExterior().isBlank() ? request.getNumeroExterior().trim() : "1");
        dom.setNumeroInterior(request.getNumeroInterior() != null ? request.getNumeroInterior().trim() : null);
        dom.setColonia(request.getColonia() != null && !request.getColonia().isBlank() ? request.getColonia().trim() : "Centro");
        dom.setMunicipio(request.getMunicipio() != null && !request.getMunicipio().isBlank() ? request.getMunicipio().trim() : "Cuauhtemoc");
        dom.setEstado(request.getEstado() != null && !request.getEstado().isBlank() ? request.getEstado().trim() : "CDMX");
        dom.setCodigoPostal(request.getCodigoPostal() != null && !request.getCodigoPostal().isBlank() ? request.getCodigoPostal().trim() : "06000");
        dom.setPais(request.getPais() != null && !request.getPais().isBlank() ? request.getPais().trim() : "Mexico");
        if (domicilioRepository != null) {
            dom = domicilioRepository.save(dom);
        }

        String nombreCompleto = usuario.getNombre().trim();
        String[] parts = nombreCompleto.split("\\s+");
        String nombre = request.getNombre() != null && !request.getNombre().isBlank() ? request.getNombre().trim() : (parts.length > 0 ? parts[0] : "Usuario");
        String apPaterno = request.getApellidoPaterno() != null && !request.getApellidoPaterno().isBlank() ? request.getApellidoPaterno().trim() : (parts.length > 1 ? parts[1] : "Perez");
        String apMaterno = request.getApellidoMaterno() != null && !request.getApellidoMaterno().isBlank() ? request.getApellidoMaterno().trim() : (parts.length > 2 ? parts[2] : "Lopez");

        Cliente cliente = new Cliente();
        cliente.setNombre(nombre);
        cliente.setSegundoNombre(request.getSegundoNombre() != null ? request.getSegundoNombre().trim() : null);
        cliente.setApellidoPaterno(apPaterno);
        cliente.setApellidoMaterno(apMaterno);
        cliente.setFechaNacimiento(request.getFechaNacimiento() != null ? request.getFechaNacimiento() : LocalDate.of(1995, 1, 1));
        cliente.setCurp(curp);
        cliente.setRfc(rfc);
        cliente.setSexo(request.getSexo() != null && !request.getSexo().isBlank() ? request.getSexo().trim() : "Masculino");
        cliente.setNacionalidad(request.getNacionalidad() != null && !request.getNacionalidad().isBlank() ? request.getNacionalidad().trim() : "Mexicana");
        cliente.setEstadoCivil(request.getEstadoCivil() != null && !request.getEstadoCivil().isBlank() ? request.getEstadoCivil().trim() : "Soltero");
        cliente.setCorreoElectronico(correo);
        cliente.setTelefonoMovil(request.getTelefonoMovil() != null && !request.getTelefonoMovil().isBlank() ? request.getTelefonoMovil().trim() : "5512345678");
        cliente.setTelefonoAlternativo(request.getTelefonoAlternativo() != null ? request.getTelefonoAlternativo().trim() : null);
        cliente.setOcupacion(request.getOcupacion() != null && !request.getOcupacion().isBlank() ? request.getOcupacion().trim() : "Profesionista");
        cliente.setEmpresa(request.getEmpresa() != null && !request.getEmpresa().isBlank() ? request.getEmpresa().trim() : "Independiente");
        cliente.setIngresoMensual(request.getIngresoMensual() != null ? request.getIngresoMensual() : new BigDecimal("25000.00"));
        cliente.setActivo(true);
        cliente.setFechaRegistro(LocalDateTime.now());
        cliente.setDomicilio(dom);

        Cliente guardado = clienteRepository.save(cliente);

        if (cuentaRepository != null) {
            long salt = Math.abs(usuario.getId() != null ? usuario.getId() : (long) correo.hashCode());
            String numCuenta = "4000" + String.format("%012d", Math.abs((correo + salt).hashCode() % 1000000000000L));
            int retry = 0;
            while (cuentaRepository.findByNumeroCuenta(numCuenta).isPresent() && retry < 25) {
                retry++;
                numCuenta = "4000" + String.format("%012d", Math.abs((correo + salt + retry).hashCode() % 1000000000000L));
            }
            Cuenta c = new Cuenta();
            c.setCliente(guardado);
            c.setNumeroCuenta(numCuenta);
            c.setSaldo(new BigDecimal("10000.00"));
            c.setEstatus("ACTIVA");
            c.setFechaCreacion(LocalDateTime.now());
            cuentaRepository.save(c);
        }
        return guardado;
    }

    @Scheduled(fixedRate = 30000)
    @Transactional
    public void limpiarSesionesInactivasEnBd() {
        int cerradas = sesionUsuarioRepository.cerrarSesionesExpiradas(LocalDateTime.now());
        if (cerradas > 0) {
            log.info("Temporizador de inactividad: {} sesiones fueron cerradas automáticamente en la base de datos por superar 5 minutos.", cerradas);
        }
    }

    // ==========================================
    // RECUPERACIÓN DE CONTRASEÑA CON 2FA (GOOGLE AUTHENTICATOR / OTP)
    // ==========================================

    @Transactional
    public SolicitarRecuperacionPasswordResponse solicitarRecuperacionPassword(SolicitarRecuperacionPasswordRequest request) {
        if (request == null || request.getCorreo() == null || request.getCorreo().isBlank()) {
            throw new ErrorValidacionException("Alerta: El correo electrónico es requerido para la recuperación de contraseña.");
        }
        String correo = request.getCorreo().trim().toLowerCase(Locale.ROOT);
        if (!com.proyecto.servicios.util.EmailValidator.esDominioValido(correo)) {
            throw new ErrorValidacionException("Alerta: " + com.proyecto.servicios.util.EmailValidator.obtenerMensajeError(correo));
        }

        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correo).orElse(null);
        Cliente clienteExistente = (clienteRepository != null)
                ? clienteRepository.findByCorreoElectronicoIgnoreCase(correo).orElse(null)
                : null;

        if (usuario == null && clienteExistente != null) {
            // Si el correo ya existe en la tabla clientes (ej. seed inicial V9) pero no en usuarios,
            // creamos automáticamente su registro en usuarios para que pueda recuperar contraseña e iniciar sesión.
            usuario = new Usuario();
            usuario.setCorreo(correo);
            usuario.setPassword("Temporal123!");
            String nombreCompleto = ((clienteExistente.getNombre() != null ? clienteExistente.getNombre() : "Usuario") + " "
                    + (clienteExistente.getApellidoPaterno() != null ? clienteExistente.getApellidoPaterno() : "")).trim();
            usuario.setNombre(nombreCompleto.isEmpty() ? "Usuario" : nombreCompleto);
            usuario.setActivo(true);
            usuario.setFechaCreacion(LocalDateTime.now());
            usuario = usuarioRepository.save(usuario);
        }

        if (usuario == null) {
            throw new ErrorValidacionException("Alerta: No existe ninguna cuenta registrada con el correo: " + correo);
        }

        // Obtener o derivar clave secreta TOTP para Google Authenticator
        String totpSecret = null;
        if (clienteRepository != null) {
            Cliente cliente = clienteRepository.findByCorreoElectronicoIgnoreCase(correo).orElse(null);
            if (cliente != null) {
                if (cliente.getTotpSecret() != null && !cliente.getTotpSecret().isBlank()) {
                    totpSecret = cliente.getTotpSecret().trim();
                } else {
                    totpSecret = com.proyecto.servicios.util.TotpUtil.generarClaveDeterminista(cliente.getId(), correo);
                    cliente.setTotpSecret(totpSecret);
                    clienteRepository.save(cliente);
                }
            }
        }
        if (totpSecret == null || totpSecret.isBlank()) {
            totpSecret = com.proyecto.servicios.util.TotpUtil.generarClaveDeterminista(usuario.getId(), correo);
        }

        String totpUri = com.proyecto.servicios.util.TotpUtil.generarOtpAuthUri("BancoIntegrador", usuario.getCorreo(), totpSecret);
        String totpQrUrl = com.proyecto.servicios.util.TotpUtil.generarQrUrl(totpUri);

        // Generar código numérico alternativo de 6 dígitos para envío por correo
        int pin = RANDOM_AUTH.nextInt(1000000);
        String codigoEmail = String.format("%06d", pin);
        LocalDateTime exp = LocalDateTime.now().plusMinutes(EXPIRACION_RECUPERACION_MINUTOS);
        cacheRecuperacion.put(correo, new CodigoRecuperacionEntry(codigoEmail, exp));

        boolean emailEnviado = false;
        if (dobleAutenticacionService != null) {
            try {
                emailEnviado = dobleAutenticacionService.enviarCodigoRecuperacionPassword(
                        usuario.getCorreo(), usuario.getNombre(), codigoEmail);
            } catch (Exception e) {
                log.warn("No se pudo enviar código de recuperación por correo a {}: {}", correo, e.getMessage());
            }
        }

        log.info("Solicitud 2FA de recuperación iniciada para '{}'. Clave TOTP generada={}, Email OTP enviado={}",
                correo, totpSecret, emailEnviado);

        return SolicitarRecuperacionPasswordResponse.builder()
                .correo(usuario.getCorreo())
                .totpSecret(totpSecret)
                .totpQrUrl(totpQrUrl)
                .totpUri(totpUri)
                .codigoEnviadoCorreo(emailEnviado)
                .mensaje("Doble Factor de Autenticación listo. Ingresa el código de 6 dígitos generado en Google Authenticator o enviado a tu correo.")
                .build();
    }

    public Verificar2FARecuperacionResponse verificar2FARecuperacion(Verificar2FARecuperacionRequest request) {
        if (request == null || request.getCorreo() == null || request.getCorreo().isBlank()) {
            throw new ErrorValidacionException("Alerta: El correo electrónico es requerido.");
        }
        if (request.getCodigo() == null || !request.getCodigo().trim().matches("^\\d{6}$")) {
            throw new ErrorValidacionException("Alerta: El código de verificación debe contener exactamente 6 dígitos numéricos.");
        }

        String correo = request.getCorreo().trim().toLowerCase(Locale.ROOT);
        String codigo = request.getCodigo().trim();

        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correo).orElse(null);
        if (usuario == null) {
            throw new ErrorValidacionException("Alerta: No se encontró ningún usuario con el correo: " + correo);
        }

        String totpSecret = null;
        if (clienteRepository != null) {
            Cliente cliente = clienteRepository.findByCorreoElectronicoIgnoreCase(correo).orElse(null);
            if (cliente != null && cliente.getTotpSecret() != null && !cliente.getTotpSecret().isBlank()) {
                totpSecret = cliente.getTotpSecret().trim();
            }
        }
        if (totpSecret == null || totpSecret.isBlank()) {
            totpSecret = com.proyecto.servicios.util.TotpUtil.generarClaveDeterminista(usuario.getId(), correo);
        }

        boolean esValidoTotp = com.proyecto.servicios.util.TotpUtil.validarCodigo(totpSecret, codigo, 1);

        // 2. Validar contra código enviado al correo
        boolean esValidoEmail = false;
        CodigoRecuperacionEntry entry = cacheRecuperacion.get(correo);
        if (entry != null) {
            if (entry.getExpiracion().isAfter(LocalDateTime.now()) && entry.getCodigo().equals(codigo)) {
                esValidoEmail = true;
                cacheRecuperacion.remove(correo);
            } else if (entry.getExpiracion().isBefore(LocalDateTime.now())) {
                cacheRecuperacion.remove(correo);
            }
        }

        if (!esValidoTotp && !esValidoEmail) {
            log.warn("Código 2FA de recuperación inválido para {}", correo);
            throw new ErrorValidacionException("Alerta: El código 2FA ingresado es inválido o ha expirado. Verifique Google Authenticator o solicite un nuevo código.");
        }

        // Generar token de recuperación temporal de un solo uso válido por 10 minutos
        String tokenRecuperacion = UUID.randomUUID().toString();
        tokensRecuperacion.put(correo, new TokenRecuperacionEntry(tokenRecuperacion, LocalDateTime.now().plusMinutes(EXPIRACION_RECUPERACION_MINUTOS)));

        log.info("Código 2FA de recuperación verificado exitosamente para {}.", correo);

        return Verificar2FARecuperacionResponse.builder()
                .valido(true)
                .tokenRecuperacion(tokenRecuperacion)
                .correo(usuario.getCorreo())
                .mensaje("Doble factor 2FA verificado exitosamente. Ya puedes ingresar y confirmar tu nueva contraseña.")
                .build();
    }

    @Transactional
    public Map<String, Object> cambiarPasswordRecuperacion(CambiarPasswordRecuperacionRequest request) {
        if (request == null || request.getCorreo() == null || request.getCorreo().isBlank()) {
            throw new ErrorValidacionException("Alerta: El correo electrónico es requerido.");
        }
        String correo = request.getCorreo().trim().toLowerCase(Locale.ROOT);

        if (request.getNuevaPassword() == null || request.getNuevaPassword().trim().length() < 6 || request.getNuevaPassword().trim().length() > 50) {
            throw new ErrorValidacionException("Alerta: La nueva contraseña debe tener entre 6 y 50 caracteres.");
        }

        String token = request.getTokenRecuperacion() != null ? request.getTokenRecuperacion().trim() : "";
        TokenRecuperacionEntry tokenEntry = tokensRecuperacion.get(correo);
        if (tokenEntry == null || !tokenEntry.getToken().equals(token) || tokenEntry.getExpiracion().isBefore(LocalDateTime.now())) {
            tokensRecuperacion.remove(correo);
            throw new ErrorValidacionException("Alerta: El token de recuperación de contraseña es inválido o ha expirado. Por favor inicia el proceso nuevamente.");
        }

        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ErrorValidacionException("Alerta: No se encontró ningún usuario con el correo: " + correo));

        usuario.setPassword(request.getNuevaPassword().trim());
        usuarioRepository.save(usuario);

        tokensRecuperacion.remove(correo);
        log.info("Contraseña actualizada exitosamente tras validación 2FA con Google Authenticator para usuario '{}'", correo);

        return Map.of(
                "exito", true,
                "correo", usuario.getCorreo(),
                "mensaje", "Tu contraseña ha sido restablecida exitosamente. Ya puedes iniciar sesión con tu nueva contraseña."
        );
    }
}
