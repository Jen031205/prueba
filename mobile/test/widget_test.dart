import 'package:flutter_test/flutter_test.dart';
import 'package:gestopago_app/main.dart';

void main() {
  testWidgets('GestoPago smoke test - App renders login', (WidgetTester tester) async {
    await tester.pumpWidget(const GestoPagoApp());
    expect(find.text('GestoPago'), findsWidgets);
    expect(find.text('Iniciar Sesión'), findsWidgets);
  });
}
