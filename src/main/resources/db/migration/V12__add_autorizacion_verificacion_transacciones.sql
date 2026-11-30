-- V12: Añadir número de autorización y número de verificación a transacciones_pagos
ALTER TABLE transacciones_pagos ADD COLUMN IF NOT EXISTS numero_autorizacion VARCHAR(50);
ALTER TABLE transacciones_pagos ADD COLUMN IF NOT EXISTS numero_verificacion VARCHAR(50);
