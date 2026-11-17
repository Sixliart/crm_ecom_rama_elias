-- ============================================================================
-- V202611160200: TABLA DE AUDITORIA DE IMPORTACION MASIVA MULTI-TENANT
-- ============================================================================

CREATE TABLE IF NOT EXISTS importacion_auditoria (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    usuario_id UUID REFERENCES usuario(id) ON DELETE SET NULL,
    nombre_archivo VARCHAR(255) NOT NULL,
    tamano_bytes BIGINT NOT NULL,
    modo VARCHAR(50) NOT NULL, -- AGREGAR / REEMPLAZAR
    resultado VARCHAR(50) NOT NULL, -- EXITOSA / FALLIDA
    total_filas INT NOT NULL DEFAULT 0,
    resumen_detalle TEXT,
    fecha_hora TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_importacion_auditoria_tenant ON importacion_auditoria(tenant_id, fecha_hora DESC);

-- Permiso para gestionar importaciones masivas
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('import.manage', 'Importar Datos Masivos', 'Permite validar e importar datos desde archivos CSV masivos')
ON CONFLICT (codigo) DO NOTHING;

-- Asignar permiso a ROLE_ADMIN_EMPRESA
INSERT INTO rol_permiso (rol_id, permiso_id)
SELECT r.id, p.id
FROM rol r
CROSS JOIN permiso p
WHERE r.nombre = 'ROLE_ADMIN_EMPRESA' AND p.codigo = 'import.manage'
ON CONFLICT DO NOTHING;

