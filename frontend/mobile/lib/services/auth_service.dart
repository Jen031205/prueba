import 'dart:async';
import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/usuario_model.dart';
import 'api_config.dart';

class AuthService {
  static Timer? _inactivityTimer;
  static int _remainingSeconds = 300; // 5 minutos
  static Function(int)? onTimerTick;
  static Function()? onSessionExpired;

  /// Mientras la alerta de inactividad está visible, los toques NO reinician
  /// el contador (solo los botones de la alerta deciden).
  static bool warningVisible = false;
  static DateTime _lastActivity = DateTime.fromMillisecondsSinceEpoch(0);

  static int get remainingSeconds => _remainingSeconds;
  static bool get isTimerActive => _inactivityTimer != null && ApiConfig.authToken != null;

  /// Cualquier interacción del usuario reinicia la cuenta a 5 minutos.
  static void registrarActividad() {
    if (!isTimerActive || warningVisible) return;
    final now = DateTime.now();
    if (now.difference(_lastActivity).inMilliseconds < 1000) return;
    _lastActivity = now;
    _remainingSeconds = 300;
  }

  /// Extiende la sesión localmente de inmediato (no depende del servidor).
  static void extenderSesion() {
    if (ApiConfig.authToken == null) return;
    warningVisible = false;
    if (_inactivityTimer == null) {
      resetInactivityTimer();
    } else {
      _remainingSeconds = 300;
      onTimerTick?.call(_remainingSeconds);
    }
  }

  static void resetInactivityTimer() {
    _inactivityTimer?.cancel();
    _remainingSeconds = 300;
    _inactivityTimer = Timer.periodic(const Duration(seconds: 1), (timer) {
      if (_remainingSeconds > 0) {
        _remainingSeconds--;
        onTimerTick?.call(_remainingSeconds);
      } else {
        timer.cancel();
        _inactivityTimer = null;
        ApiConfig.authToken = null;
        onSessionExpired?.call();
      }
    });
  }

  static void stopInactivityTimer() {
    _inactivityTimer?.cancel();
    _inactivityTimer = null;
    warningVisible = false;
  }

  static String get formattedRemainingTime {
    final minutes = (_remainingSeconds ~/ 60).toString().padLeft(2, '0');
    final seconds = (_remainingSeconds % 60).toString().padLeft(2, '0');
    return '$minutes:$seconds';
  }

  Future<LoginResponse> login(String correo, String password) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/auth/login');
    final response = await http.post(
      url,
      headers: {'Content-Type': 'application/json'},
      body: jsonEncode(LoginRequest(correo: correo, password: password).toJson()),
    );

    if (response.statusCode == 200) {
      final data = jsonDecode(utf8.decode(response.bodyBytes));
      final loginResp = LoginResponse.fromJson(data);
      if (!loginResp.requiere2FA) {
        _guardarSesion(loginResp);
      }
      return loginResp;
    } else {
      String mensaje = 'Error al iniciar sesión (${response.statusCode})';
      try {
        final data = jsonDecode(utf8.decode(response.bodyBytes));
        mensaje = data['mensaje'] ?? data['error'] ?? mensaje;
      } catch (_) {}
      throw Exception(mensaje);
    }
  }

  Future<LoginResponse> verificarLogin2FA(String challengeToken, String codigo) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/auth/login/verificar-2fa');
    final response = await http.post(
      url,
      headers: {'Content-Type': 'application/json'},
      body: jsonEncode({'challengeToken': challengeToken, 'codigo': codigo}),
    );

    if (response.statusCode == 200) {
      final loginResp = LoginResponse.fromJson(jsonDecode(utf8.decode(response.bodyBytes)));
      if (!loginResp.requiere2FA) {
        _guardarSesion(loginResp);
      }
      return loginResp;
    }

    throw Exception(_mensajeError(response, 'Error al verificar el código'));
  }

  void _guardarSesion(LoginResponse loginResp) {
    ApiConfig.authToken = loginResp.token;
    ApiConfig.userEmail = loginResp.correo;
    ApiConfig.userName = loginResp.nombre;
    if (loginResp.clienteId != null) {
      ApiConfig.userId = loginResp.clienteId;
    }
    if (loginResp.numeroCuenta != null && loginResp.numeroCuenta!.isNotEmpty) {
      ApiConfig.currentAccount = loginResp.numeroCuenta;
    }
    if (loginResp.saldo != null) {
      ApiConfig.saldo = loginResp.saldo;
    }
    resetInactivityTimer();
  }

  Future<Map<String, dynamic>> registro(String nombre, String correo, String password) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/auth/registro');
    final response = await http.post(
      url,
      headers: {'Content-Type': 'application/json'},
      body: jsonEncode(RegistroUsuarioRequest(nombre: nombre, correo: correo, password: password).toJson()),
    );

    if (response.statusCode == 202 || response.statusCode == 201 || response.statusCode == 200) {
      return jsonDecode(utf8.decode(response.bodyBytes));
    } else {
      throw Exception(_mensajeError(response, 'Error al registrar usuario'));
    }
  }

  Future<Map<String, dynamic>> verificarRegistro(String challengeToken, String codigo) async {
    final url = Uri.parse('${ApiConfig.baseUrl}/auth/registro/verificar');
    final response = await http.post(
      url,
      headers: {'Content-Type': 'application/json'},
      body: jsonEncode({'challengeToken': challengeToken, 'codigo': codigo}),
    );

    if (response.statusCode == 201 || response.statusCode == 200) {
      return jsonDecode(utf8.decode(response.bodyBytes));
    }
    throw Exception(_mensajeError(response, 'Error al verificar el correo'));
  }

  String _mensajeError(http.Response response, String fallback) {
    try {
      final data = jsonDecode(utf8.decode(response.bodyBytes));
      return data['mensaje'] ?? data['message'] ?? data['error'] ?? fallback;
    } catch (_) {
      return '$fallback (${response.statusCode})';
    }
  }

  Future<bool> validarSesion() async {
    if (ApiConfig.authToken == null) return false;
    final url = Uri.parse('${ApiConfig.baseUrl}/auth/validar-sesion');
    try {
      final response = await http.get(
        url,
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer ${ApiConfig.authToken}',
        },
      );
      if (response.statusCode == 200) {
        resetInactivityTimer();
        return true;
      }
      return false;
    } catch (_) {
      return false;
    }
  }

  Future<void> logout() async {
    if (ApiConfig.authToken != null) {
      try {
        final url = Uri.parse('${ApiConfig.baseUrl}/auth/logout');
        await http.post(
          url,
          headers: {
            'Content-Type': 'application/json',
            'Authorization': 'Bearer ${ApiConfig.authToken}',
          },
        );
      } catch (_) {}
    }
    stopInactivityTimer();
    ApiConfig.authToken = null;
    ApiConfig.userEmail = null;
    ApiConfig.userName = null;
  }
}

