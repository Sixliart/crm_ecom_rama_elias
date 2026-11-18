class Stock {
  final int id;
  final int sucursalId;
  final String varianteProductoId;
  final int stockFisico;
  final int stockReservado;
  final int stockDisponible;
  final int stockMinimo;
  final DateTime? updatedAt;

  Stock({
    required this.id,
    required this.sucursalId,
    required this.varianteProductoId,
    required this.stockFisico,
    required this.stockReservado,
    required this.stockDisponible,
    required this.stockMinimo,
    required this.updatedAt,
  });

  factory Stock.fromJson(Map<String, dynamic> json) {
    return Stock(
      id: int.tryParse(json['id']?.toString() ?? '') ?? 0,
      sucursalId: int.tryParse(json['sucursalId']?.toString() ?? '') ?? 0,
      varianteProductoId: json['varianteProductoId']?.toString() ?? '',
      stockFisico: int.tryParse(json['stockFisico']?.toString() ?? '') ?? 0,
      stockReservado: int.tryParse(json['stockReservado']?.toString() ?? '') ?? 0,
      stockDisponible: int.tryParse(json['stockDisponible']?.toString() ?? '') ?? 0,
      stockMinimo: int.tryParse(json['stockMinimo']?.toString() ?? '') ?? 0,
      updatedAt: json['updatedAt'] != null
          ? DateTime.tryParse(json['updatedAt'].toString())
          : null,
    );
  }
}