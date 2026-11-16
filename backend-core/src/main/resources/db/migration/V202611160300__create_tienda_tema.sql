-- Migración V202611160300: Crear tabla tienda_tema para personalización visual de tiendas públicas
CREATE TABLE IF NOT EXISTS tienda_tema (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL UNIQUE REFERENCES tenant(id) ON DELETE CASCADE,
    color_primario VARCHAR(20) NOT NULL DEFAULT '#2563eb',
    color_secundario VARCHAR(20) NOT NULL DEFAULT '#0f172a',
    color_acento VARCHAR(20) NOT NULL DEFAULT '#38bdf8',
    color_fondo VARCHAR(20) NOT NULL DEFAULT '#f8fafc',
    color_texto VARCHAR(20) NOT NULL DEFAULT '#0f172a',
    hero_color_inicio VARCHAR(20) NOT NULL DEFAULT '#312e81',
    hero_color_fin VARCHAR(20) NOT NULL DEFAULT '#020617',
    hero_imagen_url VARCHAR(500),
    fuente_titulos VARCHAR(100) NOT NULL DEFAULT 'Inter',
    fuente_texto VARCHAR(100) NOT NULL DEFAULT 'Inter',
    logo_url VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tienda_tema_tenant_id ON tienda_tema(tenant_id);

