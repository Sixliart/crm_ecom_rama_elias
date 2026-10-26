-- ============================================================================
-- V202610251500: COMERCIO ELECTRÓNICO, CESTA DE COMPRA Y CHECKOUT CON RESERVA
-- ============================================================================

-- 1. AJUSTES A LA TABLA PEDIDO
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS fecha_expiracion_reserva TIMESTAMP NULL;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS canal_origen VARCHAR(20) NOT NULL DEFAULT 'WEB';
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS session_token VARCHAR(64) NULL;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS sucursal_origen_id INT NULL REFERENCES sucursal(id);

CREATE INDEX IF NOT EXISTS idx_pedido_reserva ON pedido(estado, fecha_expiracion_reserva);
CREATE INDEX IF NOT EXISTS idx_pedido_session ON pedido(tenant_id, session_token);

-- 2. TABLA CARRITO
CREATE TABLE IF NOT EXISTS carrito (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    usuario_id_cliente UUID NULL REFERENCES usuario(id) ON DELETE SET NULL,
    session_token VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_carrito_tenant_session UNIQUE (tenant_id, session_token)
);

-- 3. TABLA CARRITO_ITEM
CREATE TABLE IF NOT EXISTS carrito_item (
    id BIGSERIAL PRIMARY KEY,
    carrito_id UUID NOT NULL REFERENCES carrito(id) ON DELETE CASCADE,
    variante_producto_id UUID NOT NULL REFERENCES variante_producto(id) ON DELETE CASCADE,
    cantidad INT NOT NULL CHECK (cantidad > 0),
    precio_unitario NUMERIC(12,2) NOT NULL CHECK (precio_unitario >= 0),
    CONSTRAINT uk_carrito_variante UNIQUE (carrito_id, variante_producto_id)
);

-- 4. TABLA PAGO
CREATE TABLE IF NOT EXISTS pago (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE RESTRICT,
    pedido_id UUID NOT NULL REFERENCES pedido(id) ON DELETE CASCADE,
    metodo_pago VARCHAR(30) NOT NULL,
    transaccion_id VARCHAR(100) NULL,
    monto NUMERIC(12,2) NOT NULL CHECK (monto >= 0),
    estado VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE',
    comprobante_url TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 5. TABLA ENVIO
CREATE TABLE IF NOT EXISTS envio (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE RESTRICT,
    pedido_id UUID NOT NULL REFERENCES pedido(id) ON DELETE CASCADE,
    modalidad VARCHAR(30) NOT NULL,
    direccion_destino TEXT NULL,
    guia_tracking VARCHAR(80) NULL,
    estado_envio VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE',
    costo_envio NUMERIC(12,2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 6. ÍNDICES DE RENDIMIENTO MULTI-TENANT
CREATE INDEX IF NOT EXISTS idx_carrito_tenant ON carrito(tenant_id);
CREATE INDEX IF NOT EXISTS idx_carrito_session ON carrito(tenant_id, session_token);
CREATE INDEX IF NOT EXISTS idx_carrito_usuario ON carrito(tenant_id, usuario_id_cliente);

CREATE INDEX IF NOT EXISTS idx_carrito_item_carrito ON carrito_item(carrito_id);
CREATE INDEX IF NOT EXISTS idx_carrito_item_variante ON carrito_item(variante_producto_id);

CREATE INDEX IF NOT EXISTS idx_pago_tenant ON pago(tenant_id);
CREATE INDEX IF NOT EXISTS idx_pago_pedido ON pago(pedido_id);
CREATE INDEX IF NOT EXISTS idx_pago_estado ON pago(estado);

CREATE INDEX IF NOT EXISTS idx_envio_tenant ON envio(tenant_id);
CREATE INDEX IF NOT EXISTS idx_envio_pedido ON envio(pedido_id);
CREATE INDEX IF NOT EXISTS idx_envio_estado ON envio(estado_envio);

-- 7. SEED INICIAL DE STOCK SUCURSAL PARA VARIANTES EXISTENTES SIN STOCK
DO $$
DECLARE
    r_sucursal RECORD;
    r_variante RECORD;
BEGIN
    FOR r_sucursal IN SELECT id, tenant_id FROM sucursal WHERE activo = TRUE LOOP
        FOR r_variante IN SELECT id FROM variante_producto WHERE tenant_id = r_sucursal.tenant_id AND activo = TRUE LOOP
            IF NOT EXISTS (
                SELECT 1 FROM stock_sucursal 
                WHERE sucursal_id = r_sucursal.id AND variante_producto_id = r_variante.id
            ) THEN
                INSERT INTO stock_sucursal (tenant_id, sucursal_id, variante_producto_id, stock_fisico, stock_reservado, stock_minimo)
                VALUES (r_sucursal.tenant_id, r_sucursal.id, r_variante.id, 50, 0, 5);
            END IF;
        END LOOP;
    END LOOP;
END $$;
