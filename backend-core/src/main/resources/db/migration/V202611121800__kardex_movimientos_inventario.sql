-- ============================================================================
-- V202611121800: KARDEX Y MOVIMIENTOS HISTÓRICOS DE INVENTARIO
-- ============================================================================

CREATE TABLE IF NOT EXISTS movimiento_inventario (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE RESTRICT,
    sucursal_id INTEGER NOT NULL REFERENCES sucursal(id) ON DELETE RESTRICT,
    variante_producto_id UUID NOT NULL REFERENCES variante_producto(id) ON DELETE RESTRICT,
    usuario_id UUID NULL REFERENCES usuario(id) ON DELETE SET NULL,
    tipo_movimiento VARCHAR(30) NOT NULL,
    cantidad INTEGER NOT NULL CHECK (cantidad > 0),
    stock_anterior INTEGER NOT NULL,
    stock_nuevo INTEGER NOT NULL,
    referencia_documento VARCHAR(100) NULL,
    motivo VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Índices compuestos para trazabilidad y consultas de alta concurrencia
CREATE INDEX IF NOT EXISTS idx_mov_inv_tenant_fecha 
    ON movimiento_inventario(tenant_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_mov_inv_variante 
    ON movimiento_inventario(tenant_id, variante_producto_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_mov_inv_sucursal 
    ON movimiento_inventario(tenant_id, sucursal_id, created_at DESC);

