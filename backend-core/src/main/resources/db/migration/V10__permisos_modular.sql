-- ============================================================================
-- V10: PERMISOS MODULARES CON ACCIONES (READ/WRITE)
-- ============================================================================

-- Limpiar permisos existentes
DELETE FROM rol_permiso;
DELETE FROM permiso;

-- Insertar permisos agrupados por módulo con acciones

-- Módulo: Dashboard
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('dashboard.view', 'Ver Dashboard', 'Permite ver el dashboard principal y KPIs'),
('dashboard.edit', 'Editar Dashboard', 'Permite configurar el dashboard (widgets, layout)');

-- Módulo: CRM & Prospectos
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('crm_leads.view', 'Ver Leads', 'Permite ver la lista de prospectos/leads'),
('crm_leads.create', 'Crear Leads', 'Permite crear nuevos prospectos'),
('crm_leads.edit', 'Editar Leads', 'Permite editar información de prospectos'),
('crm_leads.delete', 'Eliminar Leads', 'Permite eliminar prospectos');

-- Módulo: Pipeline de Ventas
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('pipeline.view', 'Ver Pipeline', 'Permite ver el pipeline de oportunidades'),
('pipeline.create', 'Crear Oportunidad', 'Permite crear nuevas oportunidades'),
('pipeline.edit', 'Editar Oportunidad', 'Permite editar oportunidades'),
('pipeline.move', 'Mover Oportunidad', 'Permite mover oportunidades entre etapas'),
('pipeline.delete', 'Eliminar Oportunidad', 'Permite eliminar oportunidades');

-- Módulo: Catálogo & Stock
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('catalog.view', 'Ver Catálogo', 'Permite ver el catálogo de productos'),
('catalog.create', 'Crear Producto', 'Permite crear nuevos productos'),
('catalog.edit', 'Editar Producto', 'Permite editar productos'),
('catalog.delete', 'Eliminar Producto', 'Permite eliminar productos'),
('stock.view', 'Ver Stock', 'Permite ver niveles de inventario'),
('stock.edit', 'Editar Stock', 'Permite ajustar niveles de inventario');

-- Módulo: Ventas & Pedidos
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('orders.view', 'Ver Pedidos', 'Permite ver la lista de pedidos'),
('orders.create', 'Crear Pedido', 'Permite crear nuevos pedidos'),
('orders.edit', 'Editar Pedido', 'Permite editar pedidos'),
('orders.cancel', 'Cancelar Pedido', 'Permite cancelar pedidos'),
('orders.refund', 'Reembolsar Pedido', 'Permite procesar reembolsos');

-- Módulo: Usuarios
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('users.view', 'Ver Usuarios', 'Permite ver la lista de usuarios'),
('users.create', 'Crear Usuario', 'Permite crear nuevos usuarios'),
('users.edit', 'Editar Usuario', 'Permite editar usuarios'),
('users.delete', 'Eliminar Usuario', 'Permite eliminar usuarios'),
('users.assign_role', 'Asignar Rol', 'Permite asignar roles a usuarios');

-- Módulo: Roles y Permisos
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('roles.view', 'Ver Roles', 'Permite ver la lista de roles'),
('roles.create', 'Crear Rol', 'Permite crear nuevos roles'),
('roles.edit', 'Editar Rol', 'Permite editar roles y permisos'),
('roles.delete', 'Eliminar Rol', 'Permite eliminar roles');

-- Módulo: Bitácora (Auditoría)
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('audit.view', 'Ver Bitácora', 'Permite ver el log de auditoría');

-- Módulo: Configuración
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('config.view', 'Ver Configuración', 'Permite ver la configuración del tenant'),
('config.edit', 'Editar Configuración', 'Permite modificar la configuración del tenant');

-- Módulo: Caja Registradora (Planificado)
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('cashier.view', 'Ver Caja', 'Permite ver la caja registradora'),
('cashier.open', 'Abrir Caja', 'Permite abrir el turno de caja'),
('cashier.close', 'Cerrar Caja', 'Permite cerrar el turno de caja'),
('cashier.transaction', 'Registrar Transacción', 'Permite registrar transacciones en caja');

-- Módulo: Dashboard Directivo (Planificado)
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('executive.view', 'Ver Dashboard Directivo', 'Permite ver estadísticas de ingresos globales'),
('executive.reports', 'Ver Reportes', 'Permite ver reportes ejecutivos');

-- Módulo: Facturación (Planificado)
INSERT INTO permiso (codigo, nombre, descripcion) VALUES
('invoices.view', 'Ver Facturas', 'Permite ver facturas'),
('invoices.create', 'Crear Factura', 'Permite crear nuevas facturas'),
('invoices.edit', 'Editar Factura', 'Permite editar facturas'),
('invoices.delete', 'Eliminar Factura', 'Permite eliminar facturas');
