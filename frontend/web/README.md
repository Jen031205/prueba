# GestoPago Frontend Web

Plataforma Web oficial de **GestoPago - Pagos de Servicios**, desarrollada como Single Page Application (SPA) responsiva con diseño moderno (Tailwind CSS) y JavaScript Vanilla modular.

---

## 🚀 Características

- 100% de paridad funcional con la aplicación móvil en Flutter.
- Autenticación con credenciales compartidas (`/auth/login`, `/auth/registro`).
- Control de inactividad de 5 minutos con badge contador y renovación con 1 clic.
- Catálogo interactivo de servicios con logotipos oficiales y filtros por categoría.
- Validación de referencias en tiempo real vía API REST con bloqueo de pago si es inválida.
- Confirmación de pago con resumen y 2FA OTP por correo electrónico.
- Comprobante digital imprimible con folio de transacción `TX-...`.
- Historial de transacciones con visualización detallada.

---

## 🛠️ Ejecución

Para servir la aplicación web localmente:

### Opción 1: Con Python
```bash
cd frontend
python -m http.server 3000
```
Luego abre `http://localhost:3000` en tu navegador.

### Opción 2: Con Node.js / npx
```bash
npx serve frontend
```

### Opción 3: Abrir directamente
Puedes abrir `frontend/index.html` directamente en Google Chrome o Microsoft Edge.

