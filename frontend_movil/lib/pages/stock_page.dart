import 'package:flutter/material.dart';

import '../tabs/categoria_tab.dart';
import '../tabs/producto_tab.dart';
import '../tabs/sucursal_tab.dart';

class StockPage extends StatefulWidget {
  const StockPage({super.key});

  @override
  State<StockPage> createState() => _StockPageState();
}

class _StockPageState extends State<StockPage> with SingleTickerProviderStateMixin {

  late TabController _tabController;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(
      length: 3,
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
      Tab(icon: Icon(Icons.inventory_2_outlined),text: 'Productos',),
      Tab(icon: Icon(Icons.category_outlined),text: 'Categorias',),
      Tab(icon: Icon(Icons.store_outlined),text: 'Sucursales',),
    ];
    return DefaultTabController(
      length: 3,
      child: Scaffold(
        backgroundColor: const Color(0xFFF5F6FA),
        body: SafeArea(
          child: Column(
            children: [
              TabBar(
                controller: _tabController,
                labelColor: const Color(0xFF2563EB),
                unselectedLabelColor: Colors.grey,
                indicatorColor: const Color(0xFF2563EB),
                indicatorWeight: 3,
                tabs: tabs
              ),

              Expanded(
                child: TabBarView(
                  controller: _tabController,
                  children: [
                    ProductsTab(),
                    CategoriaTab(),
                    SucursalTab(),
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