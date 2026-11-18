import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/categoria.dart';
import 'storage_service.dart';
import 'util_service.dart';

class CategoriaService {
  static final String categoriaUrl = '${UtilService.baseUrl}/admin/categorias';

  Future<List<Categoria>> getCategorias() async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse(categoriaUrl);
    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final List<dynamic> data = jsonDecode(response.body);
      return data.map((item) => Categoria.fromJson(item)).toList();
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener categorías: ${response.statusCode}',
    );
  }

  Future<Categoria> toggleActivo(String id) async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse('$categoriaUrl/$id/toggle-activo');

    final response = await http.patch(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final dynamic data = jsonDecode(response.body);
      return Categoria.fromJson(data);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al actualizar categoría: ${response.statusCode}',
    );
  }
}