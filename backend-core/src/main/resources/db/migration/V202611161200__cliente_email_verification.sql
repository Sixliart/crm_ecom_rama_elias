-- ==============================================================================
-- Migración V202611161100: Verificación de Correo Electrónico para Clientes de Tienda
-- ==============================================================================

-- 1. Agregar columna email_verificado en la tabla cliente
ALTER TABLE cliente 
ADD COLUMN IF NOT EXISTS email_verificado BOOLEAN NOT NULL DEFAULT true;

-- 2. Permitir que usuario_id sea nulo en token_verificacion_email para admitir clientes
ALTER TABLE token_verificacion_email 
ALTER COLUMN usuario_id DROP NOT NULL;

-- 3. Agregar cliente_id en token_verificacion_email
ALTER TABLE token_verificacion_email 
ADD COLUMN IF NOT EXISTS cliente_id UUID REFERENCES cliente(id) ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS idx_token_verif_cliente ON token_verificacion_email(cliente_id);
