import 'package:flutter/material.dart';
import '../models/oportunidad.dart';
import '../services/oportunidad_service.dart';
import '../services/util_service.dart';
import '../widgets/info_chip.dart';
import '../widgets/perdida_modal.dart';
import 'abstract_base_tab.dart';

class CalificacionTab extends BaseTab<Oportunidad> {
  const CalificacionTab({super.key});

  @override
  State<CalificacionTab> createState() => _ProductsTabState();
}

class _ProductsTabState extends BaseTabState<Oportunidad, CalificacionTab> {

  final OportunidadService oportunidadService = OportunidadService();

  @override
  Future<List<Oportunidad>> fetchItems() {
    return oportunidadService.getOportunidads()
      .then((oportunidades){
        return oportunidades.where((op)=>op.etapa == 'CALIFICACION').toList();
      });
  }

  @override
  String get entityName => 'calificacion';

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
              icon: Icons.calendar_today_outlined,
              label: UtilService.formatDate(oportunidad.fechaCierreEsperada),
            )
          ]
        ),
      ],
    );

    final actions = Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        ElevatedButton.icon(
          onPressed: () {
            oportunidadService.cambiarEtapa(oportunidad.id, 'PROPUESTA');
            super.refresh();
          },
          icon: const Icon(Icons.arrow_right_alt_rounded),
          label: const Text('promover'),
          style: ElevatedButton.styleFrom(
            backgroundColor: Colors.lightGreen.shade400,
            foregroundColor: Colors.white,
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(8),
            ),
          ),
        ),
        const SizedBox(width: 8),
        MarcarPerdidaButton(
          oportunidadId: oportunidad.id,
          onConfirm: (id, motivoFormateado) async {
            await oportunidadService.marcarPerdida(id, motivoFormateado);
          },
          onRefresh: super.refresh,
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
            Align(
              alignment: Alignment.centerRight,
              child: actions,
            ),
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
