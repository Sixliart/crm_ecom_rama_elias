-- ============================================================================
-- V13: ASIGNAR PERMISOS OPERACIONALES BASE A ROLE_CAJERO
-- ============================================================================
-- Asigna permisos operativos básicos de mostrador y ventas a ROLE_CAJERO:
-- Dashboard, Catálogo, Stock, Ver Pedidos y Crear Pedidos.

INSERT INTO rol_permiso (rol_id, permiso_id)
SELECT r.id, p.id
FROM rol r
CROSS JOIN permiso p
WHERE r.nombre = 'ROLE_CAJERO'
  AND p.codigo IN (
    'dashboard.view',
    'catalog.view',
    'stock.view',
    'orders.view',
    'orders.create'
  )
ON CONFLICT DO NOTHING;
