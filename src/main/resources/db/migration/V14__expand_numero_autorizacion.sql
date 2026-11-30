-- V14: Ampliar tamaño de columnas numero_autorizacion y numero_verificacion para almacenar respuestas de carrier/gestopago completas
ALTER TABLE transacciones_pagos ALTER COLUMN numero_autorizacion TYPE VARCHAR(255);
ALTER TABLE transacciones_pagos ALTER COLUMN numero_verificacion TYPE VARCHAR(255);
