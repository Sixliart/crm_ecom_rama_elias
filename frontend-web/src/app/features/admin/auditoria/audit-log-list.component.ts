import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuditoriaService } from '../../../core/services/auditoria.service';
import { TenantConfigService } from '../../../core/services/tenant-config.service';
import { AuthService } from '../../../core/services/auth.service';
import { TenantService } from '../../../core/services/tenant.service';
import { BitacoraAuditoria, PageResponse } from '../../../core/models/auditoria.models';
import { Tenant } from '../../../core/models/tenant.models';

@Component({
  selector: 'app-audit-log-list',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './audit-log-list.component.html'
})
export class AuditLogListComponent implements OnInit {
  private readonly auditoriaService = inject(AuditoriaService);
  private readonly tenantConfigService = inject(TenantConfigService);
  protected readonly authService = inject(AuthService);
  private readonly tenantService = inject(TenantService);

  /** true si el usuario autenticado es Super Administrador */
  readonly isSuperAdmin = computed(() => this.authService.hasRole('ROLE_SUPER_ADMIN'));

  /** Lista de tenants registrados (únicamente cargada para SuperAdmin) */
  readonly tenants = signal<Tenant[]>([]);

  /** Filtro de tenant seleccionado para la consulta de auditoría */
  readonly selectedTenantId = signal<string>('');

  /** Zona horaria configurada para el tenant activo */
  readonly zonaHoraria = computed(() => this.tenantConfigService.configuracion()?.zonaHoraria || 'America/La_Paz');

  // ─── Estado reactivo ───────────────────────────────────────
  readonly logs = signal<BitacoraAuditoria[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // Paginación
  readonly currentPage = signal<number>(0);
  readonly pageSize = signal<number>(20);
  readonly totalElements = signal<number>(0);
  readonly totalPages = signal<number>(0);

  // Filtros
  readonly searchFilter = signal<string>('');
  readonly selectedModulo = signal<string>('TODOS');

  // Modal de detalle
  readonly selectedLog = signal<BitacoraAuditoria | null>(null);
  readonly isModalOpen = signal<boolean>(false);
  readonly copiedToClipboard = signal<boolean>(false);

  // Módulos conocidos
  readonly modulosDisponibles = [
    'TODOS',
    'AUTH',
    'USUARIOS',
    'ROLES',
    'TENANT',
    'CRM',
    'CATALOGO',
    'INVENTARIO',
    'PEDIDOS',
    'SOPORTE'
  ];

  /** Logs filtrados localmente por texto y módulo */
  readonly filteredLogs = computed(() => {
    const list = this.logs();
    const query = this.searchFilter().trim().toLowerCase();
    const modulo = this.selectedModulo();

    return list.filter((log) => {
      const matchModulo = modulo === 'TODOS' || (log.modulo && log.modulo.toUpperCase() === modulo);
      if (!matchModulo) return false;

      if (!query) return true;
      const user = (log.usuarioNombre || '').toLowerCase();
      const email = (log.usuarioEmail || '').toLowerCase();
      const accion = (log.accion || '').toLowerCase();
      const detalle = (log.detalle || '').toLowerCase();
      const ip = (log.ipOrigen || '').toLowerCase();

      return (
        user.includes(query) ||
        email.includes(query) ||
        accion.includes(query) ||
        detalle.includes(query) ||
        ip.includes(query)
      );
    });
  });

  ngOnInit(): void {
    if (this.isSuperAdmin()) {
      this.cargarTenants();
    } else {
      const user = this.authService.currentUser();
      if (user?.tenantId && !this.tenantConfigService.configuracion()) {
        this.tenantConfigService.getConfiguracion().subscribe({
          error: (err) => console.warn('No se pudo precargar la configuración del tenant:', err)
        });
      }
    }
    this.cargarAuditoria();
  }

  /**
   * Carga la lista completa de tenants para el selector de SuperAdmin
   */
  cargarTenants(): void {
    this.tenantService.getTenants().subscribe({
      next: (data) => this.tenants.set(data || []),
      error: (err) => console.error('Error al cargar lista de tenants:', err),
    });
  }

  /**
   * Manejador de cambio de tenant en el selector
   */
  onTenantChange(tenantId: string): void {
    this.selectedTenantId.set(tenantId);
    this.cargarAuditoria(0);
  }

  /**
   * Obtiene el nombre legible de la empresa para un registro de bitácora
   */
  getTenantNombre(log: BitacoraAuditoria): string {
    if (log.tenantNombre) return log.tenantNombre;
    if (!log.tenantId) return 'Global (SaaS)';
    const t = this.tenants().find(item => item.id === log.tenantId);
    return t ? t.nombreComercial : `Empresa #${log.tenantId.substring(0, 8)}`;
  }

  /**
   * Consulta el backend con la página, tamaño y filtro opcional de tenant
   */
  cargarAuditoria(page: number = 0): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);
    this.currentPage.set(page);

