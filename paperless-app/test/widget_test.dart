import 'package:flutter_test/flutter_test.dart';
import 'package:paperless_app/main.dart';

void main() {
  testWidgets('shows the login form', (tester) async {
    await tester.pumpWidget(const PaperlessApp());

    expect(find.text('Server'), findsOneWidget);
    expect(find.text('Username'), findsOneWidget);
    expect(find.text('Password'), findsOneWidget);
    expect(find.text('Log in'), findsOneWidget);
  });
}
