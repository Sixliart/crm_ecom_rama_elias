-- ============================================================================
-- V202611122000: TRAZABILIDAD DE ENVÍOS Y LOGÍSTICA
-- ============================================================================

ALTER TABLE envio ADD COLUMN IF NOT EXISTS transportista VARCHAR(100) NULL;
ALTER TABLE envio ADD COLUMN IF NOT EXISTS notas_logistica TEXT NULL;
ALTER TABLE envio ADD COLUMN IF NOT EXISTS fecha_despacho TIMESTAMP NULL;
ALTER TABLE envio ADD COLUMN IF NOT EXISTS fecha_entrega_estimada TIMESTAMP NULL;
ALTER TABLE envio ADD COLUMN IF NOT EXISTS fecha_entrega_real TIMESTAMP NULL;
ALTER TABLE envio ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT NOW();

CREATE INDEX IF NOT EXISTS idx_envio_guia ON envio(guia_tracking);
CREATE INDEX IF NOT EXISTS idx_envio_transportista ON envio(transportista);

