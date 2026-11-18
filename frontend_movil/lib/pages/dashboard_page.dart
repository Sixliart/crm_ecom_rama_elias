import 'package:flutter/material.dart';
import '../services/tenant_service.dart';
import '../models/tenant_consumo.dart';

class DashboardPage extends StatefulWidget {
  final String nombreCompleto;
  final String rol;

  const DashboardPage({
    super.key,
    required this.nombreCompleto,
    required this.rol
  });

  @override
  State<DashboardPage> createState() => _DashboardPageState();
}

class RecursoItem {
  final IconData icon;
  final IconData icon_2;
  final Color color;
  const RecursoItem(this.icon, this.icon_2, this.color);
}

class _DashboardPageState extends State<DashboardPage> {
  late Future<TenantConsumoResponse> _consumoFuture;
  final Map<String,RecursoItem> recursos = {
    'Usuarios': const RecursoItem(Icons.people_alt_outlined, Icons.people, Colors.blue),
    'Productos': const RecursoItem(Icons.inventory_2_outlined, Icons.inventory, Colors.orange),
    'Sucursales': const RecursoItem(Icons.store_outlined, Icons.store, Colors.purple),
  };

  @override
  void initState() {
    super.initState();
    _loadConsumo();
  }

  void _loadConsumo() {
    _consumoFuture = TenantService().getTenantConsumo();
  }

