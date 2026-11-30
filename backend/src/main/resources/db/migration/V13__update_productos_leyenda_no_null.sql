-- V13: Actualizar leyendas nulas en la tabla de productos para garantizar que ningún producto tenga leyenda NULL
UPDATE productos
SET leyenda = 'Para cualquier duda, aclaración o reclamo sobre su servicio ' || COALESCE(servicio, 'de catálogo') || ' (' || COALESCE(producto, '') || '), comuníquese directamente al centro de atención a clientes del proveedor o al soporte oficial de GestoPago al 800-GESTOPAGO.'
WHERE leyenda IS NULL OR TRIM(leyenda) = '' OR LOWER(TRIM(leyenda)) = 'null';
