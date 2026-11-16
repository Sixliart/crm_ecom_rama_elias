import {
  Component,
  inject,
  signal,
  computed,
  OnInit,
  OnDestroy,
  AfterViewChecked,
  ElementRef,
  ViewChild
} from '@angular/core';
import { CommonModule, NgClass } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import Chart from 'chart.js/auto';
import { AuthService } from '../../../core/services/auth.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { DashboardService } from '../../../core/services/dashboard.service';
import { SaasService } from '../../../core/services/saas.service';
import { SaasDashboardMetricas } from '../../../core/models/saas.models';
import { finalize } from 'rxjs';
import {
  DashboardConfigItem,
  DashboardWidgetResponse,
  BalanceDelMesData,
  VentasHoyVsAyerData,
  TicketPromedioData,
  MargenPorProductoData,
  TopProductosData,
  ProductosMasReembolsadosData,
  StockBajoData,
  ProductosSinVentas30DiasData,
  VentasPorVendedorData,
  PedidosPorEstadoData
} from '../../../core/models/dashboard.models';

type DatePreset = 'hoy' | 'semana' | 'mes' | 'custom';

@Component({
  selector: 'app-dashboard-home',
  standalone: true,
  imports: [CommonModule, NgClass, FormsModule, RouterLink, TenantCurrencyPipe],
  templateUrl: './dashboard-home.component.html'
})
export class DashboardHomeComponent implements OnInit, OnDestroy, AfterViewChecked {

  // ──────────────────────────────────────────
  // Dependencias
  // ──────────────────────────────────────────
  private readonly authService = inject(AuthService);
  private readonly brandingService = inject(TenantBrandingService);
  private readonly dashboardService = inject(DashboardService);
  private readonly saasService = inject(SaasService);

  /** Métricas ejecutivas SaaS */
  readonly saasMetricas = signal<SaasDashboardMetricas | null>(null);
  readonly isLoadingSaas = signal<boolean>(false);

  /** Usuario autenticado */
  protected readonly currentUser = this.authService.currentUser;

  /** Rol del usuario */
  protected readonly userRole = computed<string>(() => {
    return this.currentUser()?.rol || 'ROLE_ADMIN_EMPRESA';
  });

  /** Indica si es vendedor */
  protected readonly isVendedor = computed<boolean>(() => {
    return this.userRole() === 'ROLE_VENDEDOR';
  });

  /** Indica si es super admin */
  protected readonly isSuperAdmin = computed<boolean>(() => {
    return this.userRole() === 'ROLE_SUPER_ADMIN';
  });

  // ──────────────────────────────────────────
  // Filtros de fecha
  // ──────────────────────────────────────────
  protected activePreset = signal<DatePreset>('mes');
  protected fechaInicio = signal<string>('');
  protected fechaFin = signal<string>('');

  // ──────────────────────────────────────────
  // Estado de widgets y datos
  // ──────────────────────────────────────────
  protected configWidgets = signal<DashboardConfigItem[]>([]);
  protected activeWidgets = computed<DashboardConfigItem[]>(() => {
    return this.configWidgets()
      .filter(w => w.activo && w.permitido)
      .sort((a, b) => a.orden - b.orden);
  });

  protected widgetData = signal<Record<string, any>>({});
  protected widgetTitles = signal<Record<string, string>>({});
  protected loadingWidgets = signal<Record<string, boolean>>({});
  protected errorWidgets = signal<Record<string, string>>({});

  protected isGlobalLoading = signal<boolean>(false);
  protected isConfigModalOpen = signal<boolean>(false);
  protected modalConfigList = signal<DashboardConfigItem[]>([]);
  protected isSavingConfig = signal<boolean>(false);
  protected configSuccessMsg = signal<string | null>(null);

  // Instancias de Chart.js para su ciclo de vida y renderizado
  private chartInstances: Record<string, Chart> = {};
  private pendingChartsToRender = new Set<string>();

