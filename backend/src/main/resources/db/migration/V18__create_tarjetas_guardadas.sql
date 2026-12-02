CREATE TABLE IF NOT EXISTS tarjetas_guardadas (
    id BIGSERIAL PRIMARY KEY,
    cliente_id BIGINT NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    numero_cuenta VARCHAR(16) NOT NULL,
    ultimos_4 VARCHAR(4) NOT NULL,
    marca VARCHAR(20) NOT NULL,
    nombre_titular VARCHAR(120) NOT NULL,
    fecha_vencimiento VARCHAR(5) NOT NULL,
    alias VARCHAR(60),
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tarjetas_guardadas_cuenta ON tarjetas_guardadas(numero_cuenta);
CREATE INDEX IF NOT EXISTS idx_tarjetas_guardadas_cliente ON tarjetas_guardadas(cliente_id);
