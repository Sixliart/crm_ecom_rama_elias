-- Migración V202611160600: Ampliar logo_url y hero_imagen_url a TEXT en tienda_tema
-- Permite almacenar tanto URLs públicas (/uploads/...) como imágenes en Base64 sin error de longitud
ALTER TABLE tienda_tema
    ALTER COLUMN logo_url TYPE TEXT,
    ALTER COLUMN hero_imagen_url TYPE TEXT;
