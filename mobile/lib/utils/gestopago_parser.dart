/// Utilidades para limpiar respuestas crudas de GestoPago que pueden venir
/// con etiquetas XML, por ejemplo:
/// `<NUM_AUTORIZACION>-1</NUM_AUTORIZACION><CODIGO_MENSAJE>03</CODIGO_MENSAJE><MENSAJE>...</MENSAJE>`
class GestoPagoParsed {
  final String? autorizacion;
  final String? codigoMensaje;
  final String? mensaje;
  final String texto;

  const GestoPagoParsed({
    this.autorizacion,
    this.codigoMensaje,
    this.mensaje,
    required this.texto,
  });
}

class GestoPagoParser {
  static String? _tag(String raw, String tag) {
    final m = RegExp('<$tag[^>]*>(.*?)</$tag>', caseSensitive: false, dotAll: true).firstMatch(raw);
    if (m == null) return null;
    final v = (m.group(1) ?? '').replaceAll(RegExp(r'<[^>]+>'), ' ').replaceAll(RegExp(r'\s+'), ' ').trim();
    return v.isEmpty ? null : v;
  }

  static GestoPagoParsed parse(String? raw, {String fallback = ''}) {
    if (raw == null || raw.trim().isEmpty) {
      return GestoPagoParsed(texto: fallback);
    }
    final value = raw.trim();
    if (!value.contains('<')) {
      return GestoPagoParsed(texto: value);
    }
    final auth = _tag(value, 'NUM_AUTORIZACION') ?? _tag(value, 'numAutorizacion') ?? _tag(value, 'AUTORIZACION');
    final codigo = _tag(value, 'CODIGO_MENSAJE') ?? _tag(value, 'codigoMensaje') ?? _tag(value, 'CODIGO');
    final mensaje = _tag(value, 'MENSAJE') ?? _tag(value, 'message') ?? _tag(value, 'DESCRIPCION');
    final stripped = value.replaceAll(RegExp(r'<[^>]+>'), ' ').replaceAll(RegExp(r'\s+'), ' ').trim();
    return GestoPagoParsed(
      autorizacion: auth,
      codigoMensaje: codigo,
      mensaje: mensaje,
      texto: mensaje ?? (stripped.isNotEmpty ? stripped : fallback),
    );
  }

  /// Devuelve solo el número de autorización limpio (o el fallback).
  static String autorizacion(String? raw, {String fallback = 'N/A'}) {
    if (raw == null || raw.trim().isEmpty) return fallback;
    final p = parse(raw);
    if (raw.contains('<')) return p.autorizacion ?? fallback;
    return raw.trim();
  }

  /// Devuelve un mensaje legible sin etiquetas XML.
  static String mensaje(String? raw, {String fallback = ''}) => parse(raw, fallback: fallback).texto;
}
