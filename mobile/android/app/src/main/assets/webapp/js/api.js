/**
 * API Service para Plataforma de Pagos de Servicios - GestoPago
 * Conecta el frontend con el backend Spring Boot / APIs de GestoPago.
 */

const ApiConfig = {
    DEFAULT_RENDER_URL: 'https://prueba-d9bn.onrender.com',
    DEFAULT_ANDROID_LOCAL_URL: 'http://10.0.2.2:8080',
    DEFAULT_WEB_LOCAL_URL: 'http://localhost:8080',
    // URL base configurable (local por defecto en pruebas locales / APK, o Render en producción)
    getBaseUrl() {
        const protocol = (typeof window !== 'undefined' && window.location && window.location.protocol)
            ? window.location.protocol
            : '';
        const host = (typeof window !== 'undefined' && window.location && window.location.hostname)
            ? window.location.hostname
            : '';
        const isLocalHost = host === 'localhost' || host === '127.0.0.1';
        const isFileProtocol = protocol === 'file:';
        const saved = localStorage.getItem('gestopago_api_url');

        // Solo limpiar URLs locales si estamos desplegados sobre HTTPS (evita Mixed Content en producción).
        if (protocol === 'https:' && !isLocalHost && saved && /^http:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)/i.test(saved)) {
            try { localStorage.removeItem('gestopago_api_url'); } catch (_) {}
            return this.DEFAULT_RENDER_URL;
        }
        if (saved && saved.trim()) {
            return saved.trim().replace(/\/+$/, '');
        }
        if (isLocalHost) {
            return this.DEFAULT_WEB_LOCAL_URL;
        }
        if (isFileProtocol) {
            return this.DEFAULT_ANDROID_LOCAL_URL;
        }
        return this.DEFAULT_RENDER_URL;
    },
    setBaseUrl(url) {
        if (!url) return;
        const clean = url.trim().replace(/\/+$/, '');
        localStorage.setItem('gestopago_api_url', clean);
    }
};

