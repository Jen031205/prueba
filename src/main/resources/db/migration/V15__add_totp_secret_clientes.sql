-- V15: Agregar columna totp_secret para soporte de Google Authenticator (TOTP)
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS totp_secret VARCHAR(64);