  Future<void> _refresh() async {
    setState(() {
      _loadConsumo();
    });

    await _consumoFuture;
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFF5F6FA),
      body: SafeArea(
        child: FutureBuilder<TenantConsumoResponse>(
          future: _consumoFuture,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return const Center(
                child: CircularProgressIndicator(),
              );
            }

            if (!snapshot.hasData) {
              return const Center(
                child: Text('No hay información disponible'),
              );
            }

            final consumo = snapshot.data!;

            return RefreshIndicator(
              onRefresh: _refresh,
              child: ListView(
                padding: const EdgeInsets.all(20),
                children: [
                  // Welcome
                  Text(
                    'Bienvenido, ${widget.nombreCompleto}!',
                    style: const TextStyle(
                      fontSize: 25,
                      fontWeight: FontWeight.bold,
                      color: Color(0xFF202938),
                    ),
                  ),

                  const SizedBox(height: 24),

                  // Subscription card
                  _buildSubscriptionCard(consumo),

                  const SizedBox(height: 24),

                  const Text(
                    'Consumo de recursos',
                    style: TextStyle(
                      fontSize: 19,
                      fontWeight: FontWeight.bold,
                    ),
                  ),

                  const SizedBox(height: 14),

                  // Resource progress bars
                  _buildResourceCard(
                    title: 'Usuarios',
                    current: consumo.usuariosActuales,
                    limit: consumo.usuariosLimite,
                    reached: consumo.limiteUsuariosAlcanzado,
                  ),

                  const SizedBox(height: 12),

                  _buildResourceCard(
                    title: 'Productos',
                    current: consumo.productosActuales,
                    limit: consumo.productosLimite,
                    reached: consumo.limiteProductosAlcanzado,
                  ),

                  const SizedBox(height: 12),

                  _buildResourceCard(
                    title: 'Sucursales',
                    current: consumo.sucursalesActuales,
                    limit: consumo.sucursalesLimite,
                    reached: consumo.sucursalesLimite > 0 &&
                        consumo.sucursalesActuales >=
                            consumo.sucursalesLimite,
                  ),

                  const SizedBox(height: 24),

                  // Overall statistics
                  const Text(
                    'Resumen general',
                    style: TextStyle(
                      fontSize: 19,
                      fontWeight: FontWeight.bold,
                    ),
                  ),

                  const SizedBox(height: 14),

                  Row(
                    children: [
                      Expanded(child: _buildMiniStat('Usuarios', consumo.usuariosActuales)),
                      const SizedBox(width: 10),
                      Expanded(child: _buildMiniStat('Productos', consumo.productosActuales)),
                      const SizedBox(width: 10),
                      Expanded(child: _buildMiniStat('Sucursales', consumo.sucursalesActuales)),
                    ],
                  ),
                ],
              ),
            );
          },
        ),
      ),
    );
  }

  // Subscription information
  Widget _buildSubscriptionCard(TenantConsumoResponse consumo) {

    return Container(
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        color: Color(0xFF263B80),
        borderRadius: BorderRadius.circular(18),
        boxShadow: [
          BoxShadow(
            color: Colors.blue.withValues(alpha: 0.12),
            blurRadius: 12,
            offset: const Offset(0, 5),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              const Icon(
                Icons.workspace_premium,
                color: Colors.white,
                size: 30,
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  'Plan ${consumo.planNombre}',
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 25,
                    fontWeight: FontWeight.bold,
                  ),
                ),
              ),
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 12,
                  vertical: 6,
                ),
                decoration: BoxDecoration(
                  color: Color(0xFF4263C7),
                  borderRadius: BorderRadius.circular(20),
                ),
                child: Text(
                  consumo.estadoSuscripcion,
                  style: const TextStyle(
                    color: Colors.white,
                    fontWeight: FontWeight.bold,
                    fontSize: 12,
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  // Resource progress card
  Widget _buildResourceCard({
    required String title,
    required int current,
    required int limit,
    required bool reached,
  }) {
    final double progress = limit > 0 ? (current / limit).clamp(0.0, 1.0) : 0.0;
    final int percentage = limit > 0 ? ((current / limit) * 100).round() : 0;

    return Container(
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(16),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withValues(alpha: 0.12),
            blurRadius: 10,
            offset: const Offset(0, 3),
          ),
        ],
      ),
      child: Column(
        children: [
          Row(
            children: [
              Container(
                padding: const EdgeInsets.all(10),
                decoration: BoxDecoration(
                  color: recursos[title]?.color.withValues(alpha: 0.12),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Icon(
                  recursos[title]?.icon,
                  color: recursos[title]?.color,
                  size: 24,
                ),
              ),

              const SizedBox(width: 12),

              Expanded(
                child: Text(
                  title,
                  style: const TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.bold,
                  ),
                ),
              ),

              Text(
                '$current / ${limit > 0 ? limit : "∞"}',
                style: const TextStyle(
                  fontSize: 15,
                  fontWeight: FontWeight.bold,
                ),
              ),
            ],
          ),

          const SizedBox(height: 18),

          ClipRRect(
            borderRadius: BorderRadius.circular(10),
            child: LinearProgressIndicator(
              value: progress,
              minHeight: 11,
              backgroundColor: Colors.grey.shade200,
              valueColor: AlwaysStoppedAnimation<Color>(
                recursos[title]?.color ?? Colors.grey.shade200,
              ),
            ),
          ),

          const SizedBox(height: 10),

          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                limit > 0 ? '$percentage% utilizado' : 'Sin límite definido',
                style: TextStyle(
                  color: Colors.grey.shade600,
                  fontSize: 12,
                ),
              ),

              Text(
                reached
                    ? 'Límite alcanzado'
                    : limit > 0
                        ? '${(limit - current).clamp(0, limit)} disponibles'
                        : 'Sin límite',
                style: TextStyle(
                  color: Colors.grey.shade600,
                  fontWeight: reached
                      ? FontWeight.bold
                      : FontWeight.normal,
                  fontSize: 12,
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  // Small statistics card
  Widget _buildMiniStat(
    String title,
    int value,
  ) {
    return Container(
      padding: const EdgeInsets.symmetric(
        vertical: 18,
        horizontal: 8,
      ),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(14),
      ),
      child: Column(
        children: [
          Icon(
            recursos[title]?.icon_2,
            color: recursos[title]?.color,
            size: 27,
          ),
          const SizedBox(height: 10),
          Text(
            value.toString(),
            style: const TextStyle(
              fontSize: 22,
              fontWeight: FontWeight.bold,
            ),
          ),
          const SizedBox(height: 4),
          Text(
            title,
            style: TextStyle(
              fontSize: 12,
              color: Colors.grey.shade600,
            ),
          ),
        ],
      ),
    );
  }

}