const ApiService = {

    async request(endpoint, options = {}) {
        const baseUrl = ApiConfig.getBaseUrl();
        const url = `${baseUrl}${endpoint.startsWith('/') ? endpoint : '/' + endpoint}`;

        const headers = {
            'Content-Type': 'application/json',
            ...(options.headers || {})
        };

        const token = (window.AuthManager && window.AuthManager.getToken) ? window.AuthManager.getToken() : null;
        if (token && !headers['Authorization']) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        try {
            const response = await fetch(url, {
                ...options,
                headers
            });

            let data;
            const contentType = response.headers.get('content-type');
            if (contentType && contentType.includes('application/json')) {
                data = await response.json();
            } else {
                data = await response.text();
            }

            if (!response.ok) {
                // Manejar respuesta de error estructurada (priorizando message / alerta / mensaje antes del reasonPhrase "Bad Request")
                const errorMessage = (typeof data === 'object' && (data.mensaje || data.alerta || data.message || data.error))
                    ? (data.mensaje || data.alerta || data.message || data.error)
                    : `Error HTTP ${response.status}: ${response.statusText}`;

                const error = new Error(errorMessage);
                error.status = response.status;
                error.data = data;
                throw error;
            }

            return data;
        } catch (err) {
            // Si es un fallo de red / CORS / servidor en arranque (Render cold start), dar un mensaje claro
            if (err && (err.name === 'TypeError' || /Failed to fetch|NetworkError|Load failed/i.test(err.message || ''))) {
                const netErr = new Error(
                    `No se pudo conectar con el servidor (${baseUrl}). Verifica que el backend esté encendido o ajusta la URL en ⚙ Cambiar servidor.`
                );
                netErr.cause = err;
                throw netErr;
            }
            throw err;
        }
    },

    // 1. AUTENTICACIÓN
    async login(correo, password) {
        return this.request('/auth/login', {
            method: 'POST',
            body: JSON.stringify({ correo, password })
        });
    },

    async verificarLogin2FA(challengeToken, codigo) {
        return this.request('/auth/login/verificar-2fa', {
            method: 'POST',
            body: JSON.stringify({ challengeToken, codigo })
        });
    },

    async registro(datosOrNombre, correo, password) {
        const payload = (typeof datosOrNombre === 'object')
            ? datosOrNombre
            : { nombre: datosOrNombre, correo, password };
        return this.request('/auth/registro', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async verificarRegistro(challengeToken, codigo) {
        return this.request('/auth/registro/verificar', {
            method: 'POST',
            body: JSON.stringify({ challengeToken, codigo })
        });
    },

    async verificarCorreo(correo) {
        if (!correo) return { correo: '', enUso: false };
        return this.request(`/auth/verificar-correo?correo=${encodeURIComponent(correo)}`, {
            method: 'GET'
        });
    },

    async validarSesion(token) {
        return this.request('/auth/validar-sesion', {
            method: 'GET',
            headers: token ? { 'Authorization': `Bearer ${token}` } : {}
        });
    },

    async logout(token) {
        return this.request('/auth/logout', {
            method: 'POST',
            headers: token ? { 'Authorization': `Bearer ${token}` } : {}
        });
    },

    // 1.1 PERFIL Y CLIENTES
    async consultarCliente(correoOrCuenta) {
        const payload = {};
        if (correoOrCuenta && correoOrCuenta.includes('@')) {
            payload.correoElectronico = correoOrCuenta.trim();
        } else if (correoOrCuenta) {
            payload.numeroCuenta = correoOrCuenta.trim();
        }
        return this.request('/clientes/consulta', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async actualizarCliente(datos) {
        return this.request('/clientes', {
            method: 'PUT',
            body: JSON.stringify(datos)
        });
    },

    async patchCliente(datos) {
        return this.request('/clientes', {
            method: 'PATCH',
            body: JSON.stringify(datos)
        });
    },

    // 2. CATÁLOGO DE PRODUCTOS Y SERVICIOS
    async obtenerCatalogo() {
        const items = await this.request('/pagos/catalogo', {
            method: 'GET'
        });
        // Si la tabla 'productos' en una BD nueva (como Render) aún está vacía,
        // invocamos automáticamente '/api/v1/productos' que descarga el catálogo oficial de PuntoRed/GestoPago y lo guarda en BD.
        if (Array.isArray(items) && items.length === 0) {
            try {
                await this.request('/api/v1/productos', { method: 'GET' });
                return await this.request('/pagos/catalogo', { method: 'GET' });
            } catch (_) {
                return items;
            }
        }
        return items;
    },

    // 3. VALIDACIÓN DE REFERENCIAS
    async validarReferencia(idProducto, idServicio, referencia) {
        return this.request('/pagos/validar-referencia', {
            method: 'POST',
            body: JSON.stringify({
                idProducto: Number(idProducto),
                idServicio: idServicio ? Number(idServicio) : null,
                referencia: referencia.trim()
            })
        });
    },

    // 4. DOBLE FACTOR 2FA & PROCESAMIENTO DE PAGO
    async solicitar2FA(idCliente, numCuenta, correo) {
        return this.request('/pagos/solicitar-2fa', {
            method: 'POST',
            body: JSON.stringify({
                idCliente: idCliente ? Number(idCliente) : null,
                numCuenta: numCuenta || null,
                correo: correo || null
            })
        });
    },

    async obtenerConfiguracion2FA(clienteId, correo) {
        const params = new URLSearchParams();
        if (clienteId) params.append('clienteId', clienteId);
        if (correo) params.append('correo', correo);
        return this.request(`/pagos/configuracion-2fa?${params.toString()}`, {
            method: 'GET'
        });
    },

    async procesarPago(pagoData) {
        return this.request('/pagos', {
            method: 'POST',
            body: JSON.stringify(pagoData)
        });
    },

    // 5. HISTORIAL DE TRANSACCIONES
    async obtenerHistorial(clienteId, numeroCuenta) {
        const params = new URLSearchParams();
        if (clienteId) params.append('clienteId', clienteId);
        if (numeroCuenta) params.append('numeroCuenta', numeroCuenta);
        const query = params.toString() ? `?${params.toString()}` : '';
        return this.request(`/pagos/historial${query}`, {
            method: 'GET'
        });
    },

    async obtenerDetalleTransaccion(folio) {
        return this.request(`/pagos/historial/${encodeURIComponent(folio)}`, {
            method: 'GET'
        });
    },

    // 6. RECUPERACIÓN DE CONTRASEÑA CON 2FA (GOOGLE AUTHENTICATOR / OTP)
    async solicitarRecuperacionPassword(correo) {
        return this.request('/auth/recuperar-password/solicitar', {
            method: 'POST',
            body: JSON.stringify({
                correo: correo ? correo.trim() : ''
            })
        });
    },

    async verificar2FARecuperacion(correo, codigo) {
        return this.request('/auth/recuperar-password/verificar', {
            method: 'POST',
            body: JSON.stringify({
                correo: correo ? correo.trim() : '',
                codigo: codigo ? codigo.trim() : ''
            })
        });
    },

    async cambiarPasswordRecuperacion(correo, tokenRecuperacion, nuevaPassword) {
        return this.request('/auth/recuperar-password/cambiar', {
            method: 'POST',
            body: JSON.stringify({
                correo: correo ? correo.trim() : '',
                tokenRecuperacion: tokenRecuperacion ? tokenRecuperacion.trim() : '',
                nuevaPassword: nuevaPassword ? nuevaPassword.trim() : ''
            })
        });
    },

    // 7. RECARGA DE SALDO Y TARJETAS GUARDADAS
    async recargarSaldo(numeroCuenta, payload) {
        return this.request(`/cuentas/${encodeURIComponent(numeroCuenta)}/recargar`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async listarTarjetas(numeroCuenta) {
        return this.request(`/cuentas/${encodeURIComponent(numeroCuenta)}/tarjetas`, {
            method: 'GET'
        });
    },

    async guardarTarjeta(numeroCuenta, payload) {
        return this.request(`/cuentas/${encodeURIComponent(numeroCuenta)}/tarjetas`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async eliminarTarjeta(numeroCuenta, tarjetaId) {
        return this.request(`/cuentas/${encodeURIComponent(numeroCuenta)}/tarjetas/${encodeURIComponent(tarjetaId)}`, {
            method: 'DELETE'
        });
    }
};

window.ApiService = ApiService;
window.ApiConfig = ApiConfig;

