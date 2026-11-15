-- ============================================================================
-- V202611122100: MÓDULO DE POSTVENTA Y TICKETS DE SOPORTE
-- ============================================================================

CREATE TABLE IF NOT EXISTS ticket_soporte (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    numero_ticket VARCHAR(30) NOT NULL,
    cliente_id UUID NULL REFERENCES cliente(id) ON DELETE SET NULL,
    pedido_id UUID NULL REFERENCES pedido(id) ON DELETE SET NULL,
    usuario_asignado_id UUID NULL REFERENCES usuario(id) ON DELETE SET NULL,
    nombre_contacto VARCHAR(150) NOT NULL,
    email_contacto VARCHAR(150) NULL,
    telefono_contacto VARCHAR(40) NULL,
    asunto VARCHAR(200) NOT NULL,
    descripcion TEXT NOT NULL,
    respuesta_resolucion TEXT NULL,
    prioridad VARCHAR(20) NOT NULL DEFAULT 'MEDIA',
    estado VARCHAR(20) NOT NULL DEFAULT 'ABIERTO',
    canal_origen VARCHAR(30) NOT NULL DEFAULT 'TIENDA_PUBLICA',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_cierre TIMESTAMP NULL,
    CONSTRAINT uk_ticket_tenant_numero UNIQUE (tenant_id, numero_ticket)
);

-- Aseguramiento de columnas por compatibilidad segura si la tabla ya existiese
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS tenant_id UUID REFERENCES tenant(id) ON DELETE CASCADE;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS numero_ticket VARCHAR(30);
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS cliente_id UUID REFERENCES cliente(id) ON DELETE SET NULL;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS pedido_id UUID REFERENCES pedido(id) ON DELETE SET NULL;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS usuario_asignado_id UUID REFERENCES usuario(id) ON DELETE SET NULL;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS nombre_contacto VARCHAR(150);
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS email_contacto VARCHAR(150);
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS telefono_contacto VARCHAR(40);
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS asunto VARCHAR(200);
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS descripcion TEXT;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS respuesta_resolucion TEXT;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS prioridad VARCHAR(20) DEFAULT 'MEDIA';
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS estado VARCHAR(20) DEFAULT 'ABIERTO';
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS canal_origen VARCHAR(30) DEFAULT 'TIENDA_PUBLICA';
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE ticket_soporte ADD COLUMN IF NOT EXISTS fecha_cierre TIMESTAMP;

-- Índices de consulta de alto rendimiento
CREATE INDEX IF NOT EXISTS idx_ticket_tenant_estado ON ticket_soporte(tenant_id, estado, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ticket_pedido ON ticket_soporte(tenant_id, pedido_id);
CREATE INDEX IF NOT EXISTS idx_ticket_cliente ON ticket_soporte(tenant_id, cliente_id);
CREATE INDEX IF NOT EXISTS idx_ticket_usuario_asignado ON ticket_soporte(usuario_asignado_id);

