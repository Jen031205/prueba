import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

/// Datos normalizados de un comprobante (ticket) de GestoPago.
class TicketData {
  final String folio;
  final String estatus;
  final bool isSuccess;
  final String servicio;
  final String producto;
  final String referencia;
  final String cuenta;
  final String autorizacion;
  final String verificacion;
  final String upc;
  final String montoLabel;
  final String monto;
  final String? saldoLabel;
  final String? saldo;
  final String fecha;
  final String mensaje;
  final String? leyenda;

  const TicketData({
    required this.folio,
    required this.estatus,
    required this.isSuccess,
    required this.servicio,
    required this.producto,
    required this.referencia,
    required this.cuenta,
    required this.autorizacion,
    required this.verificacion,
    required this.upc,
    required this.montoLabel,
    required this.monto,
    this.saldoLabel,
    this.saldo,
    required this.fecha,
    required this.mensaje,
    this.leyenda,
  });

  String get subject => 'Comprobante GestoPago - $folio';

  String get shareText {
    final b = StringBuffer()
      ..writeln('COMPROBANTE DIGITAL GESTOPAGO')
      ..writeln('Folio: $folio')
      ..writeln('Estatus: $estatus')
      ..writeln('Servicio: $servicio - $producto')
      ..writeln('Referencia: $referencia')
      ..writeln('Autorización: $autorizacion')
      ..writeln('$montoLabel: $monto')
      ..writeln('Fecha: $fecha');
    if (mensaje.isNotEmpty) b.writeln('Detalle: $mensaje');
    b.write('Aclaraciones: Soporte oficial GestoPago (800-GESTOPAGO)');
    return b.toString();
  }

  String get fileName {
    final safe = folio.replaceAll(RegExp(r'[^A-Za-z0-9_-]'), '_');
    return 'Comprobante_${safe.isEmpty ? 'GESTOPAGO' : safe}.pdf';
  }
}

/// Canal nativo Android (MainActivity.kt) para compartir, enviar correo y guardar PDF.
class NativeShare {
  static const MethodChannel _ch = MethodChannel('gestopago/share');

  static Future<void> shareText(String text, String subject) =>
      _ch.invokeMethod('shareText', {'text': text, 'subject': subject});

  static Future<void> sendEmail(String text, String subject) =>
      _ch.invokeMethod('sendEmail', {'text': text, 'subject': subject});

  static Future<void> whatsapp(String text) => _ch.invokeMethod('whatsapp', {'text': text});

  static Future<String?> savePdf(Uint8List bytes, String fileName) =>
      _ch.invokeMethod<String>('savePdf', {'bytes': bytes, 'fileName': fileName});

  static Future<void> sharePdf(String uri, String text, String subject) =>
      _ch.invokeMethod('sharePdf', {'uri': uri, 'text': text, 'subject': subject});

  static Future<void> openPdf(String uri) => _ch.invokeMethod('openPdf', {'uri': uri});
}

/// Generador de PDF simple (una página A4, Helvetica) sin dependencias externas.
class TicketPdf {
  static String _esc(String input) {
    final out = StringBuffer();
    for (final r in input.runes) {
      int c = r;
      if (c == 0x2022 || c == 0x2726 || c == 0x2713) c = 0x2A; // • ✦ ✓ -> *
      if (c == 0x2013 || c == 0x2014) c = 0x2D; // guiones largos
      if (c > 0xFF) c = 0x3F; // ?
      if (c == 0x28 || c == 0x29 || c == 0x5C) {
        out.write('\\${String.fromCharCode(c)}');
      } else if (c < 0x20 || c > 0x7E) {
        out.write('\\${c.toRadixString(8).padLeft(3, '0')}');
      } else {
        out.writeCharCode(c);
      }
    }
    return out.toString();
  }

  static List<String> _wrap(String text, int maxChars) {
    final lines = <String>[];
    for (final para in text.split('\n')) {
      var line = '';
      for (var word in para.split(RegExp(r'\s+'))) {
        if (word.isEmpty) continue;
        while (word.length > maxChars) {
          if (line.isNotEmpty) {
            lines.add(line);
            line = '';
          }
          lines.add(word.substring(0, maxChars));
          word = word.substring(maxChars);
        }
        if (line.isEmpty) {
          line = word;
        } else if (line.length + 1 + word.length <= maxChars) {
          line = '$line $word';
        } else {
          lines.add(line);
          line = word;
        }
      }
      if (line.isNotEmpty) lines.add(line);
    }
    return lines.isEmpty ? [''] : lines;
  }

