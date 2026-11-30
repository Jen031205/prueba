import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/catalogo_model.dart';
import 'api_config.dart';

class CatalogoService {
  Future<List<CatalogoItem>> obtenerCatalogo() async {
    final url = Uri.parse('${ApiConfig.baseUrl}/pagos/catalogo');
    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        if (ApiConfig.authToken != null) 'Authorization': 'Bearer ${ApiConfig.authToken}',
      },
    );

    if (response.statusCode == 200) {
      final List<dynamic> data = jsonDecode(utf8.decode(response.bodyBytes));
      return data.map((json) => CatalogoItem.fromJson(json)).toList();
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

