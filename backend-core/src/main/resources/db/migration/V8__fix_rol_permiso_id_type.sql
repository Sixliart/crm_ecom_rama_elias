-- ============================================================================
-- MIGRACIÓN V8: CAMBIAR TIPO DE COLUMNA ID A BIGINT EN ROL_PERMISO
-- ============================================================================

-- 1. Cambiar el tipo de columna de INTEGER a BIGINT
ALTER TABLE rol_permiso
ALTER COLUMN id TYPE BIGINT USING id::BIGINT;

-- 2. Cambiar el tipo de la secuencia asociada a BIGINT
ALTER SEQUENCE rol_permiso_id_seq AS BIGINT;
