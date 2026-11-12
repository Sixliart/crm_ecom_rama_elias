-- ============================================================================
-- V202611121700: BLINDAJE DE COSTOS, VARIANTES, SNAPSHOTS Y PAGOS (M4 + M5)
-- ============================================================================

-- 1. COLUMNAS DE COSTO Y PROVEEDOR EN VARIANTE_PRODUCTO
ALTER TABLE variante_producto
    ADD COLUMN IF NOT EXISTS costo NUMERIC(12,2) NOT NULL DEFAULT 0.00 CHECK (costo >= 0);

ALTER TABLE variante_producto
    ADD COLUMN IF NOT EXISTS proveedor_referencia VARCHAR(120) NULL;

-- 2. SNAPSHOT DE COSTO EN DETALLE DE PEDIDO
ALTER TABLE pedido_detalle
    ADD COLUMN IF NOT EXISTS costo_unitario_snapshot NUMERIC(12,2) NOT NULL DEFAULT 0.00;

-- 3. BACKFILL DEFENSIVO DE COSTOS EN VARIANTES
UPDATE variante_producto
SET costo = ROUND(precio * 0.65, 2)
WHERE costo = 0.00;

-- Backfill de costo unitario snapshot en detalles de pedidos históricos
UPDATE pedido_detalle pd
SET costo_unitario_snapshot = COALESCE(vp.costo, ROUND(pd.precio_unitario * 0.65, 2))
FROM variante_producto vp
WHERE pd.variante_id = vp.id
  AND pd.costo_unitario_snapshot = 0.00;

-- 4. INSERTAR PAGOS FALTANTES PARA PEDIDOS COMPLETADOS EXISTENTES
INSERT INTO pago (id, tenant_id, pedido_id, metodo_pago, transaccion_id, monto, estado, created_at)
SELECT
    gen_random_uuid(),
    p.tenant_id,
    p.id,
    COALESCE(NULLIF(p.metodo_pago, ''), 'EFECTIVO'),
    'POS-' || p.numero_pedido,
    p.total,
    'APROBADO',
    p.created_at
FROM pedido p
WHERE p.estado = 'COMPLETADO'
  AND NOT EXISTS (
      SELECT 1 FROM pago pag WHERE pag.pedido_id = p.id
  );

