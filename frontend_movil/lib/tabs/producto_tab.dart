
import 'package:flutter/material.dart';
import '../models/producto.dart';
import '../services/producto_service.dart';
import '../services/util_service.dart';
import '../widgets/info_chip.dart';
import 'abstract_base_tab.dart';

class ProductsTab extends BaseTab<Producto> {
  const ProductsTab({super.key});

  @override
  State<ProductsTab> createState() => _ProductsTabState();
}

class _ProductsTabState extends BaseTabState<Producto, ProductsTab> {

  final ProductoService productService = ProductoService();

  @override
  Future<List<Producto>> fetchItems() {
    return productService.getProductos();
  }

  @override
  String get entityName => 'productos';

  @override
  String get createButtonText => 'Crear Productos';

  @override
  Widget buildCard(Producto producto) {
    final info = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 8,
          runSpacing: 4,
          children: [
            Text(
              producto.nombre,
              style: const TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.bold,
              ),
            ),
            _buildStatusBadge(producto.activo),
          ],
        ),
        const SizedBox(height: 4),
        Text(
          producto.descripcion,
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
              icon: Icons.category,
              label: producto.categoriaId.toString(),
            ),
            InfoChip(
              icon: Icons.calendar_today_outlined,
              label: UtilService.formatDate(producto.createdAt),
            )
          ]
        ),
      ],
    );

    final actions = Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        const Text('Activar:'),
        Switch(
          value: producto.activo,
          activeThumbColor: Colors.blue,
          onChanged: (bool newValue) async {
            await productService.toggleActivo(producto.id);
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
