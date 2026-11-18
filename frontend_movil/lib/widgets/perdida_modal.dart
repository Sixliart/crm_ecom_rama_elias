import 'package:flutter/material.dart';

class MarcarPerdidaButton extends StatelessWidget {
  final String oportunidadId;
  final Future<void> Function(String id, String motivo) onConfirm;
  final Future<void> Function() onRefresh;

  const MarcarPerdidaButton({
    super.key,
    required this.oportunidadId,
    required this.onConfirm,
    required this.onRefresh,
  });

  @override
  Widget build(BuildContext context) {
    return IconButton(
      onPressed: () async {
        final String? motivo = await showDialog<String>(
          context: context,
          builder: (BuildContext context) {
            final TextEditingController razonController = TextEditingController();
            final GlobalKey<FormState> formKey = GlobalKey<FormState>();

            return AlertDialog(
              title: const Text('Marcar como perdida', style: TextStyle(fontSize: 12),),
              content: Form(
                key: formKey,
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    TextFormField(
                      controller: razonController,
                      autofocus: true,
                      maxLines: 3,
                      decoration: const InputDecoration(
                        labelText: 'Motivo',
                        border: OutlineInputBorder(),
                        hintText: '(Minimo 5 caracteres)',
                      ),
                      validator: (value) {
                        if (value == null || value.trim().isEmpty) {
                          return 'El motivo es obligatorio';
                        }
                        return null;
                      },
                    ),
                  ],
                ),
              ),
              actions: [
                TextButton(
                  onPressed: () => Navigator.of(context).pop(),
                  child: const Text('Cancelar'),
                ),
                ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: const Color.fromARGB(255, 198, 84, 76),
                    foregroundColor: Colors.white,
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(8.0),
                    ),
                  ),
                  onPressed: () {
                    if (formKey.currentState!.validate()) {
                      Navigator.of(context).pop(razonController.text.trim());
                    }
                  },
                  child: const Text('Confirmar'),
                ),
              ],
            );
          },
        );

        if (motivo != null && motivo.isNotEmpty && motivo.length>5) {
          await onConfirm(oportunidadId, motivo);
          onRefresh();
        }
      },
      icon: const Icon(Icons.delete, color: Colors.red),
      style: IconButton.styleFrom(
        backgroundColor: Colors.red.shade100,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(8),
        ),
      ),
    );
  }
}