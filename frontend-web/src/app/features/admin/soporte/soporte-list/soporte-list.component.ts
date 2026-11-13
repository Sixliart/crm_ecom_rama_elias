import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SoporteService } from '../../../../core/services/soporte.service';
import { UsuarioEmpresaService } from '../../../../core/services/usuario-empresa.service';
import { AuthService } from '../../../../core/services/auth.service';
import {
  TicketSoporte,
  TicketMetricas,
  TicketUpdateRequest,
  TicketAdminCreateRequest
} from '../../../../core/models/soporte.models';
import { UsuarioColaborador } from '../../../../core/models/usuario.models';

@Component({
  selector: 'app-soporte-list',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './soporte-list.component.html'
})
export class SoporteListComponent implements OnInit {
  private readonly soporteService = inject(SoporteService);
  private readonly usuarioEmpresaService = inject(UsuarioEmpresaService);
  protected readonly authService = inject(AuthService);

  // Estados principales
  readonly cargando = signal<boolean>(true);
  readonly errorMsg = signal<string | null>(null);
  readonly exitoMsg = signal<string | null>(null);
  readonly tickets = signal<TicketSoporte[]>([]);
  readonly metricas = signal<TicketMetricas>({ total: 0, abiertos: 0, enProceso: 0, resueltos: 0 });
  readonly agentes = signal<UsuarioColaborador[]>([]);

  // Filtros de búsqueda
  readonly filtroTexto = signal<string>('');
  readonly filtroEstado = signal<string>('TODOS');
  readonly filtroPrioridad = signal<string>('TODAS');

  // Modal Gestión de Ticket
  readonly modalGestionAbierto = signal<boolean>(false);
  readonly ticketSeleccionado = signal<TicketSoporte | null>(null);
  readonly guardandoGestion = signal<boolean>(false);
  readonly errorGestion = signal<string | null>(null);

  readonly gestionEstado = signal<string>('ABIERTO');
  readonly gestionPrioridad = signal<string>('MEDIA');
  readonly gestionUsuarioAsignadoId = signal<string | null>(null);
  readonly gestionRespuestaResolucion = signal<string>('');

  // Modal Nuevo Ticket Interno
  readonly modalNuevoAbierto = signal<boolean>(false);
  readonly guardandoNuevo = signal<boolean>(false);
  readonly errorNuevo = signal<string | null>(null);

  readonly nuevoNombreContacto = signal<string>('');
  readonly nuevoEmailContacto = signal<string>('');
  readonly nuevoTelefonoContacto = signal<string>('');
  readonly nuevoAsunto = signal<string>('');
  readonly nuevoDescripcion = signal<string>('');
  readonly nuevoPrioridad = signal<string>('MEDIA');

  ngOnInit(): void {
    this.cargarDatos();
    this.cargarAgentes();
  }

  cargarDatos(): void {
    this.cargando.set(true);
    this.errorMsg.set(null);

    // Cargar métricas
    this.soporteService.getMetricas().subscribe({
      next: (m) => this.metricas.set(m),
      error: (err) => console.warn('Error al cargar métricas de soporte:', err)
    });

    // Cargar tickets con filtros
    this.soporteService.getTickets({
      estado: this.filtroEstado(),
      prioridad: this.filtroPrioridad(),
      busqueda: this.filtroTexto()
    }).subscribe({
      next: (res) => {
        this.tickets.set(res.content || []);
        this.cargando.set(false);
      },
      error: (err) => {
        this.cargando.set(false);
        this.errorMsg.set(err.error?.detail || err.error?.message || 'Error al cargar los tickets de soporte.');
      }
    });
  }

  cargarAgentes(): void {
    this.usuarioEmpresaService.getUsuarios().subscribe({
      next: (colabs) => this.agentes.set(colabs.filter(u => u.activo)),
      error: (err) => console.warn('Error al cargar agentes colaboradores:', err)
    });
  }

  aplicarFiltros(): void {
    this.cargarDatos();
  }

  limpiarFiltros(): void {
    this.filtroTexto.set('');
    this.filtroEstado.set('TODOS');
    this.filtroPrioridad.set('TODAS');
    this.cargarDatos();
  }

  // ── GESTIÓN DE TICKET ──────────────────────────────────────────────
  abrirGestion(ticket: TicketSoporte): void {
    this.ticketSeleccionado.set(ticket);
    this.gestionEstado.set(ticket.estado);
    this.gestionPrioridad.set(ticket.prioridad);
    this.gestionUsuarioAsignadoId.set(ticket.usuarioAsignadoId || null);
    this.gestionRespuestaResolucion.set(ticket.respuestaResolucion || '');
    this.errorGestion.set(null);
    this.modalGestionAbierto.set(true);
  }

  cerrarGestion(): void {
    this.modalGestionAbierto.set(false);
    this.ticketSeleccionado.set(null);
    this.errorGestion.set(null);
  }

  guardarGestion(): void {
    const ticket = this.ticketSeleccionado();
    if (!ticket) return;

    this.guardandoGestion.set(true);
    this.errorGestion.set(null);

    const payload: TicketUpdateRequest = {
      estado: this.gestionEstado(),
      prioridad: this.gestionPrioridad(),
      usuarioAsignadoId: this.gestionUsuarioAsignadoId(),
      respuestaResolucion: this.gestionRespuestaResolucion().trim() || null
    };

    this.soporteService.actualizarTicket(ticket.id, payload).subscribe({
      next: (actualizado) => {
        this.guardandoGestion.set(false);
        this.cerrarGestion();
        this.exitoMsg.set(`Ticket ${actualizado.numeroTicket} actualizado exitosamente.`);
        this.cargarDatos();
        setTimeout(() => this.exitoMsg.set(null), 5000);
      },
      error: (err) => {
        this.guardandoGestion.set(false);
        this.errorGestion.set(err.error?.detail || err.error?.message || 'Error al actualizar el ticket.');
      }
    });
  }

