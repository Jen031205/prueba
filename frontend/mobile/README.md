# GestoPago Mobile - Aplicación Flutter & Dart

Aplicación móvil oficial de **GestoPago - Plataforma de Pagos de Servicios**, desarrollada en **Flutter** y **Dart** con **Material Design 3**.

---

## 🚀 Características Principales

1. **Autenticación Compartida**:
   - Inicio de sesión y registro de usuarios utilizando los mismos endpoints y credenciales que la plataforma Web (`/auth/login`, `/auth/registro`).
   - Control de sesión de 5 minutos por inactividad con temporizador en tiempo real visible en el AppBar.
   - Cierre de sesión manual (`/auth/logout`) o automático por vencimiento.
   - Configuración dinámica de la URL del backend desde el ícono de tuerca en la pantalla de inicio de sesión (`http://10.0.2.2:8080`, `http://localhost:8080`, o URL en producción).

2. **Catálogo Dinámico de Servicios**:
   - Consumo de `/pagos/catalogo`.
   - Logotipos oficiales de proveedores (Telcel, Movistar, AT&T, CFE, Telmex, Sky, etc.).
   - Filtros dinámicos por categorías (Recargas Telefónicas, Luz y Energía, Telefonía e Internet, Televisión de Paga, Agua y Gas).
   - Búsqueda interactiva en tiempo real.

3. **Consulta y Validación de Referencias**:
   - Validación en tiempo real consumiendo `POST /pagos/validar-referencia`.
   - Reglas específicas por servicio (Telcel 10 dígitos, CFE 14-30 dígitos, Telmex 10 ó 14-20 dígitos, Sky 12 dígitos).
   - **Bloqueo preventivo**: El botón de confirmación de pago permanece estrictamente deshabilitado hasta que la referencia es validada con éxito por el servicio.

4. **Confirmación y Procesamiento de Pagos con 2FA**:
   - Resumen detallado de la operación antes de pagar.
   - Doble Factor de Autenticación (2FA): Consumo de `POST /pagos/solicitar-2fa` para envío de código OTP al correo registrado.
   - Procesamiento seguro consumiendo `POST /pagos`.
   - Emisión de comprobante digital de pago con folio de operación (`TX-...`), nuevo saldo y fecha/hora.
   - Manejo diferenciado de operaciones Exitosas, Rechazadas y Pendientes de Conciliación.

5. **Historial de Pagos y Detalle de Transacciones**:
   - Consumo de `GET /pagos/historial`.
   - Lista con estado visual (badges verde/rojo/amarillo), logotipos de proveedor y montos.
   - Modal con desglose técnico completo (UPC, saldo anterior, nuevo saldo, folio, referencia y mensaje del proveedor).

---

## 🛠️ Ejecución de la Aplicación

### Requisitos
- Flutter SDK 3.47+ / Dart 3.13+
- Backend de Spring Boot corriendo en el puerto 8080 (o URL remota de Render)

### Comandos de Ejecución

1. **Instalar dependencias**:
   ```bash
   cd mobile
   flutter pub get
   ```

2. **Ejecutar pruebas unitarias / de widgets**:
   ```bash
   flutter test
   ```

3. **Ejecutar en Emulador Android**:
   ```bash
   flutter run
   ```
   *(En el emulador Android, la URL local por defecto mapeada es `http://10.0.2.2:8080`)*

4. **Ejecutar en Navegador Chrome (Web)**:
   ```bash
   flutter run -d chrome
   ```

5. **Ejecutar en Windows Desktop**:
   ```bash
   flutter run -d windows
   ```

### Ejecución por cable USB en un teléfono Android

1. Conecta el teléfono por USB y activa **Opciones de desarrollador** y **Depuración USB**.
2. Verifica la conexión con `flutter devices`.
3. Mantén el backend iniciado en el PC:
   ```powershell
   cd C:\Users\User\Desktop\prueba
   .\gradlew.bat bootRun
   ```
4. Ejecuta la app con la dirección LAN actual del PC:
   ```powershell
   cd C:\Users\User\Desktop\prueba\frontend\mobile
   flutter run -d <device-id> --dart-define=GESTOPAGO_BACKEND_URL=http://192.168.68.108:8080
   ```

### Generar el APK

```powershell
cd C:\Users\User\Desktop\prueba\frontend\mobile
flutter build apk --release --dart-define=GESTOPAGO_BACKEND_URL=http://192.168.68.108:8080
```

El archivo se genera en `build\app\outputs\flutter-apk\app-release.apk`.
