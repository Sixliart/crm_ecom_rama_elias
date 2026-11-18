import 'package:flutter/material.dart';

class ActionButton extends StatelessWidget {
  final VoidCallback? function;
  final String? text;
  final IconData? icon;

  const ActionButton({
    super.key,
    this.function,
    this.text,
    this.icon
  });

  @override
  Widget build(BuildContext context) {
    return ElevatedButton.icon(
      onPressed: function,
      icon: Icon(icon),
      label: Text(text ?? ''),
      style: ElevatedButton.styleFrom(
        backgroundColor: Colors.blueGrey,
        foregroundColor: Colors.white,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(8),
        ),
      ),
    );
  }
}
