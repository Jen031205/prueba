import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../services/api_config.dart';
import '../services/auth_service.dart';
import 'home_screen.dart';

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key});

  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> with SingleTickerProviderStateMixin {
  late TabController _tabController;
  final _authService = AuthService();

  // Login controllers
  final _loginEmailController = TextEditingController();
  final _loginPasswordController = TextEditingController();
  bool _loginObscure = true;
  bool _isLoadingLogin = false;

  // Registro controllers
  final _regNombreController = TextEditingController();
  final _regEmailController = TextEditingController();
  final _regPasswordController = TextEditingController();
  bool _regObscure = true;
  bool _isLoadingRegister = false;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this);
  }

  @override
  void dispose() {
    _tabController.dispose();
    _loginEmailController.dispose();
    _loginPasswordController.dispose();
    _regNombreController.dispose();
    _regEmailController.dispose();
    _regPasswordController.dispose();
    super.dispose();
  }

  void _mostrarConfigUrl() {
    final controller = TextEditingController(text: ApiConfig.baseUrl);
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Configuración del Servidor'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Text(
              'Configura la URL base del backend REST de GestoPago:',
              style: TextStyle(fontSize: 13),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: controller,
              decoration: const InputDecoration(
                labelText: 'URL Base',
                hintText: 'http://10.0.2.2:8080 o http://localhost:8080',
                border: OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              children: [
                ActionChip(
                  label: const Text('Localhost'),
                  onPressed: () => controller.text = 'http://localhost:8080',
                ),
                ActionChip(
                  label: const Text('Android Emulador'),
                  onPressed: () => controller.text = 'http://10.0.2.2:8080',
                ),
                ActionChip(
                  label: const Text('PC actual'),
                  onPressed: () => controller.text = 'http://192.168.68.108:8080',
                ),
                ActionChip(
                  label: const Text('Render'),
                  onPressed: () => controller.text = 'https://prueba-d9bn.onrender.com',
                ),
              ],
            )
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Cancelar')),
          FilledButton(
            onPressed: () {
              ApiConfig.setBaseUrl(controller.text);
              Navigator.pop(ctx);
              ScaffoldMessenger.of(context).showSnackBar(
                SnackBar(content: Text('Servidor configurado: ${ApiConfig.baseUrl}')),
              );
            },
            child: const Text('Guardar'),
          ),
        ],
      ),
    );
  }

  Future<void> _handleLogin() async {
    final email = _loginEmailController.text.trim();
    final pass = _loginPasswordController.text;

    if (email.isEmpty || pass.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Por favor ingresa correo y contraseña'), backgroundColor: Colors.red),
      );
      return;
    }

    setState(() => _isLoadingLogin = true);
    try {
      var response = await _authService.login(email, pass);
      while (response.requiere2FA) {
        final esGoogle = response.paso2FA == 'GOOGLE_AUTH';
        final codigo = await _pedirCodigo(
          titulo: esGoogle ? 'Paso 2 de 2: Google Authenticator' : 'Paso 1 de 2: Verifica tu correo',
          correo: response.correoDestino ?? email,
          totpSecret: esGoogle ? response.totpSecret : null,
        );
        if (codigo == null) return;
        response = await _authService.verificarLogin2FA(
          response.challengeToken!,
          codigo,
        );
      }
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text('¡Bienvenido, ${response.nombre}! Sesión iniciada con éxito.'),
          backgroundColor: Colors.green,
        ),
      );
      Navigator.pushReplacement(
        context,
        MaterialPageRoute(builder: (_) => const HomeScreen()),
      );
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(e.toString().replaceAll('Exception: ', '')),
          backgroundColor: Colors.red,
        ),
      );
    } finally {
      if (mounted) setState(() => _isLoadingLogin = false);
    }
  }

  Future<void> _handleRegister() async {
    final nombre = _regNombreController.text.trim();
    final email = _regEmailController.text.trim();
    final pass = _regPasswordController.text;

    if (nombre.isEmpty || email.isEmpty || pass.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Todos los campos son obligatorios'), backgroundColor: Colors.red),
      );
      return;
    }

    final nombreRegex = RegExp(r"^[\p{L}]+(?: [\p{L}]+)*$", unicode: true);
    if (!nombreRegex.hasMatch(nombre)) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('El nombre solo debe contener texto (sin números ni caracteres especiales)'),
          backgroundColor: Colors.red,
        ),
      );
      return;
    }

    final emailRegex = RegExp(r"^[^\s@]+@[^\s@]+\.[^\s@]+$");
    if (!emailRegex.hasMatch(email)) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('El correo electrónico debe tener un formato válido'),
          backgroundColor: Colors.red,
        ),
      );
      return;
    }

    if (pass.length < 6 || pass.length > 50) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('La contraseña debe tener al menos 6 caracteres (máximo 50)'), backgroundColor: Colors.orange),
      );
      return;
    }

    setState(() => _isLoadingRegister = true);
    try {
      final challenge = await _authService.registro(nombre, email, pass);
      if (!mounted) return;
      final codigo = await _pedirCodigo(
        titulo: 'Verifica tu correo para activar la cuenta',
        correo: challenge['correoDestino'] ?? email,
      );
      if (codigo == null) {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(
              content: Text('La cuenta no se activó. Vuelve a registrarte para solicitar otro código.'),
              backgroundColor: Colors.orange,
            ),
          );
        }
        return;
      }
      await _authService.verificarRegistro(challenge['challengeToken'], codigo);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Correo verificado. Usuario registrado con éxito; ahora puedes iniciar sesión.'),
          backgroundColor: Colors.green,
        ),
      );
      _loginEmailController.text = email;
      _loginPasswordController.text = pass;
      _tabController.animateTo(0);
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(e.toString().replaceAll('Exception: ', '')),
          backgroundColor: Colors.red,
        ),
      );
    } finally {
      if (mounted) setState(() => _isLoadingRegister = false);
    }
  }

  Future<String?> _pedirCodigo({
    required String titulo,
    required String correo,
    String? totpSecret,
  }) async {
    final controller = TextEditingController();
    final codigo = await showDialog<String>(
      context: context,
      barrierDismissible: false,
      builder: (context) => AlertDialog(
        title: Text(titulo),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              'Ingresa el código enviado a $correo${totpSecret != null && totpSecret.isNotEmpty ? ' o tu código de Google Authenticator' : ''}.',
            ),
            if (totpSecret != null && totpSecret.isNotEmpty) ...[
              const SizedBox(height: 8),
              Container(
                width: double.infinity,
                padding: const EdgeInsets.all(8),
                decoration: BoxDecoration(
                  color: Colors.deepPurple[50],
                  borderRadius: BorderRadius.circular(8),
                ),
                child: SelectableText(
                  'Clave TOTP: $totpSecret',
                  style: const TextStyle(fontSize: 11, fontFamily: 'monospace'),
                ),
              ),
            ],
            const SizedBox(height: 12),
            TextField(
              controller: controller,
              autofocus: true,
              keyboardType: TextInputType.number,
              maxLength: 6,
              inputFormatters: [FilteringTextInputFormatter.digitsOnly],
              decoration: const InputDecoration(
                labelText: 'Código de verificación',
                hintText: '123456',
                counterText: '',
                border: OutlineInputBorder(),
              ),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            onPressed: () {
              if (controller.text.length == 6) {
                Navigator.pop(context, controller.text);
              }
            },
            child: const Text('Verificar'),
          ),
        ],
      ),
    );
    controller.dispose();
    return codigo;
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);

    return Scaffold(
      backgroundColor: const Color(0xFFF3F4F6),
      appBar: AppBar(
        backgroundColor: Colors.transparent,
        elevation: 0,
        actions: [
          IconButton(
            icon: const Icon(Icons.settings_outlined, color: Colors.blueGrey),
            tooltip: 'Configurar servidor',
            onPressed: _mostrarConfigUrl,
          ),
        ],
      ),
      body: Center(
        child: SingleChildScrollView(
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 16),
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 440),
            child: Card(
              elevation: 4,
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
              child: Padding(
                padding: const EdgeInsets.all(28),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    // Brand Header
                    Container(
                      padding: const EdgeInsets.all(16),
                      decoration: BoxDecoration(
                        color: theme.colorScheme.primaryContainer.withAlpha(128),
                        shape: BoxShape.circle,
                      ),
                      child: Icon(
                        Icons.payments_rounded,
                        size: 44,
                        color: theme.colorScheme.primary,
                      ),
                    ),
                    const SizedBox(height: 12),
                    Text(
                      'GestoPago',
                      style: theme.textTheme.headlineMedium?.copyWith(
                        fontWeight: FontWeight.bold,
                        color: theme.colorScheme.primary,
                      ),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      'Plataforma de Pagos y Servicios',
                      style: theme.textTheme.bodyMedium?.copyWith(color: Colors.grey[600]),
                    ),
                    const SizedBox(height: 20),

                    // Tabs
                    Container(
                      decoration: BoxDecoration(
                        color: Colors.grey[200],
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: TabBar(
                        controller: _tabController,
                        indicator: BoxDecoration(
                          color: theme.colorScheme.primary,
                          borderRadius: BorderRadius.circular(12),
                        ),
                        labelColor: Colors.white,
                        unselectedLabelColor: Colors.grey[700],
                        tabs: const [
                          Tab(text: 'Iniciar Sesión'),
                          Tab(text: 'Crear Cuenta'),
                        ],
                      ),
                    ),
                    const SizedBox(height: 24),

                    // Tab Views
                    SizedBox(
                      height: 320,
                      child: TabBarView(
                        controller: _tabController,
                        children: [
                          // Tab 1: Login
                          Column(
                            crossAxisAlignment: CrossAxisAlignment.stretch,
                            children: [
                              TextField(
                                controller: _loginEmailController,
                                keyboardType: TextInputType.emailAddress,
                                decoration: const InputDecoration(
                                  labelText: 'Correo electrónico',
                                  prefixIcon: Icon(Icons.email_outlined),
                                  border: OutlineInputBorder(borderRadius: BorderRadius.all(Radius.circular(12))),
                                ),
                              ),
                              const SizedBox(height: 16),
                              TextField(
                                controller: _loginPasswordController,
                                obscureText: _loginObscure,
                                decoration: InputDecoration(
                                  labelText: 'Contraseña',
                                  prefixIcon: const Icon(Icons.lock_outline),
                                  border: const OutlineInputBorder(borderRadius: BorderRadius.all(Radius.circular(12))),
                                  suffixIcon: IconButton(
                                    icon: Icon(_loginObscure ? Icons.visibility_off : Icons.visibility),
                                    onPressed: () => setState(() => _loginObscure = !_loginObscure),
                                  ),
                                ),
                              ),
                              const SizedBox(height: 12),
                              const Row(
                                children: [
                                  Icon(Icons.shield_outlined, size: 14, color: Colors.blueGrey),
                                  SizedBox(width: 4),
                                  Expanded(
                                    child: Text(
                                      'Mismas credenciales para Web y Móvil (Sesión 5 min)',
                                      style: TextStyle(fontSize: 11, color: Colors.blueGrey),
                                    ),
                                  ),
                                ],
                              ),
                              const Spacer(),
                              FilledButton(
                                onPressed: _isLoadingLogin ? null : _handleLogin,
                                style: FilledButton.styleFrom(
                                  padding: const EdgeInsets.symmetric(vertical: 16),
                                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                                ),
                                child: _isLoadingLogin
                                    ? const SizedBox(
                                        height: 20,
                                        width: 20,
                                        child: CircularProgressIndicator(color: Colors.white, strokeWidth: 2),
                                      )
                                    : const Text('Iniciar Sesión', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
                              ),
                            ],
                          ),

                          // Tab 2: Registro
                          Column(
                            crossAxisAlignment: CrossAxisAlignment.stretch,
                            children: [
                              TextField(
                                controller: _regNombreController,
                                decoration: const InputDecoration(
                                  labelText: 'Nombre completo',
                                  prefixIcon: Icon(Icons.person_outline),
                                  border: OutlineInputBorder(borderRadius: BorderRadius.all(Radius.circular(12))),
                                ),
                              ),
                              const SizedBox(height: 14),
                              TextField(
                                controller: _regEmailController,
                                keyboardType: TextInputType.emailAddress,
                                decoration: const InputDecoration(
                                  labelText: 'Correo electrónico',
                                  prefixIcon: Icon(Icons.email_outlined),
                                  border: OutlineInputBorder(borderRadius: BorderRadius.all(Radius.circular(12))),
                                ),
                              ),
                              const SizedBox(height: 14),
                              TextField(
                                controller: _regPasswordController,
                                obscureText: _regObscure,
                                decoration: InputDecoration(
                                  labelText: 'Contraseña (mínimo 6 caracteres)',
                                  prefixIcon: const Icon(Icons.lock_outline),
                                  border: const OutlineInputBorder(borderRadius: BorderRadius.all(Radius.circular(12))),
                                  suffixIcon: IconButton(
                                    icon: Icon(_regObscure ? Icons.visibility_off : Icons.visibility),
                                    onPressed: () => setState(() => _regObscure = !_regObscure),
                                  ),
                                ),
                              ),
                              const Spacer(),
                              FilledButton(
                                onPressed: _isLoadingRegister ? null : _handleRegister,
                                style: FilledButton.styleFrom(
                                  padding: const EdgeInsets.symmetric(vertical: 16),
                                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                                ),
                                child: _isLoadingRegister
                                    ? const SizedBox(
                                        height: 20,
                                        width: 20,
                                        child: CircularProgressIndicator(color: Colors.white, strokeWidth: 2),
                                      )
                                    : const Text('Crear Cuenta', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
                              ),
                            ],
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
