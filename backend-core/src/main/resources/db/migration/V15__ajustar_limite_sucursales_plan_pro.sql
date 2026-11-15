-- ============================================================================
-- V15: AJUSTAR LÍMITE DE SUCURSALES EN PLAN PRO A 2 ALMACENES
-- ============================================================================

-- 1. Asegurar la existencia de la columna limite_sucursales en plan_saas
ALTER TABLE plan_saas ADD COLUMN IF NOT EXISTS limite_sucursales INT NOT NULL DEFAULT 1;

-- 2. Asegurar que el Plan Business permanezca con sucursales ilimitadas (-1)
UPDATE plan_saas 
SET limite_sucursales = -1 
WHERE nombre ILIKE '%Business%';

-- 3. Actualizar límite de sucursales para el Plan Pro de 1 a 2 almacenes/sucursales
UPDATE plan_saas 
SET limite_sucursales = 2 
WHERE nombre ILIKE '%Pro%' AND limite_sucursales = 1;
