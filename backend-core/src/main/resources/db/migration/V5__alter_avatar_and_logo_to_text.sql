-- ============================================================================
-- V5: Ampliar columnas de imágenes a tipo TEXT para almacenamiento en Base64
-- ============================================================================

-- Permitir almacenar imágenes en Base64 directamente sin restricción de 255 caracteres
ALTER TABLE tenant
    ALTER COLUMN logo_url TYPE TEXT;

ALTER TABLE usuario
    ALTER COLUMN avatar_url TYPE TEXT;
