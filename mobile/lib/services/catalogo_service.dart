import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/catalogo_model.dart';
import 'api_config.dart';

class CatalogoService {
  Future<List<CatalogoItem>> obtenerCatalogo() async {
    Future<http.Response> cargarCatalogo() {
      final url = Uri.parse('${ApiConfig.baseUrl}/pagos/catalogo');
      return http.get(
        url,
        headers: {
          'Content-Type': 'application/json',
          if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
        },
      ).timeout(const Duration(seconds: 45));
    }

    var response = await cargarCatalogo();

    if (response.statusCode == 200) {
      final List<dynamic> data = jsonDecode(utf8.decode(response.bodyBytes));
      var items = data.map((json) => CatalogoItem.fromJson(json)).toList();

      if (items.isEmpty) {
        try {
          final syncUrl = Uri.parse('${ApiConfig.baseUrl}/api/v1/productos');
          await http.get(
            syncUrl,
            headers: {
              'Content-Type': 'application/json',
              if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
            },
          ).timeout(const Duration(seconds: 75));

          response = await cargarCatalogo();
          if (response.statusCode == 200) {
            final List<dynamic> syncedData =
                jsonDecode(utf8.decode(response.bodyBytes));
            items = syncedData
                .map((json) => CatalogoItem.fromJson(json))
                .toList();
          }
        } catch (_) {
          rethrow;
        }
      }

      return items;
    } else {
      String mensaje = 'Error al cargar catálogo (${response.statusCode})';
      try {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        mensaje = data['mensaje'] ?? data['error'] ?? mensaje;
      } catch (_) {}
      throw Exception(mensaje);
    }
  }
}

