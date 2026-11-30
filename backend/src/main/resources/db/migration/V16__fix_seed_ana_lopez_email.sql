-- Liberar el correo real si quedó asociado al cliente seed "Ana Maria Lopez Garcia" (V9),
-- para que cualquier registro real use exactamente el nombre ingresado por el usuario.
UPDATE clientes
SET correo_electronico = 'ana.lopez@banco.com'
WHERE curp = 'GALA900101MDFRNN09'
  AND LOWER(correo_electronico) = 'jenniferailin031205@gmail.com';

-- Eliminar usuario temporal auto-creado con nombre "Ana Lopez" si aún no fue registrado por el usuario real
DELETE FROM usuarios
WHERE LOWER(correo) = 'jenniferailin031205@gmail.com'
  AND nombre = 'Ana Lopez';
