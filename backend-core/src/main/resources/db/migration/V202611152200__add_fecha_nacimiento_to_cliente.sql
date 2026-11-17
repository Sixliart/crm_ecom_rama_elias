-- Migración: Agregar fecha_nacimiento a tabla cliente para analítica y segmentación
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS fecha_nacimiento DATE;

-- Índice para optimizar búsquedas por tenant y fecha de nacimiento / cumpleaños
CREATE INDEX IF NOT EXISTS idx_cliente_fecha_nacimiento ON cliente (tenant_id, fecha_nacimiento);

