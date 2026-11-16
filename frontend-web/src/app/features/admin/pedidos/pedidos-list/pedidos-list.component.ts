import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PedidoService } from '../../../../core/services/pedido.service';
import { InventarioService } from '../../../../core/services/inventario.service';
import { ClienteCrmService } from '../../../../core/services/cliente-crm.service';
import { AuthService } from '../../../../core/services/auth.service';
import { TenantConfigService } from '../../../../core/services/tenant-config.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';
import { SoporteService } from '../../../../core/services/soporte.service';
import { PedidoList, PedidoDetail, PedidoCreateRequest } from '../../../../core/models/pedido.models';
import { TicketAdminCreateRequest } from '../../../../core/models/soporte.models';
import { Sucursal, Producto } from '../../../../core/models/inventario.models';
import { ClienteCRM } from '../../../../core/models/crm.models';

export interface LineaPedidoForm {
  varianteId: string;
  cantidad: number;
  precioUnitario: number;
  stockDisponible: number;
  productoNombre?: string;
  varianteNombre?: string;
  sku?: string;
}

export interface VarianteOpcion {
  varianteId: string;
  productoId: string;
  productoNombre: string;
  varianteNombre: string;
  sku: string;
  precio: number;
  stockDisponible: number;
}

import { PermisoCampoService } from '../../../../core/services/permiso-campo.service';
import { CampoProtegidoDirective } from '../../../../core/directives/campo-protegido.directive';

@Component({
  selector: 'app-pedidos-list',
  standalone: true,
  imports: [CommonModule, FormsModule, TenantCurrencyPipe, CampoProtegidoDirective],
  templateUrl: './pedidos-list.component.html'
})
export class PedidosListComponent implements OnInit {
  private readonly pedidoService = inject(PedidoService);
  public readonly permisoService = inject(PermisoCampoService);
  private readonly inventarioService = inject(InventarioService);
  private readonly clienteCrmService = inject(ClienteCrmService);
  private readonly authService = inject(AuthService);
  private readonly tenantConfigService = inject(TenantConfigService, { optional: true });
  protected readonly brandingService = inject(TenantBrandingService);
  private readonly soporteService = inject(SoporteService);

  // Modal de Incidencia / Ticket Postventa desde el Pedido
  readonly isTicketModalOpen = signal<boolean>(false);
  readonly guardandoTicket = signal<boolean>(false);
  readonly ticketError = signal<string | null>(null);

  readonly ticketNombreContacto = signal<string>('');
  readonly ticketEmailContacto = signal<string>('');
  readonly ticketTelefonoContacto = signal<string>('');
  readonly ticketAsunto = signal<string>('');
  readonly ticketDescripcion = signal<string>('');
  readonly ticketPrioridad = signal<string>('MEDIA');

  // Rol del usuario: Solo ROLE_ADMIN_EMPRESA y ROLE_SUPER_ADMIN pueden anular pedidos
  readonly esAdminEmpresa = computed<boolean>(() => {
    const rol = this.authService.currentUser()?.rol;
    return rol === 'ROLE_ADMIN_EMPRESA' || rol === 'ROLE_SUPER_ADMIN';
  });

  // Estados Reactivos de la Vista Principal
  readonly cargando = signal<boolean>(true);
  readonly errorMsg = signal<string | null>(null);
  readonly mensajeConfirmacion = signal<string | null>(null);
  readonly pedidos = signal<PedidoList[]>([]);

  // Filtros
  readonly filtroTexto = signal<string>('');
  readonly filtroEstado = signal<string>('TODOS');

  // Modal de Detalle de Orden
  readonly modalAbierto = signal<boolean>(false);
  readonly isDetalleModalOpen = this.modalAbierto;
  readonly cargandoDetalle = signal<boolean>(false);
  readonly pedidoSeleccionado = signal<PedidoDetail | null>(null);
  readonly cancelandoPedido = signal<boolean>(false);
  readonly cancelarError = signal<string | null>(null);

  // Panel Logístico & Despacho
  readonly guardandoLogistica = signal<boolean>(false);
  readonly logisticaError = signal<string | null>(null);
  readonly logisticaExito = signal<string | null>(null);
  readonly copiadoExito = signal<boolean>(false);
  readonly transportistaForm = signal<string>('');
  readonly numeroGuiaForm = signal<string>('');
  readonly estadoEnvioForm = signal<string>('PREPARACION');

  // Control del modal de confirmación rápida de anulación directa
  readonly pedidoAAnular = signal<PedidoList | null>(null);
  readonly isConfirmAnularModalOpen = signal<boolean>(false);
  readonly isAnulando = signal<boolean>(false);
  readonly errorAnulacion = signal<string | null>(null);

  // Modal Transaccional (+ Nuevo Pedido)
  readonly isNuevoPedidoModalOpen = signal<boolean>(false);
  readonly guardandoPedido = signal<boolean>(false);
  readonly nuevoPedidoError = signal<string | null>(null);

  // Catálogos auxiliares reactivos
  readonly sucursales = signal<Sucursal[]>([]);
  readonly clientes = signal<ClienteCRM[]>([]);
  readonly productos = signal<Producto[]>([]);
  readonly cargandoCatalogos = signal<boolean>(false);

  // Filtro de Sucursales: ÚNICAMENTE ACTIVAS (sucursal.activo === true)
  readonly sucursalesActivas = computed<Sucursal[]>(() => {
    return this.sucursales().filter(s => s.activo === true);
  });

  // Estructura reactiva del formulario de venta
  readonly nuevoPedidoSucursalId = signal<number | null>(null);
  readonly nuevoPedidoClienteId = signal<string | null>(null);
  readonly nuevoPedidoMetodoPago = signal<string>('EFECTIVO');
  readonly lineasPedido = signal<LineaPedidoForm[]>([]);

