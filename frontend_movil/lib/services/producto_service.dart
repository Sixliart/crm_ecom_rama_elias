import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/producto.dart';
import 'storage_service.dart';
import 'util_service.dart';

class ProductoService {
  static final String productoUrl = '${UtilService.baseUrl}/admin/productos';

  Future<List<Producto>> getProductos() async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse(productoUrl);

    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final List<dynamic> data = jsonDecode(response.body);
      return data.map((item) => Producto.fromJson(item)).toList();
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener productos: ${response.statusCode}',
    );
  }

  Future<Producto> toggleActivo(String id) async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse('$productoUrl/$id/toggle-activo');
    final response = await http.patch(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final dynamic data = jsonDecode(response.body);
      return Producto.fromJson(data);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al actualizar producto: ${response.statusCode}',
    );
  }
}
