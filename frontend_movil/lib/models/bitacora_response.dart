class BitacoraResponse {
  final int? id;
  final String? tenantId;
  final String? tenantNombre;
  final String? usuarioId;
  final String? usuarioEmail;
  final String? usuarioNombre;
  final String? usuarioAvatarUrl;
  final String? accion;
  final String? modulo;
  final String? detalle;
  final String? ipOrigen;
  final DateTime? fechaHora;

  BitacoraResponse({
    this.id,
    this.tenantId,
    this.tenantNombre,
    this.usuarioId,
    this.usuarioEmail,
    this.usuarioNombre,
    this.usuarioAvatarUrl,
    this.accion,
    this.modulo,
    this.detalle,
    this.ipOrigen,
    this.fechaHora,
  });

  factory BitacoraResponse.fromJson(Map<String, dynamic> json) {
    return BitacoraResponse(
      id: json['id'] is int ? json['id'] : int.tryParse(json['id']?.toString() ?? ''),
      tenantId: json['tenantId']?.toString(),
      tenantNombre: json['tenantNombre']?.toString(),
      usuarioId: json['usuarioId']?.toString(),
      usuarioEmail: json['usuarioEmail']?.toString(),
      usuarioNombre: json['usuarioNombre']?.toString(),
      usuarioAvatarUrl: json['usuarioAvatarUrl']?.toString(),
      accion: json['accion']?.toString(),
      modulo: json['modulo']?.toString(),
      detalle: json['detalle']?.toString(),
      ipOrigen: json['ipOrigen']?.toString(),
      fechaHora: json['fechaHora'] != null
          ? DateTime.tryParse(json['fechaHora'].toString())
          : null,
    );
  }

}