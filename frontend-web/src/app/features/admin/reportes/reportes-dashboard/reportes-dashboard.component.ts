import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ReporteService } from '../../../../core/services/reporte.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';
import {
  KpisResumenReporte,
  VentasRendimientoReporte,
  CrmFunnelReporte,
  ClvRankingReporte
} from '../../../../core/models/reporte.models';

@Component({
  selector: 'app-reportes-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, TenantCurrencyPipe],
  templateUrl: './reportes-dashboard.component.html'
})
export class ReportesDashboardComponent implements OnInit {
  private readonly reporteService = inject(ReporteService);
  protected readonly brandingService = inject(TenantBrandingService);

  // Estados Reactivos
  readonly cargando = signal<boolean>(true);
  readonly errorMsg = signal<string | null>(null);

  readonly kpis = signal<KpisResumenReporte | null>(null);
  readonly ventas = signal<VentasRendimientoReporte | null>(null);
  readonly funnel = signal<CrmFunnelReporte | null>(null);
  readonly clvRanking = signal<ClvRankingReporte | null>(null);

  // Filtros de fecha
  fechaInicio: string = '';
  fechaFin: string = '';

  ngOnInit(): void {
    // Configurar fechas iniciales: últimos 30 días
    const hoy = new Date();
    const hace30Dias = new Date();
    hace30Dias.setDate(hoy.getDate() - 30);

    this.fechaFin = hoy.toISOString().split('T')[0];
    this.fechaInicio = hace30Dias.toISOString().split('T')[0];

    this.cargarDatos();
  }

  cargarDatos(): void {
    this.cargando.set(true);
    this.errorMsg.set(null);

    // Cargar en paralelo
    this.reporteService.getKpisResumen().subscribe({
      next: (data) => this.kpis.set(data),
      error: (err) => console.error('Error cargando KPIs:', err)
    });

    this.reporteService.getVentasRendimiento(this.fechaInicio, this.fechaFin).subscribe({
      next: (data) => this.ventas.set(data),
      error: (err) => console.error('Error cargando ventas:', err)
    });

    this.reporteService.getCrmFunnel().subscribe({
      next: (data) => this.funnel.set(data),
      error: (err) => console.error('Error cargando funnel:', err)
    });

    this.reporteService.getClv(5).subscribe({
      next: (data) => {
        this.clvRanking.set(data);
        this.cargando.set(false);
      },
      error: (err) => {
        console.error('Error cargando CLV:', err);
        this.errorMsg.set('No se pudo comunicar con el servicio analítico. Verifique que FastAPI esté en ejecución.');
        this.cargando.set(false);
      }
    });
  }

  aplicarFiltro(): void {
    this.cargando.set(true);
    this.reporteService.getVentasRendimiento(this.fechaInicio, this.fechaFin).subscribe({
      next: (data) => {
        this.ventas.set(data);
        this.cargando.set(false);
      },
      error: (err) => {
        console.error('Error filtrando ventas:', err);
        this.cargando.set(false);
      }
    });
  }

  obtenerColorEstadoFunnel(estado: string): string {
    switch (estado) {
      case 'NUEVO': return 'bg-blue-600';
      case 'CONTACTADO': return 'bg-amber-500';
      case 'CALIFICADO': return 'bg-indigo-600';
      case 'CONVERTIDO': return 'bg-emerald-600';
      case 'DESCALIFICADO': return 'bg-rose-500';
      default: return 'bg-slate-500';
    }
  }

  obtenerBadgeEstadoFunnel(estado: string): string {
    switch (estado) {
      case 'NUEVO': return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'CONTACTADO': return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'CALIFICADO': return 'bg-indigo-50 text-indigo-700 border-indigo-200';
      case 'CONVERTIDO': return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'DESCALIFICADO': return 'bg-rose-50 text-rose-700 border-rose-200';
      default: return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  obtenerInicial(texto?: string | null): string {
    if (!texto || !texto.trim()) return '•';
    return texto.trim()[0].toUpperCase();
  }

  formatearFecha(fechaStr?: string | null): string {
    if (!fechaStr) return '—';
    const partes = fechaStr.split('-');
    if (partes.length === 3) {
      const meses = ['Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic'];
      const anio = partes[0];
      const mesIdx = parseInt(partes[1], 10) - 1;
      const dia = partes[2];
      const mes = meses[mesIdx] || partes[1];
      return `${dia} ${mes} ${anio}`;
    }
    return fechaStr;
  }
}
