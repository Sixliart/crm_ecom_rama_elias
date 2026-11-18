
import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/usuario.dart';
import 'storage_service.dart';
import 'util_service.dart';

class UsuarioService {
  static final String usuarioUrl = '${UtilService.baseUrl}/admin/usuarios';

  Future<Usuario> toggleActivo(String id) async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse('$usuarioUrl/$id/toggle-activo');
    
    final response = await http.patch(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final dynamic data = jsonDecode(response.body);
      return Usuario.fromJson(data);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener usuario: ${response.statusCode}',
    );
  }

  Future<List<Usuario>> getUsuarios() async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse(usuarioUrl);

    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final List<dynamic> data = jsonDecode(response.body);

      return data
          .map((item) => Usuario.fromJson(item))
          .toList();
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener usuarios: ${response.statusCode}',
    );
  }
}