  // Métodos de pago disponibles
  readonly metodosPago: Array<{ id: string; label: string; icon: string }> = [
    { id: 'EFECTIVO', label: 'Efectivo', icon: 'M12 6v12m-3-2.818l.879.659c1.171.879 3.07.879 4.242 0 1.172-.879 1.172-2.303 0-3.182C13.536 12.219 12.768 12 12 12c-.725 0-1.45-.22-2.003-.659-1.106-.879-1.106-2.303 0-3.182s2.9-.879 4.006 0l.415.33M21 12a9 9 0 11-18 0 9 9 0 0118 0z' },
    { id: 'QR', label: 'Pago QR', icon: 'M3.75 4.875c0-.621.504-1.125 1.125-1.125h4.5c.621 0 1.125.504 1.125 1.125v4.5c0 .621-.504 1.125-1.125 1.125h-4.5A1.125 1.125 0 013.75 9.375v-4.5zM3.75 14.625c0-.621.504-1.125 1.125-1.125h4.5c.621 0 1.125.504 1.125 1.125v4.5c0 .621-.504 1.125-1.125 1.125h-4.5a1.125 1.125 0 01-1.125-1.125v-4.5zM13.5 4.875c0-.621.504-1.125 1.125-1.125h4.5c.621 0 1.125.504 1.125 1.125v4.5c0 .621-.504 1.125-1.125 1.125h-4.5A1.125 1.125 0 0113.5 9.375v-4.5z' },
    { id: 'TRANSFERENCIA', label: 'Transferencia', icon: 'M7.5 21L3 16.5m0 0L7.5 12M3 16.5h13.5m0-13.5L21 7.5m0 0L16.5 12M21 7.5H7.5' },
    { id: 'TARJETA', label: 'Tarjeta', icon: 'M2.25 8.25h19.5M2.25 9h19.5m-16.5 5.25h6m-6 2.25h3m-3.75 3h15a2.25 2.25 0 002.25-2.25V6.75A2.25 2.25 0 0019.5 4.5h-15a2.25 2.25 0 00-2.25 2.25v10.5A2.25 2.25 0 004.5 19.5z' }
  ];

  // Variantes disponibles con su stock en la sucursal seleccionada
  readonly variantesDisponibles = computed<VarianteOpcion[]>(() => {
    const sucursalId = this.nuevoPedidoSucursalId();
    if (!sucursalId) return [];

    const prods = this.productos().filter(p => p.activo !== false);
    const resultado: VarianteOpcion[] = [];

    for (const p of prods) {
      if (!p.variantes || p.variantes.length === 0) continue;
      for (const v of p.variantes) {
        if (v.activo === false) continue;
        const st = v.stocks?.find(s => Number(s.sucursalId) === Number(sucursalId));
        const disp = st ? Math.max(0, st.stockDisponible) : 0;
        resultado.push({
          varianteId: v.id,
          productoId: p.id,
          productoNombre: p.nombre,
          varianteNombre: v.nombreVariante,
          sku: v.sku,
          precio: Number(v.precio) || 0,
          stockDisponible: disp
        });
      }
    }
    return resultado;
  });

  // Cálculo reactivo del total acumulado
  readonly totalNuevoPedido = computed<number>(() => {
    return this.lineasPedido().reduce((acc, curr) => {
      const cant = Number(curr.cantidad) || 0;
      const prec = Number(curr.precioUnitario) || 0;
      return acc + (cant * prec);
    }, 0);
  });

  // Validación reactiva del formulario
  readonly isFormValido = computed<boolean>(() => {
    const sucursalId = this.nuevoPedidoSucursalId();
    const lineas = this.lineasPedido();
    if (!sucursalId) return false;
    if (lineas.length === 0) return false;
    return lineas.every(l =>
      Boolean(l.varianteId) &&
      l.cantidad > 0 &&
      l.cantidad <= l.stockDisponible
    );
  });

  // Lista filtrada para la tabla de pedidos
  readonly pedidosFiltrados = computed<PedidoList[]>(() => {
    const list = this.pedidos();
    const texto = this.filtroTexto().trim().toLowerCase();
    const estado = this.filtroEstado();

    return list.filter(p => {
      const matchEstado = estado === 'TODOS' || p.estado === estado;
      const matchTexto = !texto || 
        p.numeroPedido.toLowerCase().includes(texto) ||
        (p.clienteNombre && p.clienteNombre.toLowerCase().includes(texto)) ||
        (p.nombreComprador && p.nombreComprador.toLowerCase().includes(texto)) ||
        (p.emailComprador && p.emailComprador.toLowerCase().includes(texto)) ||
        (p.ciNitComprador && p.ciNitComprador.toLowerCase().includes(texto)) ||
        (p.sucursalNombre && p.sucursalNombre.toLowerCase().includes(texto)) ||
        (p.vendedorNombre && p.vendedorNombre.toLowerCase().includes(texto));

      return matchEstado && matchTexto;
    });
  });

  // Métricas calculadas para los KPIs
  readonly totalFacturado = computed<number>(() => {
    return this.pedidos()
      .filter(p => p.estado !== 'CANCELADO' && p.estado !== 'CANCELADO_EXPIRADO')
      .reduce((acc, curr) => acc + (Number(curr.total) || 0), 0);
  });

  readonly conteoCompletados = computed<number>(() => {
    return this.pedidos().filter(p => p.estado === 'COMPLETADO' || p.estado === 'COMPLETADO_ENTREGADO').length;
  });

  readonly conteoPendientes = computed<number>(() => {
    return this.pedidos().filter(p => p.estado === 'PENDIENTE' || p.estado === 'PENDIENTE_PAGO').length;
  });

  puedeAnular(estado?: string | null): boolean {
    if (!estado) return false;
    return !['CANCELADO', 'CANCELADO_EXPIRADO', 'COMPLETADO_ENTREGADO'].includes(estado) && this.esAdminEmpresa();
  }

  ngOnInit(): void {
    this.cargarPedidos();
    // Precarga inicial de catálogos para agilizar el modal
    this.cargarCatalogosAuxiliares();
  }

  cargarPedidos(): void {
    this.cargando.set(true);
    this.errorMsg.set(null);

    this.pedidoService.getPedidos().subscribe({
      next: (data) => {
        this.pedidos.set(data);
        this.cargando.set(false);
      },
      error: (err) => {
        console.error('Error al cargar pedidos:', err);
        this.errorMsg.set('No se pudieron recuperar las órdenes. Verifique la conexión con el servidor.');
        this.cargando.set(false);
      }
    });
  }

