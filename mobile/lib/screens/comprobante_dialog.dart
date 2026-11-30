import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/pago_model.dart';
import '../utils/gestopago_parser.dart';
import '../utils/ticket_share.dart';

class ComprobanteDialog extends StatelessWidget {
  final PagoCompraResponse response;
  final String servicioNombre;
  final String productoNombre;
  final String referencia;
  final double monto;

  const ComprobanteDialog({
    super.key,
    required this.response,
    required this.servicioNombre,
    required this.productoNombre,
    required this.referencia,
    required this.monto,
  });

  bool get _isSuccess => response.estado && (response.codigo == '00' || response.codigo == '200');

  /// Número de autorización limpio (sin etiquetas XML de GestoPago).
  String get _autorizacion {
    final fallback = _isSuccess ? 'AUT-001234' : 'N/A';
    return GestoPagoParser.autorizacion(response.numeroAutorizacion, fallback: fallback);
  }

  /// Mensaje legible de la operación (sin etiquetas XML).
  String get _mensaje {
    final candidates = [response.mensaje, response.numeroAutorizacion];
    for (final c in candidates) {
      if (c != null && c.contains('<')) {
        final p = GestoPagoParser.parse(c);
        if (p.mensaje != null) return p.mensaje!;
      }
    }
    return GestoPagoParser.mensaje(response.mensaje);
  }

  /// Razón del rechazo legible.
  String get _razon {
    final motivo = GestoPagoParser.parse(response.motivoRechazo).mensaje ??
        (response.motivoRechazo != null && response.motivoRechazo!.trim().isNotEmpty
            ? GestoPagoParser.mensaje(response.motivoRechazo)
            : null);
    return motivo ?? _mensaje;
  }

  TicketData _buildTicket(bool isSuccess, NumberFormat currencyFormat) {
    final saldo = isSuccess ? response.nuevoSaldo : (response.nuevoSaldo ?? response.saldoAnterior ?? 10000.0);
    return TicketData(
      folio: response.folioTransaccion ?? 'N/A',
      estatus: isSuccess ? '00 (Exitosa)' : '-1 (Rechazada / No Procesada)',
      isSuccess: isSuccess,
      servicio: servicioNombre,
      producto: productoNombre,
      referencia: referencia,
      cuenta: response.numeroCuenta ?? '4000123456789012',
      autorizacion: _autorizacion,
      verificacion: response.numeroVerificacion ?? (isSuccess ? 'VER-001234' : 'N/A'),
      upc: response.upc ?? 'N/A',
      montoLabel: isSuccess ? 'Monto pagado' : 'Importe solicitado',
      monto: isSuccess ? '${currencyFormat.format(monto)} MXN' : '${currencyFormat.format(monto)} MXN (Sin cargo)',
      saldoLabel: saldo != null ? (isSuccess ? 'Nuevo saldo' : 'Saldo en cuenta') : null,
      saldo: saldo != null ? (isSuccess ? currencyFormat.format(saldo) : '${currencyFormat.format(saldo)} (Intacto)') : null,
      fecha: response.fechaHora ?? DateTime.now().toString().substring(0, 19),
      mensaje: isSuccess ? _mensaje : _razon,
      leyenda: response.leyenda,
    );
  }

