-- ============================================================================
-- V202611160400: CUENTA DE CLIENTE TIENDA PÚBLICA Y TRAZABILIDAD DE PEDIDOS
-- ============================================================================

-- 1. Modificaciones a la tabla cliente para soporte de autenticación y portal
ALTER TABLE cliente ALTER COLUMN ci_nit DROP NOT NULL;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255) NULL;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS direccion TEXT NULL;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS intentos_fallidos INT NOT NULL DEFAULT 0;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS bloqueado_hasta TIMESTAMP NULL;

-- 2. Restricción de unicidad por (tenant_id, email en minúsculas)
CREATE UNIQUE INDEX IF NOT EXISTS uk_cliente_tenant_email 
ON cliente(tenant_id, LOWER(email)) 
WHERE email IS NOT NULL AND email <> '';

-- 3. Tabla para auditoría e historial cronológico de cambios de estado del pedido
CREATE TABLE IF NOT EXISTS pedido_historial_estado (
    id BIGSERIAL PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    pedido_id UUID NOT NULL REFERENCES pedido(id) ON DELETE CASCADE,
    estado VARCHAR(50) NOT NULL,
    descripcion TEXT NULL,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_historial_pedido ON pedido_historial_estado(pedido_id);
CREATE INDEX IF NOT EXISTS idx_historial_tenant ON pedido_historial_estado(tenant_id);
CREATE INDEX IF NOT EXISTS idx_historial_fecha ON pedido_historial_estado(fecha);

