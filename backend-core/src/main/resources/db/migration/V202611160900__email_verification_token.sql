-- ==============================================================================
-- Migración V202611160900: Verificación de Correo Electrónico para Administradores de Tenant
-- ==============================================================================

-- 1. Agregar columna email_verificado en la tabla usuario
-- Se inicializa en true por defecto para no invalidar las cuentas existentes
ALTER TABLE usuario 
ADD COLUMN IF NOT EXISTS email_verificado BOOLEAN NOT NULL DEFAULT true;

-- 2. Crear tabla de tokens de verificación de correo
CREATE TABLE IF NOT EXISTS token_verificacion_email (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    token VARCHAR(255) NOT NULL UNIQUE,
    usuario_id UUID NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    fecha_expiracion TIMESTAMP NOT NULL,
    usado BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_token_verif_token ON token_verificacion_email(token);
CREATE INDEX IF NOT EXISTS idx_token_verif_usuario ON token_verificacion_email(usuario_id);

