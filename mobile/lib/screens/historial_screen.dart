import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/transaccion_model.dart';
import '../services/api_config.dart';
import '../services/historial_service.dart';
import '../utils/gestopago_parser.dart';
import '../utils/ticket_share.dart';

class HistorialScreen extends StatefulWidget {
  const HistorialScreen({super.key});

  @override
  State<HistorialScreen> createState() => _HistorialScreenState();
}

class _HistorialScreenState extends State<HistorialScreen> {
  final _historialService = HistorialService();

  List<TransaccionPagoResponse> _transacciones = [];
  List<TransaccionPagoResponse> _filteredTransacciones = [];
  bool _isLoading = true;
  String? _errorMessage;
  String _filtroEstado = 'Todas';

  final List<String> _filtros = ['Todas', 'Exitosas', 'Rechazadas', 'Pendientes'];

  @override
  void initState() {
    super.initState();
    _cargarHistorial();
  }

  Future<void> _cargarHistorial() async {
    setState(() {
      _isLoading = true;
      _errorMessage = null;
    });

    try {
      final list = await _historialService.obtenerHistorial(
        clienteId: ApiConfig.userId,
        numeroCuenta: ApiConfig.currentAccount,
      );
      if (!mounted) return;
      setState(() {
        _transacciones = list;
        _filtrar();
        _isLoading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _errorMessage = e.toString().replaceAll('Exception: ', '');
        _isLoading = false;
      });
    }
  }

  void _filtrar() {
    setState(() {
      _filteredTransacciones = _transacciones.where((tx) {
        if (_filtroEstado == 'Todas') return true;
        if (_filtroEstado == 'Exitosas') return tx.estado.toUpperCase() == 'EXITOSA';
        if (_filtroEstado == 'Rechazadas') return tx.estado.toUpperCase() == 'RECHAZADA';
        if (_filtroEstado == 'Pendientes') return tx.estado.toUpperCase().contains('PENDIENTE');
        return true;
      }).toList();
    });
  }

  TicketData _ticketFromTx(TransaccionPagoResponse tx, NumberFormat currencyFormat) {
    final isSuccess = tx.estado.toUpperCase() == 'EXITOSA';
    final msg = GestoPagoParser.parse(tx.mensajeResultado).mensaje ??
        GestoPagoParser.parse(tx.numeroAutorizacion).mensaje ??
        GestoPagoParser.mensaje(tx.mensajeResultado);
    final saldo = tx.nuevoSaldo ?? tx.saldoAnterior;
    return TicketData(
      folio: tx.folioTransaccion.isEmpty ? 'N/A' : tx.folioTransaccion,
      estatus: isSuccess ? '00 (Exitosa)' : (tx.estado.toUpperCase() == 'RECHAZADA' ? '-1 (Rechazada / No Procesada)' : tx.estado),
      isSuccess: isSuccess,
      servicio: tx.servicio,
      producto: tx.producto,
      referencia: tx.referencia,
      cuenta: tx.numeroCuenta,
      autorizacion: GestoPagoParser.autorizacion(tx.numeroAutorizacion),
      verificacion: (tx.numeroVerificacion == null || tx.numeroVerificacion!.isEmpty) ? 'N/A' : tx.numeroVerificacion!,
      upc: tx.upc ?? 'N/A',
      montoLabel: isSuccess ? 'Monto pagado' : 'Importe solicitado',
      monto: isSuccess ? '${currencyFormat.format(tx.monto)} MXN' : '${currencyFormat.format(tx.monto)} MXN (Sin cargo)',
      saldoLabel: saldo != null ? (isSuccess ? 'Nuevo saldo' : 'Saldo en cuenta') : null,
      saldo: saldo != null ? currencyFormat.format(saldo) : null,
      fecha: tx.fechaHora ?? tx.creadoEn ?? 'N/A',
      mensaje: msg,
    );
  }

