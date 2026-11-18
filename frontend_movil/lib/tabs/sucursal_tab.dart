import 'package:flutter/material.dart';

import '../models/sucursal.dart';
import '../services/sucursal_service.dart';
import '../services/util_service.dart';
import '../widgets/info_chip.dart';
import 'abstract_base_tab.dart';

class SucursalTab extends BaseTab<Sucursal> {
  const SucursalTab({super.key});

  @override
  State<SucursalTab> createState() => _SucursalTabState();
}

class _SucursalTabState extends BaseTabState<Sucursal, SucursalTab> {

  final SucursalService sucursalService = SucursalService();

  @override
  Future<List<Sucursal>> fetchItems() {
    return sucursalService.getSucursales();
  }

  @override
  String get entityName => 'sucursales';

  @override
  String get createButtonText => 'Crear Sucursal';

  @override
  Widget buildCard(Sucursal sucursal) {
    final info = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 8,
          runSpacing: 4,
          children: [
            Text(
              sucursal.nombre,
              style: const TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.bold,
              ),
            ),
            _buildStatusBadge(sucursal.activo),
          ],
        ),
        const SizedBox(height: 4),
        Text(
          sucursal.direccion,
          style: TextStyle(
            color: Colors.grey.shade600,
            fontSize: 13,
          ),
          softWrap: true,
        ),
        const SizedBox(height: 8),
        Wrap(
          spacing: 12,
          runSpacing: 6,
          children: [
            InfoChip(
              icon: Icons.phone,
              label: sucursal.telefono,
            ),
            InfoChip(
              icon: Icons.calendar_today_outlined,
              label: UtilService.formatDate(sucursal.createdAt),
            ),
            InfoChip(
              icon: Icons.update,
              label: UtilService.formatDate(sucursal.updatedAt),
            ),
          ],
        ),
      ],
    );

    final actions = Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        const Text('Activar:'),
        Switch(
          value: sucursal.activo,
          activeThumbColor: Colors.blue,
          onChanged: (bool newValue) async {
            await sucursalService.toggleActivo(sucursal.id.toString());
            super.refresh();
          },
        ),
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
                SizedBox(width: 12),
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

  Widget _buildStatusBadge(bool activo) {
    Color color;
    Color colorTxt;
    if (!activo){
      colorTxt = Colors.grey;
      color = Colors.grey.shade100;
    }else {
      colorTxt = Colors.green;
      color = Colors.green.shade100;
    }
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: color,
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        activo ? 'Activo' : 'Desactivado',
        style: TextStyle(
          color: colorTxt,
          backgroundColor: color,
          fontWeight: FontWeight.w600,
          fontSize: 12,
        ),
      ),
    );
  }
}
