import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:jwt_decoder/jwt_decoder.dart';

class StorageService {
  static const FlutterSecureStorage _storage = FlutterSecureStorage();

  static const String _tokenKey = 'jwt_token';

  static Future<void> saveToken(String token) async {
    await _storage.write(
      key: _tokenKey,
      value: token,
    );
  }

  static Future<void> saveData(String key, String value) async {
    await _storage.write(
      key: key,
      value: value,
    );
  }

  static Future<String?> getData(String key) async {
    return await _storage.read(
      key: key
    );
  }

  static Future<String?> getValidToken() async {
    final token = await _storage.read(key: _tokenKey);
    if (token == null) return null;
    try {
      if (JwtDecoder.isExpired(token)) {
        await deleteToken();
        return null;
      }
      return token;
    } catch (_) {
      await deleteToken();
      return null;
    }
  }

  static Future<void> deleteToken() async {
    await _storage.delete(key: _tokenKey);
  }

  static Future<Duration?> getRemainingTime() async {
    final token = await getValidToken();
    if (token == null) return null;
    final expiration = JwtDecoder.getExpirationDate(token);
    return expiration.difference(DateTime.now());
  }
}