import { Component, inject, signal, computed, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { ConsumoService } from '../../../core/services/consumo.service';
import { TenantConfigService } from '../../../core/services/tenant-config.service';
import { UsuarioPerfilService } from '../../../core/services/usuario-perfil.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { TenantConsumo } from '../../../core/models/consumo.models';
import { UpgradeModalComponent } from './upgrade-modal/upgrade-modal.component';
import { UpgradePlanResponse } from '../../../core/models/tenant.models';
import { TenantGuideChatbotComponent } from '../../admin/guide-chatbot/tenant-guide-chatbot.component';

/** Metadata de cada enlace de navegación lateral */
interface NavItem {
  label: string;
  route: string;
  icon: 'backups' | 'dashboard' | 'crm' | 'crm-leads' | 'pipeline' | 'catalog' | 'pos' | 'orders' | 'customers' | 'users' | 'settings' | 'audit' | 'roles' | 'analytics' | 'support' | 'import' | 'theme';
  permisoRequerido?: string;  // Permiso requerido para ver este item
}

// ─── Catálogos de ítems por rol ───────────────────────────────────────────────

const NAV_SUPER_ADMIN: NavItem[] = [
  { label: 'Dashboard SaaS', route: '/admin/dashboard', icon: 'dashboard' },
  { label: 'Empresas (Tenants)', route: '/admin/tenants', icon: 'crm' },
  { label: 'Planes & Cuotas', route: '/admin/planes', icon: 'pipeline' },
  { label: 'Facturación SaaS', route: '/admin/facturacion-saas', icon: 'orders' },
  { label: 'Usuarios Globales', route: '/admin/usuarios', icon: 'users' },
  { label: 'Roles y Permisos', route: '/admin/roles', icon: 'roles' },
  { label: 'Configuración', route: '/admin/config', icon: 'settings' },
  { label: 'Bitácora Global', route: '/admin/auditoria', icon: 'audit' },
  { label: 'Backups', route: '/admin/backups', icon: 'backups' },
];

const NAV_TENANT: NavItem[] = [
  { label: 'Dashboard', route: '/admin/dashboard', icon: 'dashboard', permisoRequerido: 'dashboard.view' },
  { label: 'CRM & Prospectos', route: '/admin/crm/leads', icon: 'crm-leads', permisoRequerido: 'crm_leads.view' },
  { label: 'Pipeline de Ventas', route: '/admin/crm/oportunidades', icon: 'pipeline', permisoRequerido: 'pipeline.view' },
  { label: 'Catálogo & Stock', route: '/admin/catalogo', icon: 'catalog', permisoRequerido: 'catalog.view' },
  { label: 'Punto de Venta (POS)', route: '/admin/pos', icon: 'pos' },
  { label: 'Ventas & Pedidos', route: '/admin/pedidos', icon: 'orders' },
  { label: 'Clientes', route: '/admin/clientes', icon: 'customers' },
  { label: 'Soporte & Tickets', route: '/admin/soporte', icon: 'support' },
  { label: 'Reportes & Analítica', route: '/admin/reportes', icon: 'analytics' },
  { label: 'Personalizar tienda', route: '/admin/personalizar-tienda', icon: 'theme' },
  { label: 'Usuarios', route: '/admin/usuarios', icon: 'users', permisoRequerido: 'users.view' },
  { label: 'Roles y Permisos', route: '/admin/roles', icon: 'roles', permisoRequerido: 'roles.view' },
  { label: 'Bitácora', route: '/admin/auditoria', icon: 'audit', permisoRequerido: 'audit.view' },
  { label: 'Configuración', route: '/admin/config', icon: 'settings', permisoRequerido: 'config.view' },
  { label: 'Importar datos', route: '/admin/importar', icon: 'import' },
];

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive, RouterOutlet, TenantCurrencyPipe, UpgradeModalComponent, TenantGuideChatbotComponent],
  templateUrl: './admin-dashboard.component.html',
})
export class AdminDashboardComponent implements OnInit {

