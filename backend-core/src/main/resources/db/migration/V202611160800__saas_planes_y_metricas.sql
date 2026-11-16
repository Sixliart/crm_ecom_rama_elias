-- ============================================================================
-- V202611160800: GESTIÓN DE PLANES SAAS, LÍMITES IA Y DATOS DE SUSCRIPCIÓN
-- ============================================================================

-- 1. Agregar columna de límite de consultas IA a la tabla plan_saas
ALTER TABLE plan_saas
    ADD COLUMN IF NOT EXISTS limite_consultas_ia INT NOT NULL DEFAULT 500;

-- 2. Configurar límites específicos por nivel de plan comercial
UPDATE plan_saas SET limite_consultas_ia = 200  WHERE id = 1; -- Básico
UPDATE plan_saas SET limite_consultas_ia = 1000 WHERE id = 2; -- Pro
UPDATE plan_saas SET limite_consultas_ia = 5000 WHERE id = 3; -- Business

-- 3. Asegurar fechas de vencimiento en tenants existentes
UPDATE tenant
SET fecha_vencimiento_plan = CURRENT_TIMESTAMP + INTERVAL '25 days'
WHERE fecha_vencimiento_plan IS NULL;

-- 4. Registrar historial de cobros de suscripción para métricas de MRR
-- Si existe el tenant Acme Corp, sembramos historial de pagos de los últimos 5 meses
INSERT INTO pago_suscripcion_saas (id, tenant_id, plan_saas_id, monto, metodo_pago, transaccion_id, estado, created_at)
SELECT
    gen_random_uuid(),
    t.id,
    t.plan_saas_id,
    45.00,
    'QR_ESTATICO',
    'TX-SUB-202607-001',
    'PAGADO',
    TIMESTAMP '2026-07-15 10:00:00'
FROM tenant t WHERE t.subdominio = 'acmecorp'
ON CONFLICT DO NOTHING;

INSERT INTO pago_suscripcion_saas (id, tenant_id, plan_saas_id, monto, metodo_pago, transaccion_id, estado, created_at)
SELECT
    gen_random_uuid(),
    t.id,
    t.plan_saas_id,
    45.00,
    'TARJETA_CREDITO',
    'TX-SUB-202608-002',
    'PAGADO',
    TIMESTAMP '2026-08-15 10:30:00'
FROM tenant t WHERE t.subdominio = 'acmecorp'
ON CONFLICT DO NOTHING;

INSERT INTO pago_suscripcion_saas (id, tenant_id, plan_saas_id, monto, metodo_pago, transaccion_id, estado, created_at)
SELECT
    gen_random_uuid(),
    t.id,
    t.plan_saas_id,
    45.00,
    'QR_ESTATICO',
    'TX-SUB-202609-003',
    'PAGADO',
    TIMESTAMP '2026-09-15 11:15:00'
FROM tenant t WHERE t.subdominio = 'acmecorp'
ON CONFLICT DO NOTHING;

INSERT INTO pago_suscripcion_saas (id, tenant_id, plan_saas_id, monto, metodo_pago, transaccion_id, estado, created_at)
SELECT
    gen_random_uuid(),
    t.id,
    t.plan_saas_id,
    45.00,
    'TRANSFERENCIA',
    'TX-SUB-202610-004',
    'PAGADO',
    TIMESTAMP '2026-10-15 09:45:00'
FROM tenant t WHERE t.subdominio = 'acmecorp'
ON CONFLICT DO NOTHING;

INSERT INTO pago_suscripcion_saas (id, tenant_id, plan_saas_id, monto, metodo_pago, transaccion_id, estado, created_at)
SELECT
    gen_random_uuid(),
    t.id,
    t.plan_saas_id,
    45.00,
    'QR_ESTATICO',
    'TX-SUB-202611-005',
    'PAGADO',
    TIMESTAMP '2026-11-15 14:20:00'
FROM tenant t WHERE t.subdominio = 'acmecorp'
ON CONFLICT DO NOTHING;