  ngOnInit(): void {
    if (this.isSuperAdmin()) {
      this.cargarMetricasSaas();
    }
    this.aplicarPresetFechas('mes', false);
    this.cargarConfiguracionYDatos();
  }

  cargarMetricasSaas(): void {
    this.isLoadingSaas.set(true);
    this.saasService.getDashboardMetricas()
      .pipe(finalize(() => this.isLoadingSaas.set(false)))
      .subscribe({
        next: (metricas) => this.saasMetricas.set(metricas),
        error: (err) => console.error('Error cargando métricas SaaS', err),
      });
  }

  calcularPorcentajeAltura(monto: number): number {
    const list = this.saasMetricas()?.mrrHistorico6Meses || [];
    const max = Math.max(...list.map(i => Number(i.montoMrr)), 100);
    const pct = Math.round((Number(monto) / max) * 100);
    return Math.max(12, Math.min(pct, 100));
  }

  ngAfterViewChecked(): void {
    if (this.pendingChartsToRender.size > 0) {
      const pending = Array.from(this.pendingChartsToRender);
      this.pendingChartsToRender.clear();
      for (const widgetKey of pending) {
        this.renderizarGrafico(widgetKey);
      }
    }
  }

  ngOnDestroy(): void {
    this.destruirTodosLosGraficos();
  }

  // ──────────────────────────────────────────
  // Manejo de Fechas y Presets
  // ──────────────────────────────────────────

  protected aplicarPresetFechas(preset: DatePreset, recargar: boolean = true): void {
    this.activePreset.set(preset);
    const hoy = new Date();
    const hoyStr = this.formatoFechaISO(hoy);

    if (preset === 'hoy') {
      this.fechaInicio.set(hoyStr);
      this.fechaFin.set(hoyStr);
    } else if (preset === 'semana') {
      const hace6Dias = new Date();
      hace6Dias.setDate(hoy.getDate() - 6);
      this.fechaInicio.set(this.formatoFechaISO(hace6Dias));
      this.fechaFin.set(hoyStr);
    } else if (preset === 'mes') {
      const inicioMes = new Date(hoy.getFullYear(), hoy.getMonth(), 1);
      this.fechaInicio.set(this.formatoFechaISO(inicioMes));
      this.fechaFin.set(hoyStr);
    }

    if (recargar) {
      this.cargarDatosTodosLosWidgets();
    }
  }

  protected alCambiarFechaManual(): void {
    this.activePreset.set('custom');
    this.cargarDatosTodosLosWidgets();
  }

  private formatoFechaISO(d: Date): string {
    const year = d.getFullYear();
    const month = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  }

  // ──────────────────────────────────────────
  // Carga de Configuración y Datos
  // ──────────────────────────────────────────

  protected cargarConfiguracionYDatos(): void {
    this.isGlobalLoading.set(true);
    this.dashboardService.getConfig().subscribe({
      next: (config) => {
        this.configWidgets.set(config);
        this.cargarDatosTodosLosWidgets();
      },
      error: (err) => {
        console.error('Error al cargar configuración de dashboard:', err);
        this.isGlobalLoading.set(false);
      }
    });
  }

  protected cargarDatosTodosLosWidgets(): void {
    const widgets = this.activeWidgets();
    if (widgets.length === 0) {
      this.isGlobalLoading.set(false);
      return;
    }

    this.isGlobalLoading.set(true);
    let completados = 0;

    for (const w of widgets) {
      this.cargarWidget(w.widget, () => {
        completados++;
        if (completados >= widgets.length) {
          this.isGlobalLoading.set(false);
        }
      });
    }
  }

