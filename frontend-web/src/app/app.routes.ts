import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { adminEmpresaGuard } from './core/guards/admin-empresa.guard';
import { tenantConfigGuard } from './core/guards/tenant-config.guard';
import { superAdminGuard } from './core/guards/super-admin.guard';
import { permisoGuard } from './core/guards/permiso.guard';

export const routes: Routes = [
    {
        path: '',
        loadComponent: () =>
            import('./features/landing/landing-page/landing-page.component')
                .then(m => m.LandingPageComponent),
    },
    {
        path: 'login',
        loadComponent: () =>
            import('./features/auth/login/login.component').then(m => m.LoginComponent),
    },
    {
        path: 'verificar-correo',
        loadComponent: () =>
            import('./features/auth/verificar-correo/verificar-correo.component')
                .then(m => m.VerificarCorreoComponent),
    },
    {
        path: 'registro',
        loadComponent: () =>
            import('./features/onboarding/onboarding-wizard/onboarding-wizard.component')
                .then(m => m.OnboardingWizardComponent),
    },
    {
        path: 'pago-movil/:txId',
        loadComponent: () =>
            import('./features/onboarding/pago-movil/pago-movil-demo.component')
                .then(m => m.PagoMovilDemoComponent),
    },
    {
        // Módulo 5: Tienda Virtual y Catálogo Público Multi-Tenant (sin AuthGuard)
        path: 'tienda/:slug',
        loadComponent: () =>
            import('./features/tienda/catalogo-tienda/catalogo-tienda.component')
                .then(m => m.TiendaCatalogoComponent || m.CatalogoTiendaComponent),
    },
    {
        // Módulo E-Commerce: Rastreo y Trazabilidad Pública de Envíos (sin AuthGuard)
        path: 'tienda/:slug/rastreo',
        loadComponent: () =>
            import('./features/ecommerce/rastreo-pedido/rastreo-pedido.component')
                .then(m => m.RastreoPedidoComponent),
    },
    {
        // Módulo 5: Checkout y Reserva Concurrente Multi-Tenant (sin AuthGuard)
        path: 'tienda/:slug/checkout',
        loadComponent: () =>
            import('./features/tienda/checkout/checkout.component')
                .then(m => m.TiendaCheckoutComponent || m.CheckoutComponent),
    },
    {
        path: 'tienda/checkout',
        redirectTo: 'tienda/acmecorp/checkout',
        pathMatch: 'full',
    },
    {
        path: 'tienda',
        redirectTo: 'tienda/acmecorp',
        pathMatch: 'full',
    },
    {
        // Layout administrativo: el AdminDashboardComponent actúa como shell
        // con Sidebar + Header permanentes. Las rutas hijas se renderizan
        // dentro de su <router-outlet> sin desmontar el layout.
        path: 'admin',
        loadComponent: () =>
            import('./features/dashboard/admin-dashboard/admin-dashboard.component').then(
                m => m.AdminDashboardComponent
            ),
        canActivate: [authGuard],
        children: [
            {
                // /admin/dashboard — vista de KPIs y bienvenida
                path: 'dashboard',
                loadComponent: () =>
                    import('./features/dashboard/dashboard-home/dashboard-home.component').then(
                        m => m.DashboardHomeComponent
                    ),
            },
            {
                // /admin/tenants — módulo de gestión de empresas SaaS
                path: 'tenants',
                canActivate: [superAdminGuard],
                loadComponent: () =>
                    import('./features/tenants/tenant-list/tenant-list.component').then(
                        m => m.TenantListComponent
                    ),
            },
            {
                // /admin/planes — CRUD de planes comerciales y cuotas SaaS
                path: 'planes',
                canActivate: [superAdminGuard],
                loadComponent: () =>
                    import('./features/admin/planes/planes-list.component').then(
                        m => m.PlanesListComponent
                    ),
            },
            {
                // /admin/facturacion-saas — Historial y conciliación de cobros SaaS
                path: 'facturacion-saas',
                canActivate: [superAdminGuard],
                loadComponent: () =>
                    import('./features/admin/facturacion/facturacion-saas.component').then(
                        m => m.FacturacionSaasComponent
                    ),
            },
            {
                // /admin/crm/leads — módulo CRM de gestión de prospectos
                path: 'crm/leads',
                loadComponent: () =>
                    import('./features/crm/leads/lead-list/lead-list.component').then(
                        m => m.LeadListComponent
                    ),
            },
            {
                // /admin/crm/oportunidades — Tablero Kanban de Oportunidades Comerciales
                path: 'crm/oportunidades',
                loadComponent: () =>
                    import('./features/crm/oportunidades/oportunidad-kanban/oportunidad-kanban.component').then(
                        m => m.OportunidadKanbanComponent
                    ),
            },
            {
                // /admin/catalogo — Catálogo & Stock
                path: 'catalogo',
                canActivate: [permisoGuard('catalog.view')],
                loadComponent: () =>
                    import('./features/inventario/catalogo-dashboard/catalogo-dashboard.component').then(
                        m => m.CatalogoDashboardComponent
                    ),
            },
            {
                // /admin/pedidos — Módulo de Ventas & Pedidos
                path: 'pedidos',
                loadComponent: () =>
                    import('./features/admin/pedidos/pedidos-list/pedidos-list.component').then(
                        m => m.PedidosListComponent
                    ),
            },
            {
                // /admin/pos — Terminal Punto de Venta (POS) Universal
                path: 'pos',
                loadComponent: () =>
                    import('./features/admin/pos/pos-terminal/pos-terminal.component').then(
                        m => m.PosTerminalComponent
                    ),
            },
            {
                // /admin/clientes — Módulo de Clientes & Compradores
                path: 'clientes',
                loadComponent: () =>
                    import('./features/admin/clientes/clientes-list/clientes-list.component').then(
                        m => m.ClientesListComponent
                    ),
            },
            {
                // /admin/soporte — Módulo de Soporte Postventa & Tickets
                path: 'soporte',
                loadComponent: () =>
                    import('./features/admin/soporte/soporte-list/soporte-list.component').then(
                        m => m.SoporteListComponent
                    ),
            },
            {
                // /admin/usuarios — Gestión de Equipo Comercial / Vendedores
                path: 'usuarios',
                loadComponent: () =>
                    import('./features/admin/usuarios/usuario-list/usuario-list.component').then(
                        m => m.UsuarioListComponent
                    ),
            },
            {
                // /admin/roles — Gestión de Roles y Permisos
                path: 'roles',
                loadComponent: () =>
                    import('./features/admin/roles/rol-list/rol-list.component').then(
                        m => m.RolListComponent
                    ),
            },
            {
                // /admin/auditoria — Bitácora y trazabilidad de auditoría
                path: 'auditoria',
                loadComponent: () =>
                    import('./features/admin/auditoria/audit-log-list.component').then(
                        m => m.AuditLogListComponent
                    ),
            },
            {
                // /admin/reportes — Módulo 7 de Reportes y Analítica Comercial (FastAPI + Spring Boot)
                path: 'reportes',
                loadComponent: () =>
                    import('./features/admin/reportes/reportes-dashboard/reportes-dashboard.component').then(
                        m => m.ReportesDashboardComponent
                    ),
            },
            {
                // /admin/personalizar-tienda — Personalización visual del tema de la tienda pública
                path: 'personalizar-tienda',
                canActivate: [adminEmpresaGuard],
                loadComponent: () =>
                    import('./features/admin/personalizar-tienda/personalizar-tienda.component').then(
                        m => m.PersonalizarTiendaComponent
                    ),
            },
            {
                // /admin/config — Configuración y personalización del Tenant
                path: 'config',
                canActivate: [tenantConfigGuard],
                loadComponent: () =>
                    import('./features/admin/config/tenant-config.component').then(
                        m => m.TenantConfigComponent
                    ),
            },
            {
                // /admin/perfil — Perfil del usuario autenticado
                path: 'perfil',
                loadComponent: () =>
                    import('./features/admin/perfil/perfil-usuario.component').then(
                        m => m.PerfilUsuarioComponent
                    ),
            },
            {
                // /admin/chatbot/config — Configuración del chatbot
                path: 'chatbot/config',
                loadComponent: () =>
                    import('./features/admin/chatbot/chatbot-config.component').then(
                        m => m.ChatbotConfigComponent
                    ),
            },
            {
                // /admin/chatbot/faqs — Gestión de FAQs del chatbot
                path: 'chatbot/faqs',
                loadComponent: () =>
                    import('./features/admin/chatbot/chatbot-faqs.component').then(
                        m => m.ChatbotFaqsComponent
                    ),
            },
            {
                // /admin/importar — Importación masiva de datos multi-entidad CSV
                path: 'importar',
                canActivate: [adminEmpresaGuard],
                loadComponent: () =>
                    import('./features/admin/importar/importar-datos.component').then(
                        m => m.ImportarDatosComponent
                    ),
            },
            {
                // /admin/backups — módulo de Backups
                path: 'backups',
                canActivate: [superAdminGuard],
                loadComponent: () =>
                    import('./features/backups/backups.component').then(
                        m => m.BackupsComponent
                    ),
            },
            {
                path: '',
                redirectTo: 'dashboard',
                pathMatch: 'full',
            },
        ],
    },
    {
        path: '**',
        redirectTo: 'login',
    },
];