import 'package:flutter/material.dart';
import '../services/auth_service.dart';
import '../services/storage_service.dart';
import 'login_page.dart';
import 'dashboard_page.dart';
import 'usuarios_page.dart';
import 'prospectos_page.dart';
import 'bitacora_page.dart';
import 'stock_page.dart';
import 'pipeline_page.dart';


class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class MenuItem {
  final String title;
  final IconData icon;
  const MenuItem(this.title, this.icon);
}

class _HomePageState extends State<HomePage> {
  String nombreCompleto = '';
  String rol = '';
  bool loading = true;

  String selectedPage = 'Dashboard';

  final Map<String, List<MenuItem>> roleMenus = {
    'SUPER_ADMIN': [
      const MenuItem('Empresas', Icons.business),
      const MenuItem('Bitacora', Icons.history),
      const MenuItem('Backups', Icons.backup),
    ],
    'ADMIN_EMPRESA': [
      const MenuItem('CRM & Prospectos', Icons.people_alt),
      const MenuItem('Pipeline Ventas', Icons.rocket_launch),
      const MenuItem('Catalogo & Stock', Icons.inventory_2),
      // const MenuItem('Ventas & Pedidos', Icons.shopping_cart),
      // const MenuItem('Reportes & Analitica', Icons.analytics),
      const MenuItem('Usuarios', Icons.group),
      // const MenuItem('Roles & Permisos', Icons.admin_panel_settings),
      const MenuItem('Bitacora', Icons.history),
      // const MenuItem('Configuracion', Icons.settings),
    ],
  };

  @override
  void initState() {
    super.initState();
    loadUserData();
  }

  Future<void> loadUserData() async {
    final name = await StorageService.getData('nombreCompleto');
    final userRole = await StorageService.getData('rol');

    if (!mounted) return;

    setState(() {
      nombreCompleto = name ?? '';
      rol = userRole?.toUpperCase().replaceFirst(RegExp(r'^ROLE_'), '') ?? '';
      loading = false;
    });
  }

  void navigateTo(String page) {
    setState(() {
      selectedPage = page;
    });

    Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) {
    if (loading) {
      return const Scaffold(
        body: Center(child: CircularProgressIndicator()),
      );
    }

    final options = roleMenus[rol] ?? [];

    return Scaffold(
      appBar: AppBar(
        title: Text(selectedPage),
      ),

      drawer: Drawer(
        child: Column(
          children: [
            UserAccountsDrawerHeader(
              accountName: Text(nombreCompleto),
              accountEmail: Text(rol),
              currentAccountPicture: const CircleAvatar(
                child: Icon(Icons.person),
              ),
            ),

            ListTile(
              leading: const Icon(Icons.dashboard),
              title: const Text('Dashboard'),
              selected: selectedPage == 'Dashboard',
              onTap: () => navigateTo('Dashboard'),
            ),

            const Divider(),

            Expanded(
              child: ListView(
                children: options.map((item) {
                  return ListTile(
                    leading: Icon(item.icon),
                    title: Text(item.title),
                    selected: selectedPage == item.title,
                    onTap: () => navigateTo(item.title),
                  );
                }).toList(),
              ),
            ),

            const Divider(),

            ListTile(
              leading: const Icon(Icons.logout),
              title: const Text('Cerrar sesión'),
              onTap: () async {
                await AuthService.logout();
                if (!context.mounted) return;
                Navigator.pushAndRemoveUntil(
                  context,
                  MaterialPageRoute(
                    builder: (_) => LoginPage(),
                  ),
                  (route) => false,
                );
              },
            ),
          ],
        ),
      ),

      body: switch (selectedPage) {
        'Dashboard' => DashboardPage(nombreCompleto: nombreCompleto, rol: rol),
        'Usuarios' => UsuariosPage(),
        'Bitacora' => BitacoraPage(),
        'CRM & Prospectos' => ProspectosPage(),
        'Catalogo & Stock' => StockPage(),
        'Pipeline Ventas' => PipelinePage(),
        _ => Center(
          child: Text(
            selectedPage,
            style: const TextStyle(fontSize: 24),
          ),
        ),
      },
    );
  }
}
