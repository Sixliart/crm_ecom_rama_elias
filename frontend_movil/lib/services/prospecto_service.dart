
import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/prospecto.dart';
import 'storage_service.dart';
import 'util_service.dart';

class ProspectoService {
  static final String usuarioUrl = '${UtilService.baseUrl}/crm/leads';

  Future<List<Prospecto>> getProspectos() async {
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
          .map((item) => Prospecto.fromJson(item))
          .toList();
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener prospectos: ${response.statusCode}',
    );
  }
}
