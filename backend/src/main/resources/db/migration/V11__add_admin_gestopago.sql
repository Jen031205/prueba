INSERT INTO usuarios (correo, password, nombre, activo)
VALUES ('admin@gestopago.com', 'Admin123*', 'Administrador GestoPago', TRUE)
ON CONFLICT (correo) DO NOTHING;

