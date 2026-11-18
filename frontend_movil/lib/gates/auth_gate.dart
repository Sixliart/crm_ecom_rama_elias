import 'dart:async';
import 'package:flutter/material.dart';

import '../services/storage_service.dart';
import '../pages/login_page.dart';
import '../pages/home_page.dart';

class AuthGate extends StatefulWidget {
  const AuthGate({super.key});

  @override
  State<AuthGate> createState() => _AuthGateState();
}

class _AuthGateState extends State<AuthGate> {
  bool loading = true;
  bool authenticated = false;

  Timer? expirationTimer;

  @override
  void initState() {
    super.initState();
    checkAuthentication();
  }

  Future<void> checkAuthentication() async {
    final token = await StorageService.getValidToken();

    if (!mounted) return;

    expirationTimer?.cancel();

    if (token != null) {
      final remaining = await StorageService.getRemainingTime();

      if (!mounted) return;

      setState(() {
        authenticated = true;
        loading = false;
      });

      if (remaining != null) {
        expirationTimer = Timer(remaining, () async {
          await StorageService.deleteToken();

          if (!mounted) return;

          setState(() {
            authenticated = false;
          });
        });
      }
    } else {
      setState(() {
        authenticated = false;
        loading = false;
      });
    }
  }

  @override
  void dispose() {
    expirationTimer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (loading) {
      return const Scaffold(
        body: Center(
          child: CircularProgressIndicator(),
        ),
      );
    }

    return authenticated
        ? HomePage()
        : LoginPage();
  }
}