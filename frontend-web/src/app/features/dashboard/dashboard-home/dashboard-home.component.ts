import { Component, inject, computed } from '@angular/core';
import { CommonModule, NgClass } from '@angular/common';
import { AuthService } from '../../../core/services/auth.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';

/** Metadata de cada tarjeta KPI */
interface KpiCard {
  title: string;
  value: string;
  change: string;
  positive: boolean;
  icon: 'users' | 'shopping-bag' | 'currency' | 'shield';
  color: string;
}

@Component({
  selector: 'app-dashboard-home',
  standalone: true,
  imports: [CommonModule, NgClass, TenantCurrencyPipe],
  templateUrl: './dashboard-home.component.html'
})
export class DashboardHomeComponent {

  // ──────────────────────────────────────────
  // Dependencias
  // ──────────────────────────────────────────
  private readonly authService = inject(AuthService);
  private readonly brandingService = inject(TenantBrandingService);

  /** Sesión del usuario activo (solo lectura) */
  protected readonly currentUser = this.authService.currentUser;

  /** true cuando el usuario es SuperAdmin */
  protected readonly isSuperAdmin = computed<boolean>(() =>
    this.currentUser()?.rol === 'ROLE_SUPER_ADMIN'
  );

  // ──────────────────────────────────────────
  // KPIs dinámicos formateados con la moneda del tenant
  // ──────────────────────────────────────────
  protected get kpis(): KpiCard[] {
    return [
      {
        title: 'Clientes Totales',
        value: '1,248',
        change: '+12%',
        positive: true,
        icon: 'users',
        color: 'from-blue-500 to-blue-600',
      },
      {
        title: 'Pedidos Hoy',
        value: '34',
        change: '+5',
        positive: true,
        icon: 'shopping-bag',
        color: 'from-violet-500 to-violet-600',
      },
      {
        title: 'Ingresos del Mes',
        value: this.brandingService.formatearMoneda(28490),
        change: '+8.3%',
        positive: true,
        icon: 'currency',
        color: 'from-emerald-500 to-emerald-600',
      },
      {
        title: 'Suscripción SaaS',
        value: 'Activa',
        change: 'Pro Plan',
        positive: true,
        icon: 'shield',
        color: 'from-amber-500 to-orange-500',
      },
    ];
  }
}
