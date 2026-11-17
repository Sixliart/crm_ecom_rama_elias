-- Migración: Sincronizar registros de stock_sucursal para todas las sucursales activas de cada tenant
-- Garantiza que cada variante cuente con su registro correspondiente en cada sucursal existente.

INSERT INTO stock_sucursal (tenant_id, sucursal_id, variante_producto_id, stock_fisico, stock_reservado, stock_minimo, created_at, updated_at)
SELECT v.tenant_id, s.id, v.id, 0, 0, 5, NOW(), NOW()
FROM variante_producto v
JOIN sucursal s ON s.tenant_id = v.tenant_id AND s.activo = true
LEFT JOIN stock_sucursal ss ON ss.sucursal_id = s.id AND ss.variante_producto_id = v.id
WHERE ss.id IS NULL;
