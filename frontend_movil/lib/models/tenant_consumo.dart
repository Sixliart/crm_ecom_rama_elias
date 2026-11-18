class TenantConsumoResponse {
  final String planNombre;
  final String estadoSuscripcion;
  final int diasRestantesMembresia;
  final DateTime? fechaVencimientoPlan;
  final int usuariosActuales;
  final int usuariosLimite;
  final int productosActuales;
  final int productosLimite;
  final int sucursalesActuales;
  final int sucursalesLimite;
  final bool limiteUsuariosAlcanzado;
  final bool limiteProductosAlcanzado;

  TenantConsumoResponse({
    required this.planNombre,
    required this.estadoSuscripcion,
    required this.diasRestantesMembresia,
    this.fechaVencimientoPlan,
    required this.usuariosActuales,
    required this.usuariosLimite,
    required this.productosActuales,
    required this.productosLimite,
    required this.sucursalesActuales,
    required this.sucursalesLimite,
    required this.limiteUsuariosAlcanzado,
    required this.limiteProductosAlcanzado,
  });

  factory TenantConsumoResponse.fromJson(Map<String, dynamic> json) {
    return TenantConsumoResponse(
      planNombre: json['planNombre'] ?? '',
      estadoSuscripcion: json['estadoSuscripcion'] ?? '',
      diasRestantesMembresia: json['diasRestantesMembresia'] ?? 0,
      fechaVencimientoPlan: json['fechaVencimientoPlan'] != null
          ? DateTime.tryParse(json['fechaVencimientoPlan'].toString())
          : null,
      usuariosActuales: json['usuariosActuales'] ?? 0,
      usuariosLimite: json['usuariosLimite'] ?? 0,
      productosActuales: json['productosActuales'] ?? 0,
      productosLimite: json['productosLimite'] ?? 0,
      sucursalesActuales: json['sucursalesActuales'] ?? 0,
      sucursalesLimite: json['sucursalesLimite'] ?? 0,
      limiteUsuariosAlcanzado: json['limiteUsuariosAlcanzado'] ?? false,
      limiteProductosAlcanzado: json['limiteProductosAlcanzado'] ?? false,
    );
  }
}