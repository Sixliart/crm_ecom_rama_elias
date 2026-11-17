import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ClienteAdminService } from '../../../../core/services/cliente-admin.service';
import { AuthService } from '../../../../core/services/auth.service';
import { PermisoCampoService } from '../../../../core/services/permiso-campo.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';
import {
  ClienteAdminList,
  ClienteAdminDetail,
  ClienteAdminEstadisticas
} from '../../../../core/models/cliente-admin.models';

@Component({
  selector: 'app-clientes-list',
  standalone: true,
  imports: [CommonModule, FormsModule, ReactiveFormsModule, TenantCurrencyPipe],
  templateUrl: './clientes-list.component.html'
})
export class ClientesListComponent implements OnInit {
  private readonly clienteAdminService = inject(ClienteAdminService);
  public readonly authService = inject(AuthService);
  public readonly permisoService = inject(PermisoCampoService);
  public readonly brandingService = inject(TenantBrandingService);
  private readonly fb = inject(FormBuilder);

  // Estados Reactivos Principales
  readonly cargando = signal<boolean>(true);
  readonly errorMsg = signal<string | null>(null);
  readonly clientes = signal<ClienteAdminList[]>([]);
  readonly estadisticas = signal<ClienteAdminEstadisticas | null>(null);

  // Filtros
  readonly filtroTexto = signal<string>('');
  readonly filtroTipo = signal<string>('TODOS');

  // Modal Detalle Cliente
  readonly isDetalleModalOpen = signal<boolean>(false);
  readonly cargandoDetalle = signal<boolean>(false);
  readonly clienteDetalle = signal<ClienteAdminDetail | null>(null);

  // Modal Crear / Editar Cliente
  readonly isFormModalOpen = signal<boolean>(false);
  readonly isEditMode = signal<boolean>(false);
  readonly clienteEditId = signal<string | null>(null);
  readonly guardando = signal<boolean>(false);
  readonly formError = signal<string | null>(null);

  clienteForm: FormGroup = this.fb.group({
    razonSocialONombre: ['', [Validators.required, Validators.maxLength(200)]],
    ciNit: ['', [Validators.maxLength(50)]],
    email: ['', [Validators.email, Validators.maxLength(150)]],
    telefono: ['', [Validators.maxLength(50)]],
    direccion: [''],
    activo: [true]
  });

  // Clientes filtrados dinámicamente
  readonly clientesFiltrados = computed<ClienteAdminList[]>(() => {
    const list = this.clientes();
    const texto = this.filtroTexto().trim().toLowerCase();
    const tipo = this.filtroTipo();

    return list.filter(c => {
      // Filtro de texto
      const coincideTexto = !texto ||
        (c.razonSocialONombre && c.razonSocialONombre.toLowerCase().includes(texto)) ||
        (c.email && c.email.toLowerCase().includes(texto)) ||
        (c.ciNit && c.ciNit.toLowerCase().includes(texto)) ||
        (c.telefono && c.telefono.toLowerCase().includes(texto)) ||
        (c.direccion && c.direccion.toLowerCase().includes(texto));

      if (!coincideTexto) return false;

      // Filtro de tipo / estado
      switch (tipo) {
        case 'CON_COMPRAS':
          return c.totalPedidos > 0;
        case 'SIN_COMPRAS':
          return c.totalPedidos === 0;
        case 'ACTIVOS':
          return c.activo === true;
        case 'INACTIVOS':
          return c.activo === false;
        case 'PORTAL_WEB':
          return c.origen === 'PORTAL_WEB';
        case 'TIENDA_ONLINE':
          return c.origen === 'TIENDA_ONLINE';
        default:
          return true;
      }
    });
  });

  ngOnInit(): void {
    this.cargarDatos();
  }

  cargarDatos(): void {
    this.cargando.set(true);
    this.errorMsg.set(null);

    this.clienteAdminService.getEstadisticas().subscribe({
      next: (kpis) => this.estadisticas.set(kpis),
      error: (err) => console.warn('No se pudieron cargar estadísticas de clientes:', err)
    });

    this.clienteAdminService.getClientes(this.filtroTexto(), this.filtroTipo()).subscribe({
      next: (data) => {
        this.clientes.set(data);
        this.cargando.set(false);
      },
      error: (err) => {
        this.cargando.set(false);
        this.errorMsg.set(err.error?.detail || err.error?.message || 'Error al cargar la lista de clientes.');
      }
    });
  }

  aplicarFiltroTipo(tipo: string): void {
    this.filtroTipo.set(tipo);
  }

  abrirDetalle(clienteId: string): void {
    this.isDetalleModalOpen.set(true);
    this.cargandoDetalle.set(true);
    this.clienteDetalle.set(null);

    this.clienteAdminService.getClienteDetalle(clienteId).subscribe({
      next: (data) => {
        this.clienteDetalle.set(data);
        this.cargandoDetalle.set(false);
      },
      error: (err) => {
        this.cargandoDetalle.set(false);
        console.error('Error al cargar detalle del cliente:', err);
      }
    });
  }

