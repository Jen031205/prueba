# GestoPago - Backend REST API

Servidor de backend desarrollado en **Spring Boot 3** y **Java 21** para la plataforma de pagos de servicios GestoPago.

---

## 🚀 Tecnologías y Servicios

- **Spring Boot 3.3.3 / Java 21**
- **Spring Data JPA & Hibernate** (PostgreSQL)
- **OpenAPI / Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **Flyway**: Migraciones automáticas de base de datos
- **GestoPago / PuntoRed**: Consumo cifrado con TripleDES/AES
- **Brevo API**: Envío de códigos 2FA y comprobantes de pago por correo

---

## 🛠️ Ejecución Local

```bash
cd backend
./gradlew bootRun
```

### Pruebas Unitarias y Cobertura JaCoCo
```bash
./gradlew test jacocoTestReport
```
*(Cobertura de código: > 81%)*