  // ──────────────────────────────────────────────────────
  // Dependencias
  // ──────────────────────────────────────────────────────
  protected readonly authService = inject(AuthService);
  protected readonly consumoService = inject(ConsumoService);
  protected readonly tenantConfigService = inject(TenantConfigService);
  protected readonly tenantThemeService = inject(TenantConfigService);
  protected readonly usuarioPerfilService = inject(UsuarioPerfilService);
  protected readonly tenantBrandingService = inject(TenantBrandingService);

  // ──────────────────────────────────────────────────────
  // Estado reactivo
  // ──────────────────────────────────────────────────────

  /** Controla la visibilidad del sidebar en viewports pequeños */
  protected readonly isSidebarOpen = signal<boolean>(false);

  /** Sesión del usuario actual (Signal de solo lectura) */
  protected readonly currentUser = this.authService.currentUser;

  /** Configuración corporativa y de branding del tenant */
  protected readonly tenantConfig = this.tenantConfigService.configuracion;

  /** Inicial del usuario para avatares por defecto */
  protected readonly inicial = computed<string>(() => {
    const user = this.currentUser();
    if (!user) return 'U';
    if (user.nombreCompleto && user.nombreCompleto.trim().length > 0) {
      return user.nombreCompleto.trim()[0].toUpperCase();
    }
    if (user.email && user.email.trim().length > 0) {
      return user.email.trim()[0].toUpperCase();
    }
    return 'U';
  });

  /** TenantId del usuario activo (null para SuperAdmin) */
  protected readonly currentTenant = this.authService.currentTenant;

  /** Estado de consumo y cuotas para ROLE_ADMIN_EMPRESA */
  protected readonly consumo = signal<TenantConsumo | null>(null);

  /** Control del modal de Upgrade de plan SaaS */
  protected readonly isUpgradeModalOpen = signal<boolean>(false);

  /** Toast reactivo temporal tras upgrade exitoso */
  protected readonly upgradeSuccessToast = signal<string | null>(null);

  /** Indica si algún recurso alcanzó el 100% de la cuota */
  protected readonly haAlcanzadoCuota = computed<boolean>(() => {
    const c = this.consumo();
    if (!c) return false;
    const usuarios = c.limiteUsuariosAlcanzado || (c.usuariosLimite > 0 && c.usuariosActuales >= c.usuariosLimite);
    const productos = c.limiteProductosAlcanzado || (c.productosLimite > 0 && c.productosActuales >= c.productosLimite);
    const almacenes = c.sucursalesLimite > 0 && c.sucursalesActuales >= c.sucursalesLimite;
    return usuarios || productos || almacenes;
  });

  // ──────────────────────────────────────────────────────
  // Computed signals derivados del rol
  // ──────────────────────────────────────────────────────

  /** true cuando el usuario es SuperAdmin */
  protected readonly isSuperAdmin = computed<boolean>(() =>
    this.currentUser()?.rol === 'ROLE_SUPER_ADMIN'
  );

  /**
   * Ítems del Sidebar según RBAC:
   * - ROLE_SUPER_ADMIN → vista global (Dashboard, Empresas SaaS, Bitácora)
   * - Roles de tenant → filtrado por permisos granulares
   */
  protected readonly menuItems = computed<NavItem[]>(() => {
    if (this.isSuperAdmin()) return NAV_SUPER_ADMIN;

    const user = this.currentUser();
    const userPermisos = user?.permisos || [];
    const isTenantAdmin = user?.rol === 'ROLE_ADMIN_EMPRESA';

    // Filtrar NAV_TENANT según permisos del usuario y rol administrador de tenant
    return NAV_TENANT.filter(item => {
      // Regla de seguridad obligatoria: Solo el rol administrador del tenant puede ver la opción de importar
      if (item.route === '/admin/importar') {
        return isTenantAdmin;
      }
      // Si no tiene permiso requerido, mostrar por defecto (compatibilidad)
      if (!item.permisoRequerido) return true;
      // Verificar si el usuario tiene el permiso requerido
      return userPermisos.includes(item.permisoRequerido);
    });
  });

