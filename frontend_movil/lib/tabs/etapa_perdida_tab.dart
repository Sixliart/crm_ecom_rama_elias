import 'package:flutter/material.dart';
import '../models/oportunidad.dart';
import '../services/oportunidad_service.dart';
import '../widgets/info_chip.dart';
import 'abstract_base_tab.dart';

class PerdidaTab extends BaseTab<Oportunidad> {
  const PerdidaTab({super.key});

  @override
  State<PerdidaTab> createState() => _ProductsTabState();
}

class _ProductsTabState extends BaseTabState<Oportunidad, PerdidaTab> {

  final OportunidadService oportunidadService = OportunidadService();

  @override
  Future<List<Oportunidad>> fetchItems() {
    return oportunidadService.getOportunidads()
      .then((oportunidades){
        return oportunidades.where((op)=>op.etapa == 'PERDIDA').toList();
      });
  }

  @override
  String get entityName => 'perdida';

  @override
  String get createButtonText => 'Crear Oportunidad';

  @override
  Widget buildCard(Oportunidad oportunidad) {
    final info = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 8,
          runSpacing: 4,
          children: [
            Text(
              oportunidad.nombre,
              style: const TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.bold,
              ),
            ),
            _buildStatusBadge(oportunidad.probabilidad!),
          ],
        ),
        const SizedBox(height: 8),
        Wrap(
          spacing: 12,
          runSpacing: 6,
          children: [
            InfoChip(
              icon: Icons.person,
              label: oportunidad.clienteId,
            ),
            InfoChip(
              icon: Icons.attach_money_sharp,
              label: oportunidad.montoEstimado.toString(),
            ),
            InfoChip(
              icon: Icons.delete,
              label: oportunidad.motivoPerdida ?? '',
            ),
          ]
        ),
        InfoChip(
          icon: Icons.lock_outline,
          label: 'OPORTUNIDAD PERDIDA',
        )
      ],
    );

    return Card(
      elevation: 1,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(
          color: Colors.grey.withValues(alpha: 0.2),
        ),
      ),
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Expanded(child: info),
              ],
            ),
            const SizedBox(height: 8),
            
          ],
        )
      ),
    );
  }

  Widget _buildStatusBadge(int probabilidad) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: Colors.grey.shade300,
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        '${probabilidad.toString()}%',
        style: TextStyle(
          color: Colors.grey.shade600,
          backgroundColor: Colors.grey.shade300,
          fontWeight: FontWeight.w600,
          fontSize: 12,
        ),
      ),
    );
  }
}
