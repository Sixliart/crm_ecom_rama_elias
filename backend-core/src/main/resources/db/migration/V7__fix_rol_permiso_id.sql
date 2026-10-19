-- ============================================================================
-- MIGRACIÓN V7: AGREGAR COLUMNA ID A TABLA ROL_PERMISO
-- ============================================================================

-- 1. Eliminar la clave primaria compuesta existente
ALTER TABLE rol_permiso
DROP CONSTRAINT rol_permiso_pkey;

-- 2. Agregar columna id bigserial como nueva clave primaria
ALTER TABLE rol_permiso
ADD COLUMN id BIGSERIAL PRIMARY KEY;

-- 3. Recrear la restricción única para (rol_id, permiso_id) para evitar duplicados
ALTER TABLE rol_permiso
ADD CONSTRAINT rol_permiso_rol_id_permiso_id_key UNIQUE (rol_id, permiso_id);
