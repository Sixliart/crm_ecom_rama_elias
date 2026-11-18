class Prospecto {
  final String id;
  final String tenantId;
  final String vendedorId;
  final String nombreVendedor;
  final String nombre;
  final String email;
  final String telefono;
  final String estado;
  final int score;
  final DateTime? createdAt;

  Prospecto({
    required this.id,
    required this.tenantId,
    required this.vendedorId,
    required this.nombreVendedor,
    required this.nombre,
    required this.email,
    required this.telefono,
    required this.estado,
    required this.score,
    required this.createdAt,
  });

  factory Prospecto.fromJson(Map<String, dynamic> json) {
    return Prospecto(
      id: json['id']?.toString() ?? '',
      tenantId: json['tenantId']?.toString() ?? '',
      vendedorId: json['vendedorId']?.toString() ?? '',
      nombreVendedor: json['nombreVendedor']?.toString() ?? '',
      nombre: json['nombre']?.toString() ?? '',
      email: json['email']?.toString() ?? '',
      telefono: json['telefono']?.toString() ?? '',
      estado: json['estado']?.toString() ?? '',
      score: int.tryParse(json['score']?.toString() ?? '') ?? 0,
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'].toString())
          : null,
    );
  }
}
