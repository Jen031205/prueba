import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../models/catalogo_model.dart';
import '../services/catalogo_service.dart';
import 'detalle_pago_screen.dart';

class CatalogoScreen extends StatefulWidget {
  const CatalogoScreen({super.key});

  @override
  State<CatalogoScreen> createState() => _CatalogoScreenState();
}

class _CatalogoScreenState extends State<CatalogoScreen> {
  final _catalogoService = CatalogoService();
  final _searchController = TextEditingController();

  List<CatalogoItem> _items = [];
  List<CatalogoItem> _filteredItems = [];
  bool _isLoading = true;
  String? _errorMessage;
  String _categoriaSeleccionada = 'Todos';

  final List<String> _categorias = [
    'Todos',
    'Recargas Telefónicas',
    'Luz y Energía',
    'Telefonía e Internet',
    'Televisión de Paga',
    'Agua y Gas',
    'Servicios Generales',
  ];

  @override
  void initState() {
    super.initState();
    _cargarCatalogo();
  }

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _cargarCatalogo() async {
    setState(() {
      _isLoading = true;
      _errorMessage = null;
    });

    try {
      final items = await _catalogoService.obtenerCatalogo();
      if (!mounted) return;
      setState(() {
        _items = items;
        _filtrar();
        _isLoading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _errorMessage = e.toString().replaceAll('Exception: ', '');
        _isLoading = false;
      });
    }
  }

  void _filtrar() {
    final query = _searchController.text.trim().toLowerCase();
    setState(() {
      _filteredItems = _items.where((item) {
        final matchesCat = (_categoriaSeleccionada == 'Todos') ||
            item.categoria.toLowerCase() == _categoriaSeleccionada.toLowerCase();

        final matchesQuery = query.isEmpty ||
            item.servicio.toLowerCase().contains(query) ||
            item.producto.toLowerCase().contains(query) ||
            item.categoria.toLowerCase().contains(query);

        return matchesCat && matchesQuery;
      }).toList();
    });
  }

