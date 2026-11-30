class TransaccionPagoResponse {
  final int? id;
  final String folioTransaccion;
  final int? clienteId;
  final String numeroCuenta;
  final int? idServicio;
  final int idProducto;
  final String servicio;
  final String producto;
  final double monto;
  final String? telefono;
  final String referencia;
  final String estado; // EXITOSA, RECHAZADA, PENDIENTE_CONCILIACION
  final String? mensajeResultado;
  final String? fechaHora;
  final double? saldoAnterior;
  final double? nuevoSaldo;
  final String? upc;
  final String? creadoEn;
  final String? logoUrl;
  final String? numeroAutorizacion;
  final String? numeroVerificacion;

  TransaccionPagoResponse({
    this.id,
    required this.folioTransaccion,
    this.clienteId,
    required this.numeroCuenta,
    this.idServicio,
    required this.idProducto,
    required this.servicio,
    required this.producto,
    required this.monto,
    this.telefono,
    required this.referencia,
    required this.estado,
    this.mensajeResultado,
    this.fechaHora,
    this.saldoAnterior,
    this.nuevoSaldo,
    this.upc,
    this.creadoEn,
    this.logoUrl,
    this.numeroAutorizacion,
    this.numeroVerificacion,
  });

  factory TransaccionPagoResponse.fromJson(Map<String, dynamic> json) {
    return TransaccionPagoResponse(
      id: json['id'],
      folioTransaccion: json['folioTransaccion'] ?? '',
      clienteId: json['clienteId'],
      numeroCuenta: json['numeroCuenta'] ?? '',
      idServicio: json['idServicio'],
      idProducto: json['idProducto'] ?? 0,
      servicio: json['servicio'] ?? 'Servicio',
      producto: json['producto'] ?? 'Producto',
      monto: json['monto'] != null ? (json['monto'] as num).toDouble() : 0.0,
      telefono: json['telefono'],
      referencia: json['referencia'] ?? '',
      estado: json['estado'] ?? 'EXITOSA',
      mensajeResultado: json['mensajeResultado'],
      fechaHora: json['fechaHora'],
      saldoAnterior: json['saldoAnterior'] != null ? (json['saldoAnterior'] as num).toDouble() : null,
      nuevoSaldo: json['nuevoSaldo'] != null ? (json['nuevoSaldo'] as num).toDouble() : null,
      upc: json['upc'],
      creadoEn: json['creadoEn'],
      logoUrl: json['logoUrl'],
      numeroAutorizacion: json['numeroAutorizacion']?.toString(),
      numeroVerificacion: json['numeroVerificacion']?.toString(),
    );
  }
}

