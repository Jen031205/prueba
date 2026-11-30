# Documento Técnico de Arquitectura y Servicios – Plataforma GestoPago

**Proyecto**: Desarrollo de una Plataforma de Pagos de Servicios – GestoPago  
**Versión**: 1.0.0  
**Fecha**: Noviembre 2026  

---

## 1. Resumen Ejecutivo
El proyecto consiste en el desarrollo de una solución integral omnicanal para el pago y consulta de servicios públicos y privados mediante el consumo de las APIs oficiales de GestoPago. Se implementaron dos interfaces de usuario independientes con paridad funcional total (100%):
1. **Frontend Web**: Desarrollado como Single Page Application (SPA) responsiva con Tailwind CSS y Vanilla JS modular en `frontend/web/`.
2. **Aplicación Móvil**: Desarrollada en **Flutter y Dart** con directrices de **Material Design 3** en `frontend/mobile/` (y `mobile/`), compatible con Android, Web y Desktop.
3. **Backend REST**: Desarrollado en **Spring Boot 3 / Java 21** en `backend/`.

---

## 2. Organización del Repositorio

El proyecto se encuentra organizado en dos carpetas principales (**front** y **back**):

```
prueba/
├── backend/                       # CARPETA BACKEND
│   ├── src/                       # Código fuente Spring Boot 3 / Java 21
│   │   ├── main/                  # APIs, Entidades, Servicios y Controladores
│   │   └── test/                  # Suite de pruebas unitarias (Cobertura JaCoCo > 81%)
│   ├── gradle/
│   ├── build.gradle
│   ├── settings.gradle
│   ├── gradlew
│   └── gradlew.bat
│
├── frontend/                      # CARPETA FRONTEND (OMNICANAL)
│   ├── web/                       # Aplicación Web Responsiva (HTML5, Tailwind CSS, ES6)
│   │   ├── index.html
│   │   ├── css/
│   │   │   └── styles.css
│   │   └── js/
│   │       ├── api.js             # Cliente HTTP REST
│   │       ├── auth.js            # Manejo de sesiones y temporizador de 5 min
│   │       └── app.js             # Lógica de catálogo, validación y pagos
│   │
│   └── mobile/                    # Aplicación Móvil Nativa (Flutter & Dart - Material 3)
│       ├── lib/
│       │   ├── main.dart
│       │   ├── models/            # DTOs de usuario, catálogo, validación, pago e historial
│       │   ├── services/          # Servicios HTTP de autenticación, catálogo, 2FA y pagos
│       │   └── screens/           # Pantallas M3: Login, Catálogo, Detalle Pago, Historial
│       ├── android/               # Configuración Android con permisos de INTERNET
│       └── pubspec.yaml
│
├── Dockerfile                     # Configuración de compilación y despliegue en Render
└── DOCUMENTO_TECNICO.md           # Este documento técnico
```

---

## 3. Arquitectura del Sistema

```
+-------------------------------------------------------------------------+
|                              CLIENTES                                   |
|  +-----------------------------+       +-----------------------------+  |
|  |     Frontend Web (SPA)      |       |  App Móvil (Flutter / Dart) |  |
|  |       frontend/web          |       |       frontend/mobile       |  |
|  +--------------+--------------+       +--------------+--------------+  |
+-----------------|-------------------------------------|-----------------+
                  | (HTTPS / REST JSON)                 | (HTTPS / REST JSON)
                  +------------------+------------------+
                                     |
+------------------------------------v------------------------------------+
|                      BACKEND SPRING BOOT (backend/)                     |
|  +-------------------------------------------------------------------+  |
|  |  CORS & Security Filter / Token Bearer Inactivity (5 minutos)     |  |
|  +-------------------------------------------------------------------+  |
|  |  Controladores REST:                                              |  |
|  |   - AuthController (/auth)                                        |  |
|  |   - PagoController (/pagos)                                       |  |
|  |   - ClienteController (/clientes)                                 |  |
|  |   - CuentaController (/cuentas)                                   |  |
|  +-------------------------------------------------------------------+  |
|  |  Servicios de Negocio:                                            |  |
|  |   - AuthService (Login, Hash BCrypt, Inactividad BD)              |  |
|  |   - PagoService (Catálogo, Validación Ref, 2FA OTP, Idempotencia) |  |
|  |   - CifradoService (TripleDES / AES / UPC / Timestamp)            |  |
|  |   - DobleAutenticacionService (Envío de OTP y Comprobantes Brevo) |  |
|  +-------------------+--------------------------------+--------------+  |
+----------------------|--------------------------------|-----------------+
                       |                                |
                       v                                v
+-------------------------------+   +------------------------------------+
|    Base de Datos PostgreSQL   |   |   Servicios Externos / Proveedor   |
|   - usuarios                  |   |   - GestoPago / PuntoRed           |
|   - clientes & cuentas        |   |     (auth.do, sendTx.do)           |
|   - productos (catálogo)      |   |   - Brevo API                      |
|   - transacciones_pagos       |   |     (Notificaciones OTP y Recibos) |
+-------------------------------+   +------------------------------------+
```

---

## 4. Endpoints de la API REST

| Método | Endpoint | Descripción |
|---|---|---|
| `POST` | `/auth/login` | Inicio de sesión y generación de token con expiración de 5 min |
| `POST` | `/auth/registro` | Registro de nuevos usuarios |
| `GET` | `/auth/validar-sesion` | Valida vigencia del token y reinicia el temporizador de inactividad |
| `POST` | `/auth/logout` | Cierre de sesión e invalidación del token |
| `GET` | `/pagos/catalogo` | Catálogo enriquecido con categorías, precios y logos oficiales |
| `POST` | `/pagos/validar-referencia` | Validación en tiempo real del formato de referencia según el servicio |
| `POST` | `/pagos/solicitar-2fa` | Envío de código OTP de 6 dígitos al correo del cliente |
| `POST` | `/pagos` | Procesamiento del pago con validación 2FA, idempotencia y GestoPago |
| `GET` | `/pagos/historial` | Historial de pagos por cliente o cuenta bancaria |
| `GET` | `/pagos/historial/{folio}` | Consulta detallada de una transacción específica |

---

## 5. Instrucciones de Ejecución

### 5.1 Ejecutar el Backend
```bash
cd backend
./gradlew bootRun
```
*Disponible en `http://localhost:8080` (o usa el backend en la nube en `https://prueba-d9bn.onrender.com`).*

### 5.2 Ejecutar la App Móvil Flutter
```bash
cd frontend/mobile
flutter run -d chrome
# o para emulador Android: flutter run
```

### 5.3 Ejecutar el Frontend Web
```bash
cd frontend/web
python -m http.server 3000
```
*Abre `http://localhost:3000` en tu navegador.*

