-- ============================================================================
-- V9: SEED DATA - TENANT ACME CORP Y USUARIO ADMIN EMPRESA
-- ============================================================================

-- 1. Crear tenant Acme Corp
INSERT INTO tenant (id, plan_saas_id, nombre_comercial, subdominio, estado_suscripcion, activo)
VALUES (
    gen_random_uuid(),
    2, -- Plan Pro
    'Acme Corp',
    'acmecorp',
    'ACTIVO',
    TRUE
);

-- 2. Obtener el ID del tenant recién creado (usamos el subdominio para identificarlo)
-- Nota: En PostgreSQL podemos usar una variable o subquery, pero para simplificar
-- vamos a insertar el usuario con una referencia directa usando el subdominio

-- 3. Crear usuario admin para Acme Corp
INSERT INTO usuario (id, tenant_id, rol_id, nombre_completo, email, password_hash, tipo_usuario, activo)
SELECT
    gen_random_uuid(),
    t.id,
    2, -- ROLE_ADMIN_EMPRESA
    'Usuario Admin',
    'usuario@acmecorp.com',
    crypt('acmecorp', gen_salt('bf', 10)),
    'ADMIN_EMPRESA',
    TRUE
FROM tenant t
WHERE t.subdominio = 'acmecorp';

-- 4. Crear una sucursal por defecto para Acme Corp
INSERT INTO sucursal (tenant_id, nombre, direccion, telefono, activo)
SELECT
    t.id,
    'Sucursal Principal',
    'Av. Principal 123',
    '+591 1234567',
    TRUE
FROM tenant t
WHERE t.subdominio = 'acmecorp';