  protected cargarWidget(widgetKey: string, onComplete?: () => void): void {
    this.loadingWidgets.update(prev => ({ ...prev, [widgetKey]: true }));
    this.errorWidgets.update(prev => {
      const copy = { ...prev };
      delete copy[widgetKey];
      return copy;
    });

    const inicio = this.fechaInicio() || undefined;
    const fin = this.fechaFin() || undefined;

    this.dashboardService.getWidgetData(widgetKey, inicio, fin).subscribe({
      next: (res: DashboardWidgetResponse) => {
        this.widgetData.update(prev => ({ ...prev, [widgetKey]: res.datos }));
        if (res.titulo) {
          this.widgetTitles.update(prev => ({ ...prev, [widgetKey]: res.titulo }));
        }
        this.loadingWidgets.update(prev => ({ ...prev, [widgetKey]: false }));
        this.pendingChartsToRender.add(widgetKey);
        if (onComplete) onComplete();
      },
      error: (err) => {
        console.error(`Error al cargar datos del widget ${widgetKey}:`, err);
        const msg = err.status === 403
          ? 'No tienes permiso para ver este widget.'
          : 'No se pudieron cargar los datos en este momento.';
        this.errorWidgets.update(prev => ({ ...prev, [widgetKey]: msg }));
        this.loadingWidgets.update(prev => ({ ...prev, [widgetKey]: false }));
        if (onComplete) onComplete();
      }
    });
  }

  // ──────────────────────────────────────────
  // Renderizado de Gráficos con Chart.js
  // ──────────────────────────────────────────

  private renderizarGrafico(widgetKey: string): void {
    const datos = this.widgetData()[widgetKey];
    if (!datos) return;

    const canvasId = `chart-canvas-${widgetKey}`;
    const canvas = document.getElementById(canvasId) as HTMLCanvasElement;
    if (!canvas) return;

    // Destruir instancia previa si existe
    if (this.chartInstances[widgetKey]) {
      this.chartInstances[widgetKey].destroy();
      delete this.chartInstances[widgetKey];
    }

    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    switch (widgetKey) {
      case 'VENTAS_HOY_VS_AYER':
        this.crearGraficoVentasHoyVsAyer(ctx, widgetKey, datos as VentasHoyVsAyerData);
        break;
      case 'TICKET_PROMEDIO':
        this.crearGraficoTicketPromedio(ctx, widgetKey, datos as TicketPromedioData);
        break;
      case 'MARGEN_POR_PRODUCTO':
        this.crearGraficoMargenPorProducto(ctx, widgetKey, datos as MargenPorProductoData);
        break;
      case 'TOP_PRODUCTOS':
        this.crearGraficoTopProductos(ctx, widgetKey, datos as TopProductosData);
        break;
      case 'VENTAS_POR_VENDEDOR':
        this.crearGraficoVentasPorVendedor(ctx, widgetKey, datos as VentasPorVendedorData);
        break;
      case 'PEDIDOS_POR_ESTADO':
        this.crearGraficoPedidosPorEstado(ctx, widgetKey, datos as PedidosPorEstadoData);
        break;
    }
  }

  protected getTituloWidget(w: DashboardConfigItem): string {
    return this.widgetTitles()[w.widget] || w.titulo;
  }

