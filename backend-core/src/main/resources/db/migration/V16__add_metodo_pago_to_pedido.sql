-- ============================================================================
-- V16: AGREGAR MÉTODO DE PAGO EN TABLA PEDIDO
-- ============================================================================

-- 1. Agregar columna metodo_pago con default 'EFECTIVO'
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS metodo_pago VARCHAR(50) NOT NULL DEFAULT 'EFECTIVO';

-- 2. Actualizar órdenes de seed para diversidad analítica
UPDATE pedido SET metodo_pago = 'QR' WHERE numero_pedido IN ('PED-2026-001', 'PED-2026-004');
UPDATE pedido SET metodo_pago = 'TRANSFERENCIA' WHERE numero_pedido IN ('PED-2026-002', 'PED-2026-006');
UPDATE pedido SET metodo_pago = 'TARJETA' WHERE numero_pedido IN ('PED-2026-003', 'PED-2026-007');
UPDATE pedido SET metodo_pago = 'EFECTIVO' WHERE numero_pedido IN ('PED-2026-005', 'PED-2026-008');
