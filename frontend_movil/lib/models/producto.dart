import 'variante.dart';

class Producto {
  final String id;
  final String tenantId;
  final int? categoriaId;
  final String nombre;
  final String descripcion;
  final bool activo;
  final List<Variante> variantes;
  final DateTime? createdAt;
  final DateTime? updatedAt;

  Producto({
    required this.id,
    required this.tenantId,
    required this.categoriaId,
    required this.nombre,
    required this.descripcion,
    required this.activo,
    required this.variantes,
    required this.createdAt,
    required this.updatedAt,
  });

  factory Producto.fromJson(Map<String, dynamic> json) {
    return Producto(
      id: json['id']?.toString() ?? '',
      tenantId: json['tenantId']?.toString() ?? '',
      categoriaId: int.tryParse(json['categoriaId']?.toString() ?? ''),
      nombre: json['nombre']?.toString() ?? '',
      descripcion: json['descripcion']?.toString() ?? '',
      activo: json['activo'] == true,
      variantes: (json['variantes'] as List<dynamic>?)
              ?.map((item) => Variante.fromJson(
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