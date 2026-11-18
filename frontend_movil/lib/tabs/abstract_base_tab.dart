
import 'package:flutter/material.dart';

import '../widgets/action_button.dart';
import '../widgets/empty_message.dart';
import '../widgets/error_message.dart';

abstract class BaseTab<T> extends StatefulWidget {
  const BaseTab({super.key});
}

abstract class BaseTabState<T, W extends BaseTab<T>> extends State<W> {

  late Future<List<T>> _itemsFuture;

  Future<List<T>> fetchItems();

  String get entityName;
  String get createButtonText;

  Widget buildCard(T item);

  void _onCreate();

  @override
  void initState() {
    super.initState();
    _loadItems();
  }

  void _loadItems() {
    _itemsFuture = fetchItems();
  }

  Future<void> refresh() async {
    setState(() {
      _loadItems();
    });

    await _itemsFuture;
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        const SizedBox(height: 12),
        // Padding(
        //   padding: const EdgeInsets.symmetric(horizontal: 16.0),
        //   child: ActionButton(
        //     function: _onCreate,
        //     icon: Icons.add,
        //     text: createButtonText,
        //   ),
        // ),
        // const SizedBox(height: 12),
        Expanded(
          child: FutureBuilder<List<T>>(
            future: _itemsFuture,
            builder: (context, snapshot) {
              if (snapshot.connectionState == ConnectionState.waiting) {
                return const Center(
                  child: CircularProgressIndicator(),
                );
              }

              if (snapshot.hasError) {
                return RefreshIndicator(
                  onRefresh: refresh,
                  child: ListView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    children: [
                      SizedBox(
                        height: 300,
                        child: Center(
                          child: ErrorMessage(
                            message: snapshot.error.toString(),
                          ),
                        ),
                      ),
                    ],
                  ),
                );
              }

              if (!snapshot.hasData || snapshot.data!.isEmpty) {
                return RefreshIndicator(
                  onRefresh: refresh,
                  child: ListView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    children: [
                      SizedBox(
                        height: 300,
                        child: Center(
                          child: EmptyMessage(message: entityName),
                        ),
                      ),
                    ],
                  ),
                );
              }

              return RefreshIndicator(
                onRefresh: refresh,
                child: buildList(snapshot.data!),
              );
            },
          ),
        ),
      ],
    );
  }

  Widget buildList(List<T> items) {
    return ListView.builder(
      physics: const AlwaysScrollableScrollPhysics(),
      padding: const EdgeInsets.all(16),
      itemCount: items.length,
      itemBuilder: (context, index) {
        return buildCard(items[index]);
      },
    );
  }
}