  @override
  Widget build(BuildContext context) {
    final currencyFormat = NumberFormat.currency(locale: 'es_MX', symbol: '\$');
    final isSuccess = _isSuccess;
    final ticket = _buildTicket(isSuccess, currencyFormat);
    final maxHeight = MediaQuery.of(context).size.height * 0.9;

    return Dialog(
      insetPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 24),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
      child: ConstrainedBox(
        constraints: BoxConstraints(maxWidth: 420, maxHeight: maxHeight),
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(20),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              // Header Icon
              Container(
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: isSuccess ? Colors.green[50] : Colors.red[50],
                  shape: BoxShape.circle,
                ),
                child: Icon(
                  isSuccess ? Icons.check_circle_rounded : Icons.cancel_rounded,
                  color: isSuccess ? Colors.green[700] : Colors.red[700],
                  size: 48,
                ),
              ),
              const SizedBox(height: 12),
              Text(
                isSuccess ? '¡Pago Exitoso!' : 'Transacción No Exitosa',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold, color: isSuccess ? Colors.black87 : Colors.red[900]),
              ),
              const SizedBox(height: 4),
              Text(
                isSuccess ? _mensaje : 'La transacción no pudo ser procesada por el proveedor GestoPago.',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 13, color: Colors.grey[700]),
              ),

              // Recuadro de Error y Razón en caso de fallo
              if (!isSuccess)
                Container(
                  width: double.infinity,
                  margin: const EdgeInsets.symmetric(vertical: 10),
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(
                    color: Colors.red[50],
                    borderRadius: BorderRadius.circular(12),
                    border: Border.all(color: Colors.red[200]!),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Icon(Icons.error_outline_rounded, size: 16, color: Colors.red[800]),
                          const SizedBox(width: 6),
                          Expanded(
                            child: Text(
                              'Estatus: -1 – Rechazo GestoPago / Carrier',
                              style: TextStyle(fontSize: 12, fontWeight: FontWeight.bold, color: Colors.red[900]),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 6),
                      Text(
                        _razon,
                        style: TextStyle(fontSize: 12, color: Colors.red[900], height: 1.3),
                      ),
                      const SizedBox(height: 4),
                      Text(
                        '* Tu saldo bancario permanece intacto. No se realizó ningún cargo a tu cuenta.',
                        style: TextStyle(fontSize: 10, color: Colors.red[700], fontStyle: FontStyle.italic),
                      ),
                    ],
                  ),
                ),

              const SizedBox(height: 8),
              const Divider(),

              // Ticket Details
              _buildRow('Folio de Operación', ticket.folio, isBold: true),
              _buildRow('Estatus', ticket.estatus, isBold: true, color: isSuccess ? Colors.green[800] : Colors.red[700]),
              _buildRow('No. de Autorización', ticket.autorizacion,
                  isBold: true, color: isSuccess ? Colors.purple[800] : Colors.red[700]),
              _buildRow('No. de Verificación', ticket.verificacion),
              _buildRow('Servicio', servicioNombre),
              _buildRow('Producto', productoNombre, isBold: true),
              _buildRow('Código UPC', ticket.upc),
              _buildRow('Mensaje', ticket.mensaje, color: isSuccess ? null : Colors.red[700]),
              _buildRow('Referencia', referencia),
              _buildRow('Cuenta debitada', ticket.cuenta),
              _buildRow(
                isSuccess ? 'Monto pagado' : 'Monto solicitado',
                isSuccess ? currencyFormat.format(monto) : '${currencyFormat.format(monto)} (Sin cargo)',
                isBold: true,
                color: isSuccess ? Colors.green[800] : Colors.red[700],
              ),
              if (isSuccess && response.saldoAnterior != null)
                _buildRow('Saldo anterior', currencyFormat.format(response.saldoAnterior)),
              if (isSuccess && response.nuevoSaldo != null)
                _buildRow('Nuevo saldo', currencyFormat.format(response.nuevoSaldo), isBold: true),
              if (!isSuccess)
                _buildRow('Saldo en cuenta', '${currencyFormat.format(response.nuevoSaldo ?? response.saldoAnterior ?? 10000.0)} (Intacto)',
                    isBold: true, color: Colors.blueGrey),
              _buildRow('Fecha / Hora', ticket.fecha),

              if (response.leyenda != null && response.leyenda!.isNotEmpty)
                Container(
                  width: double.infinity,
                  margin: const EdgeInsets.only(top: 8),
                  padding: const EdgeInsets.all(10),
                  decoration: BoxDecoration(
                    color: Colors.grey[100],
                    borderRadius: BorderRadius.circular(8),
                    border: Border.all(color: Colors.grey[300]!),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Icon(Icons.info_outline, size: 14, color: Colors.blueGrey[800]),
                          const SizedBox(width: 4),
                          Text('Aclaraciones y Reclamos:', style: TextStyle(fontSize: 11, fontWeight: FontWeight.bold, color: Colors.blueGrey[900])),
                        ],
                      ),
                      const SizedBox(height: 4),
                      Text(response.leyenda!, style: TextStyle(fontSize: 10, color: Colors.grey[800], fontStyle: FontStyle.italic)),
                    ],
                  ),
                ),

              if (isSuccess)
                Container(
                  margin: const EdgeInsets.only(top: 12, bottom: 4),
                  padding: const EdgeInsets.all(8),
                  decoration: BoxDecoration(color: Colors.purple[50], borderRadius: BorderRadius.circular(8)),
                  child: const Row(
                    children: [
                      Icon(Icons.mark_email_read_outlined, size: 16, color: Colors.purple),
                      SizedBox(width: 8),
                      Expanded(
                        child: Text(
                          'Ticket digital de compra enviado a tu correo registrado.',
                          style: TextStyle(fontSize: 11, color: Colors.purple, fontWeight: FontWeight.w600),
                        ),
                      ),
                    ],
                  ),
                )
              else
                Container(
                  margin: const EdgeInsets.only(top: 12, bottom: 4),
                  padding: const EdgeInsets.all(8),
                  decoration: BoxDecoration(color: Colors.amber[50], borderRadius: BorderRadius.circular(8), border: Border.all(color: Colors.amber[200]!)),
                  child: Row(
                    children: [
                      Icon(Icons.mail_outline_rounded, size: 16, color: Colors.amber[900]),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Text(
                          'Notificación con el motivo del rechazo enviada a tu correo. Tu saldo no fue debitado.',
                          style: TextStyle(fontSize: 11, color: Colors.amber[900], fontWeight: FontWeight.w600),
                        ),
                      ),
                    ],
                  ),
                ),

              const Divider(),
              const SizedBox(height: 8),
              Row(
                children: [
                  Expanded(
                    child: OutlinedButton.icon(
                      icon: const Icon(Icons.picture_as_pdf_outlined, size: 18),
                      label: const Text('Descargar PDF'),
                      onPressed: () => TicketActions.downloadPdf(context, ticket),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: OutlinedButton.icon(
                      icon: const Icon(Icons.share_outlined, size: 18),
                      label: const Text('Compartir'),
                      onPressed: () => TicketActions.showShareSheet(context, ticket),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 8),
              SizedBox(
                width: double.infinity,
                child: FilledButton(
                  child: const Text('Aceptar'),
                  onPressed: () => Navigator.pop(context),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildRow(String label, String value, {bool isBold = false, Color? color}) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label, style: const TextStyle(fontSize: 12, color: Colors.grey)),
          const SizedBox(width: 12),
          Flexible(
            child: Text(
              value,
              textAlign: TextAlign.right,
              softWrap: true,
              style: TextStyle(
                fontSize: 13,
                fontWeight: isBold ? FontWeight.bold : FontWeight.normal,
                color: color,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
