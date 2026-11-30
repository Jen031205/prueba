-- V10: Tabla de persistencia para el historial de transacciones de pagos de servicios

CREATE TABLE IF NOT EXISTS transacciones_pagos (
    id BIGSERIAL PRIMARY KEY,
    folio_transaccion VARCHAR(60) NOT NULL,
    numero_autorizacion VARCHAR(50),
    numero_verificacion VARCHAR(50),
    usuario_id BIGINT,
    cliente_id BIGINT,
    numero_cuenta VARCHAR(30) NOT NULL,
    id_servicio INTEGER,
    id_producto INTEGER NOT NULL,
    servicio VARCHAR(100),
    producto VARCHAR(255),
    monto NUMERIC(15, 2) NOT NULL,
    telefono VARCHAR(30),
    referencia VARCHAR(120) NOT NULL,
    estado VARCHAR(40) NOT NULL, -- 'EXITOSA', 'RECHAZADA', 'PENDIENTE_CONCILIACION'
    mensaje_resultado VARCHAR(255),
    fecha_hora VARCHAR(50),
    saldo_anterior NUMERIC(15, 2),
    nuevo_saldo NUMERIC(15, 2),
    upc VARCHAR(30),
    creado_en TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_transacciones_cliente_id ON transacciones_pagos(cliente_id);
CREATE INDEX IF NOT EXISTS idx_transacciones_usuario_id ON transacciones_pagos(usuario_id);
CREATE INDEX IF NOT EXISTS idx_transacciones_folio ON transacciones_pagos(folio_transaccion);

