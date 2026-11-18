class Categoria {
  final int? id;
  final String tenantId;
  final int? categoriaPadreId;
  final String nombre;
  final String descripcion;
  final bool activo;
  final List<Categoria> subcategorias;
  final DateTime? createdAt;

  Categoria({
    required this.id,
    required this.tenantId,
    required this.categoriaPadreId,
    required this.nombre,
    required this.descripcion,
    required this.activo,
    required this.subcategorias,
    required this.createdAt,
  });

  factory Categoria.fromJson(Map<String, dynamic> json) {
    return Categoria(
      id: int.tryParse(json['id']?.toString() ?? ''),
      tenantId: json['tenantId']?.toString() ?? '',
      categoriaPadreId:
          int.tryParse(json['categoriaPadreId']?.toString() ?? ''),
      nombre: json['nombre']?.toString() ?? '',
      descripcion: json['descripcion']?.toString() ?? '',
      activo: json['activo'] == true,
      subcategorias: (json['subcategorias'] as List<dynamic>?)
              ?.map((item) => Categoria.fromJson(
                    item as Map<String, dynamic>,
                  ))
              .toList() ??
          [],
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
    );
  }
}