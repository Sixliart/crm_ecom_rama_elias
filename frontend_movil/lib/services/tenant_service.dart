
import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/tenant_consumo.dart';
import 'storage_service.dart';
import 'util_service.dart';

class TenantService {
  static final String tenantUrl = '${UtilService.baseUrl}/admin/tenant';

  Future<TenantConsumoResponse> getTenantConsumo() async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse('$tenantUrl/consumo');

    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final Map<String, dynamic> json = jsonDecode(response.body);
      return TenantConsumoResponse.fromJson(json);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener consumo del tenant: ${response.statusCode}',
    );
  }
}