  cerrarDetalle(): void {
    this.isDetalleModalOpen.set(false);
    this.clienteDetalle.set(null);
  }

  abrirModalNuevo(): void {
    this.isEditMode.set(false);
    this.clienteEditId.set(null);
    this.formError.set(null);
    this.clienteForm.reset({
      razonSocialONombre: '',
      ciNit: '',
      email: '',
      telefono: '',
      direccion: '',
      activo: true
    });
    this.isFormModalOpen.set(true);
  }

  abrirModalEditar(cliente: ClienteAdminList): void {
    this.isEditMode.set(true);
    this.clienteEditId.set(cliente.id);
    this.formError.set(null);
    this.clienteForm.patchValue({
      razonSocialONombre: cliente.razonSocialONombre,
      ciNit: cliente.ciNit || '',
      email: cliente.email || '',
      telefono: cliente.telefono || '',
      direccion: cliente.direccion || '',
      activo: cliente.activo
    });
    this.isFormModalOpen.set(true);
  }

  cerrarFormModal(): void {
    this.isFormModalOpen.set(false);
    this.formError.set(null);
  }

  guardarCliente(): void {
    if (this.clienteForm.invalid) {
      this.clienteForm.markAllAsTouched();
      return;
    }

    this.guardando.set(true);
    this.formError.set(null);

    const formValue = this.clienteForm.value;

    if (this.isEditMode() && this.clienteEditId()) {
      this.clienteAdminService.actualizarCliente(this.clienteEditId()!, {
        razonSocialONombre: formValue.razonSocialONombre,
        ciNit: formValue.ciNit || undefined,
        email: formValue.email || undefined,
        telefono: formValue.telefono || undefined,
        direccion: formValue.direccion || undefined,
        activo: formValue.activo
      }).subscribe({
        next: () => {
          this.guardando.set(false);
          this.cerrarFormModal();
          this.cargarDatos();
        },
        error: (err) => {
          this.guardando.set(false);
          this.formError.set(err.error?.detail || err.error?.message || 'Error al actualizar cliente.');
        }
      });
    } else {
      this.clienteAdminService.crearCliente({
        razonSocialONombre: formValue.razonSocialONombre,
        ciNit: formValue.ciNit || undefined,
        email: formValue.email || undefined,
        telefono: formValue.telefono || undefined,
        direccion: formValue.direccion || undefined
      }).subscribe({
        next: () => {
          this.guardando.set(false);
          this.cerrarFormModal();
          this.cargarDatos();
        },
        error: (err) => {
          this.guardando.set(false);
          this.formError.set(err.error?.detail || err.error?.message || 'Error al registrar cliente.');
        }
      });
    }
  }

  toggleEstado(cliente: ClienteAdminList): void {
    const nuevoEstado = !cliente.activo;
    this.clienteAdminService.cambiarEstado(cliente.id, nuevoEstado).subscribe({
      next: () => {
        cliente.activo = nuevoEstado;
        if (this.estadisticas()) {
          const stats = this.estadisticas()!;
          this.estadisticas.set({
            ...stats,
            clientesActivos: nuevoEstado ? stats.clientesActivos + 1 : Math.max(0, stats.clientesActivos - 1)
          });
        }
      },
      error: (err) => {
        alert(err.error?.detail || err.error?.message || 'Error al actualizar el estado del cliente.');
      }
    });
  }

  getIniciales(nombre: string): string {
    if (!nombre) return 'C';
    const partes = nombre.trim().split(/\s+/);
    if (partes.length >= 2) {
      return (partes[0][0] + partes[1][0]).toUpperCase();
    }
    return nombre.substring(0, Math.min(2, nombre.length)).toUpperCase();
  }

  getBadgeColor(origen: string): string {
    switch (origen) {
      case 'PORTAL_WEB':
        return 'bg-purple-100 text-purple-800 border-purple-200';
      case 'TIENDA_ONLINE':
        return 'bg-emerald-100 text-emerald-800 border-emerald-200';
      case 'CRM_LEAD':
        return 'bg-amber-100 text-amber-800 border-amber-200';
      default:
        return 'bg-slate-100 text-slate-700 border-slate-200';
    }
  }

  getOrigenLabel(origen: string): string {
    switch (origen) {
      case 'PORTAL_WEB':
        return 'Portal Comprador';
      case 'TIENDA_ONLINE':
        return 'Tienda Online';
      case 'CRM_LEAD':
        return 'Lead Convertido';
      default:
        return 'Registro Directo';
    }
  }

  getEstadoPedidoClass(estado: string): string {
    switch (estado?.toUpperCase()) {
      case 'COMPLETADO':
      case 'ENTREGADO':
      case 'PAGADO':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'PENDIENTE':
      case 'PENDIENTE_PAGO':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'EN_PREPARACION':
      case 'ENVIADO':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'CANCELADO':
      case 'ANULADO':
        return 'bg-red-50 text-red-700 border-red-200';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }
}