  private crearGraficoVentasHoyVsAyer(ctx: CanvasRenderingContext2D, key: string, data: VentasHoyVsAyerData): void {
    if (!data.labels || data.labels.length === 0) return;

    const labelActual = data.rangoActualTexto
      ? `${data.etiquetaActual} [${data.rangoActualTexto}]`
      : (data.etiquetaActual || 'Período actual');
    const labelAnterior = data.rangoAnteriorTexto
      ? `${data.etiquetaAnterior} [${data.rangoAnteriorTexto}]`
      : (data.etiquetaAnterior || 'Período anterior');
    const seriesActual = data.seriesActual || data.seriesHoy || [];
    const seriesAnterior = data.seriesAnterior || data.seriesAyer || [];
    const is7Dias = data.escala === '7_DIAS';

    this.chartInstances[key] = new Chart(ctx, {
      type: is7Dias ? 'bar' : 'line',
      data: {
        labels: data.labels,
        datasets: is7Dias ? [
          {
            label: labelActual,
            data: seriesActual,
            backgroundColor: '#2563eb',
            borderRadius: 6,
            barPercentage: 0.65,
            categoryPercentage: 0.8
          },
          {
            label: labelAnterior,
            data: seriesAnterior,
            backgroundColor: '#cbd5e1',
            borderRadius: 6,
            barPercentage: 0.65,
            categoryPercentage: 0.8
          }
        ] : [
          {
            label: labelActual,
            data: seriesActual,
            borderColor: '#2563eb',
            backgroundColor: 'rgba(37, 99, 235, 0.08)',
            fill: true,
            tension: 0.35,
            borderWidth: 2.5,
            pointRadius: data.labels.length > 20 ? 0 : 3,
            pointHoverRadius: 5
          },
          {
            label: labelAnterior,
            data: seriesAnterior,
            borderColor: '#94a3b8',
            borderDash: [5, 5],
            backgroundColor: 'transparent',
            tension: 0.35,
            borderWidth: 2,
            pointRadius: 0,
            pointHoverRadius: 4
          }
        ]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        interaction: { mode: 'index', intersect: false },
        plugins: {
          legend: { position: 'top', labels: { boxWidth: 12, font: { size: 11, weight: 'bold' } } },
          tooltip: {
            callbacks: {
              label: (item) => `${item.dataset.label}: ${this.brandingService.formatearMoneda(Number(item.raw) || 0)}`
            }
          }
        },
        scales: {
          x: { grid: { display: false }, ticks: { maxTicksLimit: 12, font: { size: 10 } } },
          y: {
            grid: { color: 'rgba(226, 232, 240, 0.6)' },
            ticks: {
              font: { size: 10 },
              callback: (val) => `${val}`
            }
          }
        }
      }
    });
  }

  private crearGraficoTicketPromedio(ctx: CanvasRenderingContext2D, key: string, data: TicketPromedioData): void {
    if (!data.labels || data.labels.length === 0) return;

    this.chartInstances[key] = new Chart(ctx, {
      type: 'line',
      data: {
        labels: data.labels,
        datasets: [{
          label: 'Ticket Promedio',
          data: data.valores,
          borderColor: '#8b5cf6',
          backgroundColor: 'rgba(139, 92, 246, 0.12)',
          fill: true,
          tension: 0.3,
          borderWidth: 2,
          pointRadius: 3,
          pointBackgroundColor: '#8b5cf6'
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: false },
          tooltip: {
            callbacks: {
              label: (item) => `Ticket Promedio: ${this.brandingService.formatearMoneda(Number(item.raw) || 0)}`
            }
          }
        },
        scales: {
          x: { grid: { display: false }, ticks: { font: { size: 10 }, maxTicksLimit: 7 } },
          y: { grid: { color: 'rgba(226, 232, 240, 0.6)' }, ticks: { font: { size: 10 } } }
        }
      }
    });
  }

  private crearGraficoMargenPorProducto(ctx: CanvasRenderingContext2D, key: string, data: MargenPorProductoData): void {
    if (!data.labels || data.labels.length === 0) return;

    this.chartInstances[key] = new Chart(ctx, {
      type: 'bar',
      data: {
        labels: data.labels.map(l => l.length > 18 ? l.substring(0, 16) + '...' : l),
        datasets: [
          {
            label: 'Ingresos',
            data: data.ingresos,
            backgroundColor: '#3b82f6',
            borderRadius: 4
          },
          {
            label: 'Costos',
            data: data.costos,
            backgroundColor: '#f87171',
            borderRadius: 4
          },
          {
            label: 'Ganancia Bruta',
            data: data.ganancias,
            backgroundColor: '#10b981',
            borderRadius: 4
          }
        ]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        interaction: { mode: 'index', intersect: false },
        plugins: {
          legend: { position: 'top', labels: { boxWidth: 12, font: { size: 11 } } },
          tooltip: {
            callbacks: {
              label: (item) => `${item.dataset.label}: ${this.brandingService.formatearMoneda(Number(item.raw) || 0)}`
            }
          }
        },
        scales: {
          x: { grid: { display: false }, ticks: { font: { size: 10 } } },
          y: { grid: { color: 'rgba(226, 232, 240, 0.6)' }, ticks: { font: { size: 10 } } }
        }
      }
    });
  }

