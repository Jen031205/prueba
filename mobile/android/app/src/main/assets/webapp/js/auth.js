/**
 * Auth Manager para Frontend Web GestoPago
 * Control de sesión puramente en memoria y temporizador de inactividad de 5 minutos
 * Principios de seguridad: Almacenamiento seguro en memoria, no persistencia en recarga
 * (al recargar la página siempre exige iniciar sesión de nuevo), prevención de fuga en DevTools.
 */

(function() {
    let _inMemoryToken = null;
    let _inMemoryUser = null;
    const SESS_KEY = '_gp_sec_auth_';

    function _cleanStorage() {
        try {
            sessionStorage.removeItem(SESS_KEY);
            localStorage.removeItem('gestopago_token');
            localStorage.removeItem('gestopago_user');
        } catch (_) {}
    }

    const AuthManager = {
        remainingSeconds: 300,
        timerInterval: null,

        init() {
            // Limpiar cualquier residuo de almacenamiento para que al recargar siempre pida iniciar sesión
            _cleanStorage();
            _inMemoryToken = null;
            _inMemoryUser = null;
            this.showAuthView();
        },

        getToken() {
            return _inMemoryToken;
        },

        getUser() {
            return _inMemoryUser;
        },

        isProfileCompleted() {
            return !!(_inMemoryUser && _inMemoryUser.perfilCompleto);
        },

        setProfileCompleted(completed) {
            if (_inMemoryUser) {
                _inMemoryUser.perfilCompleto = !!completed;
            }
            if (window.AppUI && window.AppUI.updateProfileBanner) {
                window.AppUI.updateProfileBanner();
            }
        },

        setUser(user, token) {
            _inMemoryToken = token;
            _inMemoryUser = user;
            _cleanStorage();

            this.startInactivityTimer();
            this.renderUserBadge();
            this.showAppView();
        },

        startInactivityTimer() {
            clearInterval(this.timerInterval);
            this.remainingSeconds = 300; // 5 minutos de inactividad exactos (300 segundos)

            const hideWarningModal = () => {
                const warningModal = document.getElementById('modal-session-warning');
                if (warningModal && !warningModal.classList.contains('hidden')) {
                    warningModal.classList.add('hidden');
                }
            };
            hideWarningModal();

            // Registrar listeners de inactividad: cualquier interacción del usuario reinicia la cuenta a 5 minutos
            if (!this._activityListenersBound) {
                this._activityListenersBound = true;
                const events = ['mousedown', 'mousemove', 'keydown', 'scroll', 'touchstart'];
                let lastActivity = Date.now();
                const resetActivity = () => {
                    const now = Date.now();
                    // Limitar a máximo un reinicio por segundo para no afectar rendimiento
                    if (now - lastActivity > 1000) {
                        lastActivity = now;
                        if (this.getToken()) {
                            this.remainingSeconds = 300;
                            hideWarningModal();
                        }
                    }
                };
                events.forEach(ev => window.addEventListener(ev, resetActivity, { passive: true }));
            }

            this.timerInterval = setInterval(() => {
                if (this.remainingSeconds > 0) {
                    this.remainingSeconds--;
                    // Alerta preventiva emergente cuando falten 60 segundos
                    if (this.remainingSeconds <= 60 && this.remainingSeconds > 0) {
                        const warningModal = document.getElementById('modal-session-warning');
                        const countEl = document.getElementById('warning-countdown-seconds');
                        if (warningModal) warningModal.classList.remove('hidden');
                        if (countEl) {
                            const mins = Math.floor(this.remainingSeconds / 60);
                            const secs = this.remainingSeconds % 60;
                            countEl.innerText = `${mins}:${secs < 10 ? '0' : ''}${secs}`;
                        }
                    } else if (this.remainingSeconds > 60) {
                        hideWarningModal();
                    }
                } else {
                    hideWarningModal();
                    this.handleSessionExpired();
                }
            }, 1000);
        },

        async renewSession() {
            const token = this.getToken();
            if (!token) return;

            // Reset local counter IMMEDIATELY so the UI responds at once
            this.remainingSeconds = 300;
            const warningModal = document.getElementById('modal-session-warning');
            if (warningModal) warningModal.classList.add('hidden');
            if (window.AppUI && window.AppUI.showToast) {
                AppUI.showToast('✦ Sesión mantenida activa por 5 minutos más', 'success');
            }

            // Try to validate with backend in background — a failure does NOT expire the session
            // (token may still be valid; network glitch should not log the user out)
            try {
                await ApiService.validarSesion(token);
            } catch (err) {
                // Log quietly — do not force logout on a background validation error
                console.warn('[AuthManager] renewSession: background validation failed (non-fatal):', err?.message || err);
            }
        },

        updateTimerDisplay() {
            // El temporizador de 5 minutos corre en segundo plano por inactividad y NO se muestra en pantalla según requerimiento
            const timerBadge = document.getElementById('session-timer-badge');
            if (timerBadge) {
                timerBadge.classList.add('hidden');
                timerBadge.innerText = '';
            }
        },

        handleSessionExpired() {
            clearInterval(this.timerInterval);
            _inMemoryToken = null;
            _inMemoryUser = null;
            _cleanStorage();
            alert('Tu sesión ha expirado tras 5 minutos de inactividad según los estándares de seguridad de GestoPago. Por favor inicia sesión nuevamente.');
            window.location.reload();
        },

        async logout() {
            const token = this.getToken();
            if (token) {
                try {
                    await ApiService.logout(token);
                } catch (_) {}
            }
            clearInterval(this.timerInterval);
            _inMemoryToken = null;
            _inMemoryUser = null;
            _cleanStorage();
            window.location.reload();
        },

        renderUserBadge() {
            const user = this.getUser();
            const userBadge = document.getElementById('nav-user-info');
            if (userBadge && user) {
                const displayName = user.nombre || user.correo;
                const cuentaMasked = user.numeroCuenta && user.numeroCuenta.length >= 4
                    ? `•••• ${user.numeroCuenta.slice(-4)}`
                    : '';

                userBadge.innerHTML = `
                    <div onclick="AppUI.openProfileModal()" class="cursor-pointer flex items-center space-x-2 px-3 py-1 rounded-full bg-white/75 border border-purple-200/70 shadow-sm hover:border-purple-300 transition-colors" title="Ver / Editar Mi Perfil">
                        <span class="inline-flex items-center justify-center w-6 h-6 rounded-full bg-gradient-to-br from-violet-400 to-fuchsia-400 text-white font-bold text-[11px] shadow-sm">
                            ${(displayName || 'U').charAt(0).toUpperCase()}
                        </span>
                        <div class="text-left leading-tight pr-1">
                            <span class="font-bold text-slate-800 block text-xs leading-none">${displayName}</span>
                            ${cuentaMasked ? `<span class="text-[10px] text-purple-600/90 font-mono block font-bold leading-none mt-0.5">Cta: ${cuentaMasked}</span>` : ''}
                        </div>
                    </div>
                `;
            }
        },

        showAuthView() {
            document.getElementById('view-auth')?.classList.remove('hidden');
            document.getElementById('view-app')?.classList.add('hidden');
            document.getElementById('nav-authenticated')?.classList.add('hidden');
        },

        showAppView() {
            document.getElementById('view-auth')?.classList.add('hidden');
            document.getElementById('view-app')?.classList.remove('hidden');
            document.getElementById('nav-authenticated')?.classList.remove('hidden');
            if (window.AppUI) {
                AppUI.loadCatalog();
                if (AppUI.checkProfileStatus) {
                    AppUI.checkProfileStatus();
                }
            }
        }
    };

    // Asegurar limpieza total en evento de recarga o descarga de ventana
    window.addEventListener('beforeunload', () => {
        _cleanStorage();
        _inMemoryToken = null;
        _inMemoryUser = null;
    });

    window.AuthManager = AuthManager;
})();
