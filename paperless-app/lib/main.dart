import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

void main() => runApp(const PaperlessApp());

class PaperlessApp extends StatelessWidget {
  const PaperlessApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Paperless',
      theme: ThemeData(colorSchemeSeed: Colors.indigo, useMaterial3: true),
      home: const LoginPage(),
    );
  }
}

/// Talks to the REST server, the same API as the web UI.
class Api {
  Api(this.baseUrl, this.token);

  final String baseUrl;
  final String token;

  static Future<Api> login(String baseUrl, String username, String password) async {
    final response = await http.post(
      Uri.parse('$baseUrl/api/sessions'),
      headers: {'Content-Type': 'application/json'},
      body: jsonEncode({'username': username, 'password': password}),
    );
    if (response.statusCode ~/ 100 != 2) {
      throw Exception('Login failed (${response.statusCode})');
    }
    return Api(baseUrl, jsonDecode(response.body)['accessToken'] as String);
  }

  /// All documents, or the full-text search result if [query] is not empty.
  Future<List<Map<String, dynamic>>> documents(String query) async {
    final uri = Uri.parse('$baseUrl/api/documents')
        .replace(queryParameters: query.isEmpty ? null : {'q': query});
    final response = await http.get(uri, headers: {'Authorization': 'Bearer $token'});
    if (response.statusCode == 204) {
      return [];
    }
    if (response.statusCode != 200) {
      throw Exception('Request failed (${response.statusCode})');
    }
    return (jsonDecode(response.body) as List).cast<Map<String, dynamic>>();
  }
}

class LoginPage extends StatefulWidget {
  const LoginPage({super.key});

  @override
  State<LoginPage> createState() => _LoginPageState();
}

class _LoginPageState extends State<LoginPage> {
  // 10.0.2.2 is the computer of the Android emulator; use the IP of your computer on a real phone
  final _server = TextEditingController(text: 'http://10.0.2.2:8080');
  final _username = TextEditingController();
  final _password = TextEditingController();
  String? _error;
  bool _busy = false;

  Future<void> _login() async {
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final api = await Api.login(_server.text.trim(), _username.text.trim(), _password.text);
      if (!mounted) return;
      Navigator.pushReplacement(
        context,
        MaterialPageRoute(builder: (_) => DocumentsPage(api: api)),
      );
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Paperless')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          children: [
            TextField(controller: _server, decoration: const InputDecoration(labelText: 'Server')),
            TextField(controller: _username, decoration: const InputDecoration(labelText: 'Username')),
            TextField(
              controller: _password,
              decoration: const InputDecoration(labelText: 'Password'),
              obscureText: true,
            ),
            const SizedBox(height: 16),
            FilledButton(
              onPressed: _busy ? null : _login,
              child: const Text('Log in'),
            ),
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(top: 12),
                child: Text(_error!, style: const TextStyle(color: Colors.red)),
              ),
          ],
        ),
      ),
    );
  }
}

class DocumentsPage extends StatefulWidget {
  const DocumentsPage({super.key, required this.api});

  final Api api;

  @override
  State<DocumentsPage> createState() => _DocumentsPageState();
}

class _DocumentsPageState extends State<DocumentsPage> {
  final _search = TextEditingController();
  late Future<List<Map<String, dynamic>>> _documents;

  @override
  void initState() {
    super.initState();
    _documents = widget.api.documents('');
  }

  void _reload() {
    setState(() => _documents = widget.api.documents(_search.text.trim()));
  }

  void _show(Map<String, dynamic> document) {
    showDialog<void>(
      context: context,
      builder: (_) => AlertDialog(
        title: Text('${document['title']}'),
        content: SingleChildScrollView(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text('OCR: ${document['ocrStatus'] ?? 'none'}'),
              const SizedBox(height: 12),
              const Text('Summary', style: TextStyle(fontWeight: FontWeight.bold)),
              Text('${document['summary'] ?? 'No summary yet'}'),
            ],
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Close')),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Documents'),
        actions: [IconButton(icon: const Icon(Icons.refresh), onPressed: _reload)],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.all(8),
            child: TextField(
              controller: _search,
              decoration: const InputDecoration(
                labelText: 'Search',
                prefixIcon: Icon(Icons.search),
              ),
              onSubmitted: (_) => _reload(),
            ),
          ),
          Expanded(
            child: FutureBuilder<List<Map<String, dynamic>>>(
              future: _documents,
              builder: (context, snapshot) {
                if (snapshot.connectionState != ConnectionState.done) {
                  return const Center(child: CircularProgressIndicator());
                }
                if (snapshot.hasError) {
                  return Center(child: Text('${snapshot.error}'));
                }
                final documents = snapshot.data!;
                if (documents.isEmpty) {
                  return const Center(child: Text('No documents'));
                }
                return ListView.builder(
                  itemCount: documents.length,
                  itemBuilder: (context, index) {
                    final document = documents[index];
                    return ListTile(
                      title: Text('${document['title']}'),
                      subtitle: Text('OCR: ${document['ocrStatus'] ?? 'none'}'),
                      onTap: () => _show(document),
                    );
                  },
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}
