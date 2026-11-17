-- ============================================================================
-- V17: CHATBOT RAG MULTI-TENANT
-- ============================================================================

-- Tabla: configuracion_chatbot
-- Almacena la configuración del chatbot específica para cada tenant
CREATE TABLE IF NOT EXISTS configuracion_chatbot (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    mensaje_bienvenida TEXT,
    politica_envios TEXT,
    politica_devoluciones TEXT,
    politica_pagos TEXT,
    horario_atencion TEXT,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_config_tenant UNIQUE (tenant_id)
);

-- Tabla: faq_tenant
-- Almacena preguntas frecuentes personalizadas por cada tenant
CREATE TABLE IF NOT EXISTS faq_tenant (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    pregunta TEXT NOT NULL,
    respuesta TEXT NOT NULL,
    orden INT NOT NULL DEFAULT 0,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Tabla: conversacion_chatbot
-- Almacena las conversaciones del chatbot (una por sesión de cliente)
CREATE TABLE IF NOT EXISTS conversacion_chatbot (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE CASCADE,
    conversation_id UUID NOT NULL UNIQUE,
    ip_cliente VARCHAR(45),
    user_agent TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Tabla: mensaje_chatbot
-- Almacena los mensajes individuales de cada conversación
CREATE TABLE IF NOT EXISTS mensaje_chatbot (
    id BIGSERIAL PRIMARY KEY,
    conversacion_id UUID NOT NULL REFERENCES conversacion_chatbot(id) ON DELETE CASCADE,
    rol VARCHAR(20) NOT NULL CHECK (rol IN ('user', 'assistant')),
    contenido TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Índices para optimizar consultas multi-tenant
CREATE INDEX IF NOT EXISTS idx_config_chatbot_tenant ON configuracion_chatbot(tenant_id);
CREATE INDEX IF NOT EXISTS idx_faq_tenant_tenant ON faq_tenant(tenant_id);
CREATE INDEX IF NOT EXISTS idx_faq_tenant_activo ON faq_tenant(tenant_id, activo);
CREATE INDEX IF NOT EXISTS idx_conversacion_chatbot_tenant ON conversacion_chatbot(tenant_id);
CREATE INDEX IF NOT EXISTS idx_conversacion_chatbot_conv_id ON conversacion_chatbot(conversation_id);
CREATE INDEX IF NOT EXISTS idx_mensaje_chatbot_conversacion ON mensaje_chatbot(conversacion_id);
CREATE INDEX IF NOT EXISTS idx_mensaje_chatbot_created ON mensaje_chatbot(conversacion_id, created_at);

-- Trigger para actualizar updated_at en configuracion_chatbot
CREATE OR REPLACE FUNCTION actualizar_updated_at_config_chatbot()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_config_chatbot_updated_at ON configuracion_chatbot;
CREATE TRIGGER trg_config_chatbot_updated_at
    BEFORE UPDATE ON configuracion_chatbot
    FOR EACH ROW
    EXECUTE FUNCTION actualizar_updated_at_config_chatbot();

-- Trigger para actualizar updated_at en faq_tenant
CREATE OR REPLACE FUNCTION actualizar_updated_at_faq_tenant()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_faq_tenant_updated_at ON faq_tenant;
CREATE TRIGGER trg_faq_tenant_updated_at
    BEFORE UPDATE ON faq_tenant
    FOR EACH ROW
    EXECUTE FUNCTION actualizar_updated_at_faq_tenant();
