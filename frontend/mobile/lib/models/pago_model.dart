class Solicitar2FARequest {
  final int? idCliente;
  final String? numCuenta;
  final String? correo;

  Solicitar2FARequest({this.idCliente, this.numCuenta, this.correo});

  Map<String, dynamic> toJson() => {
        if (idCliente != null) 'idCliente': idCliente,
        if (numCuenta != null) 'numCuenta': numCuenta,
        if (correo != null) 'correo': correo,
      };
}

class Solicitar2FAResponse {
  final bool estado;
  final String? codigo;
  final String mensaje;
  final String? correoDestino;
  final int? expiraEnMinutos;
  final String? totpSecret;
  final String? totpQrUrl;
  final String? totpUri;

  Solicitar2FAResponse({
    required this.estado,
    this.codigo,
    required this.mensaje,
    this.correoDestino,
    this.expiraEnMinutos,
    this.totpSecret,
    this.totpQrUrl,
    this.totpUri,
  });

  factory Solicitar2FAResponse.fromJson(Map<String, dynamic> json) {
    return Solicitar2FAResponse(
      estado: json['estado'] ?? false,
      codigo: json['codigo'],
      mensaje: json['mensaje'] ?? '',
      correoDestino: json['correoDestino'],
      expiraEnMinutos: json['expiraEnMinutos'] != null ? (json['expiraEnMinutos'] as num).toInt() : null,
      totpSecret: json['totpSecret'],
      totpQrUrl: json['totpQrUrl'],
      totpUri: json['totpUri'],
    );
  }
}

class PagoCompraRequest {
  final String numCuenta;
  final int? idCliente;
  final String? correo;
  final int idProducto;
  final int? idServicio;
  final double monto;
  final String? telefono;
  final String referencia;
  final String? dobleAutentificacion;
  final String unidad;

  PagoCompraRequest({
    required this.numCuenta,
    this.idCliente,
    this.correo,
    required this.idProducto,
    this.idServicio,
    required this.monto,
    this.telefono,
    required this.referencia,
    this.dobleAutentificacion,
    this.unidad = '1',
  });

  Map<String, dynamic> toJson() => {
        'numCuenta': numCuenta,
        if (idCliente != null) 'idCliente': idCliente,
        if (correo != null && correo!.isNotEmpty) 'correo': correo,
        'idProducto': idProducto,
        if (idServicio != null) 'idServicio': idServicio,
        'monto': monto,
        if (telefono != null && telefono!.isNotEmpty) 'telefono': telefono,
        'referencia': referencia,
        if (dobleAutentificacion != null && dobleAutentificacion!.isNotEmpty)
          'dobleAutentificacion': dobleAutentificacion,
        'unidad': unidad,
      };
}

class PagoCompraResponse {
  final bool estado;
  final String? codigo;
  final String mensaje;
  final String? motivoRechazo;
  final String? folioTransaccion;
  final String? numeroAutorizacion;
  final String? numeroVerificacion;
  final String? fechaHora;
  final String? numeroCuenta;
  final double? saldoAnterior;
  final double? nuevoSaldo;
  final String? upc;
  final String? producto;
  final String? servicio;
  final String? leyenda;

  PagoCompraResponse({
    required this.estado,
    this.codigo,
    required this.mensaje,
    this.motivoRechazo,
    this.folioTransaccion,
    this.numeroAutorizacion,
    this.numeroVerificacion,
    this.fechaHora,
    this.numeroCuenta,
    this.saldoAnterior,
    this.nuevoSaldo,
    this.upc,
    this.producto,
    this.servicio,
    this.leyenda,
  });

  factory PagoCompraResponse.fromJson(Map<String, dynamic> json) {
    return PagoCompraResponse(
      estado: json['estado'] ?? false,
      codigo: json['codigo'],
      mensaje: json['mensaje'] ?? '',
      motivoRechazo: json['motivoRechazo'] ?? json['error'] ?? json['message'],
      folioTransaccion: json['folioTransaccion'],
      numeroAutorizacion: json['numeroAutorizacion'] != null
          ? json['numeroAutorizacion'].toString().replaceAll(RegExp(r'^AUTH-', caseSensitive: false), '')
          : null,
      numeroVerificacion: json['numeroVerificacion'] != null
          ? json['numeroVerificacion'].toString().replaceAll(RegExp(r'^VERIF-', caseSensitive: false), '')
          : null,
      fechaHora: json['fechaHora'],
      numeroCuenta: json['numeroCuenta'],
      saldoAnterior: json['saldoAnterior'] != null ? (json['saldoAnterior'] as num).toDouble() : null,
      nuevoSaldo: json['nuevoSaldo'] != null ? (json['nuevoSaldo'] as num).toDouble() : null,
      upc: json['upc'],
      producto: json['producto'],
      servicio: json['servicio'],
      leyenda: json['leyenda'],
    );
  }
}

