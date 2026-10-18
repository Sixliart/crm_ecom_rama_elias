-- ============================================================================
-- V3: Tabla de sesiones de pago QR para onboarding publico asincrono
-- ============================================================================
CREATE TABLE sesion_pago_qr (
    id                    UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    subdominio            VARCHAR(80)   NOT NULL,
    nombre_comercial      VARCHAR(150)  NOT NULL,
    plan_saas_id          INT           NOT NULL REFERENCES plan_saas(id) ON DELETE RESTRICT,
    admin_nombre_completo VARCHAR(150)  NOT NULL,
    admin_email           VARCHAR(150)  NOT NULL,
    admin_password_hash   VARCHAR(255)  NOT NULL,
    monto                 DECIMAL(12,2) NOT NULL,
    estado                VARCHAR(30)   NOT NULL DEFAULT 'PENDIENTE',
    fecha_expiracion      TIMESTAMP     NOT NULL,
    created_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tenant_creado_id      UUID          REFERENCES tenant(id) ON DELETE SET NULL
);

CREATE INDEX idx_sesion_pago_qr_estado     ON sesion_pago_qr(estado);
CREATE INDEX idx_sesion_pago_qr_subdominio ON sesion_pago_qr(subdominio);
CREATE INDEX idx_sesion_pago_qr_email      ON sesion_pago_qr(admin_email);
CREATE INDEX idx_sesion_pago_qr_tenant     ON sesion_pago_qr(tenant_creado_id);
