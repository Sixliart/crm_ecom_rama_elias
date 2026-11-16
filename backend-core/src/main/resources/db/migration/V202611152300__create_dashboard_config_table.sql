-- ============================================================================
-- V202611152300: CREACIÓN DE TABLA DASHBOARD_CONFIG PARA DASHBOARD DINÁMICO
-- ============================================================================

CREATE TABLE IF NOT EXISTS dashboard_config (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    usuario_id UUID NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    widget VARCHAR(60) NOT NULL,
    orden INT NOT NULL DEFAULT 0,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    configuracion_json TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_dashboard_config_tenant_user_widget UNIQUE (tenant_id, usuario_id, widget)
);

CREATE INDEX IF NOT EXISTS idx_dashboard_config_tenant_user ON dashboard_config(tenant_id, usuario_id);
CREATE INDEX IF NOT EXISTS idx_dashboard_config_orden ON dashboard_config(tenant_id, usuario_id, orden);

