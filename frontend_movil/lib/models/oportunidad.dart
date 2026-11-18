class Oportunidad {
  final String id;
  final String clienteId;
  final String razonSocialCliente;
  final String vendedorId;
  final String nombreVendedor;
  final String nombre;
  final double montoEstimado;
  final int? probabilidad;
  final String etapa;
  final String? motivoPerdida;
  final DateTime? fechaCierreEsperada;
  final DateTime createdAt;

  Oportunidad({
    required this.id,
    required this.clienteId,
    required this.razonSocialCliente,
    required this.vendedorId,
    required this.nombreVendedor,
    required this.nombre,
    required this.montoEstimado,
    this.probabilidad,
    required this.etapa,
    this.motivoPerdida,
    this.fechaCierreEsperada,
    required this.createdAt,
  });

  factory Oportunidad.fromJson(Map<String, dynamic> json) {
    return Oportunidad(
      id: json['id'] as String,
      clienteId: json['clienteId'] as String,
      razonSocialCliente: json['razonSocialCliente'] as String,
      vendedorId: json['vendedorId'] as String,
      nombreVendedor: json['nombreVendedor'] as String,
      nombre: json['nombre'] as String,
      montoEstimado: (json['montoEstimado'] as num).toDouble(),
      probabilidad: json['probabilidad'] as int?,
      etapa: json['etapa'] as String,
      motivoPerdida: json['motivoPerdida'] as String?,
      fechaCierreEsperada: json['fechaCierreEsperada'] != null
          ? DateTime.parse(json['fechaCierreEsperada'] as String)
          : null,
      createdAt: DateTime.parse(json['createdAt'] as String),
    );
  }
}
