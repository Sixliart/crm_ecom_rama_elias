-- ============================================================================
-- V202610251600: AGREGAR CAMPOS DE CONTACTO DEL COMPRADOR WEB A TABLA PEDIDO
-- ============================================================================

ALTER TABLE pedido ADD COLUMN IF NOT EXISTS nombre_comprador VARCHAR(150) NULL;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS email_comprador VARCHAR(150) NULL;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS telefono_comprador VARCHAR(50) NULL;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS ci_nit_comprador VARCHAR(50) NULL;

CREATE INDEX IF NOT EXISTS idx_pedido_comprador_email ON pedido(tenant_id, email_comprador);
CREATE INDEX IF NOT EXISTS idx_pedido_comprador_cinit ON pedido(tenant_id, ci_nit_comprador);
