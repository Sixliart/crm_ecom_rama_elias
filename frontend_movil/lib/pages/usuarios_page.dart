import 'package:flutter/material.dart';
import 'package:frontend_movil/widgets/action_button.dart';
import '../widgets/empty_message.dart';
import '../widgets/error_message.dart';
import '../widgets/info_chip.dart';
import '../models/usuario.dart';
import '../services/usuario_service.dart';
import '../services/util_service.dart';

class UsuariosPage extends StatefulWidget {
  const UsuariosPage({super.key});

  @override
  State<UsuariosPage> createState() => _UsuariosPageState();
}

class _UsuariosPageState extends State<UsuariosPage> {
  final UsuarioService usuarioService = UsuarioService();

  List<Usuario> usuarios = [];
  bool loading = true;
  String? errorMessage;

  @override
  void initState() {
    super.initState();
    _loadUsuarios();
  }

  Future<void> _loadUsuarios() async {
    setState(() {
      loading = true;
      errorMessage = null;
    });

    try {
      final result = await usuarioService.getUsuarios();
      if (!mounted) return;
      setState(() {
        usuarios = result;
        loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        errorMessage = e.toString();
        loading = false;
      });
    }
  }

  Future<void> _refresh() async {
    await _loadUsuarios();
  }

  Widget statusBadge(bool? activo) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: activo!
            ? Colors.green.withValues(alpha: 0.12)
            : Colors.red.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        activo ? 'Activo' : 'Inactivo',
        style: TextStyle(
          color: activo ? Colors.green : Colors.red,
          fontWeight: FontWeight.w600,
          fontSize: 12,
        ),
      ),
    );
  }

  
  Widget buildUserList() {
    if (usuarios.isEmpty) {
      return const EmptyMessage(message: 'usuarios');
    }

    return LayoutBuilder(
      builder: (context, constraints) {

        return ListView.separated(
          padding: const EdgeInsets.all(12),
          itemCount: usuarios.length,
          separatorBuilder: (_, _) => const SizedBox(height: 10),
          itemBuilder: (context, index) {
            var usuario = usuarios[index];

            final avatar = CircleAvatar(
              radius: 22,
              backgroundImage: usuario.avatarUrl != null &&
                      usuario.avatarUrl!.isNotEmpty
                  ? NetworkImage(usuario.avatarUrl!)
                  : null,
              child: usuario.avatarUrl == null ||
                      usuario.avatarUrl!.isEmpty
                  ? const Icon(Icons.person, size: 20)
                  : null,
            );

            final userInfo = Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Wrap(
                  crossAxisAlignment: WrapCrossAlignment.center,
                  spacing: 8,
                  runSpacing: 4,
                  children: [
                    Text(
                      usuario.nombreCompleto,
                      style: const TextStyle(
                        fontSize: 15,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                    statusBadge(usuario.activo),
                  ],
                ),
                const SizedBox(height: 4),
                Text(
                  usuario.email,
                  style: TextStyle(
                    color: Colors.grey.shade600,
                    fontSize: 13,
                  ),
                  softWrap: true,
                ),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 12,
                  runSpacing: 6,
                  children: [
                    InfoChip(
                      icon: Icons.badge_outlined,
                      label: usuario.rolNombre?.toUpperCase().replaceFirst(RegExp(r'^ROLE_'), '') ?? '-',
                    ),
                    InfoChip(
                      icon: Icons.store_outlined,
                      label: usuario.sucursalNombre ?? 'Todas',
                    ),
                    InfoChip(
                      icon: Icons.calendar_today_outlined,
                      label: UtilService.formatDate(usuario.createdAt),
                    ),
                  ],
                ),
              ],
            );

            final actions = Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Text('Activar:'),
                Switch(
                  value: usuario.activo ?? false,
                  activeThumbColor: Colors.blue,
                  onChanged: (bool newValue) async {
                    await usuarioService.toggleActivo(usuario.id);
                    _refresh();
                  },
                ),
              ],
            );

            return Card(
              elevation: 1,
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(12),
                side: BorderSide(
                  color: Colors.grey.withValues(alpha: 0.2),
                ),
              ),
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        avatar,
                        const SizedBox(width: 12),
                        Expanded(child: userInfo),
                      ],
                    ),
                    const SizedBox(height: 8),
                    Align(
                      alignment: Alignment.centerRight,
                      child: actions,
                    ),
                  ],
                )
              ),
            );
          },
        );
      },
    );
  }


  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: LayoutBuilder(
            builder: (context, constraints) {
              return Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  // Padding(
                  //   padding: const EdgeInsets.fromLTRB(0, 0, 24, 0),
                  //   child: Row(
                  //     children: [
                  //       const Spacer(),
                  //       ActionButton(text: 'Crear Usuario',
                  //         icon: Icons.add,
                  //         function:   () {
                  //       })
                  //     ]
                  //   ),
                  // ),

                  const SizedBox(height: 16),

                  Expanded(
                    child: RefreshIndicator(
                      onRefresh: _refresh,
                      child: Builder(
                        builder: (context) {
                          if (loading) {
                            return ListView(
                              physics: const AlwaysScrollableScrollPhysics(),
                              children: const [
                                SizedBox(height: 200),
                                Center(
                                  child: CircularProgressIndicator(),
                                ),
                              ],
                            );
                          }
                          if (errorMessage != null) {
                            ErrorMessage(message: errorMessage!);
                          }
                          return buildUserList();
                        },
                      ),
                    ),
                  )
                ],
              );
            },
          ),
        ),
      ),
    );
  }

}