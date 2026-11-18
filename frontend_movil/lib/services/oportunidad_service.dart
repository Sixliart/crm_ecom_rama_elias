import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/oportunidad.dart';
import 'storage_service.dart';
import 'util_service.dart';

class OportunidadService {
  static final String oportunidadUrl = '${UtilService.baseUrl}/crm/oportunidades';

  Future<List<Oportunidad>> getOportunidads() async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse(oportunidadUrl);
    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final List<dynamic> data = jsonDecode(response.body);
      return data.map((item) => Oportunidad.fromJson(item)).toList();
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener oportunidads: ${response.statusCode}',
    );
  }

  Future<Oportunidad> cambiarEtapa(String id, String etapa) async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse('$oportunidadUrl/$id/etapa');
    final response = await http.patch(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
      body: jsonEncode({
        'etapa': etapa,
      }),
    );

    if (response.statusCode == 200) {
      final dynamic data = jsonDecode(response.body);
      return Oportunidad.fromJson(data);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al actualizar oportunidad: ${response.statusCode}',
    );
  }

  Future<Oportunidad> marcarPerdida(String id, String motivo) async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse('$oportunidadUrl/$id/perdida');
    final response = await http.patch(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
      body: jsonEncode({
        'motivo': motivo,
      }),
    );

    if (response.statusCode == 200) {
      final dynamic data = jsonDecode(response.body);
      return Oportunidad.fromJson(data);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al actualizar oportunidad: ${response.statusCode}',
    );
  }
  
  Future<Oportunidad> marcarGanada(String id) async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse('$oportunidadUrl/$id/ganada');
    final response = await http.patch(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final dynamic data = jsonDecode(response.body);
      return Oportunidad.fromJson(data);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al actualizar oportunidad: ${response.statusCode}',
    );
  }
}
