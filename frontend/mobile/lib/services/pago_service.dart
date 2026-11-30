import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/pago_model.dart';
import '../models/validacion_referencia_model.dart';
import 'api_config.dart';

class PagoService {
  Future<ValidacionReferenciaResponse> validarReferencia(int idProducto, int? idServicio, String referencia) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/pagos/validar-referencia');
    final response = await http.post(
      url,
      headers: {
        'Content-Type': 'application/json',
        if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
      },
      body: jsonEncode(ValidacionReferenciaRequest(
        idProducto: idProducto,
        idServicio: idServicio,
        referencia: referencia.trim(),
      ).toJson()),
    );

    if (response.statusCode == 200) {
      final data = jsonDecode(utf8.decode(response.bodyBytes));
      return ValidacionReferenciaResponse.fromJson(data);
    } else {
      String mensaje = 'Error al validar referencia';
      try {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        mensaje = data['mensaje'] ?? data['error'] ?? mensaje;
      } catch (_) {}
      throw Exception(mensaje);
    }
  }

  Future<Solicitar2FAResponse> solicitar2FA(int? idCliente, String? numCuenta, [String? correo]) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/pagos/solicitar-2fa');
    final response = await http.post(
      url,
      headers: {
        'Content-Type': 'application/json',
        if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
      },
      body: jsonEncode(Solicitar2FARequest(
        idCliente: idCliente,
        numCuenta: numCuenta,
        correo: correo,
      ).toJson()),
    );

    if (response.statusCode == 200) {
      final data = jsonDecode(utf8.decode(response.bodyBytes));
      return Solicitar2FAResponse.fromJson(data);
    } else {
      String mensaje = 'Error al solicitar código 2FA';
      try {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        mensaje = data['mensaje'] ?? data['error'] ?? mensaje;
      } catch (_) {}
      throw Exception(mensaje);
    }
  }

  Future<PagoCompraResponse> procesarPago(PagoCompraRequest request) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/pagos');
    final response = await http.post(
      url,
      headers: {
        'Content-Type': 'application/json',
        if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
      },
      body: jsonEncode(request.toJson()),
    );

    final data = jsonDecode(utf8.decode(response.bodyBytes));
    if (response.statusCode == 200) {
      return PagoCompraResponse.fromJson(data);
    } else if (data is Map<String, dynamic> && (data.containsKey('motivoRechazo') || data.containsKey('folioTransaccion') || data.containsKey('estado'))) {
      return PagoCompraResponse.fromJson(data);
    } else {
      String mensaje = (data is Map) ? (data['mensaje'] ?? data['error'] ?? 'Error al procesar el pago (${response.statusCode})') : 'Error al procesar el pago (${response.statusCode})';
      throw Exception(mensaje);
    }
  }
}

