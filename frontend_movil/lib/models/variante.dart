import 'stock.dart';

class Variante {
  final String id;
  final String productoId;
  final String sku;
  final String nombreVariante;
  final double precio;
  final bool activo;
  final List<Stock> stocks;
  final DateTime? createdAt;
  final DateTime? updatedAt;

  Variante({
    required this.id,
    required this.productoId,
    required this.sku,
    required this.nombreVariante,
    required this.precio,
    required this.activo,
    required this.stocks,
    required this.createdAt,
    required this.updatedAt,
  });

  factory Variante.fromJson(Map<String, dynamic> json) {
    return Variante(
      id: json['id']?.toString() ?? '',
      productoId: json['productoId']?.toString() ?? '',
      sku: json['sku']?.toString() ?? '',
      nombreVariante: json['nombreVariante']?.toString() ?? '',
      precio: double.tryParse(json['precio']?.toString() ?? '') ?? 0.0,
      activo: json['activo'] == true,
      stocks: (json['stocks'] as List<dynamic>?)
              ?.map((item) => Stock.fromJson(
                    item as Map<String, dynamic>,
                  ))
              .toList() ??
          [],
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
      updatedAt: json['updatedAt'] != null
          ? DateTime.tryParse(json['updatedAt'].toString())
          : null,
    );
  }
}