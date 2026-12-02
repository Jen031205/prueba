package com.proyecto.servicios.service.pagos.Impl;

import com.proyecto.servicios.entity.sf.clientes.Cliente;
import com.proyecto.servicios.model.pagos.Solicitar2FAResponse;
import com.proyecto.servicios.service.clientes.ErrorValidacionException;
import com.proyecto.servicios.service.pagos.DobleAutenticacionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import com.proyecto.servicios.client.BrevoEmailClient;
import com.proyecto.servicios.model.pagos.brevo.BrevoEmailRequest;
import com.proyecto.servicios.model.pagos.brevo.BrevoEmailResponse;
import com.proyecto.servicios.model.pagos.brevo.BrevoRecipient;
import com.proyecto.servicios.model.pagos.brevo.BrevoSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class DobleAutenticacionServiceImpl implements DobleAutenticacionService {

    private static final int EXPIRACION_MINUTOS = 10;
    private static final String DEFAULT_CLIENTE = "Cliente";
    private static final String DIV_CIERRE = "</div>";
    private static final String TR_TD_CIERRE = "</td></tr>";
    private static final String SALUDO_HOLA = "Hola ";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<Long, Codigo2FAEntry> cacheCodigos = new ConcurrentHashMap<>();

    private final BrevoEmailClient brevoEmailClient;
    private final JavaMailSender mailSender;

    @Value("${brevo.api.key:}")
    private String brevoApiKey;

    @Value("${brevo.sender.name:Banco Integrador - Notificaciones}")
    private String brevoSenderName;

    @Value("${brevo.sender.email:notificaciones@banco.com}")
    private String brevoSenderEmail;

    @Value("${spring.mail.username:notificaciones@banco.com}")
    private String remitenteMail;

    private com.proyecto.servicios.repositorys.sf.clientes.ClienteRepository clienteRepository;

    public DobleAutenticacionServiceImpl() {
        this(null, null, null);
    }

    public DobleAutenticacionServiceImpl(BrevoEmailClient brevoEmailClient, JavaMailSender mailSender) {
        this(brevoEmailClient, mailSender, null);
    }

    @Autowired
    public DobleAutenticacionServiceImpl(@Autowired(required = false) BrevoEmailClient brevoEmailClient,
            @Autowired(required = false) JavaMailSender mailSender,
            @Autowired(required = false) com.proyecto.servicios.repositorys.sf.clientes.ClienteRepository clienteRepository) {
        this.brevoEmailClient = brevoEmailClient;
        this.mailSender = mailSender;
        this.clienteRepository = clienteRepository;
    }

    public String obtenerClaveTotpParaCliente(Long clienteId) {
        if (clienteId == null) {
            return "JBSWY3DPEHPK3PXP";
        }
        if (clienteRepository != null) {
            try {
                Cliente c = clienteRepository.findById(clienteId).orElse(null);
                if (c != null) {
                    if (c.getTotpSecret() != null && !c.getTotpSecret().isBlank()) {
                        return c.getTotpSecret().trim();
                    }
                    String secret = com.proyecto.servicios.util.TotpUtil.generarClaveDeterminista(c.getId(), c.getCorreoElectronico());
                    c.setTotpSecret(secret);
                    clienteRepository.save(c);
                    return secret;
                }
            } catch (Exception e) {
                log.warn("No fue posible consultar/guardar clave TOTP en BD para cliente {}: {}", clienteId, e.getMessage());
            }
        }
        return com.proyecto.servicios.util.TotpUtil.generarClaveDeterminista(clienteId, "cliente" + clienteId + "@banco.com");
    }

    @Override
    public java.util.Map<String, String> obtenerConfiguracionGoogleAuth(Cliente cliente) {
        if (cliente == null) {
            throw new ErrorValidacionException("El cliente no puede ser nulo");
        }
        String secret = obtenerClaveTotpParaCliente(cliente.getId());
        String uri = com.proyecto.servicios.util.TotpUtil.generarOtpAuthUri("BancoIntegrador", cliente.getCorreoElectronico(), secret);
        String qrUrl = com.proyecto.servicios.util.TotpUtil.generarQrUrl(uri);
        return java.util.Map.of(
                "clienteId", String.valueOf(cliente.getId()),
                "correo", cliente.getCorreoElectronico() != null ? cliente.getCorreoElectronico() : "",
                "secret", secret,
                "otpauthUri", uri,
                "qrUrl", qrUrl,
                "instrucciones", "Abre Google Authenticator en tu teléfono, pulsa '+' y escanea el código QR o ingresa la clave secreta manualmente."
        );
    }

    @Override
    public Solicitar2FAResponse generarYEnviarCodigo(Cliente cliente) {
        String codigo = String.format("%06d", RANDOM.nextInt(1000000));
        Instant expiraEn = Instant.now().plusSeconds(EXPIRACION_MINUTOS * 60L);

        cacheCodigos.put(cliente.getId(), new Codigo2FAEntry(codigo, expiraEn, 0));
        String correoDestinoReal = resolverDestinatario(cliente, null);
        if (!enviarCodigoAutenticacion(correoDestinoReal, cliente.getNombre(), codigo, "Autorización de compra")) {
            cacheCodigos.remove(cliente.getId());
            throw new ErrorValidacionException("No se pudo enviar el código de seguridad. Verifica la configuración del correo e inténtalo nuevamente.");
        }

        // Asegurar que la clave TOTP exista en BD para validar tokens de Google Authenticator,
        // pero NO exponer el secreto ni el QR en la respuesta de solicitud de compra.
        obtenerClaveTotpParaCliente(cliente.getId());

        return Solicitar2FAResponse.builder()
                .estado(true)
                .mensaje("Código de doble autenticación generado y enviado al correo electrónico. También puedes usar el token de 6 dígitos de tu app Google Authenticator.")
                .correoDestino(enmascararCorreo(correoDestinoReal != null ? correoDestinoReal : cliente.getCorreoElectronico()))
                .expiraEnMinutos(EXPIRACION_MINUTOS)
                .codigoDemo(null)
                .totpSecret(null)
                .totpQrUrl(null)
                .totpUri(null)
                .build();
    }

    @Override
    public boolean validarCodigo(Long clienteId, String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new ErrorValidacionException("El código de doble autenticación es obligatorio");
        }

        String codigoLimpio = codigo.trim();

        // 1. VALIDACIÓN CON GOOGLE AUTHENTICATOR (TOTP RFC 6238):
        String totpSecret = obtenerClaveTotpParaCliente(clienteId);
        if (totpSecret != null && com.proyecto.servicios.util.TotpUtil.validarCodigo(totpSecret, codigoLimpio, 1)) {
            log.info("Doble autenticación 2FA validada EXITOSAMENTE mediante Google Authenticator (TOTP) para cliente ID {}", clienteId);
            cacheCodigos.remove(clienteId);
            return true;
        }

        // 2. VALIDACIÓN CON CÓDIGO ENVIADO POR CORREO ELECTRÓNICO (Flujo original intacto):
        Codigo2FAEntry entry = cacheCodigos.get(clienteId);
        if (entry == null) {
            throw new ErrorValidacionException(
                    "El código de doble autenticación es incorrecto. Verifique el código en Google Authenticator o solicite uno nuevo por correo.");
        }

        if (Instant.now().isAfter(entry.expiraEn())) {
            cacheCodigos.remove(clienteId);
            throw new ErrorValidacionException(
                    "El código de doble autenticación ha expirado. Por favor solicita uno nuevo.");
        }

        if (!entry.codigo().equals(codigoLimpio)) {
            int fallos = entry.intentosFallidos() + 1;
            if (fallos >= 3) {
                cacheCodigos.remove(clienteId);
                log.warn("Código 2FA invalidado por seguridad tras 3 intentos fallidos para cliente {}", clienteId);
                throw new ErrorValidacionException(
                        "Has superado el número máximo de intentos permitidos (3). El código 2FA ha sido bloqueado por seguridad. Solicita uno nuevo o usa Google Authenticator.");
            } else {
                cacheCodigos.put(clienteId, new Codigo2FAEntry(entry.codigo(), entry.expiraEn(), fallos));
                int restantes = 3 - fallos;
                throw new ErrorValidacionException(
                        "El código de doble autenticación ingresado es incorrecto. Verifique en Google Authenticator o en su correo. Intentos restantes antes del bloqueo: "
                                + restantes);
            }
        }

        // Código válido por correo: se consume para evitar reutilización
        cacheCodigos.remove(clienteId);
        log.info("Doble autenticación 2FA validada exitosamente mediante código de correo para cliente {}", clienteId);
        return true;
    }

    @Override
    public void enviarComprobantePago(Cliente cliente, String folioTransaccion, BigDecimal monto,
            String referencia, String numeroCuenta, BigDecimal nuevoSaldo) {
        enviarComprobantePago(cliente, null, folioTransaccion, null, null, null, null, monto, referencia, numeroCuenta,
                nuevoSaldo);
    }

    @Override
    public void enviarComprobantePago(Cliente cliente, String correoAlternativo, String folioTransaccion,
            String numeroAutorizacion, String numeroVerificacion,
            String servicio, String producto,
            BigDecimal monto, String referencia, String numeroCuenta, BigDecimal nuevoSaldo) {
        String destinatario = resolverDestinatario(cliente, correoAlternativo);
        if (destinatario == null) {
            log.warn("No se encontró correo electrónico válido para enviar el comprobante de pago");
            return;
        }

        String nombre = (cliente != null && cliente.getNombre() != null) ? cliente.getNombre() : "Estimado Cliente";
        String aut = valorODefecto(numeroAutorizacion, "N/A");
        String verif = valorODefecto(numeroVerificacion, "N/A");
        String srv = valorODefecto(servicio, "Servicio GestoPago");
        String prod = valorODefecto(producto, "Pago de Servicio");

        String asunto = "¡Pago Exitoso! Ticket de Compra - Folio: " + folioTransaccion + " - " + srv;
        String fechaHora = LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String cuentaEnmascarada = enmascararCuenta(numeroCuenta);

        StringBuilder sbComp = new StringBuilder(2000);
        sbComp.append("<div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 12px; background-color: #ffffff;'>");
        sbComp.append("<div style='text-align: center; margin-bottom: 24px;'>");
        sbComp.append("  <div style='background-color: #ecfdf5; color: #059669; font-size: 20px; font-weight: bold; padding: 14px 24px; border-radius: 8px; display: inline-block;'>");
        sbComp.append("    &#10003; &#161;Pago Realizado con &#201;xito! - Ticket Digital de Compra");
        sbComp.append("  ").append(DIV_CIERRE);
        sbComp.append(DIV_CIERRE);
        sbComp.append("<p style='font-size: 15px; color: #334155;'>").append(SALUDO_HOLA).append("<strong>").append(nombre).append("</strong>,</p>");
        sbComp.append("<p style='font-size: 15px; color: #334155;'>Te confirmamos que tu transacci&#243;n de pago de servicios a trav&#233;s de <strong>GestoPago</strong> ha sido autorizada y procesada correctamente:</p>");
        sbComp.append("<table style='width: 100%; border-collapse: collapse; margin: 20px 0; font-size: 14px; color: #334155;'>");
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Folio de Transacci&#243;n:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(folioTransaccion).append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>No. de Autorizaci&#243;n:</td><td style='padding: 10px 0; font-weight: bold; color: #7c3aed; font-family: monospace; text-align: right;'>").append(aut).append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>No. de Verificaci&#243;n:</td><td style='padding: 10px 0; font-weight: bold; color: #4338ca; font-family: monospace; text-align: right;'>").append(verif).append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Servicio:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>").append(srv).append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Producto:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>").append(prod).append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Referencia del Servicio:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(referencia != null ? referencia : "N/A").append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Cuenta de Cargo:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(cuentaEnmascarada).append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 2px solid #059669;'><td style='padding: 12px 0; font-size: 16px; color: #0f172a; font-weight: bold;'>Importe Pagado:</td><td style='padding: 12px 0; font-size: 18px; font-weight: bold; color: #059669; text-align: right;'>$").append(monto != null ? monto : "0.00").append(" MXN").append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Nuevo Saldo Disponible:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>$").append(nuevoSaldo != null ? nuevoSaldo : "0.00").append(" MXN").append(TR_TD_CIERRE);
        sbComp.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Fecha y Hora:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>").append(fechaHora).append(TR_TD_CIERRE);
        sbComp.append("  <tr><td colspan='2' style='padding: 12px 0 0 0;'><div style='background-color: #f8fafc; border: 1px dashed #cbd5e1; padding: 10px; border-radius: 6px; font-size: 11px; color: #475569;'><strong>&#128222; Aclaraciones y Reclamos:</strong> Para cualquier duda, aclaraci&#243;n o reclamo sobre este pago, comun&#237;quese directamente al centro de atenci&#243;n a clientes del proveedor o al soporte oficial de GestoPago.</div></td></tr>");
        sbComp.append("</table>");
        sbComp.append("<p style='font-size: 13px; color: #94a3b8; border-top: 1px solid #f1f5f9; padding-top: 16px; margin-bottom: 0;'>Gracias por utilizar nuestra plataforma bancaria y GestoPago. Este correo certifica tu comprobante digital y ticket de compra de la operaci&#243;n.</p>");
        sbComp.append(DIV_CIERRE);
        String htmlContent = sbComp.toString();

        String textoPlano = SALUDO_HOLA + nombre + ",\n\n"
                + "¡Tu pago ha sido procesado exitosamente por GestoPago!\n"
                + "TICKET DE COMPRA DIGITAL\n"
                + "Folio: " + folioTransaccion + "\n"
                + "No. de Autorización: " + aut + "\n"
                + "No. de Verificación: " + verif + "\n"
                + "Servicio: " + srv + " (" + prod + ")\n"
                + "Referencia: " + referencia + "\n"
                + "Monto: $" + monto + " MXN\n"
                + "Cuenta: " + cuentaEnmascarada + "\n"
                + "Nuevo Saldo: $" + nuevoSaldo + " MXN\n"
                + "Fecha: " + fechaHora + "\n\n"
                + "Gracias por tu preferencia.\n";

        despacharCorreo(destinatario, nombre, asunto, htmlContent, textoPlano);
        log.info("Ticket de compra enviado exitosamente a {} (Folio={})", destinatario, folioTransaccion);
    }

    @Override
    public void enviarNotificacionRechazoPago(Cliente cliente, String correoAlternativo, String folioTransaccion,
            String motivoRechazo, String codigoError,
            String servicio, String producto,
            BigDecimal monto, String referencia, String numeroCuenta) {
        enviarNotificacionRechazoPago(cliente, correoAlternativo, folioTransaccion, "-1", "N/A",
                motivoRechazo, codigoError, servicio, producto, monto, referencia, numeroCuenta, null, null);
    }

    @Override
    public void enviarNotificacionRechazoPago(Cliente cliente, String correoAlternativo, String folioTransaccion,
            String numeroAutorizacion, String numeroVerificacion,
            String motivoRechazo, String codigoError,
            String servicio, String producto,
            BigDecimal monto, String referencia, String numeroCuenta,
            String upc, String leyenda) {
        String destinatario = resolverDestinatario(cliente, correoAlternativo);
        if (destinatario == null) {
            log.warn("No se encontró correo electrónico válido para enviar la notificación de pago no realizado");
            return;
        }

        String nombre = (cliente != null && cliente.getNombre() != null) ? cliente.getNombre() : "Estimado Cliente";
        String srv = valorODefecto(servicio, "Servicio GestoPago");
        String prod = valorODefecto(producto, "Pago de Servicio");
        String folio = valorODefecto(folioTransaccion, "TX-REJ-NA");
        String codigo = valorODefecto(codigoError, "-1");
        String aut = valorODefecto(numeroAutorizacion, "-1");
        String verif = valorODefecto(numeroVerificacion, "N/A");
        String motivo = valorODefecto(motivoRechazo, "Por el momento el carrier no responde, favor de intentar más tarde (Estatus -1).");
        String fechaHora = LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String cuentaEnmascarada = enmascararCuenta(numeroCuenta);

        String asunto = "Aviso: Transacción No Exitosa (Estatus -1) - " + srv + " (Folio: " + folio + ")";

        StringBuilder sbRej = new StringBuilder(2500);
        sbRej.append("<div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 24px; border: 1px solid #fee2e2; border-radius: 12px; background-color: #ffffff;'>");
        sbRej.append("<div style='text-align: center; margin-bottom: 24px;'>");
        sbRej.append("  <div style='background-color: #fef2f2; color: #dc2626; font-size: 18px; font-weight: bold; padding: 14px 24px; border-radius: 8px; border: 1px solid #fecaca; display: inline-block;'>");
        sbRej.append("    &#10005; Transacci&#243;n No Exitosa / Pago No Procesado (Estatus: -1)");
        sbRej.append("  ").append(DIV_CIERRE);
        sbRej.append(DIV_CIERRE);
        sbRej.append("<p style='font-size: 15px; color: #334155;'>").append(SALUDO_HOLA).append("<strong>").append(nombre).append("</strong>,</p>");
        sbRej.append("<p style='font-size: 15px; color: #334155;'>Te informamos que tu solicitud de pago para <strong>").append(prod).append(" (").append(srv).append(")</strong> no pudo ser completada por el carrier / proveedor GestoPago.</p>");
        sbRej.append("<div style='background-color: #fff1f2; border-left: 4px solid #e11d48; padding: 16px; margin: 20px 0; border-radius: 4px;'>");
        sbRej.append("  <p style='margin: 0 0 6px 0; font-size: 13px; font-weight: bold; color: #9f1239; text-transform: uppercase;'>Motivo / Respuesta de Proveedor:</p>");
        sbRej.append("  <p style='margin: 0; font-size: 15px; color: #881337; font-weight: 600; line-height: 1.4;'>").append(motivo).append("</p>");
        sbRej.append("  <p style='margin: 8px 0 0 0; font-size: 13px; color: #be123c; font-family: monospace;'><strong>Estatus de Diagn&#243;stico:</strong> ").append(codigo).append(" (Carrier no responde / Rechazado)</p>");
        sbRej.append(DIV_CIERRE);
        sbRej.append("<table style='width: 100%; border-collapse: collapse; margin: 20px 0; font-size: 14px; color: #334155;'>");
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Folio de Solicitud:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(folio).append(TR_TD_CIERRE);
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Estatus:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; color: #dc2626; text-align: right;'>-1 (No exitosa)</td></tr>");
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>No. de Autorizaci&#243;n:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; color: #dc2626; text-align: right;'>").append(aut).append(TR_TD_CIERRE);
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>No. de Verificaci&#243;n:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(verif).append(TR_TD_CIERRE);
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Servicio:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>").append(srv).append(TR_TD_CIERRE);
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Producto:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>").append(prod).append(TR_TD_CIERRE);
        if (upc != null && !upc.isBlank()) {
            sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>C&#243;digo UPC:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(upc).append(TR_TD_CIERRE);
        }
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Referencia ingresada:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(referencia != null ? referencia : "N/A").append(TR_TD_CIERRE);
        sbRej.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Cuenta de Cargo:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(cuentaEnmascarada).append(TR_TD_CIERRE);
        sbRej.append("  <tr style='border-bottom: 2px solid #e2e8f0;'><td style='padding: 12px 0; font-size: 15px; color: #0f172a;'>Importe Solicitado:</td><td style='padding: 12px 0; font-size: 16px; font-weight: bold; color: #dc2626; text-align: right;'>$").append(monto != null ? monto : "0.00").append(" MXN (No cobrado / Sin cargo)").append(TR_TD_CIERRE);
        sbRej.append("  <tr><td style='padding: 10px 0; color: #64748b;'>Fecha y Hora del Intento:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>").append(fechaHora).append(TR_TD_CIERRE);
        sbRej.append("</table>");
        if (leyenda != null && !leyenda.isBlank()) {
            sbRej.append("<div style='background-color: #f8fafc; border: 1px dashed #cbd5e1; padding: 12px; border-radius: 8px; margin: 16px 0; font-size: 11px; color: #64748b;'>");
            sbRej.append("  <strong>Aclaraciones y Reclamos:</strong> ").append(leyenda);
            sbRej.append(DIV_CIERRE);
        }
        sbRej.append("<div style='background-color: #ecfdf5; border: 1px solid #a7f3d0; padding: 14px; border-radius: 8px; margin-top: 16px;'>");
        sbRej.append("  <p style='margin: 0; font-size: 13px; color: #065f46;'><strong>&#128737; Protecci&#243;n a tu saldo:</strong> No se realiz&#243; ning&#250;n cargo a tu cuenta bancaria. Tu saldo disponible permanece completamente intacto.</p>");
        sbRej.append(DIV_CIERRE);
        sbRej.append("<p style='font-size: 13px; color: #94a3b8; border-top: 1px solid #f1f5f9; padding-top: 16px; margin-top: 20px; margin-bottom: 0;'>Por favor verifica la referencia e intenta de nuevo m&#225;s tarde cuando el carrier restablezca comunicaci&#243;n.</p>");
        sbRej.append(DIV_CIERRE);
        String htmlContent = sbRej.toString();

        String textoPlano = SALUDO_HOLA + nombre + ",\n\n"
                + "Te informamos que tu solicitud de pago para " + prod + " (" + srv + ") NO PUDO SER PROCESADA.\n\n"
                + "ESTATUS: -1 (No procesada)\n"
                + "MOTIVO / RESPUESTA: " + motivo + "\n"
                + "No. de Autorización: " + aut + "\n"
                + "No. de Verificación: " + verif + "\n"
                + "Folio: " + folio + "\n"
                + "Referencia: " + (referencia != null ? referencia : "N/A") + "\n"
                + "Monto: $" + monto + " MXN (No cobrado / Sin cargo)\n"
                + "Cuenta: " + cuentaEnmascarada + "\n"
                + "Fecha y Hora: " + fechaHora + "\n\n"
                + "PROTECCIÓN A TU CUENTA: Tu saldo permanece intacto. NO se realizó ningún cobro a tu cuenta.\n";

        despacharCorreo(destinatario, nombre, asunto, htmlContent, textoPlano);
        log.info("Notificación de pago no realizado (Estatus -1) enviada exitosamente a {} (Folio={})", destinatario, folio);
    }

    private String valorODefecto(String valor, String defecto) {
        return (valor != null && !valor.isBlank()) ? valor : defecto;
    }

    private String resolverDestinatario(Cliente cliente, String correoAlternativo) {
        String correo = null;
        if (correoAlternativo != null && !correoAlternativo.isBlank() && correoAlternativo.contains("@")) {
            correo = correoAlternativo.trim();
        } else if (cliente != null && cliente.getCorreoElectronico() != null && !cliente.getCorreoElectronico().isBlank()) {
            correo = cliente.getCorreoElectronico().trim();
        }
        if (correo == null) {
            return (brevoSenderEmail != null && !brevoSenderEmail.isBlank()) ? brevoSenderEmail : null;
        }
        String lower = correo.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith("@ejemplo.com") || lower.endsWith("@test.com") || lower.endsWith("@banco.com") || lower.contains("ejemplo")) {
            log.info("Destinatario {} es de dominio de prueba. Redirigiendo envío a correo real: {}", correo, brevoSenderEmail);
            return (brevoSenderEmail != null && !brevoSenderEmail.isBlank()) ? brevoSenderEmail : correo;
        }
        return correo;
    }

    private String enmascararCuenta(String numeroCuenta) {
        if (numeroCuenta != null && numeroCuenta.length() >= 4) {
            return "**** **** **** " + numeroCuenta.substring(numeroCuenta.length() - 4);
        }
        return (numeroCuenta != null && !numeroCuenta.isBlank()) ? numeroCuenta : "N/A";
    }

    @Override
    public boolean enviarCodigoAutenticacion(String correo, String nombre, String codigo, String proposito) {
        String destinatario = resolverDestinatario(null, correo);
        if (destinatario == null || destinatario.isBlank()) {
            log.warn("No se encontró correo válido para enviar el código de autenticación");
            return false;
        }

        String nombreUsuario = (nombre != null && !nombre.isBlank()) ? nombre : DEFAULT_CLIENTE;
        String asunto = "Código de seguridad - " + proposito;
        String htmlContent = "<div style='font-family: Arial, sans-serif; max-width: 560px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 12px; background-color: #ffffff;'>"
                + "<h2 style='color: #1e3a8a; margin-top: 0;'>" + proposito + "</h2>"
                + "<p>" + SALUDO_HOLA + "<strong>" + nombreUsuario + "</strong>,</p>"
                + "<p>Tu código de seguridad es:</p>"
                + "<div style='text-align: center; margin: 28px 0;'><span style='display: inline-block; font-size: 32px; font-weight: bold; letter-spacing: 8px; color: #1e3a8a; background-color: #f1f5f9; padding: 14px 28px; border-radius: 8px; border: 1px dashed #cbd5e1;'>"
                + codigo + "</span></div>"
                + "<p>El código vence en " + EXPIRACION_MINUTOS + " minutos. Si no solicitaste esta acción, ignora este mensaje.</p>"
                + DIV_CIERRE;
        String textoPlano = SALUDO_HOLA + nombreUsuario + ",\n\n"
                + "Tu código de seguridad para " + proposito + " es: " + codigo + "\n"
                + "Vence en " + EXPIRACION_MINUTOS + " minutos.\n"
                + "Si no solicitaste esta acción, ignora este mensaje.\n";

        boolean enviado = despacharCorreo(destinatario, nombreUsuario, asunto, htmlContent, textoPlano);
        if (enviado) {
            log.info("Código de autenticación enviado a {} para {}", enmascararCorreo(destinatario), proposito);
        }
        return enviado;
    }

    @Override
    public boolean enviarCodigoRecuperacionPassword(String correo, String nombre, String codigo) {
        String destinatario = resolverDestinatario(null, correo);
        if (destinatario == null || destinatario.isBlank()) {
            log.warn("No se encontró correo válido para enviar código de recuperación de contraseña");
            return false;
        }

        String nombreUsuario = (nombre != null && !nombre.isBlank()) ? nombre : "Usuario";
        String asunto = "Recuperación de Contraseña - Código 2FA";

        String htmlContent = "<div style='font-family: Arial, sans-serif; max-width: 560px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 12px; background-color: #ffffff;'>"
                + "<div style='text-align: center; margin-bottom: 20px;'>"
                + "  <div style='background-color: #f3e8ff; color: #7e22ce; font-size: 18px; font-weight: bold; padding: 12px 20px; border-radius: 8px; border: 1px solid #e9d5ff; display: inline-block;'>"
                + "    &#128273; Recuperaci&#243;n de Contrase&#241;a"
                + "  </div>"
                + "</div>"
                + "<p style='font-size: 15px; color: #334155;'>" + SALUDO_HOLA + "<strong>" + nombreUsuario + "</strong>,</p>"
                + "<p style='font-size: 15px; color: #334155;'>Has solicitado restablecer tu contrase&#241;a de acceso. Para confirmar tu identidad con Doble Factor de Autenticaci&#243;n (2FA), ingresa el siguiente c&#243;digo o el c&#243;digo generado por tu aplicaci&#243;n <strong>Google Authenticator</strong>:</p>"
                + "<div style='text-align: center; margin: 28px 0;'>"
                + "  <span style='display: inline-block; font-size: 32px; font-weight: bold; letter-spacing: 8px; color: #7e22ce; background-color: #faf5ff; padding: 14px 28px; border-radius: 8px; border: 2px dashed #d8b4fe;'>"
                + codigo + "</span>"
                + "</div>"
                + "<p style='font-size: 14px; color: #64748b;'>Este c&#243;digo es personal e intransferible y expirar&#225; en <strong>" + EXPIRACION_MINUTOS + " minutos</strong>.</p>"
                + "<p style='font-size: 13px; color: #94a3b8; border-top: 1px solid #f1f5f9; padding-top: 16px; margin-bottom: 0;'>Si t&#250; no solicitaste este cambio de contrase&#241;a, puedes ignorar este mensaje; tu contrase&#241;a actual seguir&#225; protegida.</p>"
                + "</div>";

        String textoPlano = SALUDO_HOLA + nombreUsuario + ",\n\n"
                + "Has solicitado restablecer tu contraseña. Tu código de doble factor (2FA) es: " + codigo + "\n\n"
                + "También puedes utilizar el código generado por tu app Google Authenticator si la tienes configurada.\n"
                + "Este código es válido por " + EXPIRACION_MINUTOS + " minutos.\n"
                + "Si no solicitaste este cambio, puedes ignorar este correo.\n";

        boolean enviado = despacharCorreo(destinatario, nombreUsuario, asunto, htmlContent, textoPlano);
        if (enviado) {
            log.info("Código de recuperación de contraseña enviado exitosamente a {}", destinatario);
        }
        return enviado;
    }

    @Override
    public boolean enviarConfirmacionRecargaSaldo(Cliente cliente, String correoAlternativo, String folioRecarga,
                                                  BigDecimal montoRecargado, String ultimos4Tarjeta,
                                                  String numeroCuenta, BigDecimal nuevoSaldo) {
        String destinatario = resolverDestinatario(cliente, correoAlternativo);
        if (destinatario == null) {
            log.warn("No se encontró correo electrónico válido para enviar la confirmación de recarga de saldo");
            return false;
        }

        String nombre = (cliente != null && cliente.getNombre() != null && !cliente.getNombre().isBlank())
                ? cliente.getNombre()
                : DEFAULT_CLIENTE;
        String fechaHora = LocalDateTime.now(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String cuentaEnmascarada = enmascararCuenta(numeroCuenta);
        String tarjetaEnmascarada = "**** **** **** " + (ultimos4Tarjeta != null ? ultimos4Tarjeta : "****");
        String montoTexto = montoRecargado != null ? String.format(java.util.Locale.US, "%.2f", montoRecargado) : "0.00";
        String saldoTexto = nuevoSaldo != null ? String.format(java.util.Locale.US, "%.2f", nuevoSaldo) : "0.00";

        String asunto = "Confirmación de Recarga de Saldo - GestoPago ($" + montoTexto + " MXN)";

        StringBuilder sb = new StringBuilder(1600);
        sb.append("<div style='font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 12px; background-color: #ffffff;'>");
        sb.append("<div style='text-align: center; margin-bottom: 24px;'>");
        sb.append("  <div style='background-color: #ecfdf5; color: #059669; font-size: 20px; font-weight: bold; padding: 14px 24px; border-radius: 8px; display: inline-block;'>");
        sb.append("    &#10003; &#161;Recarga de Saldo Exitosa!");
        sb.append("  ").append(DIV_CIERRE);
        sb.append(DIV_CIERRE);
        sb.append("<p style='font-size: 15px; color: #334155;'>").append(SALUDO_HOLA).append("<strong>").append(nombre).append("</strong>,</p>");
        sb.append("<p style='font-size: 15px; color: #334155;'>Te confirmamos que tu recarga de saldo con tarjeta en <strong>GestoPago</strong> se ha acreditado correctamente a tu cuenta digital:</p>");
        sb.append("<table style='width: 100%; border-collapse: collapse; margin: 20px 0; font-size: 14px; color: #334155;'>");
        sb.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Folio de Recarga:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(folioRecarga).append(TR_TD_CIERRE);
        sb.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Tarjeta Utilizada:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(tarjetaEnmascarada).append(TR_TD_CIERRE);
        sb.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Cuenta Acreditada:</td><td style='padding: 10px 0; font-weight: bold; font-family: monospace; text-align: right;'>").append(cuentaEnmascarada).append(TR_TD_CIERRE);
        sb.append("  <tr style='border-bottom: 2px solid #059669;'><td style='padding: 12px 0; font-size: 16px; color: #0f172a; font-weight: bold;'>Monto Recargado:</td><td style='padding: 12px 0; font-size: 18px; font-weight: bold; color: #059669; text-align: right;'>+$").append(montoTexto).append(" MXN").append(TR_TD_CIERRE);
        sb.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Nuevo Saldo Disponible:</td><td style='padding: 10px 0; font-weight: bold; color: #6d28d9; text-align: right;'>$").append(saldoTexto).append(" MXN").append(TR_TD_CIERRE);
        sb.append("  <tr style='border-bottom: 1px solid #f1f5f9;'><td style='padding: 10px 0; color: #64748b;'>Fecha y Hora:</td><td style='padding: 10px 0; font-weight: bold; text-align: right;'>").append(fechaHora).append(TR_TD_CIERRE);
        sb.append("</table>");
        sb.append("<p style='font-size: 13px; color: #94a3b8; border-top: 1px solid #f1f5f9; padding-top: 16px; margin-bottom: 0;'>Si no reconoces esta operaci&#243;n, por favor cont&#225;ctanos de inmediato. Gracias por usar GestoPago.</p>");
        sb.append(DIV_CIERRE);

        String textoPlano = SALUDO_HOLA + nombre + ",\n\n"
                + "¡Tu recarga de saldo en GestoPago ha sido acreditada exitosamente!\n"
                + "Folio: " + folioRecarga + "\n"
                + "Tarjeta: " + tarjetaEnmascarada + "\n"
                + "Cuenta: " + cuentaEnmascarada + "\n"
                + "Monto Recargado: +$" + montoTexto + " MXN\n"
                + "Nuevo Saldo Disponible: $" + saldoTexto + " MXN\n"
                + "Fecha y Hora: " + fechaHora + "\n";

        boolean enviado = despacharCorreo(destinatario, nombre, asunto, sb.toString(), textoPlano);
        if (enviado) {
            log.info("Correo de confirmación de recarga de saldo enviado exitosamente a {}", destinatario);
        }
        return enviado;
    }

    private boolean despacharCorreo(String destinatario, String nombre, String asunto, String htmlContent,
            String textoPlano) {
        // 1. Intentar envío vía Brevo REST API si la API Key está configurada
        if (brevoEmailClient != null && brevoApiKey != null && !brevoApiKey.isBlank()) {
            try {
                BrevoEmailRequest brevoRequest = BrevoEmailRequest.builder()
                        .sender(BrevoSender.builder()
                                .name(brevoSenderName)
                                .email(brevoSenderEmail)
                                .build())
                        .to(List.of(BrevoRecipient.builder()
                                .name(nombre != null ? nombre : DEFAULT_CLIENTE)
                                .email(destinatario)
                                .build()))
                        .subject(asunto)
                        .htmlContent(htmlContent)
                        .textContent(textoPlano)
                        .build();

                BrevoEmailResponse response = brevoEmailClient.sendEmail(brevoApiKey, brevoRequest);
                log.info("Correo enviado exitosamente vía Brevo REST API a {}. MessageId: {}",
                        destinatario, response != null ? response.getMessageId() : "OK");
                return true;
            } catch (Exception e) {
                log.warn("Fallo al enviar correo vía Brevo REST API a {}: {}. Intentando fallback SMTP...",
                        destinatario, e.getMessage());
            }
        }

        // 2. Fallback: Envío vía SMTP (Brevo Relay u otro servidor configurado)
        if (mailSender == null) {
            log.warn("Servidor de correo no configurado para envío a {}", destinatario);
            return false;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(remitenteMail);
            message.setTo(destinatario);
            message.setSubject(asunto);
            message.setText(textoPlano);
            mailSender.send(message);
            log.info("Correo enviado satisfactoriamente vía SMTP a {}", destinatario);
            return true;
        } catch (Exception e) {
            log.warn("Error al enviar correo SMTP a {}: {}", destinatario, e.getMessage());
            return false;
        }
    }

    private String enmascararCorreo(String correo) {
        if (correo == null || !correo.contains("@")) {
            return correo;
        }
        int atIndex = correo.indexOf('@');
        if (atIndex <= 2) {
            return "***" + correo.substring(atIndex);
        }
        return correo.substring(0, 2) + "***" + correo.substring(atIndex);
    }

    private record Codigo2FAEntry(String codigo, Instant expiraEn, int intentosFallidos) {
    }
}
