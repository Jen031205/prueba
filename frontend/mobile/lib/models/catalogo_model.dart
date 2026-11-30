class CatalogoItem {
  final int? id;
  final int idProducto;
  final int? idServicio;
  final int? idCatTipoServicio;
  final String servicio;
  final String producto;
  final String categoria;
  final double? precio;
  final String? tipoReferencia;
  final bool? hasDigitoVerificador;
  final String? leyenda;
  final String? logoUrl;
  final String? placeholderReferencia;
  final int longitudMinima;
  final int longitudMaxima;

  CatalogoItem({
    this.id,
    required this.idProducto,
    this.idServicio,
    this.idCatTipoServicio,
    required this.servicio,
    required this.producto,
    required this.categoria,
    this.precio,
    this.tipoReferencia,
    this.hasDigitoVerificador,
    this.leyenda,
    this.logoUrl,
    this.placeholderReferencia,
    this.longitudMinima = 4,
    this.longitudMaxima = 40,
  });

  factory CatalogoItem.fromJson(Map<String, dynamic> json) {
    return CatalogoItem(
      id: json['id'],
      idProducto: json['idProducto'] ?? 0,
      idServicio: json['idServicio'],
      idCatTipoServicio: json['idCatTipoServicio'],
      servicio: json['servicio'] ?? 'Servicio',
      producto: json['producto'] ?? 'Producto',
      categoria: json['categoria'] ?? 'Servicios Generales',
      precio: json['precio'] != null ? (json['precio'] as num).toDouble() : null,
      tipoReferencia: json['tipoReferencia'],
      hasDigitoVerificador: json['hasDigitoVerificador'],
      leyenda: json['leyenda'],
      logoUrl: json['logoUrl'],
      placeholderReferencia: json['placeholderReferencia'],
      longitudMinima: json['longitudMinima'] ?? 4,
      longitudMaxima: json['longitudMaxima'] ?? 40,
    );
  }
}

