import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';

import '../models/catalogo_model.dart';
import '../models/pago_model.dart';
import '../models/validacion_referencia_model.dart';
import '../services/api_config.dart';
import '../services/pago_service.dart';
import 'comprobante_dialog.dart';

class DetallePagoScreen extends StatefulWidget {
  final CatalogoItem item;

  const DetallePagoScreen({super.key, required this.item});

  @override
  State<DetallePagoScreen> createState() => _DetallePagoScreenState();
}

class _DetallePagoScreenState extends State<DetallePagoScreen> {
  final _pagoService = PagoService();
  final _referenciaController = TextEditingController();
  final _telefonoController = TextEditingController();
  final _montoController = TextEditingController();
  final _cuentaController = TextEditingController(
    text: ApiConfig.currentAccount ?? '4000123456789012',
  );
  final _otpController = TextEditingController();

  ValidacionReferenciaResponse? _validacionResult;
  bool _isValidating = false;
  bool _isRequestingOtp = false;
  bool _isProcessingPayment = false;
  bool _otpSent = false;
  String? _otpDestino;

  @override
  void initState() {
    super.initState();
    if (widget.item.precio != null && widget.item.precio! > 0) {
      _montoController.text = widget.item.precio!.toStringAsFixed(2);
    } else {
      _montoController.text = '100.00';
    }
  }

  @override
  void dispose() {
    _referenciaController.dispose();
    _telefonoController.dispose();
    _montoController.dispose();
    _cuentaController.dispose();
    _otpController.dispose();
    super.dispose();
  }