  @override
  Widget build(BuildContext context) {
    final currencyFormat = NumberFormat.currency(locale: 'es_MX', symbol: '\$');

    return Scaffold(
      body: Column(
        children: [
          // Search & Filter Header
          Container(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
            color: Colors.white,
            child: Column(
              children: [
                TextField(
                  controller: _searchController,
                  onChanged: (_) => _filtrar(),
                  decoration: InputDecoration(
                    hintText: 'Buscar servicios (ej. Telcel, CFE, Telmex...)',
                    prefixIcon: const Icon(Icons.search),
                    suffixIcon: _searchController.text.isNotEmpty
                        ? IconButton(
                            icon: const Icon(Icons.clear),
                            onPressed: () {
                              _searchController.clear();
                              _filtrar();
                            },
                          )
                        : null,
                    filled: true,
                    fillColor: Colors.grey[100],
                    contentPadding: const EdgeInsets.symmetric(horizontal: 16),
                    border: OutlineInputBorder(
                      borderRadius: BorderRadius.circular(12),
                      borderSide: BorderSide.none,
                    ),
                  ),
                ),
                const SizedBox(height: 8),

                // Category Chips
                SizedBox(
                  height: 38,
                  child: ListView.separated(
                    scrollDirection: Axis.horizontal,
                    itemCount: _categorias.length,
                    separatorBuilder: (context, index) => const SizedBox(width: 8),
                    itemBuilder: (ctx, i) {
                      final cat = _categorias[i];
                      final isSelected = cat == _categoriaSeleccionada;
                      return ChoiceChip(
                        label: Text(cat, style: TextStyle(fontSize: 12, fontWeight: isSelected ? FontWeight.bold : FontWeight.normal)),
                        selected: isSelected,
                        onSelected: (selected) {
                          if (selected) {
                            setState(() => _categoriaSeleccionada = cat);
                            _filtrar();
                          }
                        },
                      );
                    },
                  ),
                ),
              ],
            ),
          ),
          const Divider(height: 1),

          // Catalog Content
          Expanded(
            child: _isLoading
                ? const Center(
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        CircularProgressIndicator(),
                        SizedBox(height: 12),
                        Text('Cargando catálogo oficial de GestoPago...'),
                      ],
                    ),
                  )
                : _errorMessage != null
                    ? Center(
                        child: Padding(
                          padding: const EdgeInsets.all(24),
                          child: Column(
                            mainAxisAlignment: MainAxisAlignment.center,
                            children: [
                              const Icon(Icons.cloud_off_rounded, size: 48, color: Colors.red),
                              const SizedBox(height: 12),
                              Text(_errorMessage!, textAlign: TextAlign.center),
                              const SizedBox(height: 16),
                              FilledButton.icon(
                                icon: const Icon(Icons.refresh),
                                label: const Text('Reintentar'),
                                onPressed: _cargarCatalogo,
                              ),
                            ],
                          ),
                        ),
                      )
                    : _filteredItems.isEmpty
                        ? Center(
                            child: Column(
                              mainAxisAlignment: MainAxisAlignment.center,
                              children: [
                                Icon(Icons.search_off_rounded, size: 48, color: Colors.grey[400]),
                                const SizedBox(height: 12),
                                Text(
                                  'No se encontraron servicios disponibles',
                                  style: TextStyle(color: Colors.grey[600]),
                                ),
                              ],
                            ),
                          )
                        : RefreshIndicator(
                            onRefresh: _cargarCatalogo,
                            child: ListView.builder(
                              padding: const EdgeInsets.all(12),
                              itemCount: _filteredItems.length,
                              itemBuilder: (ctx, index) {
                                final item = _filteredItems[index];
                                final hasPrice = item.precio != null && item.precio! > 0;
                                final descripcion = (item.leyenda != null && item.leyenda!.trim().isNotEmpty)
                                    ? item.leyenda!.trim()
                                    : _generarDescripcionServicio(item.servicio, item.producto, item.categoria);

                                return Card(
                                  margin: const EdgeInsets.only(bottom: 12),
                                  elevation: 1.5,
                                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
                                  child: InkWell(
                                    borderRadius: BorderRadius.circular(16),
                                    onTap: () {
                                      Navigator.push(
                                        context,
                                        MaterialPageRoute(
                                          builder: (_) => DetallePagoScreen(item: item),
                                        ),
                                      );
                                    },
                                    child: Padding(
                                      padding: const EdgeInsets.all(14),
                                      child: Column(
                                        crossAxisAlignment: CrossAxisAlignment.start,
                                        children: [
                                          Row(
                                            crossAxisAlignment: CrossAxisAlignment.start,
                                            children: [
                                              // Logo Container con imagen o branding fiel
                                              Container(
                                                width: 52,
                                                height: 52,
                                                decoration: BoxDecoration(
                                                  color: Colors.white,
                                                  borderRadius: BorderRadius.circular(12),
                                                  border: Border.all(color: Colors.grey[200]!),
                                                  boxShadow: [
                                                    BoxShadow(
                                                      color: Colors.black.withValues(alpha: 0.04),
                                                      blurRadius: 4,
                                                      offset: const Offset(0, 2),
                                                    ),
                                                  ],
                                                ),
                                                child: ClipRRect(
                                                  borderRadius: BorderRadius.circular(10),
                                                  child: (item.logoUrl != null && !item.logoUrl!.toLowerCase().endsWith('.svg'))
                                                      ? Image.network(
                                                          item.logoUrl!,
                                                          fit: BoxFit.contain,
                                                          errorBuilder: (_, __, ___) => _buildBrandAvatar(item.servicio, item.producto),
                                                        )
                                                      : _buildBrandAvatar(item.servicio, item.producto),
                                                ),
                                              ),
                                              const SizedBox(width: 12),

                                              // Info
                                              Expanded(
                                                child: Column(
                                                  crossAxisAlignment: CrossAxisAlignment.start,
                                                  children: [
                                                    Text(
                                                      item.producto,
                                                      style: const TextStyle(
                                                        fontWeight: FontWeight.bold,
                                                        fontSize: 15,
                                                      ),
                                                      maxLines: 1,
                                                      overflow: TextOverflow.ellipsis,
                                                    ),
                                                    const SizedBox(height: 2),
                                                    Text(
                                                      item.servicio,
                                                      style: TextStyle(
                                                        color: Colors.grey[600],
                                                        fontSize: 12,
                                                      ),
                                                      maxLines: 1,
                                                      overflow: TextOverflow.ellipsis,
                                                    ),
                                                    const SizedBox(height: 6),
                                                    Container(
                                                      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                                                      decoration: BoxDecoration(
                                                        color: const Color(0xFFF3E8FF),
                                                        borderRadius: BorderRadius.circular(6),
                                                      ),
                                                      child: Text(
                                                        item.categoria,
                                                        style: const TextStyle(fontSize: 10, fontWeight: FontWeight.bold, color: Color(0xFF7E22CE)),
                                                      ),
                                                    ),
                                                  ],
                                                ),
                                              ),
                                              const SizedBox(width: 8),

                                              // Price & Action
                                              Column(
                                                crossAxisAlignment: CrossAxisAlignment.end,
                                                children: [
                                                  Text(
                                                    hasPrice ? currencyFormat.format(item.precio) : 'Monto libre',
                                                    style: TextStyle(
                                                      fontWeight: FontWeight.bold,
                                                      fontSize: 14,
                                                      color: hasPrice ? Colors.green[800] : Colors.blueGrey,
                                                    ),
                                                  ),
                                                  const SizedBox(height: 6),
                                                  Container(
                                                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
                                                    decoration: BoxDecoration(
                                                      color: const Color(0xFF7C3AED),
                                                      borderRadius: BorderRadius.circular(10),
                                                    ),
                                                    child: const Text(
                                                      'Pagar',
                                                      style: TextStyle(
                                                        fontSize: 12,
                                                        fontWeight: FontWeight.bold,
                                                        color: Colors.white,
                                                      ),
                                                    ),
                                                  ),
                                                ],
                                              ),
                                            ],
                                          ),
                                          const SizedBox(height: 10),

                                          // Descripción oficial del servicio
                                          Container(
                                            width: double.infinity,
                                            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
                                            decoration: BoxDecoration(
                                              color: const Color(0xFFF8FAFC),
                                              borderRadius: BorderRadius.circular(8),
                                              border: Border.all(color: const Color(0xFFE2E8F0)),
                                            ),
                                            child: Text(
                                              descripcion,
                                              style: const TextStyle(
                                                fontSize: 11,
                                                color: Color(0xFF475569),
                                                height: 1.35,
                                              ),
                                              maxLines: 2,
                                              overflow: TextOverflow.ellipsis,
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                  ),
                                );
                              },
                            ),
                          ),
          ),
        ],
      ),
    );
  }

  String _generarDescripcionServicio(String servicio, String producto, String categoria) {
    final s = ('$servicio $producto').toUpperCase();
    if (s.contains('CFE') || s.contains('LUZ') || s.contains('ELECTRICIDAD')) {
      return 'Pago oficial de luz CFE con número de servicio de tu aviso recibo.';
    }
    if (s.contains('TELCEL') || s.contains('MOVISTAR') || s.contains('AT&T') || s.contains('ATT') ||
        s.contains('UNEFON') || s.contains('BAIT') || s.contains('VIRGIN') || s.contains('RECARGA')) {
      return 'Recarga de tiempo aire o paquete móvil a 10 dígitos con confirmación bancaria.';
    }
    if (s.contains('TELMEX') || s.contains('IZZI') || s.contains('TOTALPLAY') || s.contains('MEGACABLE')) {
      return 'Abono y pago mensual de telefonía, internet y televisión fija en línea.';
    }
    if (s.contains('SKY') || s.contains('VETV') || s.contains('DISH')) {
      return 'Recarga de televisión de paga satelital para mantener tu señal activa.';
    }
    if (s.contains('AGUA') || s.contains('AGUAKAN') || s.contains('AGSAL') || s.contains('SIAPA') || s.contains('SACMEX')) {
      return 'Pago de derechos y suministro de agua potable al organismo operador.';
    }
    if (s.contains('NATURGY') || s.contains('ENGIE') || s.contains('GAS')) {
      return 'Liquidación y pago de servicio de gas natural o estacionario por tubería.';
    }
    if (s.contains('INBURSA') || s.contains('ACUARIO')) {
      return 'Acceso y compra oficial para Acuario Inbursa con validación digital.';
    }
    if (s.contains('TAG') || s.contains('PASE') || s.contains('IAVE') || s.contains('TELEVIA')) {
      return 'Recarga de saldo para dispositivo TAG de telepeaje electrónico.';
    }
    if (categoria == 'Recargas Telefónicas') {
      return 'Recarga prepago de telefonía móvil con aplicación inmediata.';
    }
    return 'Pago y validación oficial en línea de $producto mediante GestoPago.';
  }

  Widget _buildBrandAvatar(String servicio, String producto) {
    final s = ('$servicio $producto').toUpperCase();
    Color bg = const Color(0xFF6B21A8);
    Color fg = Colors.white;
    String label = 'GP';
    IconData? icon;

    if (s.contains('TELCEL')) {
      bg = const Color(0xFF002F6C);
      label = 'telcel';
    } else if (s.contains('CFE') || s.contains('LUZ')) {
      bg = const Color(0xFF006837);
      label = 'CFE';
      icon = Icons.bolt;
    } else if (s.contains('MOVISTAR')) {
      bg = const Color(0xFF0B2742);
      fg = const Color(0xFF5BC500);
      label = 'M';
    } else if (s.contains('AT&T') || s.contains('ATT')) {
      bg = const Color(0xFF00A8E0);
      label = 'AT&T';
    } else if (s.contains('TELMEX')) {
      bg = const Color(0xFF00529B);
      label = 'TELMEX';
    } else if (s.contains('UNEFON')) {
      bg = const Color(0xFFFFBA00);
      fg = Colors.black;
      label = '!U';
    } else if (s.contains('BAIT')) {
      bg = const Color(0xFF99004D);
      label = 'bait';
    } else if (s.contains('ABIB')) {
      bg = const Color(0xFF005B94);
      label = 'abib';
    } else if (s.contains('DISH')) {
      bg = const Color(0xFFED1C24);
      label = 'dish';
    } else if (s.contains('MEGACABLE')) {
      bg = const Color(0xFF002F6C);
      fg = const Color(0xFFFFCC00);
      label = 'MEGA';
    } else if (s.contains('SKY') || s.contains('VETV')) {
      bg = const Color(0xFF0072C6);
      label = 'sky';
      icon = Icons.satellite_alt_rounded;
    } else if (s.contains('IZZI')) {
      bg = const Color(0xFF1E293B);
      fg = const Color(0xFFFF007F);
      label = 'izzi';
    } else if (s.contains('TOTALPLAY')) {
      bg = const Color(0xFF0F172A);
      fg = const Color(0xFF38BDF8);
      label = 'total';
    } else if (s.contains('NATURGY') || s.contains('GAS')) {
      bg = const Color(0xFFEA580C);
      label = 'naturgy';
      icon = Icons.local_fire_department_rounded;
    } else if (s.contains('INBURSA') || s.contains('ACUARIO')) {
      bg = const Color(0xFF0A2540);
      fg = const Color(0xFF00D4FF);
      label = 'INBURSA';
    } else if (s.contains('AGUAKAN') || s.contains('CANCUN')) {
      bg = const Color(0xFF008080);
      label = 'AGUAKAN';
      icon = Icons.water_drop_rounded;
    } else if (s.contains('SALTILLO') || s.contains('AGSAL')) {
      bg = const Color(0xFF003B71);
      label = 'AGSAL';
      icon = Icons.water_drop_rounded;
    } else if (s.contains('SACMEX') || s.contains('SIAPA') || s.contains('AGUA')) {
      bg = const Color(0xFF0284C7);
      label = 'AGUA';
      icon = Icons.water_drop_rounded;
    } else if (s.contains('VIRGIN')) {
      bg = const Color(0xFFD80027);
      label = 'Virgin';
    } else if (s.contains('TAG') || s.contains('PASE') || s.contains('IAVE')) {
      bg = const Color(0xFF047857);
      label = 'PASE';
      icon = Icons.toll_rounded;
    } else if (s.contains('SPOTIFY')) {
      bg = const Color(0xFF121212);
      fg = const Color(0xFF1DB954);
      label = 'Spotify';
      icon = Icons.graphic_eq_rounded;
    } else if (s.contains('NETFLIX')) {
      bg = const Color(0xFF141414);
      fg = const Color(0xFFE50914);
      label = 'NETFLIX';
    }

    return Container(
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(10),
      ),
      child: Center(
        child: icon != null
            ? Icon(icon, color: fg, size: 28)
            : Text(
                label,
                style: TextStyle(
                  color: fg,
                  fontWeight: FontWeight.w900,
                  fontSize: label.length > 5 ? 9 : 12,
                  letterSpacing: 0.5,
                ),
                textAlign: TextAlign.center,
                maxLines: 1,
                overflow: TextOverflow.clip,
              ),
      ),
    );
  }
}
