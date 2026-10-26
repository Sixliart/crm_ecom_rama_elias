import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PedidoService } from '../../../../core/services/pedido.service';
import { InventarioService } from '../../../../core/services/inventario.service';
import { ClienteCrmService } from '../../../../core/services/cliente-crm.service';
import { AuthService } from '../../../../core/services/auth.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';
import { PedidoList, PedidoDetail, PedidoCreateRequest } from '../../../../core/models/pedido.models';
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

@Component({
  selector: 'app-pedidos-list',
  standalone: true,
  imports: [CommonModule, FormsModule, TenantCurrencyPipe],
  templateUrl: './pedidos-list.component.html'
})
export class PedidosListComponent implements OnInit {
  private readonly pedidoService = inject(PedidoService);
  private readonly inventarioService = inject(InventarioService);
  private readonly clienteCrmService = inject(ClienteCrmService);
  private readonly authService = inject(AuthService);
  protected readonly brandingService = inject(TenantBrandingService);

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

    this.pedidoService.getPedidoPorId(pedido.id).subscribe({
      next: (detalle) => {
        this.pedidoSeleccionado.set(detalle);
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
}
