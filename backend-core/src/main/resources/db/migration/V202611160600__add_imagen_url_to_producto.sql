-- ============================================================================
-- V202611160600: Agregar columna imagen_url a la tabla producto
-- ============================================================================

ALTER TABLE producto ADD COLUMN IF NOT EXISTS imagen_url TEXT;
