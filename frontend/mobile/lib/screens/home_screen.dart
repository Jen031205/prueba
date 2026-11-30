import 'package:flutter/material.dart';
import '../services/api_config.dart';
import '../services/auth_service.dart';
import 'catalogo_screen.dart';
import 'historial_screen.dart';
import 'login_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _currentIndex = 0;
  final _authService = AuthService();
  String _timerString = '05:00';
  final ValueNotifier<int> _warningSeconds = ValueNotifier<int>(60);
  BuildContext? _warningCtx;

  @override
  void initState() {
    super.initState();
    AuthService.onTimerTick = (seconds) {
      if (mounted) {
        setState(() {
          _timerString = AuthService.formattedRemainingTime;
        });
        _warningSeconds.value = seconds;
        // Alerta preventiva cuando falten 60 segundos (igual que en la web)
        if (seconds <= 60 && seconds > 0 && !AuthService.warningVisible) {
          _mostrarAlertaInactividad();
        }
      }
    };

    AuthService.onSessionExpired = () {
      if (mounted) {
        _cerrarAlertaInactividad();
        showDialog(
          context: context,
          barrierDismissible: false,
          builder: (ctx) => AlertDialog(
            title: const Row(
              children: [
                Icon(Icons.timer_off_outlined, color: Colors.red),
                SizedBox(width: 8),
                Flexible(child: Text('Sesión Expirada')),
              ],
            ),
            content: const Text(
              'Tu sesión ha expirado por inactividad (límite de 5 minutos según normativa de seguridad). Por favor inicia sesión nuevamente.',
            ),
            actions: [
              FilledButton(
                onPressed: () {
                  Navigator.pop(ctx);
                  Navigator.pushAndRemoveUntil(
                    context,
                    MaterialPageRoute(builder: (_) => const LoginScreen()),
                    (route) => false,
                  );
                },
                child: const Text('Iniciar Sesión'),
              ),
            ],
          ),
        );
      }
    };
  }

  @override
  void dispose() {
    AuthService.onTimerTick = null;
    AuthService.onSessionExpired = null;
    AuthService.warningVisible = false;
    _warningSeconds.dispose();
    super.dispose();
  }

  void _cerrarAlertaInactividad() {
    final ctx = _warningCtx;
    _warningCtx = null;
    AuthService.warningVisible = false;
    if (ctx != null && ctx.mounted) {
      Navigator.of(ctx).pop();
    }
  }

  void _mostrarAlertaInactividad() {
    AuthService.warningVisible = true;
    showDialog(
      context: context,
      barrierDismissible: false,
      useRootNavigator: true,
      builder: (ctx) {
        _warningCtx = ctx;
        return PopScope(
          canPop: false,
          child: AlertDialog(
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24), side: BorderSide(color: Colors.amber[300]!)),
            icon: Container(
              width: 56,
              height: 56,
              decoration: const BoxDecoration(
                shape: BoxShape.circle,
                gradient: LinearGradient(colors: [Color(0xFFFBBF24), Color(0xFFF97316)]),
              ),
              child: const Icon(Icons.schedule_rounded, color: Colors.white, size: 30),
            ),
            title: const Text('Alerta de Inactividad', textAlign: TextAlign.center, style: TextStyle(fontWeight: FontWeight.w900)),
            content: ValueListenableBuilder<int>(
              valueListenable: _warningSeconds,
              builder: (_, secs, __) {
                final s = secs < 0 ? 0 : secs;
                final txt = '${s ~/ 60}:${(s % 60).toString().padLeft(2, '0')}';
                return Text.rich(
                  TextSpan(
                    style: TextStyle(fontSize: 13, color: Colors.grey[700], height: 1.5),
                    children: [
                      const TextSpan(text: 'Tu sesión está por expirar en '),
                      TextSpan(
                        text: ' $txt ',
                        style: TextStyle(fontWeight: FontWeight.bold, color: Colors.amber[900], backgroundColor: Colors.amber[100], fontFamily: 'monospace'),
                      ),
                      const TextSpan(text: ' por inactividad.\n¿Deseas continuar navegando?'),
                    ],
                  ),
                  textAlign: TextAlign.center,
                );
              },
            ),
            actionsAlignment: MainAxisAlignment.center,
            actions: [
              Row(
                children: [
                  Expanded(
                    child: OutlinedButton(
                      onPressed: () async {
                        _cerrarAlertaInactividad();
                        await _authService.logout();
                        if (!mounted) return;
                        Navigator.pushAndRemoveUntil(
                          context,
                          MaterialPageRoute(builder: (_) => const LoginScreen()),
                          (route) => false,
                        );
                      },
                      child: const Text('Cerrar ahora'),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: FilledButton(
                      onPressed: () {
                        _cerrarAlertaInactividad();
                        _renovarSesion();
                      },
                      child: const Text('Mantener sesión', textAlign: TextAlign.center),
                    ),
                  ),
                ],
              ),
            ],
          ),
        );
      },
    ).then((_) {
      _warningCtx = null;
      AuthService.warningVisible = false;
    });
  }

  Future<void> _renovarSesion() async {
    // Se reinicia el contador al instante; la validación con el servidor
    // es en segundo plano y un fallo de red NO cierra la sesión.
    AuthService.extenderSesion();
    if (mounted) {
      setState(() => _timerString = AuthService.formattedRemainingTime);
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Sesión mantenida activa por 5 minutos más'),
          backgroundColor: Colors.green,
          duration: Duration(seconds: 2),
        ),
      );
    }
    try {
      await _authService.validarSesion();
    } catch (_) {}
  }

  Future<void> _confirmarLogout() async {
    final confirmar = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Cerrar Sesión'),
        content: const Text('¿Estás seguro de que deseas salir de tu cuenta?'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancelar')),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Colors.red),
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Cerrar Sesión'),
          ),
        ],
      ),
    );

    if (confirmar == true) {
      await _authService.logout();
      if (!mounted) return;
      Navigator.pushAndRemoveUntil(
        context,
        MaterialPageRoute(builder: (_) => const LoginScreen()),
        (route) => false,
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);

    final screens = [
      const CatalogoScreen(),
      const HistorialScreen(),
      _buildPerfilScreen(),
    ];

    return Scaffold(
      appBar: AppBar(
        title: Row(
          children: [
            Icon(Icons.payments_rounded, color: theme.colorScheme.primary),
            const SizedBox(width: 8),
            const Text('GestoPago', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 19)),
          ],
        ),
        actions: [
          // Temporizador de Inactividad de 5 Minutos
          InkWell(
            borderRadius: BorderRadius.circular(16),
            onTap: _renovarSesion,
            child: Container(
              margin: const EdgeInsets.symmetric(vertical: 10, horizontal: 4),
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
              decoration: BoxDecoration(
                color: Colors.amber[50],
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: Colors.amber[400]!),
              ),
              child: Row(
                children: [
                  Icon(Icons.timer_outlined, size: 16, color: Colors.amber[900]),
                  const SizedBox(width: 4),
                  Text(
                    _timerString,
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.bold,
                      color: Colors.amber[900],
                    ),
                  ),
                ],
              ),
            ),
          ),
          IconButton(
            icon: const Icon(Icons.exit_to_app_rounded),
            tooltip: 'Cerrar Sesión',
            onPressed: _confirmarLogout,
          ),
        ],
      ),
      body: screens[_currentIndex],
      bottomNavigationBar: NavigationBar(
        selectedIndex: _currentIndex,
        onDestinationSelected: (idx) => setState(() => _currentIndex = idx),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.storefront_outlined),
            selectedIcon: Icon(Icons.storefront),
            label: 'Catálogo',
          ),
          NavigationDestination(
            icon: Icon(Icons.receipt_long_outlined),
            selectedIcon: Icon(Icons.receipt_long),
            label: 'Historial',
          ),
          NavigationDestination(
            icon: Icon(Icons.account_circle_outlined),
            selectedIcon: Icon(Icons.account_circle),
            label: 'Mi Cuenta',
          ),
        ],
      ),
    );
  }

  Widget _buildPerfilScreen() {
    final cuenta = ApiConfig.currentAccount ?? '4000123456789012';
    final saldo = ApiConfig.saldo ?? 10000.00;
    final clabeTail = cuenta.length >= 11 ? cuenta.substring(cuenta.length - 11) : cuenta.padLeft(11, '0');
    final clabe = '012180${clabeTail}5';

    return SingleChildScrollView(
      padding: const EdgeInsets.all(20),
      child: Column(
        children: [
          // Tarjeta Digital Bancaria (Estilo Débito)
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(20),
            decoration: BoxDecoration(
              gradient: const LinearGradient(
                colors: [Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF4C1D95)],
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
              ),
              borderRadius: BorderRadius.circular(20),
              boxShadow: [
                BoxShadow(
                  color: Colors.deepPurple.withValues(alpha: 0.3),
                  blurRadius: 15,
                  offset: const Offset(0, 8),
                ),
              ],
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    const Text(
                      'DÉBITO DIGITAL MAESTRA',
                      style: TextStyle(color: Colors.white70, fontSize: 11, fontWeight: FontWeight.bold, letterSpacing: 1.5),
                    ),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                      decoration: BoxDecoration(
                        color: Colors.green.withValues(alpha: 0.2),
                        borderRadius: BorderRadius.circular(10),
                        border: Border.all(color: Colors.greenAccent.withValues(alpha: 0.4)),
                      ),
                      child: const Text('● ACTIVA', style: TextStyle(color: Colors.greenAccent, fontSize: 10, fontWeight: FontWeight.bold)),
                    ),
                  ],
                ),
                const SizedBox(height: 18),
                Text(
                  cuenta.replaceAllMapped(RegExp(r'.{4}'), (match) => '${match.group(0)} ').trim(),
                  style: const TextStyle(color: Colors.white, fontSize: 18, fontFamily: 'monospace', letterSpacing: 2, fontWeight: FontWeight.bold),
                ),
                const SizedBox(height: 16),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        const Text('Saldo Disponible', style: TextStyle(color: Colors.white60, fontSize: 10)),
                        Text(
                          '\$${saldo.toStringAsFixed(2)} MXN',
                          style: const TextStyle(color: Colors.white, fontSize: 17, fontWeight: FontWeight.bold),
                        ),
                      ],
                    ),
                    Column(
                      crossAxisAlignment: CrossAxisAlignment.end,
                      children: [
                        const Text('CLABE Interbancaria', style: TextStyle(color: Colors.white60, fontSize: 10)),
                        Text(
                          clabe,
                          style: const TextStyle(color: Colors.white70, fontSize: 11, fontFamily: 'monospace'),
                        ),
                      ],
                    ),
                  ],
                ),
              ],
            ),
          ),
          const SizedBox(height: 20),

          // Información de Identidad Oficial (Protegida)
          Card(
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
            elevation: 1,
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      const Icon(Icons.verified_user_outlined, size: 18, color: Colors.deepPurple),
                      const SizedBox(width: 8),
                      const Text(
                        'Identidad y Registro Oficial',
                        style: TextStyle(fontWeight: FontWeight.bold, fontSize: 14),
                      ),
                      const Spacer(),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                        decoration: BoxDecoration(
                          color: Colors.purple[50],
                          borderRadius: BorderRadius.circular(6),
                          border: Border.all(color: Colors.purple[200]!),
                        ),
                        child: const Text('Protegido CNBV', style: TextStyle(fontSize: 9, color: Colors.deepPurple, fontWeight: FontWeight.bold)),
                      ),
                    ],
                  ),
                  const Divider(height: 24),
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    dense: true,
                    leading: const Icon(Icons.person_outline),
                    title: const Text('Titular Registrado'),
                    subtitle: Text(ApiConfig.userName ?? 'Usuario Registrado', style: const TextStyle(fontWeight: FontWeight.w600)),
                    trailing: const Icon(Icons.lock_outline, size: 16, color: Colors.grey),
                  ),
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    dense: true,
                    leading: const Icon(Icons.email_outlined),
                    title: const Text('Correo Electrónico'),
                    subtitle: Text(ApiConfig.userEmail ?? 'admin@gestopago.com'),
                  ),
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    dense: true,
                    leading: const Icon(Icons.shield_outlined),
                    title: const Text('Seguridad de Sesión'),
                    subtitle: const Text('Cierre automático tras 5 min de inactividad'),
                    trailing: TextButton(
                      onPressed: _renovarSesion,
                      child: const Text('Renovar'),
                    ),
                  ),
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    dense: true,
                    leading: const Icon(Icons.dns_outlined),
                    title: const Text('Servidor Backend'),
                    subtitle: Text(ApiConfig.baseUrl),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 20),

          FilledButton.icon(
            style: FilledButton.styleFrom(
              backgroundColor: Colors.red[700],
              minimumSize: const Size.fromHeight(50),
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
            ),
            icon: const Icon(Icons.logout),
            label: const Text('Cerrar Sesión'),
            onPressed: _confirmarLogout,
          ),
        ],
      ),
    );
  }
}

