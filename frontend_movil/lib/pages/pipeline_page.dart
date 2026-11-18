import 'package:flutter/material.dart';

import '../tabs/etapa_calificacion_tab.dart';
import '../tabs/etapa_propuesta_tab.dart';
import '../tabs/etapa_negociacion_tab.dart';
import '../tabs/etapa_ganada_tab.dart';
import '../tabs/etapa_perdida_tab.dart';

class PipelinePage extends StatefulWidget {
  const PipelinePage({super.key});

  @override
  State<PipelinePage> createState() => _StockPageState();
}

class _StockPageState extends State<PipelinePage> with SingleTickerProviderStateMixin {

  late TabController _tabController;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(
      length: 5,
      vsync: this,
    );
  }

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    List<Tab> tabs = [
      Tab(text: 'CALIFICACION',),
      Tab(text: 'PROPUESTA',),
      Tab(text: 'NEGOCIACION',),
      Tab(text: 'GANADA',),
      Tab(text: 'PERDIDA',),
    ];
    return DefaultTabController(
      length: 3,
      child: Scaffold(
        backgroundColor: const Color(0xFFF5F6FA),
        body: SafeArea(
          child: Column(
            children: [
              TabBar(
                isScrollable: true,
                controller: _tabController,
                labelColor: const Color.fromARGB(255, 46, 87, 177),
                unselectedLabelColor: Colors.grey,
                indicatorColor: const Color.fromARGB(255, 46, 87, 177),
                indicatorWeight: 3,
                tabs: tabs
              ),

              Expanded(
                child: TabBarView(
                  controller: _tabController,
                  children: [
                    CalificacionTab(),
                    PropuestaTab(),
                    NegociacionTab(),
                    GanadaTab(),
                    PerdidaTab(),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}