  cargarCatalogosAuxiliares(): void {
    this.cargandoCatalogos.set(true);

    this.inventarioService.getSucursales().subscribe({
      next: (data) => {
        this.sucursales.set(data);
        const activas = data.filter(s => s.activo === true);
        if (activas.length > 0 && !this.nuevoPedidoSucursalId()) {
          this.seleccionarSucursal(activas[0].id);
        }
      },
      error: (err) => console.error('Error al cargar sucursales:', err)
    });

    this.clienteCrmService.getClientes().subscribe({
      next: (data) => this.clientes.set(data),
      error: (err) => console.error('Error al cargar clientes CRM:', err)
    });

    this.inventarioService.getProductos().subscribe({
      next: (data) => {
        this.productos.set(data);
        this.cargandoCatalogos.set(false);
      },
      error: (err) => {
        console.error('Error al cargar catálogo de productos:', err);
        this.cargandoCatalogos.set(false);
      }
    });
  }

  // ─── Modal Transaccional (+ Nuevo Pedido) ─────────────────────────────────

  abrirNuevoPedido(): void {
    // 1. Resetear el formulario
    this.nuevoPedidoError.set(null);
    const activas = this.sucursalesActivas();
    const predeterminadaId = activas.length > 0 ? activas[0].id : null;
    this.nuevoPedidoSucursalId.set(predeterminadaId);
    this.nuevoPedidoClienteId.set(null);
    this.nuevoPedidoMetodoPago.set('EFECTIVO');
    
    // Iniciar con una línea vacía lista para agregar
    this.lineasPedido.set([{
      varianteId: '',
      cantidad: 1,
      precioUnitario: 0,
      stockDisponible: 0,
      productoNombre: '',
      varianteNombre: '',
      sku: ''
    }]);

    // 2. Establecer señal reactiva en true
    this.isNuevoPedidoModalOpen.set(true);

    // 3. Refrescar catálogos si estuvieran desactualizados
    this.cargarCatalogosAuxiliares();
  }

  cerrarNuevoPedidoModal(): void {
    this.isNuevoPedidoModalOpen.set(false);
    this.nuevoPedidoError.set(null);
  }

  seleccionarSucursal(sucursalId: number | string): void {
    const id = Number(sucursalId);
    this.nuevoPedidoSucursalId.set(id);

    // Revaluar stock de las líneas existentes en la nueva sucursal
    const lineas = this.lineasPedido();
    if (lineas.length > 0) {
      const variantes = this.variantesDisponibles();
      const actualizadas = lineas.map(l => {
        const v = variantes.find(item => item.varianteId === l.varianteId);
        return {
          ...l,
          stockDisponible: v ? v.stockDisponible : 0
        };
      });
      this.lineasPedido.set(actualizadas);
    }
  }

  agregarLinea(): void {
    const actual = this.lineasPedido();
    this.lineasPedido.set([
      ...actual,
      {
        varianteId: '',
        cantidad: 1,
        precioUnitario: 0,
        stockDisponible: 0,
        productoNombre: '',
        varianteNombre: '',
        sku: ''
      }
    ]);
  }

  eliminarLinea(index: number): void {
    const actual = [...this.lineasPedido()];
    actual.splice(index, 1);
    this.lineasPedido.set(actual);
  }

  onVarianteSeleccionada(index: number, varianteId: string): void {
    const v = this.variantesDisponibles().find(item => item.varianteId === varianteId);
    const lineas = [...this.lineasPedido()];
    if (v) {
      lineas[index] = {
        varianteId: v.varianteId,
        cantidad: lineas[index].cantidad && lineas[index].cantidad > 0 ? lineas[index].cantidad : 1,
        precioUnitario: v.precio,
        stockDisponible: v.stockDisponible,
        productoNombre: v.productoNombre,
        varianteNombre: v.varianteNombre,
        sku: v.sku
      };
    } else {
      lineas[index] = {
        varianteId: '',
        cantidad: 1,
        precioUnitario: 0,
        stockDisponible: 0,
        productoNombre: '',
        varianteNombre: '',
        sku: ''
      };
    }
    this.lineasPedido.set(lineas);
  }

  onCantidadCambio(index: number, cantidad: number): void {
    const lineas = [...this.lineasPedido()];
    lineas[index] = {
      ...lineas[index],
      cantidad: Math.max(1, Number(cantidad) || 1)
    };
    this.lineasPedido.set(lineas);
  }

  seleccionarMetodoPago(metodo: string): void {
    this.nuevoPedidoMetodoPago.set(metodo);
  }

  onSubmitNuevoPedido(): void {
    if (!this.isFormValido() || this.guardandoPedido()) {
      return;
    }

    this.guardandoPedido.set(true);
    this.nuevoPedidoError.set(null);

    const payload: PedidoCreateRequest = {
      sucursalId: Number(this.nuevoPedidoSucursalId()),
      clienteId: this.nuevoPedidoClienteId() ? this.nuevoPedidoClienteId() : null,
      metodoPago: this.nuevoPedidoMetodoPago(),
      items: this.lineasPedido().map(l => ({
        varianteId: l.varianteId,
        cantidad: l.cantidad,
        precioUnitario: l.precioUnitario
      }))
    };

    this.pedidoService.crearPedido(payload).subscribe({
      next: (pedidoCreado) => {
        this.guardandoPedido.set(false);
        this.isNuevoPedidoModalOpen.set(false);
        this.cargarPedidos();
        this.mensajeConfirmacion.set(
          `¡Venta registrada con éxito! N° de Orden: ${pedidoCreado.numeroPedido} en ${pedidoCreado.sucursalNombre}.`
        );
        setTimeout(() => this.mensajeConfirmacion.set(null), 6000);
      },
      error: (err) => {
        console.error('Error al emitir nuevo pedido:', err);
        this.guardandoPedido.set(false);
        const detalle = err?.error?.detail || err?.error?.mensaje || 'Error al emitir el pedido. Verifique la disponibilidad de stock.';
        this.nuevoPedidoError.set(detalle);
      }
    });
  }

  // ─── Modal Detalle de Pedido Existente ─────────────────────────────────────

