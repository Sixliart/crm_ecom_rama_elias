import 'package:flutter/material.dart';
import '../widgets/empty_message.dart';
import '../widgets/error_message.dart';
import '../widgets/info_chip.dart';
import '../models/bitacora_response.dart';
import '../services/bitacora_service.dart';
import '../services/util_service.dart';

class BitacoraPage extends StatefulWidget {
  const BitacoraPage({super.key});

  @override
  State<BitacoraPage> createState() => _BitacoraPageState();
}

class _BitacoraPageState extends State<BitacoraPage> {
  final BitacoraService bitacoraService = BitacoraService();
  final Map<String,Color> modules = {
    'AUTH': Colors.blue,
    'USUARIOS': Colors.purple,
    'TENANT': Colors.green,
    'CRM': Colors.orange,
    'CATALOGO': const Color.fromARGB(255, 53, 118, 87),
    'SEGURIDAD': Colors.red,
    'UNKNOW': Colors.grey,
  };

  List<BitacoraResponse> bitacoraLogs = [];
  bool loading = true;
  String? errorMessage;
  // Pagination
  int currentPage = 0;
  final int pageSize = 20;
  int totalPages = 0;
  int totalElements = 0;
  bool isFirstPage = true;
  bool isLastPage = true;

  @override
  void initState() {
    super.initState();
    _loadbitacoraLogs();
  }

  Future<void> _loadbitacoraLogs({int page = 0}) async {
    setState(() {
      loading = true;
      errorMessage = null;
    });

    try {
      final result = await bitacoraService.getBitacora(
        page: page,
        size: pageSize,
      );

      if (!mounted) return;

      setState(() {
        bitacoraLogs = result.content;

        currentPage = result.currentPage;
        totalPages = result.totalPages;
        totalElements = result.totalElements;

        isFirstPage = result.first;
        isLastPage = result.last;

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
    await _loadbitacoraLogs(page: currentPage);
  }

  Widget buildPagination() {
    if (totalPages <= 1) {
      return const SizedBox.shrink();
    }

    return Padding(
      padding: const EdgeInsets.symmetric(
        horizontal: 12,
        vertical: 10,
      ),
      child: Wrap(
        alignment: WrapAlignment.spaceBetween,
        crossAxisAlignment: WrapCrossAlignment.center,
        spacing: 12,
        runSpacing: 8,
        children: [
          Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              OutlinedButton(
                onPressed: loading || isFirstPage
                    ? null
                    : () => _loadbitacoraLogs(
                          page: currentPage - 1,
                        ),
                child: const Icon(Icons.chevron_left),
              ),

              const SizedBox(width: 8),

              Expanded(
                child: Text(
                  'Pág. ${currentPage + 1} de $totalPages ($totalElements items)',
                  textAlign: TextAlign.center,
                  style: const TextStyle(
                    fontSize: 13,
                    color: Colors.grey,
                  ),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ),

              const SizedBox(width: 8),

              OutlinedButton(
                onPressed: loading || isLastPage
                    ? null
                    : () => _loadbitacoraLogs(
                          page: currentPage + 1,
                        ),
                child: const Icon(Icons.chevron_right),
              ),
            ],
          ),
        ],
      ),
    );
  }


  Widget moduleBadge(String? module) {
    module ??= 'UNKNOW';
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: modules[module]?.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        module,
        style: TextStyle(
          color: modules[module],
          fontWeight: FontWeight.w600,
          fontSize: 12,
        ),
      ),
    );
  }

  Widget actionBadge(String? action) {
    action ??= 'UNKNOW';
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: Colors.grey.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(
        action,
        style: TextStyle(
          color: Colors.grey,
          fontWeight: FontWeight.w600,
          fontSize: 12,
        ),
      ),
    );
  }

  Widget buildBitacoraList() {
    if (bitacoraLogs.isEmpty) {
      return ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        children: const [EmptyMessage(message: 'logs')],
      );
    }

    return ListView.separated(
      padding: const EdgeInsets.all(12),
      physics: const AlwaysScrollableScrollPhysics(),
      itemCount: bitacoraLogs.length,
      separatorBuilder: (_, _) => const SizedBox(height: 10),
      itemBuilder: (context, index) {
        final bitacora = bitacoraLogs[index];

        final logInfo = Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(
              crossAxisAlignment: WrapCrossAlignment.center,
              spacing: 8,
              runSpacing: 4,
              children: [
                Text(
                  bitacora.id?.toString() ?? '-',
                  style: const TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.bold,
                  ),
                ),
                moduleBadge(bitacora.modulo),
                actionBadge(bitacora.accion),
              ],
            ),
            const SizedBox(height: 4),
            Text(
              bitacora.usuarioEmail ?? 'unknow',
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
                  label: bitacora.ipOrigen ?? '0.0.0.0',
                ),
                InfoChip(
                  icon: Icons.store_outlined,
                  label: bitacora.tenantNombre ?? 'Global (SaaS)',
                ),
                InfoChip(
                  icon: Icons.calendar_today_outlined,
                  label: UtilService.formatDate(bitacora.fechaHora),
                ),
              ],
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
                    const SizedBox(width: 12),
                    Expanded(child: logInfo),
                  ],
                ),
                const SizedBox(height: 4),
                ExpansionTile(
                  shape: const Border(),
                  collapsedShape: const Border(),
                  tilePadding: EdgeInsets.zero,
                  childrenPadding: const EdgeInsets.symmetric(
                    horizontal: 12,
                    vertical: 6,
                  ),
                  title: const Text(''),
                  children: [
                    Align(
                      alignment: Alignment.centerLeft,
                      child: Text(
                        bitacora.detalle ?? '...',
                        style: TextStyle(
                          fontSize: 13,
                          color: Colors.grey.shade700,
                        ),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        );
      },
    );
  }


  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFFF5F6FA),
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: loading && bitacoraLogs.isEmpty
              ? const Center(
                  child: CircularProgressIndicator(),
                )
              : Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(
                      child: RefreshIndicator(
                        onRefresh: _refresh,
                        child: errorMessage != null
                            ? ListView(
                                physics:
                                    const AlwaysScrollableScrollPhysics(),
                                children: [
                                  SizedBox(
                                    height: 300,
                                    child: Center(
                                      child: ErrorMessage(
                                        message: errorMessage!,
                                      ),
                                    ),
                                  ),
                                ],
                              )
                            : buildBitacoraList(),
                      ),
                    ),
                    if (errorMessage == null) buildPagination(),
                  ],
                ),
        ),
      ),
    );
  }
}