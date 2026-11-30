# GestoPago - Frontend Omnicanal

Esta carpeta contiene las dos interfaces de usuario independientes del proyecto, ambas compartiendo el 100% de la funcionalidad, diseño intuitivo y consumo de las APIs de GestoPago:

---

## 📁 Estructura

1. **[`web/`](./web)**:
   - Aplicación Web SPA desarrollada con HTML5, Tailwind CSS y JavaScript ES6 modular.
   - Diseño responsivo adaptable a celulares, tablets y monitores.
   - Ejecución rápida: Abrir `frontend/web/index.html` o con `python -m http.server 3000`.

2. **[`mobile/`](./mobile)**:
   - Aplicación Móvil nativa desarrollada en **Flutter y Dart** con **Material Design 3**.
   - Optimización para pantallas táctiles, teclado numérico, hojas inferiores (BottomSheets) y temporizador de seguridad de 5 minutos.
   - Ejecución: `cd frontend/mobile && flutter run -d chrome` (o en emulador/teléfono Android con `flutter run`).