  void _mostrarDetalle(TransaccionPagoResponse tx) {
    final currencyFormat = NumberFormat.currency(locale: 'es_MX', symbol: '\$');
    final ticket = _ticketFromTx(tx, currencyFormat);

    showModalBottomSheet(
      context: context,
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(20))),
      builder: (ctx) => ConstrainedBox(
        constraints: BoxConstraints(maxHeight: MediaQuery.of(ctx).size.height * 0.88),
        child: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(20),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    const Flexible(child: Text('Detalle de Transacción', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold))),
                    IconButton(icon: const Icon(Icons.close), onPressed: () => Navigator.pop(ctx)),
                  ],
                ),
                const Divider(),
                const SizedBox(height: 8),

                _detailRow('Folio', tx.folioTransaccion, isBold: true),
                _detailRow('Estado', tx.estado, color: _getColorForEstado(tx.estado), isBold: true),
                if (tx.numeroAutorizacion != null && tx.numeroAutorizacion!.isNotEmpty)
                  _detailRow('No. Autorización', ticket.autorizacion, isBold: true),
                _detailRow('Servicio', tx.servicio),
                _detailRow('Producto', tx.producto),
                _detailRow('Referencia', tx.referencia),
                _detailRow('Cuenta debito', tx.numeroCuenta),
                _detailRow('Importe', currencyFormat.format(tx.monto), isBold: true),
                if (tx.saldoAnterior != null) _detailRow('Saldo anterior', currencyFormat.format(tx.saldoAnterior)),
                if (tx.nuevoSaldo != null) _detailRow('Nuevo saldo', currencyFormat.format(tx.nuevoSaldo)),
                if (tx.fechaHora != null) _detailRow('Fecha / Hora', tx.fechaHora!),
                if (tx.upc != null) _detailRow('UPC GestoPago', tx.upc!),
                if (ticket.mensaje.isNotEmpty) ...[
                  const SizedBox(height: 8),
                  Container(
                    padding: const EdgeInsets.all(10),
                    decoration: BoxDecoration(
                      color: Colors.grey[100],
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Text(
                      'Mensaje del servicio: ${ticket.mensaje}',
                      style: TextStyle(fontSize: 12, color: Colors.grey[800]),
                    ),
                  ),
                ],

                const SizedBox(height: 16),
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
                        onPressed: () {
                          Navigator.pop(ctx);
                          TicketActions.showShareSheet(context, ticket);
                        },
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                FilledButton(
                  onPressed: () => Navigator.pop(ctx),
                  child: const Text('Cerrar'),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Color _getColorForEstado(String estado) {
    switch (estado.toUpperCase()) {
      case 'EXITOSA':
        return Colors.green[700]!;
      case 'RECHAZADA':
        return Colors.red[700]!;
      case 'PENDIENTE_CONCILIACION':
      default:
        return Colors.amber[800]!;
    }
  }

  Widget _detailRow(String label, String value, {bool isBold = false, Color? color}) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(label, style: const TextStyle(fontSize: 13, color: Colors.grey)),
          const SizedBox(width: 8),
          Flexible(
            child: Text(
              value,
              textAlign: TextAlign.right,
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

  @override
  Widget build(BuildContext context) {
    final currencyFormat = NumberFormat.currency(locale: 'es_MX', symbol: '\$');

    return Scaffold(
      body: Column(
        children: [
          // Filter Chips
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
            color: Colors.white,
            child: SizedBox(
              height: 38,
              child: ListView.separated(
                scrollDirection: Axis.horizontal,
                itemCount: _filtros.length,
                separatorBuilder: (context, index) => const SizedBox(width: 8),
                itemBuilder: (ctx, i) {
                  final filtro = _filtros[i];
                  final isSelected = filtro == _filtroEstado;
                  return ChoiceChip(
                    label: Text(filtro, style: TextStyle(fontSize: 12, fontWeight: isSelected ? FontWeight.bold : FontWeight.normal)),
                    selected: isSelected,
                    onSelected: (selected) {
                      if (selected) {
                        setState(() => _filtroEstado = filtro);
                        _filtrar();
                      }
                    },
                  );
                },
              ),
            ),
          ),
          const Divider(height: 1),

          // Transaction List
          Expanded(
            child: _isLoading
                ? const Center(child: CircularProgressIndicator())
                : _errorMessage != null
                    ? Center(
                        child: Column(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            const Icon(Icons.error_outline, size: 48, color: Colors.red),
                            const SizedBox(height: 12),
                            Text(_errorMessage!),
                            const SizedBox(height: 12),
                            FilledButton(onPressed: _cargarHistorial, child: const Text('Reintentar')),
                          ],
                        ),
                      )
                    : _filteredTransacciones.isEmpty
                        ? Center(
                            child: Column(
                              mainAxisAlignment: MainAxisAlignment.center,
                              children: [
                                Icon(Icons.receipt_long_outlined, size: 54, color: Colors.grey[400]),
                                const SizedBox(height: 12),
                                Text(
                                  'Aún no tienes pagos registrados en este historial',
                                  style: TextStyle(color: Colors.grey[600]),
                                ),
                              ],
                            ),
                          )
                        : RefreshIndicator(
                            onRefresh: _cargarHistorial,
                            child: ListView.builder(
                              padding: const EdgeInsets.all(12),
                              itemCount: _filteredTransacciones.length,
                              itemBuilder: (ctx, i) {
                                final tx = _filteredTransacciones[i];
                                final isSuccess = tx.estado.toUpperCase() == 'EXITOSA';
                                final isRechazada = tx.estado.toUpperCase() == 'RECHAZADA';
                                final estadoColor = _getColorForEstado(tx.estado);

                                return Card(
                                  margin: const EdgeInsets.only(bottom: 10),
                                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
                                  elevation: 1,
                                  child: ListTile(
                                    contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
                                    onTap: () => _mostrarDetalle(tx),
                                    leading: Container(
                                      width: 48,
                                      height: 48,
                                      padding: const EdgeInsets.all(4),
                                      decoration: BoxDecoration(
                                        color: isSuccess ? Colors.green[50] : (isRechazada ? Colors.red[50] : Colors.amber[50]),
                                        borderRadius: BorderRadius.circular(10),
                                      ),
                                      child: tx.logoUrl != null
                                          ? Image.network(
                                              tx.logoUrl!,
                                              fit: BoxFit.contain,
                                              errorBuilder: (context, error, stackTrace) => Icon(
                                                Icons.receipt,
                                                color: estadoColor,
                                              ),
                                            )
                                          : Icon(Icons.receipt, color: estadoColor),
                                    ),
                                    title: Text(
                                      tx.producto,
                                      style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 14),
                                    ),
                                    subtitle: Column(
                                      crossAxisAlignment: CrossAxisAlignment.start,
                                      children: [
                                        Text(
                                          'Ref: ${tx.referencia} • ${tx.servicio}',
                                          style: TextStyle(fontSize: 12, color: Colors.grey[700]),
                                        ),
                                        const SizedBox(height: 2),
                                        Text(
                                          tx.fechaHora ?? 'Reciente',
                                          style: TextStyle(fontSize: 11, color: Colors.grey[500]),
                                        ),
                                      ],
                                    ),
                                    trailing: Column(
                                      mainAxisAlignment: MainAxisAlignment.center,
                                      crossAxisAlignment: CrossAxisAlignment.end,
                                      children: [
                                        Text(
                                          currencyFormat.format(tx.monto),
                                          style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 14),
                                        ),
                                        const SizedBox(height: 4),
                                        Container(
                                          padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                                          decoration: BoxDecoration(
                                            color: estadoColor.withAlpha(30),
                                            borderRadius: BorderRadius.circular(4),
                                          ),
                                          child: Text(
                                            tx.estado,
                                            style: TextStyle(
                                              fontSize: 10,
                                              fontWeight: FontWeight.bold,
                                              color: estadoColor,
                                            ),
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                );
                              },
                            ),
                          ),
          ),
        ],
      ),
    );
  }
}
