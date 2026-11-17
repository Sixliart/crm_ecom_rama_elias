-- Sincronizar secuencias para tablas con inserts explícitos de IDs
SELECT setval('rol_id_seq', (SELECT COALESCE(MAX(id), 1) FROM rol), true);
SELECT setval('permiso_campo_id_seq', (SELECT COALESCE(MAX(id), 1) FROM permiso_campo), true);
SELECT setval('rol_permiso_id_seq', (SELECT COALESCE(MAX(id), 1) FROM rol_permiso), true);
SELECT setval('permiso_id_seq', (SELECT COALESCE(MAX(id), 1) FROM permiso), true);
SELECT setval('plan_saas_id_seq', (SELECT COALESCE(MAX(id), 1) FROM plan_saas), true);
SELECT setval('sucursal_id_seq', (SELECT COALESCE(MAX(id), 1) FROM sucursal), true);
SELECT setval('categoria_id_seq', (SELECT COALESCE(MAX(id), 1) FROM categoria), true);
SELECT setval('stock_sucursal_id_seq', (SELECT COALESCE(MAX(id), 1) FROM stock_sucursal), true);
SELECT setval('bitacora_auditoria_id_seq', (SELECT COALESCE(MAX(id), 1) FROM bitacora_auditoria), true);
SELECT setval('pedido_detalle_id_seq', (SELECT COALESCE(MAX(id), 1) FROM pedido_detalle), true);
SELECT setval('carrito_item_id_seq', (SELECT COALESCE(MAX(id), 1) FROM carrito_item), true);
SELECT setval('pedido_historial_estado_id_seq', (SELECT COALESCE(MAX(id), 1) FROM pedido_historial_estado), true);
