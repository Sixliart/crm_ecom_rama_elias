-- ============================================================================
-- V14: TABLAS DE PEDIDOS, DETALLES Y SEED DATA ANALÍTICO PARA ACME CORP
-- ============================================================================

-- 1. TABLA DE PEDIDOS (VENTAS)
CREATE TABLE IF NOT EXISTS pedido (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenant(id) ON DELETE RESTRICT,
    cliente_id UUID NULL REFERENCES cliente(id) ON DELETE SET NULL,
    sucursal_id INT NULL REFERENCES sucursal(id) ON DELETE SET NULL,
    vendedor_id UUID NULL REFERENCES usuario(id) ON DELETE SET NULL,
    numero_pedido VARCHAR(50) NOT NULL,
    total NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    estado VARCHAR(50) NOT NULL DEFAULT 'COMPLETADO',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_pedido_tenant ON pedido(tenant_id);
CREATE INDEX IF NOT EXISTS idx_pedido_created_at ON pedido(created_at);
CREATE INDEX IF NOT EXISTS idx_pedido_sucursal ON pedido(sucursal_id);
CREATE INDEX IF NOT EXISTS idx_pedido_cliente ON pedido(cliente_id);

-- 2. TABLA DE DETALLES DE PEDIDO
CREATE TABLE IF NOT EXISTS pedido_detalle (
    id BIGSERIAL PRIMARY KEY,
    pedido_id UUID NOT NULL REFERENCES pedido(id) ON DELETE CASCADE,
    producto_id UUID NULL REFERENCES producto(id) ON DELETE SET NULL,
    variante_id UUID NULL REFERENCES variante_producto(id) ON DELETE SET NULL,
    cantidad INT NOT NULL DEFAULT 1,
    precio_unitario NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    subtotal NUMERIC(12, 2) NOT NULL DEFAULT 0.00
);

CREATE INDEX IF NOT EXISTS idx_pedido_detalle_pedido ON pedido_detalle(pedido_id);
CREATE INDEX IF NOT EXISTS idx_pedido_detalle_producto ON pedido_detalle(producto_id);

-- 3. SEED DATA ANALÍTICO PARA ACME CORP (tenant_id = '12496b6a-a08d-4c8f-b172-5ce8b23b63d5')
DO $$
DECLARE
    v_tenant_id UUID := '12496b6a-a08d-4c8f-b172-5ce8b23b63d5';
    v_user_id UUID;
    v_sucursal_ppal INT;
    v_sucursal_norte INT;
    v_sucursal_sur INT;
    v_prod_laptop UUID := gen_random_uuid();
    v_prod_monitor UUID := gen_random_uuid();
    v_prod_teclado UUID := gen_random_uuid();
    v_prod_mouse UUID := gen_random_uuid();
    v_var_laptop UUID := gen_random_uuid();
    v_var_monitor UUID := gen_random_uuid();
    v_var_teclado UUID := gen_random_uuid();
    v_var_mouse UUID := gen_random_uuid();
    v_cli_beta UUID := gen_random_uuid();
    v_cli_soluciones UUID := gen_random_uuid();
    v_cli_global UUID := gen_random_uuid();
    v_cli_nova UUID := gen_random_uuid();
    v_ped1 UUID := gen_random_uuid();
    v_ped2 UUID := gen_random_uuid();
    v_ped3 UUID := gen_random_uuid();
    v_ped4 UUID := gen_random_uuid();
    v_ped5 UUID := gen_random_uuid();
    v_ped6 UUID := gen_random_uuid();
    v_ped7 UUID := gen_random_uuid();
    v_ped8 UUID := gen_random_uuid();
BEGIN
    -- Validar si existe el tenant Acme Corp
    IF EXISTS (SELECT 1 FROM tenant WHERE id = v_tenant_id) THEN
        -- Obtener usuario admin
        SELECT id INTO v_user_id FROM usuario WHERE tenant_id = v_tenant_id LIMIT 1;
        
        -- Obtener sucursal existente
        SELECT id INTO v_sucursal_ppal FROM sucursal WHERE tenant_id = v_tenant_id LIMIT 1;

        -- Crear sucursales adicionales si no existen
        INSERT INTO sucursal (tenant_id, nombre, direccion, telefono, activo)
        VALUES 
            (v_tenant_id, 'Sucursal Zona Norte', 'Av. América 450', '+591 4455667', TRUE)
        RETURNING id INTO v_sucursal_norte;

        INSERT INTO sucursal (tenant_id, nombre, direccion, telefono, activo)
        VALUES 
            (v_tenant_id, 'Sucursal Zona Sur', 'Calle 10 Calacoto', '+591 2233445', TRUE)
        RETURNING id INTO v_sucursal_sur;

        -- Crear Productos para Acme Corp
        INSERT INTO producto (id, tenant_id, nombre, descripcion, activo)
        VALUES 
            (v_prod_laptop, v_tenant_id, 'Laptop UltraBook Pro 15', 'Portátil de alto rendimiento Core i7 32GB RAM', TRUE),
            (v_prod_monitor, v_tenant_id, 'Monitor Curvo 34" 4K', 'Monitor IPS 144Hz para productividad y diseño', TRUE),
            (v_prod_teclado, v_tenant_id, 'Teclado Mecánico Inalámbrico', 'Switches táctiles silenciosos con batería recargable', TRUE),
            (v_prod_mouse, v_tenant_id, 'Mouse Ergonómico Vertical', 'Sensor óptico de alta precisión Bluetooth', TRUE);

        -- Variantes de productos
        INSERT INTO variante_producto (id, tenant_id, producto_id, sku, nombre_variante, precio, activo)
        VALUES
            (v_var_laptop, v_tenant_id, v_prod_laptop, 'ACM-LAP-01', 'Gris Espacial 1TB SSD', 1450.00, TRUE),
            (v_var_monitor, v_tenant_id, v_prod_monitor, 'ACM-MON-01', 'Negro Mate 34 pulgadas', 650.00, TRUE),
            (v_var_teclado, v_tenant_id, v_prod_teclado, 'ACM-TEC-01', 'Blanco / Retroiluminado', 120.00, TRUE),
            (v_var_mouse, v_tenant_id, v_prod_mouse, 'ACM-MOU-01', 'Grafito / Ergo Pro', 75.00, TRUE);

        -- Leads para el CRM Funnel (representando los 5 estados)
        INSERT INTO lead (tenant_id, vendedor_id, nombre, email, telefono, estado, score)
        VALUES
            (v_tenant_id, v_user_id, 'Roberto Mendoza', 'roberto@mendoza.com', '70112233', 'NUEVO', 20),
            (v_tenant_id, v_user_id, 'Laura Gutiérrez', 'laura@gutierrez.bo', '70223344', 'NUEVO', 25),
            (v_tenant_id, v_user_id, 'Rodrigo Paz', 'rodrigo@paztech.com', '70334455', 'CONTACTADO', 45),
            (v_tenant_id, v_user_id, 'Valeria Suárez', 'valeria@suarezcorp.com', '70445566', 'CONTACTADO', 50),
            (v_tenant_id, v_user_id, 'Esteban Morales', 'esteban@morales.com', '70556677', 'CALIFICADO', 80),
            (v_tenant_id, v_user_id, 'Gabriela Ramos', 'gabriela@ramostrans.com', '70667788', 'CALIFICADO', 85),
            (v_tenant_id, v_user_id, 'Corporación Beta S.A.', 'contacto@corpbeta.com', '70778899', 'CONVERTIDO', 95),
            (v_tenant_id, v_user_id, 'Soluciones Digitales SRL', 'info@solucionesdig.com', '70889900', 'CONVERTIDO', 90),
            (v_tenant_id, v_user_id, 'Negocios Fantasía', 'admin@fantasia.xyz', '70990011', 'DESCALIFICADO', 10);

        -- Clientes para Acme Corp (para análisis CLV)
        INSERT INTO cliente (id, tenant_id, razon_social_o_nombre, ci_nit, email, telefono, clv_acumulado, activo)
        VALUES
            (v_cli_beta, v_tenant_id, 'Corporación Beta S.A.', '1029384756', 'contacto@corpbeta.com', '70778899', 15850.00, TRUE),
            (v_cli_soluciones, v_tenant_id, 'Soluciones Digitales SRL', '2938475610', 'info@solucionesdig.com', '70889900', 9450.00, TRUE),
            (v_cli_global, v_tenant_id, 'Importadora Global Bo', '3847561029', 'ventas@globalbo.com', '71001122', 5900.00, TRUE),
            (v_cli_nova, v_tenant_id, 'Distribuidora Nova', '4756102938', 'compras@novabolivia.com', '71112233', 3200.00, TRUE);

        -- Pedidos y ventas distribuidos en fechas
        -- Pedido 1: Hace 2 días en Sucursal Principal
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped1, v_tenant_id, v_cli_beta, v_sucursal_ppal, v_user_id, 'PED-2026-001', 2900.00, 'COMPLETADO', CURRENT_TIMESTAMP - INTERVAL '2 days');
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES (v_ped1, v_prod_laptop, v_var_laptop, 2, 1450.00, 2900.00);

        -- Pedido 2: Hace 4 días en Sucursal Zona Norte
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped2, v_tenant_id, v_cli_soluciones, v_sucursal_norte, v_user_id, 'PED-2026-002', 1950.00, 'COMPLETADO', CURRENT_TIMESTAMP - INTERVAL '4 days');
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES (v_ped2, v_prod_monitor, v_var_monitor, 3, 650.00, 1950.00);

        -- Pedido 3: Hace 7 días en Sucursal Zona Sur
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped3, v_tenant_id, v_cli_global, v_sucursal_sur, v_user_id, 'PED-2026-003', 1450.00, 'COMPLETADO', CURRENT_TIMESTAMP - INTERVAL '7 days');
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES (v_ped3, v_prod_laptop, v_var_laptop, 1, 1450.00, 1450.00);

        -- Pedido 4: Hace 10 días en Sucursal Principal
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped4, v_tenant_id, v_cli_beta, v_sucursal_ppal, v_user_id, 'PED-2026-004', 3625.00, 'COMPLETADO', CURRENT_TIMESTAMP - INTERVAL '10 days');
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES 
            (v_ped4, v_prod_laptop, v_var_laptop, 2, 1450.00, 2900.00),
            (v_ped4, v_prod_teclado, v_var_teclado, 5, 120.00, 600.00),
            (v_ped4, v_prod_mouse, v_var_mouse, 1, 75.00, 75.00);

        -- Pedido 5: Hace 14 días en Sucursal Zona Norte
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped5, v_tenant_id, v_cli_nova, v_sucursal_norte, v_user_id, 'PED-2026-005', 845.00, 'COMPLETADO', CURRENT_TIMESTAMP - INTERVAL '14 days');
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES 
            (v_ped5, v_prod_teclado, v_var_teclado, 5, 120.00, 600.00),
            (v_ped5, v_prod_mouse, v_var_mouse, 3, 75.00, 225.00);

        -- Pedido 6: Hace 18 días en Sucursal Zona Sur
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped6, v_tenant_id, v_cli_soluciones, v_sucursal_sur, v_user_id, 'PED-2026-006', 2175.00, 'COMPLETADO', CURRENT_TIMESTAMP - INTERVAL '18 days');
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES 
            (v_ped6, v_prod_laptop, v_var_laptop, 1, 1450.00, 1450.00),
            (v_ped6, v_prod_monitor, v_var_monitor, 1, 650.00, 650.00),
            (v_ped6, v_prod_mouse, v_var_mouse, 1, 75.00, 75.00);

        -- Pedido 7: Hace 22 días en Sucursal Principal
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped7, v_tenant_id, v_cli_beta, v_sucursal_ppal, v_user_id, 'PED-2026-007', 4350.00, 'COMPLETADO', CURRENT_TIMESTAMP - INTERVAL '22 days');
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES (v_ped7, v_prod_laptop, v_var_laptop, 3, 1450.00, 4350.00);

        -- Pedido 8: Hoy en Sucursal Principal
        INSERT INTO pedido (id, tenant_id, cliente_id, sucursal_id, vendedor_id, numero_pedido, total, estado, created_at)
        VALUES (v_ped8, v_tenant_id, v_cli_global, v_sucursal_ppal, v_user_id, 'PED-2026-008', 1375.00, 'COMPLETADO', CURRENT_TIMESTAMP);
        
        INSERT INTO pedido_detalle (pedido_id, producto_id, variante_id, cantidad, precio_unitario, subtotal)
        VALUES 
            (v_ped8, v_prod_monitor, v_var_monitor, 2, 650.00, 1300.00),
            (v_ped8, v_prod_mouse, v_var_mouse, 1, 75.00, 75.00);

    END IF;
END $$;
