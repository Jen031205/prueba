class LoginRequest {
  final String correo;
  final String password;

  LoginRequest({required this.correo, required this.password});

  Map<String, dynamic> toJson() => {
        'correo': correo,
        'password': password,
      };
}

class LoginResponse {
  final String token;
  final String correo;
  final String nombre;
  final String? mensaje;
  final int tiempoInactividadMinutos;
  final int? clienteId;
  final String? numeroCuenta;
  final double? saldo;

  LoginResponse({
    required this.token,
    required this.correo,
    required this.nombre,
    this.mensaje,
    this.tiempoInactividadMinutos = 5,
    this.clienteId,
    this.numeroCuenta,
    this.saldo,
  });

  factory LoginResponse.fromJson(Map<String, dynamic> json) {
    return LoginResponse(
      token: json['token'] ?? '',
      correo: json['correo'] ?? '',
      nombre: json['nombre'] ?? '',
      mensaje: json['mensaje'],
      tiempoInactividadMinutos: json['tiempoInactividadMinutos'] ?? 5,
      clienteId: json['clienteId'] != null ? (json['clienteId'] as num).toInt() : null,
      numeroCuenta: json['numeroCuenta'],
      saldo: json['saldo'] != null ? (json['saldo'] as num).toDouble() : null,
    );
  }
}

class RegistroUsuarioRequest {
  final String nombre;
  final String correo;
  final String password;

  RegistroUsuarioRequest({
    required this.nombre,
    required this.correo,
    required this.password,
  });

  Map<String, dynamic> toJson() => {
        'nombre': nombre,
        'correo': correo,
        'password': password,
      };
}

