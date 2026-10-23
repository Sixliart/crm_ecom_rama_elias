-- ============================================================================
-- V12: ASIGNAR PERMISOS OPERACIONALES BASE A ROLE_VENDEDOR
-- ============================================================================
-- Asigna permisos esenciales para operación comercial al rol VENDEDOR:
-- Dashboard, CRM & Prospectos, Pipeline de Ventas, Catálogo/Stock y Pedidos.

INSERT INTO rol_permiso (rol_id, permiso_id)
SELECT r.id, p.id
FROM rol r
CROSS JOIN permiso p
WHERE r.nombre = 'ROLE_VENDEDOR'
  AND p.codigo IN (
    'dashboard.view',
    'crm_leads.view',
    'crm_leads.create',
    'crm_leads.edit',
    'pipeline.view',
    'pipeline.create',
    'pipeline.edit',
    'pipeline.move',
    'catalog.view',
    'stock.view',
    'orders.view',
    'orders.create',
    'orders.edit'
  )
ON CONFLICT DO NOTHING;

-- Asegurar que la secuencia de IDs de rol esté alineada con el ID máximo existente
SELECT setval(pg_get_serial_sequence('rol', 'id'), COALESCE(MAX(id), 1)) FROM rol;
