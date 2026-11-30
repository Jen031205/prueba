import 'package:intl/intl.dart';

class CurrencyHelper {
  static final NumberFormat _mxn = NumberFormat.currency(locale: 'es_MX', symbol: '\$');

  static String format(num? value) {
    final v = (value ?? 0).toDouble();
    try {
      return _mxn.format(v);
    } catch (_) {
      final fixed = v.toStringAsFixed(2);
      final parts = fixed.split('.');
      final intPart = parts[0].replaceAllMapped(
        RegExp(r'(\d{1,3})(?=(\d{3})+(?!\d))'),
        (m) => '${m[1]},',
      );
      return '\$$intPart.${parts[1]}';
    }
  }
}
