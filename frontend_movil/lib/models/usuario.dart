class Usuario {
  final String id;
  final String tenantId;
  final String nombreCompleto;
  final String email;
  final String? rolNombre;
  final int? rolId;
  final String? avatarUrl;
  final bool? activo;
  final DateTime? createdAt;
  final String? sucursalNombre;
  final int? sucursalId;

  Usuario({
    required this.id,
    required this.tenantId,
    required this.nombreCompleto,
    required this.email,
    this.rolNombre,
    this.rolId,
    this.avatarUrl,
    this.activo,
    this.createdAt,
    this.sucursalNombre,
    this.sucursalId,
  });

  factory Usuario.fromJson(Map<String, dynamic> json) {
    return Usuario(
      id: json['id']?.toString() ?? '',
      tenantId: json['tenantId']?.toString() ?? '',
      nombreCompleto: json['nombreCompleto'] ?? '',
      email: json['email'] ?? '',
      rolNombre: json['rolNombre'],
      rolId: json['rolId'],
      avatarUrl: json['avatarUrl'],
      activo: json['activo'],
      createdAt: json['createdAt'] != null
          ? DateTime.tryParse(json['createdAt'])
          : null,
      sucursalNombre: json['sucursalNombre'],
      sucursalId: json['sucursalId'],
    );
  }
}