    const tenantFiltro = this.isSuperAdmin() && this.selectedTenantId() ? this.selectedTenantId() : undefined;

    this.auditoriaService.getAuditoria(page, this.pageSize(), tenantFiltro).subscribe({
      next: (res: PageResponse<BitacoraAuditoria>) => {
        this.logs.set(res.content || []);
        this.totalPages.set(res.totalPages || 0);
        this.totalElements.set(res.totalElements || 0);
        this.isLoading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar bitácora:', err);
        this.errorMessage.set(
          err.error?.mensaje || 'No se pudo obtener la bitácora de auditoría. Intente nuevamente.'
        );
        this.isLoading.set(false);
      }
    });
  }

  cambiarTamanoPagina(nuevoTamano: number): void {
    this.pageSize.set(nuevoTamano);
    this.cargarAuditoria(0);
  }

  paginaAnterior(): void {
    if (this.currentPage() > 0) {
      this.cargarAuditoria(this.currentPage() - 1);
    }
  }

  paginaSiguiente(): void {
    if (this.currentPage() < this.totalPages() - 1) {
      this.cargarAuditoria(this.currentPage() + 1);
    }
  }

  irAPagina(page: number): void {
    if (page >= 0 && page < this.totalPages()) {
      this.cargarAuditoria(page);
    }
  }

  seleccionarModulo(modulo: string): void {
    this.selectedModulo.set(modulo);
  }

  abrirDetalle(log: BitacoraAuditoria): void {
    this.selectedLog.set(log);
    this.copiedToClipboard.set(false);
    this.isModalOpen.set(true);
  }

  cerrarDetalle(): void {
    this.isModalOpen.set(false);
    this.selectedLog.set(null);
  }

  copiarDetalle(): void {
    const log = this.selectedLog();
    if (!log) return;
    const content = JSON.stringify(log, null, 2);
    navigator.clipboard.writeText(content).then(() => {
      this.copiedToClipboard.set(true);
      setTimeout(() => this.copiedToClipboard.set(false), 2000);
    });
  }

  /** Formatea o detecta si el detalle es JSON válido */
  formatDetalle(detalle: string | null): string {
    if (!detalle) return 'Sin detalle';
    try {
      const parsed = JSON.parse(detalle);
      return JSON.stringify(parsed, null, 2);
    } catch {
      return detalle;
    }
  }

  /**
   * Devuelve las clases Tailwind correspondientes para cada módulo
   */
  getModuloClass(modulo: string | null): string {
    const m = (modulo || '').toUpperCase();
    switch (m) {
      case 'AUTH':
        return 'bg-blue-50 text-blue-700 ring-blue-600/20 border-blue-200';
      case 'USUARIOS':
        return 'bg-indigo-50 text-indigo-700 ring-indigo-600/20 border-indigo-200';
      case 'ROLES':
        return 'bg-sky-50 text-sky-700 ring-sky-600/20 border-sky-200';
      case 'TENANT':
        return 'bg-emerald-50 text-emerald-700 ring-emerald-600/20 border-emerald-200';
      case 'CRM':
        return 'bg-amber-50 text-amber-800 ring-amber-600/20 border-amber-200';
      case 'CATALOGO':
        return 'bg-cyan-50 text-cyan-700 ring-cyan-600/20 border-cyan-200';
      case 'INVENTARIO':
        return 'bg-teal-50 text-teal-700 ring-teal-600/20 border-teal-200';
      case 'PEDIDOS':
        return 'bg-blue-50 text-blue-700 ring-blue-600/20 border-blue-200';
      case 'SOPORTE':
        return 'bg-rose-50 text-rose-700 ring-rose-600/20 border-rose-200';
      case 'SEGURIDAD':
        return 'bg-rose-50 text-rose-700 ring-rose-600/20 border-rose-200';
      default:
        return 'bg-slate-100 text-slate-700 ring-slate-500/20 border-slate-200';
    }
  }
}
