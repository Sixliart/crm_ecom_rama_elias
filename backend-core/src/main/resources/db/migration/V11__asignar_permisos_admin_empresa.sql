-- ============================================================================
-- V11: ASIGNAR TODOS LOS PERMISOS A ROLE_ADMIN_EMPRESA
-- ============================================================================
-- Esta migración asigna todos los permisos existentes al rol ADMIN_EMPRESA
-- para que los administradores de empresa tengan acceso completo al sistema.

INSERT INTO rol_permiso (rol_id, permiso_id)
SELECT r.id, p.id
FROM rol r
CROSS JOIN permiso p
WHERE r.nombre = 'ROLE_ADMIN_EMPRESA'
ON CONFLICT DO NOTHING;

-- También asignar permisos a ROLE_SUPER_ADMIN para consistencia
INSERT INTO rol_permiso (rol_id, permiso_id)
SELECT r.id, p.id
FROM rol r
CROSS JOIN permiso p
WHERE r.nombre = 'ROLE_SUPER_ADMIN'
ON CONFLICT DO NOTHING;