  abrirDetalle(pedido: PedidoList): void {
    this.modalAbierto.set(true);
    this.cargandoDetalle.set(true);
    this.pedidoSeleccionado.set(null);
    this.logisticaError.set(null);
    this.logisticaExito.set(null);
    this.copiadoExito.set(false);

    this.pedidoService.getPedidoPorId(pedido.id).subscribe({
      next: (detalle) => {
        this.pedidoSeleccionado.set(detalle);
        this.transportistaForm.set(detalle.transportista || '');
        this.numeroGuiaForm.set(detalle.numeroGuia || '');
        this.estadoEnvioForm.set(detalle.estadoEnvio || 'PREPARACION');
        this.cargandoDetalle.set(false);
      },
      error: (err) => {
        console.error('Error al cargar detalle del pedido:', err);
        this.cargandoDetalle.set(false);
      }
    });
  }

  verDetalle(pedido: PedidoList): void {
    this.abrirDetalle(pedido);
  }

  cerrarModal(): void {
    this.modalAbierto.set(false);
    this.pedidoSeleccionado.set(null);
    this.cancelarError.set(null);
    this.logisticaError.set(null);
    this.logisticaExito.set(null);
    this.copiadoExito.set(false);
  }

  guardarLogistica(): void {
    const pedido = this.pedidoSeleccionado();
    if (!pedido || ['CANCELADO', 'CANCELADO_EXPIRADO'].includes(pedido.estado)) return;

    this.guardandoLogistica.set(true);
    this.logisticaError.set(null);
    this.logisticaExito.set(null);

    this.pedidoService.actualizarEnvio(pedido.id, {
      estadoEnvio: this.estadoEnvioForm(),
      numeroGuia: this.numeroGuiaForm(),
      transportista: this.transportistaForm()
    }).subscribe({
      next: (actualizado) => {
        this.guardandoLogistica.set(false);
        this.pedidoSeleccionado.set(actualizado);
        this.transportistaForm.set(actualizado.transportista || '');
        this.numeroGuiaForm.set(actualizado.numeroGuia || '');
        this.estadoEnvioForm.set(actualizado.estadoEnvio || 'PREPARACION');
        this.logisticaExito.set('Despacho logístico actualizado correctamente.');
        setTimeout(() => this.logisticaExito.set(null), 3500);

        this.pedidos.update(lista =>
          lista.map(p => p.id === actualizado.id ? { ...p, estadoEnvio: actualizado.estadoEnvio } : p)
        );
      },
      error: (err) => {
        this.guardandoLogistica.set(false);
        const detalle = err?.error?.detail || err?.error?.mensaje || 'Error al actualizar despacho logístico.';
        this.logisticaError.set(detalle);
      }
    });
  }

  copiarEnlaceRastreo(numeroPedido: string): void {
    const slug = this.tenantConfigService?.configuracion()?.subdominio || 'acmecorp';
    const origin = typeof window !== 'undefined' && window.location?.origin ? window.location.origin : 'http://localhost:4200';
    const url = `${origin}/tienda/${slug}/rastreo?orden=${numeroPedido}`;

    if (typeof navigator !== 'undefined' && navigator.clipboard) {
      navigator.clipboard.writeText(url).then(() => {
        this.copiadoExito.set(true);
        setTimeout(() => this.copiadoExito.set(false), 2500);
      }).catch(() => {
        this.copiadoExito.set(false);
      });
    }
  }

  esPasoLogisticoActivo(estadoEnvio: string | undefined, paso: number): boolean {
    const est = (estadoEnvio || this.estadoEnvioForm() || 'PREPARACION').toUpperCase();
    if (est === 'ENTREGADO') return paso <= 3;
    if (est === 'EN_CAMINO') return paso <= 2;
    if (est === 'PREPARACION' || est === 'PENDIENTE') return paso <= 1;
    return false;
  }

  abrirConfirmacionAnular(pedido: PedidoList | PedidoDetail, event?: MouseEvent): void {
    if (event) {
      event.stopPropagation();
    }
    this.pedidoAAnular.set(pedido as PedidoList);
    this.errorAnulacion.set(null);
    this.isConfirmAnularModalOpen.set(true);
  }

  cerrarConfirmacionAnular(): void {
    this.isConfirmAnularModalOpen.set(false);
    this.pedidoAAnular.set(null);
    this.isAnulando.set(false);
    this.errorAnulacion.set(null);
  }

  confirmarAnulacionDirecta(): void {
    const pedido = this.pedidoAAnular();
    if (!pedido || this.isAnulando()) return;

    this.isAnulando.set(true);
    this.errorAnulacion.set(null);

    this.pedidoService.cancelarPedido(pedido.id).subscribe({
      next: (pedidoActualizado) => {
        this.cerrarConfirmacionAnular();
        // Si el modal de detalle isDetalleModalOpen() estuviese abierto sobre ese mismo pedido, actualizar su estado a 'CANCELADO'
        if (this.isDetalleModalOpen() && this.pedidoSeleccionado()?.id === pedido.id) {
          this.pedidoSeleccionado.set({
            ...this.pedidoSeleccionado()!,
            ...pedidoActualizado,
            estado: 'CANCELADO'
          });
        }
        // Refrescar la tabla, los KPIs superiores y las sumatorias
        this.cargarPedidos();
        this.mensajeConfirmacion.set(
          `¡Orden ${pedidoActualizado.numeroPedido} anulada con éxito! El inventario físico ha sido retornado a su sucursal.`
        );
        setTimeout(() => this.mensajeConfirmacion.set(null), 6000);
      },
      error: (err) => {
        console.error('Error al anular pedido:', err);
        this.isAnulando.set(false);
        this.errorAnulacion.set(err?.error?.message ?? err?.error?.detail ?? 'No se pudo anular la orden.');
      }
    });
  }

  cancelarPedido(pedido: PedidoDetail): void {
    this.abrirConfirmacionAnular(pedido);
  }

  // ─── Helpers de Formato y Estilos ─────────────────────────────────────────