  private crearGraficoTopProductos(ctx: CanvasRenderingContext2D, key: string, data: TopProductosData): void {
    if (!data.labels || data.labels.length === 0) return;

    this.chartInstances[key] = new Chart(ctx, {
      type: 'bar',
      data: {
        labels: data.labels.map(l => l.length > 20 ? l.substring(0, 18) + '...' : l),
        datasets: [{
          label: 'Total Facturado',
          data: data.totales,
          backgroundColor: '#6366f1',
          borderRadius: 6
        }]
      },
      options: {
        indexAxis: 'y',
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: false },
          tooltip: {
            callbacks: {
              label: (item) => `Facturado: ${this.brandingService.formatearMoneda(Number(item.raw) || 0)}`
            }
          }
        },
        scales: {
          x: { grid: { color: 'rgba(226, 232, 240, 0.6)' }, ticks: { font: { size: 10 } } },
          y: { grid: { display: false }, ticks: { font: { size: 10 } } }
        }
      }
    });
  }

  private crearGraficoVentasPorVendedor(ctx: CanvasRenderingContext2D, key: string, data: VentasPorVendedorData): void {
    if (!data.labels || data.labels.length === 0) return;

    this.chartInstances[key] = new Chart(ctx, {
      type: 'bar',
      data: {
        labels: data.labels,
        datasets: [{
          label: 'Ventas Totales',
          data: data.ventas,
          backgroundColor: '#0ea5e9',
          borderRadius: 6
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: false },
          tooltip: {
            callbacks: {
              label: (item) => `Total Ventas: ${this.brandingService.formatearMoneda(Number(item.raw) || 0)}`
            }
          }
        },
        scales: {
          x: { grid: { display: false }, ticks: { font: { size: 10 } } },
          y: { grid: { color: 'rgba(226, 232, 240, 0.6)' }, ticks: { font: { size: 10 } } }
        }
      }
    });
  }

  private crearGraficoPedidosPorEstado(ctx: CanvasRenderingContext2D, key: string, data: PedidosPorEstadoData): void {
    if (!data.labels || data.labels.length === 0) return;

    const coloresEstado: Record<string, string> = {
      'COMPLETADO': '#10b981',
      'PENDIENTE_PAGO': '#f59e0b',
      'CANCELADO': '#ef4444',
      'CANCELADO_EXPIRADO': '#f97316',
      'REEMBOLSADO': '#a855f7'
    };

    const bgColors = data.labels.map(l => coloresEstado[l] || '#64748b');

    this.chartInstances[key] = new Chart(ctx, {
      type: 'doughnut',
      data: {
        labels: data.labels,
        datasets: [{
          data: data.cantidades,
          backgroundColor: bgColors,
          borderWidth: 2,
          borderColor: '#ffffff'
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        cutout: '68%',
        plugins: {
          legend: { position: 'bottom', labels: { boxWidth: 12, font: { size: 11 } } },
          tooltip: {
            callbacks: {
              label: (item) => {
                const total = data.totalPedidos;
                const val = Number(item.raw) || 0;
                const pct = total > 0 ? ((val / total) * 100).toFixed(1) : '0';
                return ` ${item.label}: ${val} pedidos (${pct}%)`;
              }
            }
          }
        }
      }
    });
  }

  private destruirTodosLosGraficos(): void {
    for (const key of Object.keys(this.chartInstances)) {
      if (this.chartInstances[key]) {
        this.chartInstances[key].destroy();
      }
    }
    this.chartInstances = {};
  }

  // ──────────────────────────────────────────
  // Modal de Personalización de Widgets
  // ──────────────────────────────────────────

  protected abrirModalConfiguracion(): void {
    // Clonar la lista actual de configuración
    const clon = this.configWidgets().map(item => ({ ...item }));
    clon.sort((a, b) => a.orden - b.orden);
    this.modalConfigList.set(clon);
    this.configSuccessMsg.set(null);
    this.isConfigModalOpen.set(true);
  }

  protected cerrarModalConfiguracion(): void {
    this.isConfigModalOpen.set(false);
  }

  protected moverWidgetArriba(index: number): void {
    if (index <= 0) return;
    const items = [...this.modalConfigList()];
    const temp = items[index];
    items[index] = items[index - 1];
    items[index - 1] = temp;
    this.recalcularOrdenes(items);
    this.modalConfigList.set(items);
  }

  protected moverWidgetAbajo(index: number): void {
    const items = [...this.modalConfigList()];
    if (index >= items.length - 1) return;
    const temp = items[index];
    items[index] = items[index + 1];
    items[index + 1] = temp;
    this.recalcularOrdenes(items);
    this.modalConfigList.set(items);
  }

  protected toggleWidgetActivo(index: number): void {
    const items = [...this.modalConfigList()];
    if (!items[index].permitido) return;
    items[index].activo = !items[index].activo;
    this.modalConfigList.set(items);
  }

  private recalcularOrdenes(items: DashboardConfigItem[]): void {
    items.forEach((item, idx) => {
      item.orden = idx;
    });
  }

  protected guardarConfiguracion(): void {
    this.isSavingConfig.set(true);
    const itemsAGuardar = this.modalConfigList();

    this.dashboardService.saveConfig(itemsAGuardar).subscribe({
      next: (actualizada) => {
        this.configWidgets.set(actualizada);
        this.isSavingConfig.set(false);
        this.configSuccessMsg.set('Configuración guardada exitosamente.');
        setTimeout(() => {
          this.cerrarModalConfiguracion();
          this.cargarDatosTodosLosWidgets();
        }, 600);
      },
      error: (err) => {
        console.error('Error al guardar configuración:', err);
        this.isSavingConfig.set(false);
      }
    });
  }

  protected restaurarPredeterminados(): void {
    this.dashboardService.getCatalogo().subscribe({
      next: (catalogo) => {
        const resetItems = catalogo.map((c, i) => ({
          ...c,
          orden: i,
          activo: c.permitido
        }));
        this.modalConfigList.set(resetItems);
      }
    });
  }

  // Helpers para la plantilla tipados estrictamente
  protected getBalanceMesData(key: string): BalanceDelMesData | null {
    return (this.widgetData()[key] as BalanceDelMesData) || null;
  }
  protected getVentasHoyAyerData(key: string): VentasHoyVsAyerData | null {
    return (this.widgetData()[key] as VentasHoyVsAyerData) || null;
  }
  protected getTicketPromedioData(key: string): TicketPromedioData | null {
    return (this.widgetData()[key] as TicketPromedioData) || null;
  }
  protected getMargenProductoData(key: string): MargenPorProductoData | null {
    return (this.widgetData()[key] as MargenPorProductoData) || null;
  }
  protected getTopProductosData(key: string): TopProductosData | null {
    return (this.widgetData()[key] as TopProductosData) || null;
  }
  protected getReembolsosData(key: string): ProductosMasReembolsadosData | null {
    return (this.widgetData()[key] as ProductosMasReembolsadosData) || null;
  }
  protected getStockBajoData(key: string): StockBajoData | null {
    return (this.widgetData()[key] as StockBajoData) || null;
  }
  protected getSinVentasData(key: string): ProductosSinVentas30DiasData | null {
    return (this.widgetData()[key] as ProductosSinVentas30DiasData) || null;
  }
  protected getVentasVendedorData(key: string): VentasPorVendedorData | null {
    return (this.widgetData()[key] as VentasPorVendedorData) || null;
  }
  protected getPedidosEstadoData(key: string): PedidosPorEstadoData | null {
    return (this.widgetData()[key] as PedidosPorEstadoData) || null;
  }

  protected estaCargando(key: string): boolean {
    return !!this.loadingWidgets()[key];
  }

  protected obtenerError(key: string): string | undefined {
    return this.errorWidgets()[key];
  }
}
