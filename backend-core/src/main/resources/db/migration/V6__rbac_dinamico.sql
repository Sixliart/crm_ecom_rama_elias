-- ============================================================================
-- MIGRACIÓN V6: RBAC DINÁMICO CON PERMISOS Y ASIGNACIÓN DE SUCURSAL
-- ============================================================================

-- 1. Crear tabla de permisos
CREATE TABLE permiso (
    id SERIAL PRIMARY KEY,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    nombre VARCHAR(100) NOT NULL,
    descripcion TEXT
);

-- 2. Insertar 10 permisos de visualización predefinidos
INSERT INTO permiso (id, codigo, nombre, descripcion) VALUES
(1, 'view_dashboard', 'Ver Dashboard', 'Acceso al panel principal con KPIs y métricas generales'),
(2, 'view_caja', 'Ver Caja Registradora', 'Acceso al módulo de punto de venta y caja'),
(3, 'view_inventario', 'Ver Inventario', 'Acceso a la gestión de productos y stock'),
(4, 'view_ventas', 'Ver Ventas', 'Acceso al historial y gestión de ventas'),
(5, 'view_clientes', 'Ver Clientes', 'Acceso a la base de datos de clientes'),
(6, 'view_finanzas', 'Ver Finanzas', 'Acceso a reportes financieros y contabilidad'),
(7, 'view_reportes', 'Ver Reportes', 'Acceso a reportes analíticos y estadísticas'),
(8, 'view_configuracion', 'Ver Configuración', 'Acceso a la configuración del sistema'),
(9, 'view_crm', 'Ver CRM', 'Acceso al módulo de gestión de relaciones con clientes'),
(10, 'view_sucursales', 'Ver Sucursales', 'Acceso a la gestión de sucursales');

-- 3. Crear tabla de relación muchos a muchos entre roles y permisos
CREATE TABLE rol_permiso (
    rol_id INT NOT NULL REFERENCES rol(id) ON DELETE CASCADE,
    permiso_id INT NOT NULL REFERENCES permiso(id) ON DELETE CASCADE,
    PRIMARY KEY (rol_id, permiso_id)
);

-- 4. Agregar columna sucursal_id a la tabla usuario
ALTER TABLE usuario
ADD COLUMN sucursal_id INT NULL REFERENCES sucursal(id) ON DELETE SET NULL;

-- 5. Crear índice para mejorar búsquedas por sucursal
CREATE INDEX idx_usuario_sucursal ON usuario(sucursal_id);

-- 6. Insertar rol sugerido "Cajero" como rol global (tenant_id NULL)
-- Este rol aparecerá como sugerencia cuando el administrador cree roles
INSERT INTO rol (id, tenant_id, nombre) VALUES
(5, NULL, 'ROLE_CAJERO');

-- 7. Asignar permisos básicos al rol Cajero sugerido
INSERT INTO rol_permiso (rol_id, permiso_id) VALUES
(5, 2),  -- view_caja
(5, 4),  -- view_ventas
(5, 5);  -- view_clientes
