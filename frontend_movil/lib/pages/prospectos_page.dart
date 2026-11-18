import 'package:flutter/material.dart';
import '../widgets/error_message.dart';
import '../services/util_service.dart';
import '../widgets/info_chip.dart';
import '../models/prospecto.dart';
import '../services/prospecto_service.dart';
import '../widgets/action_button.dart';
import '../widgets/empty_message.dart';

class ProspectosPage extends StatefulWidget {
  const ProspectosPage({super.key});

  @override
  State<ProspectosPage> createState() => _ProspectosPageState();
}

class _ProspectosPageState extends State<ProspectosPage> {
  final ProspectoService prospectoService = ProspectoService();
  late Future<List<Prospecto>> _prospectosFuture;
  bool loading = true;
  String? errorMessage;
  
  @override
  void initState() {
    super.initState();
    _loadProspectos();
  }

  Future<void> _refresh() async {
    setState(() {
      _loadProspectos();
    });();
    await _prospectosFuture;
  }

  Future<void> _loadProspectos() async {
    setState(() {
      loading = true;
      errorMessage = null;
    });
    _prospectosFuture = prospectoService.getProspectos();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFF5F6FA),
      body: SafeArea(
        child: FutureBuilder<List<Prospecto>>(
          future: _prospectosFuture,
          builder: (context, snapshot) {
            return Column(
              children: [
                // Padding(
                //   padding: const EdgeInsets.fromLTRB(0, 12, 24, 0),
                //   child: Row(
                //     children: [
                //       Spacer(),
                //       ActionButton(text: 'Crear Prospecto', icon: Icons.add, 
                //         function: () {
                //       })
                //     ]
                //   ),
                // ),
                SizedBox(height: 12),
                Expanded(
                  child: Builder(
                    builder: (context) {
                      if (snapshot.connectionState == ConnectionState.waiting) {
                        return Center(child: CircularProgressIndicator());
                      }

                      if (snapshot.hasError) {
                        return ErrorMessage(message: snapshot.error.toString());
                      }

                      if (!snapshot.hasData || snapshot.data!.isEmpty) {
                        return EmptyMessage(message: 'prospectos');
                      }

                      return RefreshIndicator(
                        onRefresh: _refresh,
                        child: _buildLeadsList(snapshot.data!),
                      );
                    },
                  ),
                ),
              ],
            );
          },
        )
      )
    );
  }
}

Widget _buildLeadsList(List<Prospecto> prospectos){
  return ListView(
    padding: const EdgeInsets.all(20),
    children: [
      SizedBox(height: 24),
      ...prospectos.map((prospecto) => _buildCard(prospecto)),
    ]
  );
}

Widget _buildCard(Prospecto prospecto) {
  final avatar = CircleAvatar(
    radius: 22,
    child: Icon(Icons.person, size: 20)
  );

  final info = Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Wrap(
        crossAxisAlignment: WrapCrossAlignment.center,
        spacing: 8,
        runSpacing: 4,
        children: [
          Text(
            prospecto.nombre,
            style: const TextStyle(
              fontSize: 15,
              fontWeight: FontWeight.bold,
            ),
          ),
          _buildStatusBadge(prospecto.estado),
        ],
      ),
      const SizedBox(height: 4),
      Text(
        prospecto.email,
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
            icon: Icons.phone,
            label: prospecto.telefono,
          ),
          InfoChip(
            icon: Icons.person,
            label: prospecto.nombreVendedor,
          ),
          InfoChip(
            icon: Icons.calendar_today_outlined,
            label: UtilService.formatDate(prospecto.createdAt),
          )
        ]
      ),
      if (prospecto.estado == 'CALIFICADO')
        ...[
          SizedBox(height: 8),
          _buildProgressBar(prospecto.score),
          Text('${prospecto.score} / 100')
        ],
    ],
  );

  final actions = Row(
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
              SizedBox(width: 12),
              Expanded(child: info),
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
}

Widget _buildStatusBadge(String estado) {
  Color color;
  Color colorTxt;
  switch (estado){
    case 'NUEVO':
      colorTxt = Colors.blue;
      color = Colors.blue.shade100;
      break;
    case 'CALIFICADO':
      colorTxt = Colors.orange;
      color = Colors.orange.shade100;
      break;
    case 'CONVERTIDO':
      colorTxt = Colors.green;
      color = Colors.green.shade100;
      break;
    default:
      colorTxt = Colors.grey;
      color = Colors.grey.shade100;
      break;
  }
  return Container(
    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
    decoration: BoxDecoration(
      color: color,
      borderRadius: BorderRadius.circular(20),
    ),
    child: Text(
      estado,
      style: TextStyle(
        color: colorTxt,
        fontWeight: FontWeight.w600,
        fontSize: 12,
      ),
    ),
  );
}

Widget _buildProgressBar(int score){
  return ClipRRect(
    borderRadius: BorderRadius.circular(10),
    child: LinearProgressIndicator(
      value: (score / 100).clamp(0.0, 1.0),
      minHeight: 8,
      backgroundColor: Colors.grey.shade300,
      valueColor: AlwaysStoppedAnimation<Color>(
        Colors.blue.shade200,
      ),
    ),
  );
}