  obtenerBadgeMetodoPago(metodo?: string | null): { clase: string; texto: string; icon: string } {
    const m = (metodo || 'EFECTIVO').toUpperCase().trim();
    switch (m) {
      case 'QR':
        return {
          clase: 'bg-purple-50 text-purple-700 border-purple-200',
          texto: 'QR',
          icon: 'M3.75 4.875c0-.621.504-1.125 1.125-1.125h4.5c.621 0 1.125.504 1.125 1.125v4.5c0 .621-.504 1.125-1.125 1.125h-4.5A1.125 1.125 0 013.75 9.375v-4.5zM3.75 14.625c0-.621.504-1.125 1.125-1.125h4.5c.621 0 1.125.504 1.125 1.125v4.5c0 .621-.504 1.125-1.125 1.125h-4.5a1.125 1.125 0 01-1.125-1.125v-4.5zM13.5 4.875c0-.621.504-1.125 1.125-1.125h4.5c.621 0 1.125.504 1.125 1.125v4.5c0 .621-.504 1.125-1.125 1.125h-4.5A1.125 1.125 0 0113.5 9.375v-4.5z'
        };
      case 'TRANSFERENCIA':
        return {
          clase: 'bg-sky-50 text-sky-700 border-sky-200',
          texto: 'Transferencia',
          icon: 'M7.5 21L3 16.5m0 0L7.5 12M3 16.5h13.5m0-13.5L21 7.5m0 0L16.5 12M21 7.5H7.5'
        };
      case 'TARJETA':
        return {
          clase: 'bg-orange-50 text-orange-700 border-orange-200',
          texto: 'Tarjeta',
          icon: 'M2.25 8.25h19.5M2.25 9h19.5m-16.5 5.25h6m-6 2.25h3m-3.75 3h15a2.25 2.25 0 002.25-2.25V6.75A2.25 2.25 0 0019.5 4.5h-15a2.25 2.25 0 00-2.25 2.25v10.5A2.25 2.25 0 004.5 19.5z'
        };
      case 'EFECTIVO':
      default:
        return {
          clase: 'bg-emerald-50 text-emerald-700 border-emerald-200',
          texto: 'Efectivo',
          icon: 'M12 6v12m-3-2.818l.879.659c1.171.879 3.07.879 4.242 0 1.172-.879 1.172-2.303 0-3.182C13.536 12.219 12.768 12 12 12c-.725 0-1.45-.22-2.003-.659-1.106-.879-1.106-2.303 0-3.182s2.9-.879 4.006 0l.415.33M21 12a9 9 0 11-18 0 9 9 0 0118 0z'
        };
    }
  }

  obtenerTextoLargoMetodoPago(metodo?: string | null): string {
    const m = (metodo || 'EFECTIVO').toUpperCase().trim();
    switch (m) {
      case 'QR': return 'Pago con Código QR';
      case 'TRANSFERENCIA': return 'Transferencia Bancaria';
      case 'TARJETA': return 'Tarjeta de Débito / Crédito';
      case 'EFECTIVO':
      default: return 'Pago en Efectivo';
    }
  }

