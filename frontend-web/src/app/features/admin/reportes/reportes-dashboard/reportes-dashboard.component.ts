import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { forkJoin, of } from 'rxjs';
import { catchError, finalize } from 'rxjs/operators';
import { ReporteService } from '../../../../core/services/reporte.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';
import {
  KpisResumenReporte,
  VentasRendimientoReporte,
  CrmFunnelReporte,
  ClvRankingReporte,
  ReporteRespuesta,
  ReporteConsultaParametros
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

  // Estados Reactivos del Dashboard Tradicional
  readonly cargando = signal<boolean>(true);
  readonly errorMsg = signal<string | null>(null);

  readonly kpis = signal<KpisResumenReporte | null>(null);
  readonly ventas = signal<VentasRendimientoReporte | null>(null);
  readonly funnel = signal<CrmFunnelReporte | null>(null);
  readonly clvRanking = signal<ClvRankingReporte | null>(null);

  // Filtros de fecha y escala temporal rápida (Hoy, 7 Días, Este Mes)
  readonly activePreset = signal<'hoy' | '7dias' | 'mes' | 'personalizado'>('mes');
  fechaInicio: string = '';
  fechaFin: string = '';

  // ─── Estados del Asistente de Reportes (Texto & Voz) ─────────────────────
  textoConsulta: string = '';
  readonly cargandoAsistente = signal<boolean>(false);
  readonly errorAsistente = signal<string | null>(null);
  readonly reporteAsistente = signal<ReporteRespuesta | null>(null);
  readonly grabandoVoz = signal<boolean>(false);
  readonly descargandoArchivo = signal<boolean>(false);
  readonly soportaVoz = signal<boolean>(true);

  // ─── Estados de Generación / Limpieza de Datos Demo ─────────────────────
  readonly cargandoDemo = signal<boolean>(false);
  readonly mensajeDemo = signal<string | null>(null);
  readonly tipoMensajeDemo = signal<'exito' | 'error' | null>(null);

  private recognitionInstance: any = null;

  ngOnInit(): void {
    // Configurar fechas iniciales: últimos 30 días
    const hoy = new Date();
    const hace30Dias = new Date();
    hace30Dias.setDate(hoy.getDate() - 30);

    this.fechaFin = hoy.toISOString().split('T')[0];
    this.fechaInicio = hace30Dias.toISOString().split('T')[0];

    // Verificar compatibilidad del navegador con Web Speech API
    const SpeechRec = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    this.soportaVoz.set(!!SpeechRec);

    this.cargarDatos();
  }

  cargarDatos(): void {
    this.cargando.set(true);
    this.errorMsg.set(null);

    forkJoin({
      kpis: this.reporteService.getKpisResumen().pipe(catchError((err) => {
        console.error('Error cargando KPIs:', err);
        return of(null);
      })),
      ventas: this.reporteService.getVentasRendimiento(this.fechaInicio, this.fechaFin).pipe(catchError((err) => {
        console.error('Error cargando ventas:', err);
        return of(null);
      })),
      funnel: this.reporteService.getCrmFunnel().pipe(catchError((err) => {
        console.error('Error cargando funnel:', err);
        return of(null);
      })),
      clv: this.reporteService.getClv(5).pipe(catchError((err) => {
        console.error('Error cargando CLV:', err);
        return of(null);
      }))
    }).pipe(
      finalize(() => this.cargando.set(false))
    ).subscribe({
      next: (res) => {
        if (res.kpis) this.kpis.set(res.kpis);
        if (res.ventas) this.ventas.set(res.ventas);
        if (res.funnel) this.funnel.set(res.funnel);
        if (res.clv) this.clvRanking.set(res.clv);

        if (!res.kpis && !res.ventas && !res.clv) {
          this.errorMsg.set('No se pudieron obtener las métricas del tablero analítico.');
        }
      },
      error: (err) => {
        console.error('Error en carga de datos:', err);
        this.errorMsg.set('Error general al cargar el tablero de reportes.');
      }
    });
  }

  aplicarPresetFechas(preset: 'hoy' | '7dias' | 'mes'): void {
    this.activePreset.set(preset);
    const hoy = new Date();
    const fFin = hoy.toISOString().split('T')[0];
    let fInicio = fFin;

    if (preset === 'hoy') {
      fInicio = fFin;
    } else if (preset === '7dias') {
      const hace7Dias = new Date();
      hace7Dias.setDate(hoy.getDate() - 7);
      fInicio = hace7Dias.toISOString().split('T')[0];
    } else if (preset === 'mes') {
      const hace30Dias = new Date();
      hace30Dias.setDate(hoy.getDate() - 30);
      fInicio = hace30Dias.toISOString().split('T')[0];
    }

    this.fechaInicio = fInicio;
    this.fechaFin = fFin;
    this.cargarDatos();
  }

  aplicarFiltro(): void {
    this.activePreset.set('personalizado');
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

  // ─── Métodos del Asistente por Texto y Voz ─────────────────────────────────

  ejecutarConsultaAsistente(textoOpcional?: string): void {
    const texto = (textoOpcional !== undefined ? textoOpcional : this.textoConsulta).trim();
    if (!texto) return;

    this.textoConsulta = texto;
    this.cargandoAsistente.set(true);
    this.errorAsistente.set(null);

    this.reporteService.consultarReporteAsistente(texto).subscribe({
      next: (data) => {
        this.reporteAsistente.set(data);
        this.cargandoAsistente.set(false);
      },
      error: (err) => {
        console.error('Error en asistente de reportes:', err);
        const mensaje = err?.error?.message || err?.message || 'Error al procesar la consulta con el asistente.';
        this.errorAsistente.set(mensaje);
        this.cargandoAsistente.set(false);
      }
    });
  }

  alternarGrabacionVoz(): void {
    const SpeechRecognition = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;

    if (!SpeechRecognition) {
      this.soportaVoz.set(false);
      this.errorAsistente.set('Tu navegador web no soporta Web Speech API para reconocimiento de voz. Escribe tu consulta en el recuadro de texto.');
      return;
    }

    if (this.grabandoVoz()) {
      // Detener grabación si ya está activa
      if (this.recognitionInstance) {
        this.recognitionInstance.stop();
      }
      this.grabandoVoz.set(false);
      return;
    }

    try {
      const recognition = new SpeechRecognition();
      recognition.lang = 'es-ES';
      recognition.continuous = false;
      recognition.interimResults = false;

      recognition.onstart = () => {
        this.grabandoVoz.set(true);
        this.errorAsistente.set(null);
      };

      recognition.onresult = (event: any) => {
        const transcript = event.results?.[0]?.[0]?.transcript;
        if (transcript) {
          this.textoConsulta = transcript;
          this.grabandoVoz.set(false);
          this.ejecutarConsultaAsistente(transcript);
        }
      };

      recognition.onerror = (event: any) => {
        console.error('Error en reconocimiento de voz:', event);
        this.grabandoVoz.set(false);
        if (event.error !== 'no-speech') {
          this.errorAsistente.set('Error en el micrófono (' + event.error + '). Asegúrate de dar permisos de micrófono.');
        }
      };

      recognition.onend = () => {
        this.grabandoVoz.set(false);
      };

      this.recognitionInstance = recognition;
      recognition.start();

    } catch (e) {
      console.error('Fallo al inicializar Web Speech API:', e);
      this.grabandoVoz.set(false);
    }
  }

  exportar(formato: 'pdf' | 'xlsx'): void {
    const reporte = this.reporteAsistente();
    if (!reporte || !reporte.parametros) {
      return;
    }

    this.descargandoArchivo.set(true);
    this.reporteService.exportarReporte(reporte.parametros, formato).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        const tipoName = reporte.parametros?.tipo?.toLowerCase() || 'reporte';
        a.download = `reporte_${tipoName}_${new Date().getTime()}.${formato}`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
        this.descargandoArchivo.set(false);
      },
      error: (err) => {
        console.error('Error al exportar reporte:', err);
        this.errorAsistente.set('Error al exportar el reporte en formato ' + formato.toUpperCase());
        this.descargandoArchivo.set(false);
      }
    });
  }

  consultarRapido(query: string): void {
    this.textoConsulta = query;
    this.ejecutarConsultaAsistente(query);
  }

  // ─── Generación y Limpieza de Datos Demo ──────────────────────────────────

  generarDemo(cantidad: number = 5000): void {
    this.cargandoDemo.set(true);
    this.mensajeDemo.set(null);

    this.reporteService.generarDatosDemo(cantidad).subscribe({
      next: (resp) => {
        this.tipoMensajeDemo.set('exito');
        this.mensajeDemo.set(
          `¡Éxito! Se generaron ${resp.pedidosGenerados} pedidos, ${resp.detallesGenerados} líneas de detalle, ` +
          `${resp.clientesGenerados} clientes y ${resp.leadsGenerados} prospectos en ${resp.tiempoMs} ms.`
        );
        this.cargandoDemo.set(false);

        // Recargar dashboard tradicional y el asistente IA
        this.cargarDatos();
        this.ejecutarConsultaAsistente('Ventas de los últimos 30 días');
      },
      error: (err) => {
        console.error('Error generando datos demo:', err);
        this.tipoMensajeDemo.set('error');
        const msg = err?.error?.message || err?.message || 'Error al generar los datos demo.';
        this.mensajeDemo.set(`Error: ${msg}`);
        this.cargandoDemo.set(false);
      }
    });
  }

  limpiarDemo(): void {
    if (!confirm('¿Estás seguro de que deseas eliminar todos los datos de demostración? Las ventas y clientes reales no se verán afectados.')) {
      return;
    }

    this.cargandoDemo.set(true);
    this.mensajeDemo.set(null);

    this.reporteService.limpiarDatosDemo().subscribe({
      next: (resp) => {
        this.tipoMensajeDemo.set('exito');
        this.mensajeDemo.set(
          `Datos demo eliminados: ${resp.pedidosEliminados || 0} pedidos, ` +
          `${resp.detallesEliminados || 0} detalles y ${resp.leadsEliminados || 0} prospectos.`
        );
        this.cargandoDemo.set(false);

        // Recargar datos limpios
        this.cargarDatos();
        this.ejecutarConsultaAsistente('Ventas de los últimos 30 días');
      },
      error: (err) => {
        console.error('Error limpiando datos demo:', err);
        this.tipoMensajeDemo.set('error');
        const msg = err?.error?.message || err?.message || 'Error al limpiar datos demo.';
        this.mensajeDemo.set(`Error: ${msg}`);
        this.cargandoDemo.set(false);
      }
    });
  }

  cerrarMensajeDemo(): void {
    this.mensajeDemo.set(null);
  }

  // ─── Utilidades Visuales del Dashboard ─────────────────────────────────────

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