  static Uint8List build(TicketData d) {
    final s = StringBuffer();
    void text(String font, double size, double x, double y, String t, {String color = '0 0 0'}) {
      s.writeln('BT $color rg /$font ${size.toStringAsFixed(1)} Tf ${x.toStringAsFixed(1)} ${y.toStringAsFixed(1)} Td (${_esc(t)}) Tj ET');
    }

    void line(double y) {
      s.writeln('0.88 0.88 0.92 RG 0.5 w 40 ${y.toStringAsFixed(1)} m 555 ${y.toStringAsFixed(1)} l S');
    }

    // Encabezado
    s.writeln('0.48 0.23 0.85 rg 0 762 595 80 re f');
    text('F2', 18, 40, 808, 'GESTOPAGO / BANCO INTEGRADOR', color: '1 1 1');
    text('F1', 10, 40, 788, 'Comprobante Digital Oficial de Pago de Servicios', color: '0.95 0.92 1');

    double y = 735;
    final statusColor = d.isSuccess ? '0.05 0.55 0.25' : '0.80 0.10 0.15';
    text('F2', 12, 40, y, d.isSuccess ? 'TRANSACCION EXITOSA' : 'TRANSACCION NO EXITOSA (ESTATUS -1)', color: statusColor);
    y -= 12;
    line(y);
    y -= 20;

    final rows = <List<String>>[
      ['Folio Transacción:', d.folio],
      ['Estatus:', d.estatus],
      ['Fecha y Hora:', d.fecha],
      ['Servicio:', d.servicio],
      ['Producto:', d.producto],
      ['No. Autorización:', d.autorizacion],
      ['No. Verificación:', d.verificacion],
      ['Código UPC:', d.upc],
      ['Referencia del Servicio:', d.referencia],
      ['Cuenta de Cargo:', d.cuenta],
      [d.montoLabel, d.monto],
      if (d.saldoLabel != null && d.saldo != null) [d.saldoLabel!, d.saldo!],
      if (d.mensaje.isNotEmpty) ['Mensaje:', d.mensaje],
    ];

    for (final r in rows) {
      final vLines = _wrap(r[1], 55);
      text('F1', 10, 40, y, r[0], color: '0.40 0.42 0.50');
      for (var i = 0; i < vLines.length; i++) {
        text('F2', 10, 215, y - i * 14, vLines[i]);
      }
      y -= 14.0 * vLines.length + 4;
      line(y + 6);
      y -= 8;
      if (y < 120) break;
    }

    y -= 6;
    text('F2', 9, 40, y, 'Aclaraciones y Reclamos:', color: '0.25 0.25 0.35');
    y -= 13;
    final ley = (d.leyenda != null && d.leyenda!.trim().isNotEmpty)
        ? d.leyenda!.trim()
        : 'Para cualquier duda, aclaración o reclamo comuníquese con el soporte oficial de GestoPago al 800-GESTOPAGO.';
    for (final l in _wrap(ley, 100)) {
      if (y < 50) break;
      text('F1', 8, 40, y, l, color: '0.35 0.35 0.40');
      y -= 11;
    }
    text('F1', 8, 40, 40, 'Este comprobante digital certifica la operación registrada en la plataforma bancaria.', color: '0.55 0.55 0.60');

    final content = s.toString();
    final objects = <String>[
      '<< /Type /Catalog /Pages 2 0 R >>',
      '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
      '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>',
      '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>',
      '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>',
      '<< /Length ${content.length} >>\nstream\n${content}endstream',
    ];

    final pdf = StringBuffer('%PDF-1.4\n');
    final offsets = <int>[];
    for (var i = 0; i < objects.length; i++) {
      offsets.add(pdf.length);
      pdf.write('${i + 1} 0 obj\n${objects[i]}\nendobj\n');
    }
    final xref = pdf.length;
    pdf.write('xref\n0 ${objects.length + 1}\n0000000000 65535 f \n');
    for (final o in offsets) {
      pdf.write('${o.toString().padLeft(10, '0')} 00000 n \n');
    }
    pdf.write('trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n');
    // Todo el contenido es ASCII (los acentos van escapados en octal).
    return Uint8List.fromList(ascii.encode(pdf.toString()));
  }
}

/// Acciones de alto nivel usadas por las pantallas.
class TicketActions {
  static final Map<String, String> _savedUris = {};

  static Future<String?> _ensureSaved(TicketData d) async {
    final cached = _savedUris[d.fileName];
    if (cached != null) return cached;
    final uri = await NativeShare.savePdf(TicketPdf.build(d), d.fileName);
    if (uri != null) _savedUris[d.fileName] = uri;
    return uri;
  }

  static void _snack(ScaffoldMessengerState? m, String msg, {Color? color, SnackBarAction? action}) {
    m?.hideCurrentSnackBar();
    m?.showSnackBar(SnackBar(content: Text(msg), backgroundColor: color, action: action, duration: const Duration(seconds: 4)));
  }