  Future<void> _validarReferencia() async {
    final ref = _referenciaController.text.trim();
    if (ref.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Ingresa la referencia antes de validar'),
          backgroundColor: Colors.orange,
        ),
      );
      return;
    }

    setState(() {
      _isValidating = true;
      _validacionResult = null;
    });

    try {
      final res = await _pagoService.validarReferencia(
        widget.item.idProducto,
        widget.item.idServicio,
        ref,
      );
      if (!mounted) return;
      setState(() => _validacionResult = res);
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text('Error al validar: $e'),
          backgroundColor: Colors.red,
        ),
      );
    } finally {
      if (mounted) setState(() => _isValidating = false);
    }
  }

  void _abrirModalConfirmacionY2FA() {
    final monto = double.tryParse(_montoController.text) ?? 0.0;
    if (monto <= 0) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('El monto debe ser mayor a \$0.00'),
          backgroundColor: Colors.red,
        ),
      );
      return;
    }

    showModalBottomSheet(
      context: context,
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (ctx) => StatefulBuilder(
        builder: (modalContext, setModalState) {
          final currencyFormat = NumberFormat.currency(
            locale: 'es_MX',
            symbol: '\$',
          );

          return Padding(
            padding: EdgeInsets.only(
              left: 24,
              right: 24,
              top: 24,
              bottom: MediaQuery.of(modalContext).viewInsets.bottom + 24,
            ),
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      const Text(
                        'Confirmación de Pago',
                        style: TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                      IconButton(
                        icon: const Icon(Icons.close),
                        onPressed: () => Navigator.pop(modalContext),
                      ),
                    ],
                  ),
                  const Divider(),
                  const SizedBox(height: 8),

                  // Resumen de la Operación
                  Container(
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(
                      color: Colors.blueGrey[50],
                      borderRadius: BorderRadius.circular(12),
                      border: Border.all(color: Colors.blueGrey[200]!),
                    ),
                    child: Column(
                      children: [
                        _summaryRow('Servicio:', widget.item.servicio),
                        _summaryRow('Producto:', widget.item.producto),
                        _summaryRow(
                          'Referencia:',
                          _referenciaController.text.trim(),
                        ),
                        _summaryRow(
                          'Cuenta débito:',
                          _cuentaController.text.trim().length >= 4
                              ? '•••• •••• •••• ${_cuentaController.text.trim().substring(_cuentaController.text.trim().length - 4)}'
                              : _cuentaController.text.trim(),
                        ),
                        _summaryRow(
                          'Importe:',
                          currencyFormat.format(monto),
                          isBold: true,
                          color: Colors.blue[900],
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 16),

                  // Sección 2FA
                  const Text(
                    'Doble Factor de Autenticación (2FA)',
                    style: TextStyle(fontWeight: FontWeight.bold, fontSize: 14),
                  ),
                  const SizedBox(height: 4),
                  const Text(
                    'Por seguridad bancaria se requiere un código de verificación que será enviado a tu correo registrado.',
                    style: TextStyle(fontSize: 12, color: Colors.grey),
                  ),
                  const SizedBox(height: 12),

                  if (!_otpSent)
                    OutlinedButton.icon(
                      icon: _isRequestingOtp
                          ? const SizedBox(
                              width: 16,
                              height: 16,
                              child: CircularProgressIndicator(strokeWidth: 2),
                            )
                          : const Icon(Icons.mark_email_read_outlined),
                      label: Text(
                        _isRequestingOtp
                            ? 'Enviando código...'
                            : 'Solicitar Código de Seguridad por Correo',
                      ),
                      onPressed: _isRequestingOtp
                          ? null
                          : () async {
                              setModalState(() => _isRequestingOtp = true);
                              try {
                                final res = await _pagoService.solicitar2FA(
                                  ApiConfig.userId,
                                  _cuentaController.text.trim(),
                                  ApiConfig.userEmail,
                                );
                                setModalState(() {
                                  _otpSent = true;
                                  _otpDestino = res.correoDestino;
                                });
                                if (mounted) {
                                  ScaffoldMessenger.of(context).showSnackBar(
                                    SnackBar(
                                      content: Text(
                                        'Código enviado al correo: ${_otpDestino ?? 'registrado'}',
                                      ),
                                      backgroundColor: Colors.green,
                                    ),
                                  );
                                }
                              } catch (e) {
                                if (mounted) {
                                  ScaffoldMessenger.of(context).showSnackBar(
                                    SnackBar(
                                      content: Text('Error: $e'),
                                      backgroundColor: Colors.red,
                                    ),
                                  );
                                }
                              } finally {
                                setModalState(() => _isRequestingOtp = false);
                              }
                            },
                    )
                  else ...[
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 12,
                        vertical: 8,
                      ),
                      decoration: BoxDecoration(
                        color: Colors.green[50],
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: Row(
                        children: [
                          Icon(
                            Icons.check_circle_outline,
                            color: Colors.green[700],
                            size: 18,
                          ),
                          const SizedBox(width: 8),
                          Expanded(
                            child: Text(
                              'Código enviado a ${_otpDestino ?? 'tu correo'}. Ingrésalo a continuación:',
                              style: TextStyle(
                                fontSize: 12,
                                color: Colors.green[900],
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 12),
                    TextField(
                      controller: _otpController,
                      keyboardType: TextInputType.number,
                      maxLength: 6,
                      textAlign: TextAlign.center,
                      onChanged: (_) => setModalState(() {}),
                      style: const TextStyle(
                        fontSize: 22,
                        letterSpacing: 6,
                        fontWeight: FontWeight.bold,
                      ),
                      decoration: const InputDecoration(
                        hintText: '123456',
                        counterText: '',
                        border: OutlineInputBorder(),
                        labelText: 'Código 2FA',
                      ),
                    ),
                  ],

                  const SizedBox(height: 20),

                  // Botón confirmar pago
                  FilledButton(
                    style: FilledButton.styleFrom(
                      padding: const EdgeInsets.symmetric(vertical: 16),
                      backgroundColor: Colors.green[700],
                    ),
                    onPressed:
                        (_isProcessingPayment ||
                            (_otpSent && _otpController.text.trim().isEmpty))
                        ? null
                        : () async {
                            final otp = _otpController.text.trim();
                            if (_otpSent && otp.isEmpty) {
                              ScaffoldMessenger.of(context).showSnackBar(
                                const SnackBar(
                                  content: Text(
                                    'Ingresa el código de 6 dígitos recibido',
                                  ),
                                ),
                              );
                              return;
                            }

                            final refVal = _referenciaController.text.trim();
                            setModalState(() => _isProcessingPayment = true);
                            try {
                              final sName =
                                  '${widget.item.servicio} ${widget.item.producto}'
                                      .toUpperCase();
                              final esRecarga =
                                  widget.item.idCatTipoServicio == 1 ||
                                  widget.item.categoria ==
                                      'Recargas Telefónicas' ||
                                  sName.contains('TELCEL') ||
                                  sName.contains('MOVISTAR') ||
                                  sName.contains('AT&T') ||
                                  sName.contains('ATT') ||
                                  sName.contains('UNEFON') ||
                                  sName.contains('BAIT') ||
                                  sName.contains('RECARGA') ||
                                  sName.contains('VIRGIN');
                              final telefonoGestoPago =
                                  (esRecarga &&
                                      RegExp(r'^\d{10}$').hasMatch(refVal))
                                  ? refVal
                                  : '1';

                              final req = PagoCompraRequest(
                                numCuenta: _cuentaController.text.trim(),
                                idCliente: ApiConfig.userId,
                                correo: ApiConfig.userEmail,
                                idProducto: widget.item.idProducto,
                                idServicio: widget.item.idServicio,
                                monto: monto,
                                telefono: telefonoGestoPago,
                                referencia: refVal,
                                dobleAutentificacion: otp.isNotEmpty
                                    ? otp
                                    : null,
                              );

                              final res = await _pagoService.procesarPago(req);

                              if (res.codigo == '2FA_REQUERIDO') {
                                setModalState(() {
                                  _otpSent = true;
                                  _otpDestino = res.mensaje;
                                  _isProcessingPayment = false;
                                });
                                return;
                              }

                              if (modalContext.mounted) {
                                Navigator.pop(modalContext); // Cierra modal
                              }
                              // El código 2FA es de un solo uso: limpiar para la siguiente compra
                              _isProcessingPayment = false;
                              _otpSent = false;
                              _otpDestino = null;
                              _otpController.clear();
                              if (res.estado && res.nuevoSaldo != null) {
                                ApiConfig.saldo = res.nuevoSaldo;
                              }
                              if (!mounted) return;

                              // Muestra comprobante (tanto para exitoso como para rechazo/error de GestoPago)
                              showDialog(
                                context: context,
                                barrierDismissible: false,
                                builder: (_) => ComprobanteDialog(
                                  response: res,
                                  servicioNombre: widget.item.servicio,
                                  productoNombre: widget.item.producto,
                                  referencia: refVal,
                                  monto: monto,
                                ),
                              );
                            } catch (e) {
                              setModalState(() => _isProcessingPayment = false);
                              if (modalContext.mounted) {
                                Navigator.pop(
                                  modalContext,
                                ); // Cierra modal de pago
                              }
                              if (!mounted) return;

                              final errorRes = PagoCompraResponse(
                                estado: false,
                                codigo: 'ERROR_CONEXION',
                                mensaje: 'No fue posible completar la transacción con GestoPago.',
                                motivoRechazo: e.toString().replaceAll(
                                  'Exception: ',
                                  '',
                                ),
                                folioTransaccion:
                                    'TX-REJ-${DateTime.now().millisecondsSinceEpoch.toRadixString(36).toUpperCase()}',
                                numeroCuenta: _cuentaController.text.trim(),
                                numeroAutorizacion: null,
                                numeroVerificacion: null,
                                fechaHora: DateTime.now().toString().substring(
                                  0,
                                  19,
                                ),
                                saldoAnterior: ApiConfig.saldo,
                                nuevoSaldo: ApiConfig.saldo,
                              );

                              showDialog(
                                context: context,
                                barrierDismissible: false,
                                builder: (_) => ComprobanteDialog(
                                  response: errorRes,
                                  servicioNombre: widget.item.servicio,
                                  productoNombre: widget.item.producto,
                                  referencia: refVal,
                                  monto: monto,
                                ),
                              );
                            }
                          },
                    child: _isProcessingPayment
                        ? const SizedBox(
                            width: 20,
                            height: 20,
                            child: CircularProgressIndicator(
                              color: Colors.white,
                              strokeWidth: 2,
                            ),
                          )
                        : const Text(
                            'Confirmar y Procesar Pago',
                            style: TextStyle(
                              fontSize: 16,
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                  ),
                ],
              ),
            ),
          );
        },
      ),
    );
  }

  Widget _summaryRow(
    String label,
    String value, {
    bool isBold = false,
    Color? color,
  }) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 3),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(
            label,
            style: const TextStyle(fontSize: 13, color: Colors.blueGrey),
          ),
          Flexible(
            child: Text(
              value,
              textAlign: TextAlign.right,
              style: TextStyle(
                fontSize: 13,
                fontWeight: isBold ? FontWeight.bold : FontWeight.w500,
                color: color,
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _generarDescripcionWidget() {
    final desc =
        (widget.item.leyenda != null && widget.item.leyenda!.trim().isNotEmpty)
        ? widget.item.leyenda!.trim()
        : _generarDescripcionServicio(
            widget.item.servicio,
            widget.item.producto,
            widget.item.categoria,
          );
    return Padding(
      padding: const EdgeInsets.only(top: 6),
      child: Text(
        desc,
        style: TextStyle(fontSize: 12, color: Colors.grey[700], height: 1.3),
        maxLines: 3,
        overflow: TextOverflow.ellipsis,
      ),
    );
  }

  String _generarDescripcionServicio(
    String servicio,
    String producto,
    String categoria,
  ) {
    final s = ('$servicio $producto').toUpperCase();
    if (s.contains('CFE') || s.contains('LUZ') || s.contains('ELECTRICIDAD')) {
      return 'Pago oficial de luz CFE con número de servicio de tu aviso recibo.';
    }
    if (s.contains('TELCEL') ||
        s.contains('MOVISTAR') ||
        s.contains('AT&T') ||
        s.contains('ATT') ||
        s.contains('UNEFON') ||
        s.contains('BAIT') ||
        s.contains('VIRGIN') ||
        s.contains('RECARGA')) {
      return 'Recarga de tiempo aire o paquete móvil a 10 dígitos con confirmación bancaria.';
    }
    if (s.contains('TELMEX') ||
        s.contains('IZZI') ||
        s.contains('TOTALPLAY') ||
        s.contains('MEGACABLE')) {
      return 'Abono y pago mensual de telefonía, internet y televisión fija en línea.';
    }
    if (s.contains('SKY') || s.contains('VETV') || s.contains('DISH')) {
      return 'Recarga de televisión de paga satelital para mantener tu señal activa.';
    }
    if (s.contains('AGUA') ||
        s.contains('AGUAKAN') ||
        s.contains('AGSAL') ||
        s.contains('SIAPA') ||
        s.contains('SACMEX')) {
      return 'Pago de derechos y suministro de agua potable al organismo operador.';
    }
    if (s.contains('NATURGY') || s.contains('ENGIE') || s.contains('GAS')) {
      return 'Liquidación y pago de servicio de gas natural o estacionario por tubería.';
    }
    if (s.contains('INBURSA') || s.contains('ACUARIO')) {
      return 'Acceso y compra oficial para Acuario Inbursa con validación digital.';
    }
    if (s.contains('TAG') ||
        s.contains('PASE') ||
        s.contains('IAVE') ||
        s.contains('TELEVIA')) {
      return 'Recarga de saldo para dispositivo TAG de telepeaje electrónico.';
    }
    if (categoria == 'Recargas Telefónicas') {
      return 'Recarga prepago de telefonía móvil con aplicación inmediata.';
    }
    return 'Pago y validación oficial en línea de $producto mediante GestoPago.';
  }

  Widget _buildBrandAvatar(String servicio, String producto) {
    final s = ('$servicio $producto').toUpperCase();
    Color bg = const Color(0xFF6B21A8);
    Color fg = Colors.white;
    String label = 'GP';
    IconData? icon;

    if (s.contains('TELCEL')) {
      bg = const Color(0xFF002F6C);
      label = 'telcel';
    } else if (s.contains('CFE') || s.contains('LUZ')) {
      bg = const Color(0xFF006837);
      label = 'CFE';
      icon = Icons.bolt;
    } else if (s.contains('MOVISTAR')) {
      bg = const Color(0xFF0B2742);
      fg = const Color(0xFF5BC500);
      label = 'M';
    } else if (s.contains('AT&T') || s.contains('ATT')) {
      bg = const Color(0xFF00A8E0);
      label = 'AT&T';
    } else if (s.contains('TELMEX')) {
      bg = const Color(0xFF00529B);
      label = 'TELMEX';
    } else if (s.contains('UNEFON')) {
      bg = const Color(0xFFFFBA00);
      fg = Colors.black;
      label = '!U';
    } else if (s.contains('BAIT')) {
      bg = const Color(0xFF99004D);
      label = 'bait';
    } else if (s.contains('ABIB')) {
      bg = const Color(0xFF005B94);
      label = 'abib';
    } else if (s.contains('DISH')) {
      bg = const Color(0xFFED1C24);
      label = 'dish';
    } else if (s.contains('MEGACABLE')) {
      bg = const Color(0xFF002F6C);
      fg = const Color(0xFFFFCC00);
      label = 'MEGA';
    } else if (s.contains('SKY') || s.contains('VETV')) {
      bg = const Color(0xFF0072C6);
      label = 'sky';
      icon = Icons.satellite_alt_rounded;
    } else if (s.contains('IZZI')) {
      bg = const Color(0xFF1E293B);
      fg = const Color(0xFFFF007F);
      label = 'izzi';
    } else if (s.contains('TOTALPLAY')) {
      bg = const Color(0xFF0F172A);
      fg = const Color(0xFF38BDF8);
      label = 'total';
    } else if (s.contains('NATURGY') || s.contains('GAS')) {
      bg = const Color(0xFFEA580C);
      label = 'naturgy';
      icon = Icons.local_fire_department_rounded;
    } else if (s.contains('INBURSA') || s.contains('ACUARIO')) {
      bg = const Color(0xFF0A2540);
      fg = const Color(0xFF00D4FF);
      label = 'INBURSA';
    } else if (s.contains('AGUAKAN') || s.contains('CANCUN')) {
      bg = const Color(0xFF008080);
      label = 'AGUAKAN';
      icon = Icons.water_drop_rounded;
    } else if (s.contains('SALTILLO') || s.contains('AGSAL')) {
      bg = const Color(0xFF003B71);
      label = 'AGSAL';
      icon = Icons.water_drop_rounded;
    } else if (s.contains('SACMEX') ||
        s.contains('SIAPA') ||
        s.contains('AGUA')) {
      bg = const Color(0xFF0284C7);
      label = 'AGUA';
      icon = Icons.water_drop_rounded;
    } else if (s.contains('VIRGIN')) {
      bg = const Color(0xFFD80027);
      label = 'Virgin';
    } else if (s.contains('TAG') || s.contains('PASE') || s.contains('IAVE')) {
      bg = const Color(0xFF047857);
      label = 'PASE';
      icon = Icons.toll_rounded;
    } else if (s.contains('SPOTIFY')) {
      bg = const Color(0xFF121212);
      fg = const Color(0xFF1DB954);
      label = 'Spotify';
      icon = Icons.graphic_eq_rounded;
    } else if (s.contains('NETFLIX')) {
      bg = const Color(0xFF141414);
      fg = const Color(0xFFE50914);
      label = 'NETFLIX';
    }

    return Container(
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(10),
      ),
      child: Center(
        child: icon != null
            ? Icon(icon, color: fg, size: 28)
            : Text(
                label,
                style: TextStyle(
                  color: fg,
                  fontWeight: FontWeight.w900,
                  fontSize: label.length > 5 ? 9 : 12,
                  letterSpacing: 0.5,
                ),
                textAlign: TextAlign.center,
                maxLines: 1,
                overflow: TextOverflow.clip,
              ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final isFixedPrice = widget.item.precio != null && widget.item.precio! > 0;
    final esReferenciaValida =
        _validacionResult != null && _validacionResult!.valida;

    return Scaffold(
      appBar: AppBar(title: Text(widget.item.servicio)),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            // Service Header Card
            Card(
              elevation: 2,
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(16),
              ),
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Row(
                  children: [
                    Container(
                      width: 64,
                      height: 64,
                      decoration: BoxDecoration(
                        color: Colors.white,
                        borderRadius: BorderRadius.circular(12),
                        border: Border.all(color: Colors.grey[300]!),
                      ),
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(10),
                        child:
                            (widget.item.logoUrl != null &&
                                !widget.item.logoUrl!.toLowerCase().endsWith(
                                  '.svg',
                                ))
                            ? Image.network(
                                widget.item.logoUrl!,
                                fit: BoxFit.contain,
                                errorBuilder: (_, __, ___) => _buildBrandAvatar(
                                  widget.item.servicio,
                                  widget.item.producto,
                                ),
                              )
                            : _buildBrandAvatar(
                                widget.item.servicio,
                                widget.item.producto,
                              ),
                      ),
                    ),
                    const SizedBox(width: 16),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            widget.item.producto,
                            style: const TextStyle(
                              fontSize: 17,
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                          const SizedBox(height: 4),
                          Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 8,
                              vertical: 2,
                            ),
                            decoration: BoxDecoration(
                              color: Colors.blue[50],
                              borderRadius: BorderRadius.circular(6),
                            ),
                            child: Text(
                              widget.item.categoria,
                              style: TextStyle(
                                fontSize: 11,
                                color: Colors.blue[800],
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ),
                          _generarDescripcionWidget(),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 16),

            // Formulario de Pago
            Card(
              elevation: 1,
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(16),
              ),
              child: Padding(
                padding: const EdgeInsets.all(18),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    const Text(
                      'Datos del Pago',
                      style: TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                    const SizedBox(height: 14),

                    // Cuenta
                    TextField(
                      controller: _cuentaController,
                      decoration: const InputDecoration(
                        labelText: 'Cuenta de Débito',
                        prefixIcon: Icon(Icons.credit_card),
                        border: OutlineInputBorder(),
                        helperText: 'Cuenta de cargo para procesar el pago',
                      ),
                    ),
                    const SizedBox(height: 14),

                    // Monto
                    TextField(
                      controller: _montoController,
                      enabled: !isFixedPrice,
                      keyboardType: const TextInputType.numberWithOptions(
                        decimal: true,
                      ),
                      decoration: InputDecoration(
                        labelText: 'Monto a Pagar (MXN)',
                        prefixIcon: const Icon(Icons.attach_money),
                        border: const OutlineInputBorder(),
                        helperText: isFixedPrice
                            ? 'Precio fijado por catálogo del servicio'
                            : 'Monto libre a pagar para el recibo/servicio',
                        suffixText: 'MXN',
                      ),
                    ),
                    const SizedBox(height: 14),

                    // Referencia
                    TextField(
                      controller: _referenciaController,
                      maxLength: 10,
                      keyboardType: TextInputType.number,
                      inputFormatters: [
                        FilteringTextInputFormatter.digitsOnly,
                        LengthLimitingTextInputFormatter(10),
                      ],
                      onChanged: (_) {
                        if (_validacionResult != null) {
                          setState(() => _validacionResult = null);
                        }
                      },
                      decoration: InputDecoration(
                        labelText: 'Número de Referencia / Teléfono / Contrato',
                        prefixIcon: const Icon(Icons.numbers),
                        hintText:
                            widget.item.placeholderReferencia ??
                            'Ingresa la referencia',
                        border: const OutlineInputBorder(),
                        helperText:
                            'Longitud: ${widget.item.longitudMinima} a ${widget.item.longitudMaxima} caracteres',
                      ),
                    ),
                    const SizedBox(height: 12),

                    // Botón Validar Referencia
                    OutlinedButton.icon(
                      icon: _isValidating
                          ? const SizedBox(
                              width: 16,
                              height: 16,
                              child: CircularProgressIndicator(strokeWidth: 2),
                            )
                          : const Icon(Icons.verified_outlined),
                      label: Text(
                        _isValidating
                            ? 'Validando con API...'
                            : 'Validar Referencia',
                      ),
                      onPressed: _isValidating ? null : _validarReferencia,
                    ),

                    // Mensaje de Validación de Referencia
                    if (_validacionResult != null) ...[
                      const SizedBox(height: 12),
                      Container(
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: _validacionResult!.valida
                              ? Colors.green[50]
                              : Colors.red[50],
                          borderRadius: BorderRadius.circular(10),
                          border: Border.all(
                            color: _validacionResult!.valida
                                ? Colors.green[300]!
                                : Colors.red[300]!,
                          ),
                        ),
                        child: Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Icon(
                              _validacionResult!.valida
                                  ? Icons.check_circle
                                  : Icons.error_outline,
                              color: _validacionResult!.valida
                                  ? Colors.green[700]
                                  : Colors.red[700],
                              size: 20,
                            ),
                            const SizedBox(width: 10),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    _validacionResult!.mensaje,
                                    style: TextStyle(
                                      fontWeight: FontWeight.bold,
                                      color: _validacionResult!.valida
                                          ? Colors.green[900]
                                          : Colors.red[900],
                                      fontSize: 13,
                                    ),
                                  ),
                                  if (_validacionResult!.formatoRequerido !=
                                      null) ...[
                                    const SizedBox(height: 2),
                                    Text(
                                      'Formato requerido: ${_validacionResult!.formatoRequerido}',
                                      style: TextStyle(
                                        fontSize: 11,
                                        color: Colors.grey[800],
                                      ),
                                    ),
                                  ],
                                ],
                              ),
                            ),
                          ],
                        ),
                      ),
                    ],
                  ],
                ),
              ),
            ),
            const SizedBox(height: 20),

            // Botón Continuar al Pago (BLOQUEADO SI LA REFERENCIA NO ES VÁLIDA)
            FilledButton.icon(
              icon: const Icon(Icons.lock_outline),
              label: Text(
                esReferenciaValida
                    ? 'Continuar con el Pago Seguro'
                    : 'Valida la referencia para continuar',
                style: const TextStyle(
                  fontSize: 16,
                  fontWeight: FontWeight.bold,
                ),
              ),
              style: FilledButton.styleFrom(
                padding: const EdgeInsets.symmetric(vertical: 16),
                backgroundColor: esReferenciaValida
                    ? Theme.of(context).colorScheme.primary
                    : Colors.grey[400],
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(12),
                ),
              ),
              onPressed: esReferenciaValida
                  ? _abrirModalConfirmacionY2FA
                  : null,
            ),
          ],
        ),
      ),
    );
  }
}
