import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/transaccion_model.dart';
import 'api_config.dart';

class HistorialService {
  Future<List<TransaccionPagoResponse>> obtenerHistorial({int? clienteId, String? numeroCuenta}) async {
    final queryParams = <String, String>{};
    if (clienteId != null) queryParams['clienteId'] = clienteId.toString();
    if (numeroCuenta != null && numeroCuenta.isNotEmpty) queryParams['numeroCuenta'] = numeroCuenta;

    final uri = Uri.parse('${ApiConfig.baseUrl}/pagos/historial').replace(
      queryParameters: queryParams.isNotEmpty ? queryParams : null,
    );

    final response = await http.get(
      uri,
      headers: {
        'Content-Type': 'application/json',
        if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
      },
    );

    if (response.statusCode == 200) {
      final List<dynamic> data = jsonDecode(utf8.decode(response.bodyBytes));
      return data.map((json) => TransaccionPagoResponse.fromJson(json)).toList();
    } else {
      String mensaje = 'Error al consultar historial (${response.statusCode})';
      try {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        mensaje = data['mensaje'] ?? data['error'] ?? mensaje;
      } catch (_) {}
      throw Exception(mensaje);
    }
  }

  Future<TransaccionPagoResponse> obtenerDetalle(String folio) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/pagos/historial/${Uri.encodeComponent(folio)}');
    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
      },
    );

    if (response.statusCode == 200) {
      final data = jsonDecode(utf8.decode(response.bodyBytes));
      return TransaccionPagoResponse.fromJson(data);
    } else {
      String mensaje = 'No se encontró la transacción';
      try {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        mensaje = data['mensaje'] ?? data['error'] ?? mensaje;
      } catch (_) {}
      throw Exception(mensaje);
    }
  }
}

