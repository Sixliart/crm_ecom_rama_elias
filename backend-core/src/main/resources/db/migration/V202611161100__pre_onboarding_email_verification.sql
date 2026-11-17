-- ==============================================================================
-- Migración V202611161100: Verificación Previa de Correo Electrónico (Pre-Onboarding)
-- ==============================================================================

-- 1. Agregar columna email_verificado en la tabla usuario si no existe
ALTER TABLE usuario 
ADD COLUMN IF NOT EXISTS email_verificado BOOLEAN NOT NULL DEFAULT true;

-- 2. Crear tabla token_verificacion_email si no existe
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

-- 3. Crear tabla de verificación previa de correo antes del pago
CREATE TABLE IF NOT EXISTS pre_onboarding_verificacion_email (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(150) NOT NULL,
    codigo VARCHAR(10) NOT NULL,
    token VARCHAR(255) NOT NULL UNIQUE,
    subdominio VARCHAR(100),
    nombre_completo VARCHAR(200),
    verificado BOOLEAN NOT NULL DEFAULT false,
    fecha_expiracion TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_pre_onb_email ON pre_onboarding_verificacion_email(email);
CREATE INDEX IF NOT EXISTS idx_pre_onb_codigo ON pre_onboarding_verificacion_email(email, codigo);
CREATE INDEX IF NOT EXISTS idx_pre_onb_token ON pre_onboarding_verificacion_email(token);
