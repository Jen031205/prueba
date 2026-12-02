import 'package:flutter/foundation.dart';

class ApiConfig {
  static const String _configuredBaseUrl =
      String.fromEnvironment('GESTOPAGO_BACKEND_URL');

  // En Android (APK) apunta por defecto al backend desplegado en Render.
  // Se puede cambiar al instante desde el engrane del login (Localhost, Emulador o Render).
  static String _baseUrl = _configuredBaseUrl.isNotEmpty
      ? _configuredBaseUrl
      : (kIsWeb
          ? 'http://localhost:8080'
          : (defaultTargetPlatform == TargetPlatform.android
              ? 'https://prueba-d9bn.onrender.com'
              : 'http://localhost:8080'));

  static String get baseUrl => _baseUrl;

  static void setBaseUrl(String url) {
    if (url.trim().isEmpty) return;
    _baseUrl = url.endsWith('/') ? url.substring(0, url.length - 1) : url;
  }

  static String? authToken;
  static String? userEmail;
  static String? userName;
  static int? userId;
  static String? currentAccount = '4000123456789012';
  static double? saldo = 0.00;
}