  obtenerBadgeEstado(estado: string): string {
    switch (estado) {
      case 'COMPLETADO':
      case 'COMPLETADO_ENTREGADO':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'PENDIENTE':
      case 'PENDIENTE_PAGO':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'CANCELADO':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      case 'CANCELADO_EXPIRADO':
        return 'bg-slate-100 text-slate-600 border-slate-300';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  obtenerPuntoEstado(estado: string): string {
    switch (estado) {
      case 'COMPLETADO':
      case 'COMPLETADO_ENTREGADO':
        return 'bg-emerald-500';
      case 'PENDIENTE':
      case 'PENDIENTE_PAGO':
        return 'bg-amber-500';
      case 'CANCELADO':
        return 'bg-rose-500';
      case 'CANCELADO_EXPIRADO':
        return 'bg-slate-400';
      default:
        return 'bg-slate-400';
    }
  }

  obtenerInicial(nombre?: string | null): string {
    if (!nombre || !nombre.trim()) return 'C';
    return nombre.trim()[0].toUpperCase();
  }

  // ─── Impresión de Comprobantes (Ticket 80mm & Nota de Venta A4) ────────────

  imprimirTicket80mm(pedido: PedidoDetail): void {
    const printWindow = window.open('', '_blank', 'width=420,height=700');
    if (!printWindow) {
      alert('Por favor permita las ventanas emergentes (pop-ups) en su navegador para imprimir el ticket térmico.');
      return;
    }
    const html = this.generarHtmlTicket80mm(pedido);
    printWindow.document.open();
    printWindow.document.write(html);
    printWindow.document.close();
    printWindow.focus();
    setTimeout(() => {
      printWindow.print();
    }, 250);
  }

  imprimirNotaVentaA4(pedido: PedidoDetail): void {
    const printWindow = window.open('', '_blank', 'width=900,height=800');
    if (!printWindow) {
      alert('Por favor permita las ventanas emergentes (pop-ups) en su navegador para imprimir la nota de venta.');
      return;
    }
    const html = this.generarHtmlNotaVentaA4(pedido);
    printWindow.document.open();
    printWindow.document.write(html);
    printWindow.document.close();
    printWindow.focus();
    setTimeout(() => {
      printWindow.print();
    }, 250);
  }

  private generarHtmlTicket80mm(pedido: PedidoDetail): string {
    const nombreComercial = this.tenantConfigService?.configuracion()?.nombreComercial 
      || this.authService.currentUser()?.nombreTenant 
      || 'COMERCIO SAAS';
    const logoUrl = this.tenantConfigService?.configuracion()?.logoUrl;
    const fechaHora = pedido.createdAt 
      ? new Date(pedido.createdAt).toLocaleString('es-ES', { dateStyle: 'short', timeStyle: 'short' })
      : new Date().toLocaleString('es-ES');

    const esAnulado = pedido.estado === 'CANCELADO' || pedido.estado === 'CANCELADO_EXPIRADO';
    const selloAnulado = esAnulado
      ? `<div style="border: 2px dashed #dc2626; background-color: #fef2f2; border-radius: 4px; padding: 6px; margin: 8px 0; text-align: center; color: #dc2626; font-weight: bold; font-size: 14px; letter-spacing: 1px;">
           ⚠ DOCUMENTO ANULADO ⚠
         </div>`
      : '';

    let itemsHtml = '';
    for (const item of (pedido.detalles || [])) {
      itemsHtml += `
        <tr>
          <td colspan="4" style="font-weight: bold; padding-top: 5px;">
            ${this.escapeHtml(item.productoNombre)} ${item.varianteNombre ? `(${this.escapeHtml(item.varianteNombre)})` : ''}
          </td>
        </tr>
        <tr style="border-bottom: 1px dotted #ccc;">
          <td style="width: 15%;">${item.cantidad}</td>
          <td style="width: 25%; font-family: monospace; font-size: 10px;">${this.escapeHtml(item.sku || '—')}</td>
          <td style="width: 30%; text-align: right;">${this.brandingService.formatearMoneda(item.precioUnitario)}</td>
          <td style="width: 30%; text-align: right; font-weight: bold;">${this.brandingService.formatearMoneda(item.subtotal)}</td>
        </tr>
      `;
    }

    return `
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="UTF-8">
        <title>Ticket - ${this.escapeHtml(pedido.numeroPedido)}</title>
        <style>
          @page {
            size: 80mm auto;
            margin: 0;
          }
          * { box-sizing: border-box; }
          body {
            font-family: 'Courier New', Courier, monospace, -apple-system, sans-serif;
            font-size: 11px;
            color: #000;
            background: #fff;
            margin: 0;
            padding: 4mm;
            width: 80mm;
            line-height: 1.35;
          }
          .text-center { text-align: center; }
          .text-right { text-align: right; }
          .bold { font-weight: bold; }
          .divider { border-top: 1px dashed #000; margin: 6px 0; }
          .double-divider { border-top: 2px dashed #000; margin: 6px 0; }
          table { width: 100%; border-collapse: collapse; font-size: 11px; }
          th, td { padding: 2px 0; text-align: left; }
          .logo { max-height: 48px; max-width: 140px; margin: 0 auto 4px; display: block; }
          @media print {
            body { margin: 0; padding: 4mm; }
          }
        </style>
      </head>
      <body>
        <div class="text-center">
          ${logoUrl ? `<img src="${logoUrl}" class="logo" alt="Logo" />` : ''}
          <div class="bold" style="font-size: 14px; text-transform: uppercase;">${this.escapeHtml(nombreComercial)}</div>
          <div>Almacén: ${this.escapeHtml(pedido.sucursalNombre || 'Casa Matriz')}</div>
          <div>Atendido por: ${this.escapeHtml(pedido.vendedorNombre || 'Mostrador')}</div>
          <div class="bold" style="font-size: 13px; margin-top: 4px;">ORDEN: ${this.escapeHtml(pedido.numeroPedido)}</div>
          <div style="font-size: 10px; color: #333;">${fechaHora}</div>
        </div>

        ${selloAnulado}

        <div class="divider"></div>

        <div>
          <div><span class="bold">Cliente:</span> ${this.escapeHtml(pedido.clienteNombre || 'Venta Rápida / Mostrador')}</div>
          ${pedido.clienteCiNit ? `<div><span class="bold">CI / NIT:</span> ${this.escapeHtml(pedido.clienteCiNit)}</div>` : ''}
          ${pedido.clienteTelefono ? `<div><span class="bold">Teléfono:</span> ${this.escapeHtml(pedido.clienteTelefono)}</div>` : ''}
        </div>

        <div class="divider"></div>

        <table>
          <thead>
            <tr style="border-bottom: 1px solid #000; font-size: 10px;">
              <th style="width: 15%;">Cant</th>
              <th style="width: 25%;">SKU</th>
              <th style="width: 30%; text-align: right;">P.Unit</th>
              <th style="width: 30%; text-align: right;">Total</th>
            </tr>
          </thead>
          <tbody>
            ${itemsHtml}
          </tbody>
        </table>

        <div class="double-divider"></div>

        <table style="width: 100%;">
          <tr>
            <td class="bold" style="font-size: 13px;">TOTAL A PAGAR:</td>
            <td class="text-right bold" style="font-size: 14px;">${this.brandingService.formatearMoneda(pedido.total)}</td>
          </tr>
          <tr>
            <td style="font-size: 10px;">Método de Pago:</td>
            <td class="text-right bold" style="font-size: 10px;">${this.escapeHtml(pedido.metodoPago || 'EFECTIVO')}</td>
          </tr>
          <tr>
            <td style="font-size: 10px;">Estado:</td>
            <td class="text-right bold" style="font-size: 10px;">${this.escapeHtml(pedido.estado || 'COMPLETADO')}</td>
          </tr>
        </table>

        <div class="divider"></div>

        <div class="text-center" style="margin-top: 8px; font-size: 10px;">
          <div class="bold">¡GRACIAS POR SU COMPRA!</div>
          <div style="color: #444; margin-top: 2px;">Comprobante de Entrega de Mercadería</div>
          <div style="font-family: monospace; font-size: 9px; margin-top: 4px; color: #666;">* No válido como crédito fiscal *</div>
        </div>
      </body>
      </html>
    `;
  }

  private generarHtmlNotaVentaA4(pedido: PedidoDetail): string {
    const nombreComercial = this.tenantConfigService?.configuracion()?.nombreComercial 
      || this.authService.currentUser()?.nombreTenant 
      || 'Comercio SaaS';
    const logoUrl = this.tenantConfigService?.configuracion()?.logoUrl;
    const subdominio = this.tenantConfigService?.configuracion()?.subdominio;
    const fechaHora = pedido.createdAt 
      ? new Date(pedido.createdAt).toLocaleString('es-ES', { dateStyle: 'full', timeStyle: 'short' })
      : new Date().toLocaleString('es-ES');

    const esAnulado = pedido.estado === 'CANCELADO' || pedido.estado === 'CANCELADO_EXPIRADO';
    const selloAnulado = esAnulado
      ? `<div style="border: 3px solid #dc2626; background-color: #fef2f2; border-radius: 8px; padding: 10px; margin: 12px 0 20px 0; text-align: center; color: #dc2626; font-weight: 800; font-size: 18px; letter-spacing: 2px; text-transform: uppercase;">
           ⚠ DOCUMENTO ANULADO ⚠
         </div>`
      : '';

    let rowsHtml = '';
    let index = 1;
    for (const item of (pedido.detalles || [])) {
      rowsHtml += `
        <tr style="border-bottom: 1px solid #e2e8f0; ${index % 2 === 0 ? 'background-color: #f8fafc;' : ''}">
          <td style="padding: 10px 12px; text-align: center; color: #64748b;">${index++}</td>
          <td style="padding: 10px 12px;">
            <div style="font-weight: 600; color: #0f172a;">${this.escapeHtml(item.productoNombre)}</div>
            ${item.varianteNombre ? `<div style="font-size: 11px; color: #64748b;">Variante: ${this.escapeHtml(item.varianteNombre)}</div>` : ''}
          </td>
          <td style="padding: 10px 12px; font-family: monospace; font-size: 11px; color: #475569;">${this.escapeHtml(item.sku || '—')}</td>
          <td style="padding: 10px 12px; text-align: center; font-weight: 600; color: #0f172a;">${item.cantidad}</td>
          <td style="padding: 10px 12px; text-align: right; color: #334155;">${this.brandingService.formatearMoneda(item.precioUnitario)}</td>
          <td style="padding: 10px 12px; text-align: right; font-weight: 700; color: #0f172a;">${this.brandingService.formatearMoneda(item.subtotal)}</td>
        </tr>
      `;
    }

    return `
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="UTF-8">
        <title>Nota de Venta - ${this.escapeHtml(pedido.numeroPedido)}</title>
        <style>
          @page {
            size: A4 portrait;
            margin: 0;
          }
          * { box-sizing: border-box; }
          body {
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
            color: #1e293b;
            background: #fff;
            margin: 0;
            padding: 12mm;
            font-size: 12px;
            line-height: 1.5;
            -webkit-print-color-adjust: exact;
            print-color-adjust: exact;
          }
          .header {
            display: flex;
            justify-content: space-between;
            align-items: flex-start;
            border-bottom: 2px solid #2563eb;
            padding-bottom: 16px;
            margin-bottom: 20px;
          }
          .brand { display: flex; align-items: center; gap: 12px; }
          .logo { max-height: 56px; max-width: 160px; object-fit: contain; }
          .company-name { font-size: 20px; font-weight: 800; color: #0f172a; letter-spacing: -0.5px; }
          .voucher-card {
            border: 1px solid #cbd5e1;
            background: #f8fafc;
            border-radius: 8px;
            padding: 10px 16px;
            text-align: right;
            min-width: 200px;
          }
          .voucher-title { font-size: 14px; font-weight: 700; color: #1e40af; text-transform: uppercase; }
          .order-num { font-size: 18px; font-weight: 800; color: #0f172a; font-family: monospace; }
          .info-grid {
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: 16px;
            margin-bottom: 24px;
          }
          .info-block {
            border: 1px solid #e2e8f0;
            border-radius: 8px;
            padding: 12px 14px;
            background: #fafafa;
          }
          .info-block-title {
            font-size: 10px;
            font-weight: 700;
            text-transform: uppercase;
            color: #64748b;
            letter-spacing: 0.5px;
            margin-bottom: 6px;
            border-bottom: 1px solid #e2e8f0;
            padding-bottom: 4px;
          }
          .info-row { display: flex; justify-content: space-between; margin-bottom: 3px; }
          .info-label { color: #64748b; font-size: 11px; }
          .info-val { font-weight: 600; color: #0f172a; font-size: 11px; }
          table { width: 100%; border-collapse: collapse; margin-bottom: 24px; }
          th {
            background-color: #f1f5f9;
            color: #475569;
            font-size: 11px;
            font-weight: 700;
            text-transform: uppercase;
            letter-spacing: 0.5px;
            padding: 10px 12px;
            border-bottom: 2px solid #cbd5e1;
          }
          .total-box {
            display: flex;
            justify-content: flex-end;
            margin-bottom: 40px;
          }
          .total-card {
            width: 280px;
            border: 1px solid #cbd5e1;
            border-radius: 8px;
            background: #f8fafc;
            overflow: hidden;
          }
          .total-row {
            display: flex;
            justify-content: space-between;
            padding: 8px 14px;
            font-size: 12px;
          }
          .grand-total {
            background-color: #1e3a8a;
            color: #fff;
            padding: 10px 14px;
            font-size: 16px;
            font-weight: 800;
            display: flex;
            justify-content: space-between;
          }
          .signatures {
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: 40px;
            margin-top: 50px;
            text-align: center;
          }
          .sig-line {
            border-top: 1px solid #94a3b8;
            padding-top: 6px;
            font-size: 11px;
            color: #475569;
            font-weight: 600;
          }
          .footer-note {
            margin-top: 30px;
            text-align: center;
            font-size: 10px;
            color: #94a3b8;
            border-top: 1px dashed #e2e8f0;
            padding-top: 10px;
          }
        </style>
      </head>
      <body>
        <div class="header">
          <div class="brand">
            ${logoUrl ? `<img src="${logoUrl}" class="logo" alt="Logo" />` : ''}
            <div>
              <div class="company-name">${this.escapeHtml(nombreComercial)}</div>
              <div style="color: #64748b; font-size: 11px;">Punto de Venta &amp; Distribución</div>
              ${subdominio ? `<div style="color: #3b82f6; font-size: 11px; font-weight: 500;">${this.escapeHtml(subdominio)}.saas.com</div>` : ''}
            </div>
          </div>
          <div class="voucher-card">
            <div class="voucher-title">Nota de Venta</div>
            <div class="order-num">${this.escapeHtml(pedido.numeroPedido)}</div>
            <div style="font-size: 11px; color: #475569; margin-top: 4px;">Estado: <strong>${this.escapeHtml(pedido.estado || 'COMPLETADO')}</strong></div>
          </div>
        </div>

        ${selloAnulado}

        <div class="info-grid">
          <!-- Datos del Cliente -->
          <div class="info-block">
            <div class="info-block-title">Información del Cliente</div>
            <div class="info-row">
              <span class="info-label">Razón Social / Nombre:</span>
              <span class="info-val">${this.escapeHtml(pedido.clienteNombre || 'Cliente Mostrador / Venta Rápida')}</span>
            </div>
            <div class="info-row">
              <span class="info-label">NIT / CI:</span>
              <span class="info-val">${this.escapeHtml(pedido.clienteCiNit || 'S/N')}</span>
            </div>
            <div class="info-row">
              <span class="info-label">Teléfono:</span>
              <span class="info-val">${this.escapeHtml(pedido.clienteTelefono || '—')}</span>
            </div>
            <div class="info-row">
              <span class="info-label">Correo Electrónico:</span>
              <span class="info-val">${this.escapeHtml(pedido.clienteEmail || '—')}</span>
            </div>
          </div>

          <!-- Datos de la Venta -->
          <div class="info-block">
            <div class="info-block-title">Detalles de la Operación</div>
            <div class="info-row">
              <span class="info-label">Fecha y Hora de Emisión:</span>
              <span class="info-val">${fechaHora}</span>
            </div>
            <div class="info-row">
              <span class="info-label">Almacén / Sucursal:</span>
              <span class="info-val">${this.escapeHtml(pedido.sucursalNombre || 'Casa Matriz')}</span>
            </div>
            <div class="info-row">
              <span class="info-label">Atendido por (Vendedor):</span>
              <span class="info-val">${this.escapeHtml(pedido.vendedorNombre || 'Mostrador')}</span>
            </div>
            <div class="info-row">
              <span class="info-label">Modalidad de Pago:</span>
              <span class="info-val">${this.escapeHtml(pedido.metodoPago || 'EFECTIVO')}</span>
            </div>
          </div>
        </div>

        <!-- Tabla de Productos -->
        <table>
          <thead>
            <tr>
              <th style="width: 5%; text-align: center;">#</th>
              <th style="width: 45%;">Descripción del Producto</th>
              <th style="width: 15%;">SKU</th>
              <th style="width: 10%; text-align: center;">Cant.</th>
              <th style="width: 12%; text-align: right;">P. Unitario</th>
              <th style="width: 13%; text-align: right;">Subtotal</th>
            </tr>
          </thead>
          <tbody>
            ${rowsHtml}
          </tbody>
        </table>

        <!-- Resumen y Totales -->
        <div class="total-box">
          <div class="total-card">
            <div class="total-row" style="color: #64748b;">
              <span>Subtotal Productos:</span>
              <span style="font-weight: 600; color: #0f172a;">${this.brandingService.formatearMoneda(pedido.total)}</span>
            </div>
            <div class="total-row" style="color: #64748b; border-bottom: 1px solid #e2e8f0;">
              <span>Descuento / Ajustes:</span>
              <span style="font-weight: 600; color: #0f172a;">${this.brandingService.formatearMoneda(0)}</span>
            </div>
            <div class="grand-total">
              <span>TOTAL A PAGAR:</span>
              <span>${this.brandingService.formatearMoneda(pedido.total)}</span>
            </div>
          </div>
        </div>

        <!-- Firmas de conformidad -->
        <div class="signatures">
          <div>
            <div class="sig-line">Entregado Conforme (Almacén)</div>
            <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">Firma y Sello Despacho</div>
          </div>
          <div>
            <div class="sig-line">Recibido Conforme (Cliente)</div>
            <div style="font-size: 10px; color: #94a3b8; margin-top: 2px;">Firma y Aclaración de Firma</div>
          </div>
        </div>

        <div class="footer-note">
          Este documento constituye un comprobante interno de venta y entrega de mercadería emitido a través del sistema CRM &amp; E-commerce SaaS.
        </div>
      </body>
      </html>
    `;
  }

  abrirModalTicket(pedido: PedidoDetail): void {
    const nombre = pedido.nombreComprador || pedido.clienteNombre || 'Cliente';
    const email = pedido.emailComprador || '';
    const telefono = pedido.telefonoComprador || '';
    this.ticketNombreContacto.set(nombre);
    this.ticketEmailContacto.set(email);
    this.ticketTelefonoContacto.set(telefono);
    this.ticketAsunto.set(`Incidencia en Pedido ${pedido.numeroPedido}`);
    this.ticketDescripcion.set('');
    this.ticketPrioridad.set('MEDIA');
    this.ticketError.set(null);
    this.isTicketModalOpen.set(true);
  }

  cerrarModalTicket(): void {
    this.isTicketModalOpen.set(false);
    this.ticketError.set(null);
  }

  guardarTicketDesdePedido(): void {
    const ord = this.pedidoSeleccionado();
    if (!ord) return;

    if (!this.ticketNombreContacto().trim()) {
      this.ticketError.set('El nombre de contacto es obligatorio.');
      return;
    }
    if (!this.ticketAsunto().trim()) {
      this.ticketError.set('El asunto del reclamo es obligatorio.');
      return;
    }
    if (!this.ticketDescripcion().trim()) {
      this.ticketError.set('La descripción del problema es obligatoria.');
      return;
    }

    this.guardandoTicket.set(true);
    this.ticketError.set(null);

    const payload: TicketAdminCreateRequest = {
      pedidoId: ord.id,
      clienteId: ord.clienteId || null,
      nombreContacto: this.ticketNombreContacto().trim(),
      emailContacto: this.ticketEmailContacto().trim() || null,
      telefonoContacto: this.ticketTelefonoContacto().trim() || null,
      asunto: this.ticketAsunto().trim(),
      descripcion: this.ticketDescripcion().trim(),
      prioridad: this.ticketPrioridad(),
      canalOrigen: 'ADMIN_PEDIDO'
    };

    this.soporteService.crearTicketAdmin(payload).subscribe({
      next: (creado) => {
        this.guardandoTicket.set(false);
        this.cerrarModalTicket();
        this.mensajeConfirmacion.set(`¡Ticket de soporte ${creado.numeroTicket} creado con éxito para la orden ${ord.numeroPedido}!`);
        setTimeout(() => this.mensajeConfirmacion.set(null), 6000);
      },
      error: (err) => {
        this.guardandoTicket.set(false);
        this.ticketError.set(err.error?.detail || err.error?.message || 'Error al crear el ticket de soporte.');
      }
    });
  }

  private escapeHtml(text?: string | null): string {
    if (!text) return '';
    return text
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }
}

