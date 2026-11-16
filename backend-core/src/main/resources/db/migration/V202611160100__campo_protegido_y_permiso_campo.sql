-- ============================================================================
-- V202611160100: PERMISOS A NIVEL DE CAMPO (FIELD-LEVEL PERMISSIONS)
-- ============================================================================

-- 1. Tabla de catálogo de campos protegidos
CREATE TABLE IF NOT EXISTS campo_protegido (
    clave VARCHAR(100) PRIMARY KEY,
    recurso VARCHAR(50) NOT NULL,
    etiqueta VARCHAR(100) NOT NULL,
    sensible BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Tabla de asignación de permisos por tenant y rol
CREATE TABLE IF NOT EXISTS permiso_campo (
    id BIGSERIAL PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    rol_id INT NOT NULL REFERENCES rol(id) ON DELETE CASCADE,
    clave_campo VARCHAR(100) NOT NULL REFERENCES campo_protegido(clave) ON DELETE CASCADE,
    nivel VARCHAR(20) NOT NULL CHECK (nivel IN ('OCULTO', 'LECTURA', 'EDICION')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_permiso_campo_tenant_rol_campo UNIQUE (tenant_id, rol_id, clave_campo)
);

CREATE INDEX IF NOT EXISTS idx_permiso_campo_tenant_rol ON permiso_campo(tenant_id, rol_id);

-- 3. Agregar columnas requeridas a tablas del dominio
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS salario NUMERIC(12,2) NULL;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS utilidad NUMERIC(12,2) NULL;

-- 4. Sembrado inicial del catálogo con los 5 campos objetivo
INSERT INTO campo_protegido (clave, recurso, etiqueta, sensible) VALUES
('producto.precioCosto', 'producto', 'Precio de Costo', TRUE),
('venta.utilidad', 'venta', 'Margen de Utilidad', TRUE),
('cliente.telefono', 'cliente', 'Teléfono', FALSE),
('cliente.email', 'cliente', 'Email', FALSE),
('empleado.salario', 'empleado', 'Salario', TRUE)
ON CONFLICT (clave) DO UPDATE SET
    recurso = EXCLUDED.recurso,
    etiqueta = EXCLUDED.etiqueta,
    sensible = EXCLUDED.sensible;

-- 5. Asignar por defecto permiso EDICION al rol ROLE_ADMIN_EMPRESA en tenants existentes
INSERT INTO permiso_campo (tenant_id, rol_id, clave_campo, nivel)
SELECT t.id, r.id, cp.clave, 'EDICION'
FROM tenant t
CROSS JOIN rol r
CROSS JOIN campo_protegido cp
WHERE r.nombre = 'ROLE_ADMIN_EMPRESA'
ON CONFLICT (tenant_id, rol_id, clave_campo) DO NOTHING;

