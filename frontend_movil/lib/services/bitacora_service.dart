import 'dart:convert';
import 'package:http/http.dart' as http;
import '../models/bitacora_response.dart';
import 'util_service.dart';
import 'storage_service.dart';

class BitacoraPageResult {
  final List<BitacoraResponse> content;
  final int totalElements;
  final int totalPages;
  final int currentPage;
  final int pageSize;
  final bool first;
  final bool last;

  BitacoraPageResult({
    required this.content,
    required this.totalElements,
    required this.totalPages,
    required this.currentPage,
    required this.pageSize,
    required this.first,
    required this.last,
  });

  factory BitacoraPageResult.fromJson(Map<String, dynamic> json) {
    return BitacoraPageResult(
      content: (json['content'] as List<dynamic>)
          .map((item) => BitacoraResponse.fromJson(item))
          .toList(),
      totalElements: json['totalElements'] ?? 0,
      totalPages: json['totalPages'] ?? 0,
      currentPage: json['number'] ?? 0,
      pageSize: json['size'] ?? 20,
      first: json['first'] ?? true,
      last: json['last'] ?? true,
    );
  }
}

class BitacoraService {
  static final String bitacoraUrl = '${UtilService.baseUrl}/admin/auditoria';

  Future<BitacoraPageResult> getBitacora({
    int page = 0,
    int size = 20,
  }) async {
    final token = await StorageService.getValidToken();

    if (token == null) {
      throw Exception('Sesión expirada. Inicie sesión nuevamente.');
    }

    final url = Uri.parse(bitacoraUrl).replace(
      queryParameters: {
        'page': page.toString(),
        'size': size.toString(),
      },
    );

    final response = await http.get(
      url,
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $token',
      },
    );

    if (response.statusCode == 200) {
      final Map<String, dynamic> jsonResponse =
          jsonDecode(response.body);

      return BitacoraPageResult.fromJson(jsonResponse);
    }

    if (response.statusCode == 401) {
      throw Exception('No autorizado. Inicie sesión nuevamente.');
    }

    throw Exception(
      'Error al obtener bitácora: ${response.statusCode}',
    );
  }
}