  // ── NUEVO TICKET DIRECTO ───────────────────────────────────────────
  abrirNuevoTicket(): void {
    this.nuevoNombreContacto.set('');
    this.nuevoEmailContacto.set('');
    this.nuevoTelefonoContacto.set('');
    this.nuevoAsunto.set('');
    this.nuevoDescripcion.set('');
    this.nuevoPrioridad.set('MEDIA');
    this.errorNuevo.set(null);
    this.modalNuevoAbierto.set(true);
  }

  cerrarNuevoTicket(): void {
    this.modalNuevoAbierto.set(false);
    this.errorNuevo.set(null);
  }

  guardarNuevoTicket(): void {
    if (!this.nuevoNombreContacto().trim()) {
      this.errorNuevo.set('El nombre de contacto es obligatorio.');
      return;
    }
    if (!this.nuevoAsunto().trim()) {
      this.errorNuevo.set('El asunto es obligatorio.');
      return;
    }
    if (!this.nuevoDescripcion().trim()) {
      this.errorNuevo.set('La descripción es obligatoria.');
      return;
    }

    this.guardandoNuevo.set(true);
    this.errorNuevo.set(null);

    const payload: TicketAdminCreateRequest = {
      nombreContacto: this.nuevoNombreContacto().trim(),
      emailContacto: this.nuevoEmailContacto().trim() || null,
      telefonoContacto: this.nuevoTelefonoContacto().trim() || null,
      asunto: this.nuevoAsunto().trim(),
      descripcion: this.nuevoDescripcion().trim(),
      prioridad: this.nuevoPrioridad(),
      canalOrigen: 'DIRECTO'
    };

    this.soporteService.crearTicketAdmin(payload).subscribe({
      next: (creado) => {
        this.guardandoNuevo.set(false);
        this.cerrarNuevoTicket();
        this.exitoMsg.set(`Ticket ${creado.numeroTicket} registrado exitosamente.`);
        this.cargarDatos();
        setTimeout(() => this.exitoMsg.set(null), 5000);
      },
      error: (err) => {
        this.guardandoNuevo.set(false);
        this.errorNuevo.set(err.error?.detail || err.error?.message || 'Error al registrar el ticket.');
      }
    });
  }

  // ── BADGES Y FORMATEADORES VISUALES ───────────────────────────────
  obtenerBadgePrioridad(prioridad: string): { clase: string; label: string } {
    switch (prioridad?.toUpperCase()) {
      case 'URGENTE':
        return { clase: 'bg-rose-50 text-rose-700 border-rose-200', label: 'Urgente' };
      case 'ALTA':
        return { clase: 'bg-amber-50 text-amber-700 border-amber-200', label: 'Alta' };
      case 'BAJA':
        return { clase: 'bg-slate-50 text-slate-600 border-slate-200', label: 'Baja' };
      case 'MEDIA':
      default:
        return { clase: 'bg-blue-50 text-blue-700 border-blue-200', label: 'Media' };
    }
  }

  obtenerBadgeEstado(estado: string): { clase: string; dot: string; label: string } {
    switch (estado?.toUpperCase()) {
      case 'ABIERTO':
        return { clase: 'bg-amber-50 text-amber-700 border-amber-200', dot: 'bg-amber-500', label: 'Abierto' };
      case 'EN_PROCESO':
        return { clase: 'bg-blue-50 text-blue-700 border-blue-200', dot: 'bg-blue-500', label: 'En Proceso' };
      case 'RESUELTO':
        return { clase: 'bg-emerald-50 text-emerald-700 border-emerald-200', dot: 'bg-emerald-500', label: 'Resuelto' };
      case 'CERRADO':
        return { clase: 'bg-slate-100 text-slate-700 border-slate-200', dot: 'bg-slate-500', label: 'Cerrado' };
      default:
        return { clase: 'bg-slate-50 text-slate-600 border-slate-200', dot: 'bg-slate-400', label: estado };
    }
  }

  obtenerBadgeCanal(canal: string): { label: string; icon: string } {
    switch (canal?.toUpperCase()) {
      case 'TIENDA_PUBLICA':
        return { label: 'Tienda Online', icon: 'M15.75 10.5V6a3.75 3.75 0 10-7.5 0v4.5m11.356-1.993l1.263 12c.07.665-.45 1.243-1.119 1.243H4.25c-.669 0-1.189-.578-1.119-1.243l1.263-12A1.125 1.125 0 015.513 7.5h12.974c.576 0 1.059.435 1.119 1.007zM8.625 10.5a.375.375 0 11-.75 0 .375.375 0 01.75 0zm7.5 0a.375.375 0 11-.75 0 .375.375 0 01.75 0z' };
      case 'ADMIN_PEDIDO':
        return { label: 'Detalle de Orden', icon: 'M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z' };
      default:
        return { label: 'Directo / Backoffice', icon: 'M16.862 4.487l1.687-1.688a1.875 1.875 0 112.652 2.652L10.582 16.07a4.5 4.5 0 01-1.897 1.13L6 18l.8-2.685a4.5 4.5 0 011.13-1.897l8.932-8.931zm0 0L19.5 7.125M18 14v4.75A2.25 2.25 0 0115.75 21H5.25A2.25 2.25 0 013 18.75V8.25A2.25 2.25 0 015.25 6H10' };
    }
  }
}

