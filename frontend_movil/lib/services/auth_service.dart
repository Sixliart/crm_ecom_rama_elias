import 'dart:convert';
import 'package:http/http.dart' as http;
import 'storage_service.dart';
import 'util_service.dart';

class AuthService {

  static Future<bool> login(
    String email,
    String password,
  ) async {
    try {
      final response = await http.post(
        Uri.parse('${UtilService.baseUrl}/auth/login'),
        headers: {
          'Content-Type': 'application/json',
        },
        body: jsonEncode({
          'email': email,
          'password': password,
        }),
      );

      if (response.statusCode != 200) return false;

      final data = jsonDecode(response.body);
      final token = data['token'];
      if (token == null || token is! String) return false;
      
      await StorageService.saveToken(token);
      final validToken = await StorageService.getValidToken();
      if (validToken == null) return false;

      for (final key in ['email', 'rol', 'tenantId', 'nombreTenant', 'nombreCompleto']){
        final value = data[key];
        if (value != null && value is String) await StorageService.saveData(key, value);
      }

      return true;
    } catch (e) {
      return false;
    }
  }

  static Future<void> logout() async {
    await StorageService.deleteToken();
  }
}