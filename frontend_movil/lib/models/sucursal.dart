class Sucursal {
  final int? id;
  final String tenantId;
  final String nombre;
  final String direccion;
  final String telefono;
  final bool activo;
  final DateTime? createdAt;
  final DateTime? updatedAt;

  Sucursal({
    required this.id,
    required this.tenantId,
    required this.nombre,
    required this.direccion,
    required this.telefono,
    required this.activo,
    required this.createdAt,
    required this.updatedAt,
  });

  factory Sucursal.fromJson(Map<String, dynamic> json) {
    return Sucursal(
      id: int.tryParse(json['id']?.toString() ?? ''),
      tenantId: json['tenantId']?.toString() ?? '',
      nombre: json['nombre']?.toString() ?? '',
      direccion: json['direccion']?.toString() ?? '',
      telefono: json['telefono']?.toString() ?? '',
      activo: json['activo'] == true,
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
      updatedAt: json['updatedAt'] != null
          ? DateTime.tryParse(json['updatedAt'].toString())
          : null,
    );
  }
}