  static Future<void> downloadPdf(BuildContext context, TicketData d) async {
    final m = ScaffoldMessenger.maybeOf(context);
    try {
      _savedUris.remove(d.fileName);
      final uri = await _ensureSaved(d);
      if (uri == null) throw Exception('sin ruta');
      _snack(m, 'PDF guardado en Descargas: ${d.fileName}',
          color: Colors.green[700],
          action: SnackBarAction(
            label: 'Abrir',
            textColor: Colors.white,
            onPressed: () => NativeShare.openPdf(uri).catchError((_) {}),
          ));
    } catch (_) {
      _snack(m, 'No fue posible guardar el PDF en este dispositivo.', color: Colors.red[700]);
    }
  }

  static Future<void> sharePdf(BuildContext context, TicketData d) async {
    final m = ScaffoldMessenger.maybeOf(context);
    try {
      final uri = await _ensureSaved(d);
      if (uri != null && uri.startsWith('content://')) {
        await NativeShare.sharePdf(uri, d.shareText, d.subject);
      } else {
        await NativeShare.shareText(d.shareText, d.subject);
      }
    } catch (_) {
      _snack(m, 'No fue posible compartir el PDF.', color: Colors.red[700]);
    }
  }

  static Future<void> copy(BuildContext context, TicketData d) async {
    final m = ScaffoldMessenger.maybeOf(context);
    await Clipboard.setData(ClipboardData(text: d.shareText));
    _snack(m, 'Resumen del ticket copiado al portapapeles', color: Colors.green[700]);
  }

  static Future<void> _run(BuildContext context, Future<void> Function() action, String error) async {
    final m = ScaffoldMessenger.maybeOf(context);
    try {
      await action();
    } catch (_) {
      _snack(m, error, color: Colors.red[700]);
    }
  }

  /// Hoja inferior con todas las opciones para compartir el ticket.
  static Future<void> showShareSheet(BuildContext context, TicketData d) {
    return showModalBottomSheet(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(24))),
      builder: (sheetCtx) {
        Widget btn(IconData icon, String label, Color bg, Color fg, Future<void> Function() onTap) {
          return Expanded(
            child: Padding(
              padding: const EdgeInsets.all(4),
              child: FilledButton.icon(
                style: FilledButton.styleFrom(
                  backgroundColor: bg,
                  foregroundColor: fg,
                  padding: const EdgeInsets.symmetric(vertical: 14),
                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                ),
                icon: Icon(icon, size: 18),
                label: Text(label, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.bold)),
                onPressed: () {
                  Navigator.pop(sheetCtx);
                  onTap();
                },
              ),
            ),
          );
        }

        return SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const Text('Compartir Comprobante', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
                const SizedBox(height: 4),
                Text('Elige cómo deseas compartir o guardar tu ticket.', style: TextStyle(fontSize: 12, color: Colors.grey[600])),
                const SizedBox(height: 12),
                Container(
                  constraints: const BoxConstraints(maxHeight: 170),
                  padding: const EdgeInsets.all(10),
                  decoration: BoxDecoration(
                    color: Colors.purple[50],
                    borderRadius: BorderRadius.circular(12),
                    border: Border.all(color: Colors.purple[100]!),
                  ),
                  child: SingleChildScrollView(
                    child: SelectableText(d.shareText, style: const TextStyle(fontSize: 11, fontFamily: 'monospace', height: 1.35)),
                  ),
                ),
                const SizedBox(height: 12),
                Row(children: [
                  btn(Icons.picture_as_pdf_outlined, 'Descargar PDF', Colors.deepPurple, Colors.white, () => downloadPdf(context, d)),
                  btn(Icons.ios_share, 'Enviar PDF', Colors.purple[50]!, Colors.deepPurple, () => sharePdf(context, d)),
                ]),
                Row(children: [
                  btn(Icons.chat_rounded, 'WhatsApp', const Color(0xFF10B981), Colors.white,
                      () => _run(context, () => NativeShare.whatsapp(d.shareText), 'No fue posible abrir WhatsApp.')),
                  btn(Icons.email_outlined, 'Correo', Colors.indigo[50]!, Colors.indigo[800]!,
                      () => _run(context, () => NativeShare.sendEmail(d.shareText, d.subject), 'No se encontró una app de correo.')),
                ]),
                Row(children: [
                  btn(Icons.copy_rounded, 'Copiar texto', Colors.grey[200]!, Colors.black87, () => copy(context, d)),
                  btn(Icons.share_outlined, 'Más apps', Colors.grey[200]!, Colors.black87,
                      () => _run(context, () => NativeShare.shareText(d.shareText, d.subject), 'No fue posible compartir.')),
                ]),
              ],
            ),
          ),
        );
      },
    );
  }
}
