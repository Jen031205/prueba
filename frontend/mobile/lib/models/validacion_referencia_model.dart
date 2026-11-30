class ValidacionReferenciaRequest {
  final int idProducto;
  final int? idServicio;
  final String referencia;

  ValidacionReferenciaRequest({
    required this.idProducto,
    this.idServicio,
    required this.referencia,
  });

  Map<String, dynamic> toJson() => {
        'idProducto': idProducto,
        if (idServicio != null) 'idServicio': idServicio,
        'referencia': referencia,
      };
}

class ValidacionReferenciaResponse {
  final bool valida;
  final String mensaje;
  final String? servicio;
  final String? producto;
  final String? tipoReferenciaEsperada;
  final String? formatoRequerido;
  final String? referenciaIngresada;

  ValidacionReferenciaResponse({
    required this.valida,
    required this.mensaje,
    this.servicio,
    this.producto,
    this.tipoReferenciaEsperada,
    this.formatoRequerido,
    this.referenciaIngresada,
  });

  factory ValidacionReferenciaResponse.fromJson(Map<String, dynamic> json) {
    return ValidacionReferenciaResponse(
      valida: json['valida'] ?? false,
      mensaje: json['mensaje'] ?? '',
      servicio: json['servicio'],
      producto: json['producto'],
      tipoReferenciaEsperada: json['tipoReferenciaEsperada'],
      formatoRequerido: json['formatoRequerido'],
      referenciaIngresada: json['referenciaIngresada'],
    );
  }
}