  /** Nombre del workspace según rol y tenant */
  protected readonly workspaceName = computed<string>(() => {
    const user = this.currentUser();
    if (!user) return 'Panel Administrativo';
    const config = this.tenantConfig();
    if (user.rol === 'ROLE_SUPER_ADMIN') {
      return config?.nombreComercial ? `SaaS • ${config.nombreComercial}` : 'Panel Global SaaS';
    }
    return config?.nombreComercial || user.nombreTenant || 'Panel Administrativo';
  });

  /** Etiqueta legible para el badge de rol */
  protected readonly roleLabel = computed<string>(() => {
    const rol = this.currentUser()?.rol ?? '';
    const labels: Record<string, string> = {
      ROLE_SUPER_ADMIN: 'Super Admin',
      ROLE_ADMIN_EMPRESA: 'Admin Empresa',
      ROLE_VENDEDOR: 'Vendedor',
    };
    return labels[rol] ?? rol;
  });

  ngOnInit(): void {
    if (this.currentUser()) {
      if (this.currentUser()?.rol === 'ROLE_ADMIN_EMPRESA') {
        this.consumoService.getConsumoActual().subscribe({
          next: (data) => this.consumo.set(data),
          error: (err) => console.error('Error al obtener consumo del tenant:', err),
        });
      }

      // Precarga y aplica la configuración corporativa (tema visual, logotipo y moneda)
      // de forma transversal para todos los roles en el layout /admin
      this.tenantConfigService.getConfiguracion().subscribe({
        next: (config) => {
          this.tenantConfigService.configuracion.set(config);
          if (config.colorPrimario) {
            this.tenantThemeService.aplicarTema(config.colorPrimario, config.colorSecundario);
          }
          if (config.moneda) {
            this.tenantBrandingService.setMoneda(config.moneda);
          }
        },
        error: (err) => console.warn('No se pudo precargar configuración del tenant:', err),
      });

      // Sincroniza datos de perfil (nombre completo, avatarUrl) en la sesión si estuvieran ausentes
      this.usuarioPerfilService.getPerfil().subscribe({
        next: (perfil) => {
          this.authService.updateSessionProfile({
            nombreCompleto: perfil.nombreCompleto,
            avatarUrl: perfil.avatarUrl
          });
        },
        error: (err) => console.warn('No se pudo precargar perfil de usuario:', err),
      });
    }
  }

  // ──────────────────────────────────────────────────────
  // Acciones
  // ──────────────────────────────────────────────────────

  /** Calcula porcentaje de uso para las barras de progreso (0 a 100) */
  protected calcularPorcentaje(actual: number, limite: number): number {
    if (limite === -1) return 100;
    if (!limite || limite <= 0) return 0;
    return Math.min(100, Math.round((actual / limite) * 100));
  }

  /** Alterna el sidebar en móvil */
  protected toggleSidebar(): void {
    this.isSidebarOpen.update(open => !open);
  }

  /** Abre el modal de upgrade de plan */
  protected abrirUpgradeModal(): void {
    this.isUpgradeModalOpen.set(true);
  }

  /** Cierra el modal de upgrade */
  protected cerrarUpgradeModal(): void {
    this.isUpgradeModalOpen.set(false);
  }

  /** Callback tras upgrade confirmado exitosamente */
  protected onUpgradeExitoso(resp: UpgradePlanResponse): void {
    this.recargarConsumo();
    this.upgradeSuccessToast.set(`¡Plan actualizado con éxito al Plan ${resp.nombrePlan}! Tus nuevas cuotas están activas.`);
    setTimeout(() => {
      this.upgradeSuccessToast.set(null);
    }, 6000);
  }

  /** Refresca las métricas de consumo en tiempo real */
  protected recargarConsumo(): void {
    this.consumoService.getConsumoActual().subscribe({
      next: (data) => this.consumo.set(data),
      error: (err) => console.error('Error al refrescar consumo del tenant:', err),
    });
  }

  /** Cierra sesión y redirige a /login */
  protected onLogout(): void {
    this.authService.logout();
  }
}
