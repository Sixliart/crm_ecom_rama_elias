-- ============================================================================
-- V4: Bitácora de Auditoría y Branding/Personalización para Tenant y Usuario
-- ============================================================================

-- 1. Tabla de Bitácora / Auditoría
CREATE TABLE bitacora_auditoria (
    id          BIGSERIAL     PRIMARY KEY,
    tenant_id   UUID          REFERENCES tenant(id) ON DELETE CASCADE,
    usuario_id  UUID          REFERENCES usuario(id) ON DELETE SET NULL,
    accion      VARCHAR(100)  NOT NULL,
    modulo      VARCHAR(50)   NOT NULL,
    detalle     TEXT,
    ip_origen   VARCHAR(45),
    fecha_hora  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_bitacora_tenant_fecha ON bitacora_auditoria(tenant_id, fecha_hora DESC);

-- 2. Branding y Personalización en Tenant
ALTER TABLE tenant
    ADD COLUMN logo_url         VARCHAR(255),
    ADD COLUMN color_primario   VARCHAR(20) DEFAULT '#2563eb',
    ADD COLUMN color_secundario VARCHAR(20) DEFAULT '#0f172a',
    ADD COLUMN moneda           VARCHAR(10) DEFAULT 'BOB',
    ADD COLUMN zona_horaria     VARCHAR(50) DEFAULT 'America/La_Paz',
    ADD COLUMN idioma           VARCHAR(10) DEFAULT 'es';

-- 3. Datos extendidos de Perfil en Usuario
ALTER TABLE usuario
    ADD COLUMN avatar_url VARCHAR(255),
    ADD COLUMN telefono   VARCHAR(50),
    ADD COLUMN cargo      VARCHAR(100);
