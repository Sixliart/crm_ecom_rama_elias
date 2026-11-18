import { Component, OnInit, inject, signal, computed, ViewChild, ElementRef, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PedidoService } from '../../../../core/services/pedido.service';
import { InventarioService } from '../../../../core/services/inventario.service';
import { ClienteCrmService } from '../../../../core/services/cliente-crm.service';
import { ClienteAdminService } from '../../../../core/services/cliente-admin.service';
import { AuthService } from '../../../../core/services/auth.service';
import { TenantConfigService } from '../../../../core/services/tenant-config.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';
import { PedidoCreateRequest, PedidoDetail } from '../../../../core/models/pedido.models';
import { Sucursal, Producto, VarianteProducto, Categoria } from '../../../../core/models/inventario.models';
import { ClienteCRM } from '../../../../core/models/crm.models';
import { ClienteAdminCreateRequest } from '../../../../core/models/cliente-admin.models';

export interface PosTicketItem {
  varianteId: string;
  productoId: string;
  productoNombre: string;
  varianteNombre: string;
  sku: string;
  precioUnitario: number;
  cantidad: number;
  stockDisponible: number;
}

@Component({
  selector: 'app-pos-terminal',
  standalone: true,
  imports: [CommonModule, FormsModule, TenantCurrencyPipe],
  templateUrl: './pos-terminal.component.html'
})
export class PosTerminalComponent implements OnInit {
  @ViewChild('searchInput') searchInput?: ElementRef<HTMLInputElement>;

  private readonly pedidoService = inject(PedidoService);
  private readonly inventarioService = inject(InventarioService);
  private readonly clienteCrmService = inject(ClienteCrmService);
  private readonly clienteAdminService = inject(ClienteAdminService);
  protected readonly authService = inject(AuthService);
  private readonly tenantConfigService = inject(TenantConfigService, { optional: true });
  protected readonly brandingService = inject(TenantBrandingService);

  // ─── Estados de Pantalla y Workspace ──────────────────────────────────────
  readonly isFullScreen = signal<boolean>(false);
  readonly isFullscreen = this.isFullScreen;

  // ─── Estados Principales ───────────────────────────────────────────────────
  readonly cargando = signal<boolean>(true);
  readonly errorMsg = signal<string | null>(null);
  readonly alertaTicket = signal<string | null>(null);
  readonly toastExito = signal<string | null>(null);

  // Catálogos Base
  readonly sucursales = signal<Sucursal[]>([]);
  readonly sucursalSeleccionadaId = signal<number | null>(null);
  readonly productos = signal<Producto[]>([]);
  readonly categorias = signal<Categoria[]>([]);
  readonly clientes = signal<ClienteCRM[]>([]);

  // Filtros del Catálogo
  readonly busqueda = signal<string>('');
  readonly categoriaFiltroId = signal<number | null>(null);

  // Ticket / Carrito POS
  readonly ticketItems = signal<PosTicketItem[]>([]);
  readonly clienteId = signal<string | null>(null);
  readonly busquedaCliente = signal<string>('');
  readonly isClienteDropdownOpen = signal<boolean>(false);

  // Cobro y Cierre
  readonly metodoPago = signal<'EFECTIVO' | 'PAGO_QR' | 'TARJETA' | 'TRANSFERENCIA'>('EFECTIVO');
  readonly efectivoRecibido = signal<number | null>(null);
  readonly guardandoVenta = signal<boolean>(false);
  readonly errorVenta = signal<string | null>(null);

  // Modal Venta Exitosa
  readonly isVentaExitosaModalOpen = signal<boolean>(false);
  readonly ventaExitosa = signal<PedidoDetail | null>(null);
  readonly vueltoEntregado = signal<number>(0);

  // Modal Cliente Rápido
  readonly isQuickClienteModalOpen = signal<boolean>(false);
  readonly guardandoCliente = signal<boolean>(false);
  readonly errorCliente = signal<string | null>(null);
  readonly nuevoClienteNombre = signal<string>('');
  readonly nuevoClienteCiNit = signal<string>('');
  readonly nuevoClienteTelefono = signal<string>('');
  readonly nuevoClienteEmail = signal<string>('');
  readonly nuevoClienteDireccion = signal<string>('');

  // Modal Cambio de Sucursal con Ticket Activo
  readonly isBranchModalOpen = signal<boolean>(false);
  readonly pendingBranchId = signal<number | null>(null);

  // ─── Computed Signals ─────────────────────────────────────────────────────

  /** Sesión del usuario/cajero autenticado */
  readonly currentUser = this.authService.currentUser;

  /** Sucursales activas para emitir ventas */
  readonly sucursalesActivas = computed<Sucursal[]>(() => {
    return this.sucursales().filter(s => s.activo === true);
  });

  /** Categorías activas para la barra de filtros */
  readonly categoriasActivas = computed<Categoria[]>(() => {
    return this.categorias().filter(c => c.activo === true);
  });

  /** Sucursal activa seleccionada */
  readonly sucursalActual = computed<Sucursal | undefined>(() => {
    const id = this.sucursalSeleccionadaId();
    if (!id) return undefined;
    return this.sucursales().find(s => s.id === id);
  });

  /** Cliente seleccionado en el ticket (o undefined para Consumidor Final) */
  readonly clienteSeleccionado = computed<ClienteCRM | undefined>(() => {
    const id = this.clienteId();
    if (!id) return undefined;
    return this.clientes().find(c => c.id === id);
  });

  /** Clientes CRM filtrados para el dropdown autocomplete */
  readonly clientesFiltradosAutocomplete = computed<ClienteCRM[]>(() => {
    const query = this.busquedaCliente().trim().toLowerCase();
    const list = this.clientes();
    if (!query) return list.slice(0, 10);
    return list.filter(c =>
      c.razonSocialONombre.toLowerCase().includes(query) ||
      (c.ciNit && c.ciNit.toLowerCase().includes(query))
    ).slice(0, 15);
  });

  /** Total de productos activos en catálogo */
  readonly totalProductosActivos = computed<number>(() => {
    return this.productos().filter(p => p.activo !== false).length;
  });

  /** Conteo de productos por categoría */
  readonly conteoPorCategoria = computed<Record<number, number>>(() => {
    const counts: Record<number, number> = {};
    for (const prod of this.productos()) {
      if (prod.activo === false) continue;
      if (prod.categoriaId !== null && prod.categoriaId !== undefined) {
        counts[prod.categoriaId] = (counts[prod.categoriaId] || 0) + 1;
      }
    }
    return counts;
  });

  /** Catálogo de productos filtrados por categoría y búsqueda */
  readonly productosFiltrados = computed<Producto[]>(() => {
    const catId = this.categoriaFiltroId();
    const query = this.busqueda().trim().toLowerCase();

    return this.productos().filter(p => {
      if (p.activo === false) return false;

      // Filtro de categoría
      if (catId !== null && p.categoriaId !== catId) {
        return false;
      }

      // Filtro de texto / SKU / variantes
      if (!query) return true;

      const coincideProducto = p.nombre.toLowerCase().includes(query) ||
        (p.descripcion && p.descripcion.toLowerCase().includes(query));

      if (coincideProducto) return true;

      const coincideVariante = (p.variantes || []).some(v =>
        v.activo !== false && (
          (v.sku && v.sku.toLowerCase().includes(query)) ||
          (v.nombreVariante && v.nombreVariante.toLowerCase().includes(query))
        )
      );

      return coincideVariante;
    });
  });

  /** Total a pagar en el ticket de caja */
  readonly totalTicket = computed<number>(() => {
    return this.ticketItems().reduce((acc, item) => {
      const cant = Number(item.cantidad) || 0;
      const precio = Number(item.precioUnitario) || 0;
      return acc + (cant * precio);
    }, 0);
  });

  /** Cantidad total de unidades en el ticket */
  readonly cantidadTotalItems = computed<number>(() => {
    return this.ticketItems().reduce((acc, item) => acc + (Number(item.cantidad) || 0), 0);
  });

  /** Cálculo en vivo del vuelto a devolver en efectivo */
  readonly cambioVuelto = computed<number>(() => {
    if (this.metodoPago() !== 'EFECTIVO') return 0;
    const recibido = Number(this.efectivoRecibido()) || 0;
    const total = this.totalTicket();
    return Math.max(0, recibido - total);
  });

  /** Diferencia faltante si el efectivo recibido es menor al total */
  readonly montoFaltante = computed<number>(() => {
    if (this.metodoPago() !== 'EFECTIVO') return 0;
    const recibido = Number(this.efectivoRecibido()) || 0;
    const total = this.totalTicket();
    return total > recibido ? total - recibido : 0;
  });

  /** Sugerencias inteligentes de 3 billetes redondeados según el total */
  readonly sugerenciasEfectivo = computed<number[]>(() => {
    const total = this.totalTicket();
    if (total <= 0) return [];
    const set = new Set<number>();

    const red10 = Math.ceil(total / 10) * 10;
    if (red10 > total) set.add(red10);

    const red50 = Math.ceil(total / 50) * 50;
    if (red50 > total) set.add(red50);

    const red100 = Math.ceil(total / 100) * 100;
    if (red100 > total) set.add(red100);

    const red200 = Math.ceil(total / 200) * 200;
    if (red200 > total) set.add(red200);

    if (set.size < 3) {
      set.add(total + 10);
      set.add(total + 20);
      set.add(total + 50);
      set.add(total + 100);
    }

    const sorted = Array.from(set).filter(v => v > total).sort((a, b) => a - b);
    return sorted.slice(0, 3);
  });

  /** Validador para habilitar botón de Cobrar y Emitir Venta */
  readonly puedeCobrar = computed<boolean>(() => {
    if (this.guardandoVenta()) return false;
    if (!this.sucursalSeleccionadaId()) return false;
    if (this.ticketItems().length === 0) return false;
    if (this.totalTicket() <= 0) return false;

    if (this.metodoPago() === 'EFECTIVO') {
      const recibido = Number(this.efectivoRecibido()) || 0;
      return recibido >= this.totalTicket();
    }

    return true;
  });

  // ─── Atajos de Teclado Globales (F2 y F9) ──────────────────────────────────

  @HostListener('window:keydown', ['$event'])
  handleKeyboardShortcuts(event: KeyboardEvent): void {
    if (event.key === 'F2') {
      event.preventDefault();
      this.searchInput?.nativeElement?.focus();
      this.searchInput?.nativeElement?.select();
      return;
    }

    if (event.key === 'F9') {
      event.preventDefault();
      if (this.puedeCobrar()) {
        this.cobrarYEmitirVenta();
      } else {
        this.mostrarAlerta('No se puede emitir venta: revise ítems en ticket o efectivo recibido.');
      }
      return;
    }

    if (event.key === 'Escape') {
      if (this.isFullScreen()) {
        this.isFullScreen.set(false);
        return;
      }
      if (this.isClienteDropdownOpen()) {
        this.isClienteDropdownOpen.set(false);
        return;
      }
      if (this.isQuickClienteModalOpen()) {
        this.cerrarModalClienteRapido();
        return;
      }
      if (this.isBranchModalOpen()) {
        this.cancelarCambioSucursal();
        return;
      }
    }
  }

  // ─── Inicialización ────────────────────────────────────────────────────────

  ngOnInit(): void {
    this.cargarDatos();
  }

  toggleFullScreen(): void {
    this.isFullScreen.update(v => !v);
  }

  cargarDatos(): void {
    this.cargando.set(true);
    this.errorMsg.set(null);

    // 1. Cargar Sucursales
    this.inventarioService.getSucursales().subscribe({
      next: (sucursales) => {
        this.sucursales.set(sucursales);
        const activas = sucursales.filter(s => s.activo === true);
        if (activas.length === 1) {
          this.sucursalSeleccionadaId.set(activas[0].id);
        } else if (activas.length > 1 && !this.sucursalSeleccionadaId()) {
          this.sucursalSeleccionadaId.set(activas[0].id);
        }
      },
      error: (err) => console.error('Error al cargar sucursales:', err)
    });

    // 2. Cargar Categorías
    this.inventarioService.getCategorias().subscribe({
      next: (cats) => this.categorias.set(cats),
      error: (err) => console.error('Error al cargar categorías:', err)
    });

    // 3. Cargar Clientes CRM
    this.clienteCrmService.getClientes().subscribe({
      next: (clis) => this.clientes.set(clis),
      error: (err) => console.error('Error al cargar clientes CRM:', err)
    });

    // 4. Cargar Productos y Variantes con Stock
    this.cargarProductos();
  }

  cargarProductos(): void {
    this.inventarioService.getProductos().subscribe({
      next: (prods) => {
        this.productos.set(prods);
        this.cargando.set(false);
      },
      error: (err) => {
        console.error('Error al cargar catálogo de productos:', err);
        this.errorMsg.set('No se pudo cargar el catálogo de productos. Verifique la conexión.');
        this.cargando.set(false);
      }
    });
  }

  // ─── Gestión de Sucursal y Cambio Seguro ──────────────────────────────────

  onSucursalChange(nuevaId: number | null): void {
    if (nuevaId === null) return;
    if (nuevaId === this.sucursalSeleccionadaId()) return;

    if (this.ticketItems().length > 0) {
      this.pendingBranchId.set(nuevaId);
      this.isBranchModalOpen.set(true);
    } else {
      this.sucursalSeleccionadaId.set(nuevaId);
    }
  }

  confirmarCambioSucursal(): void {
    const nuevaId = this.pendingBranchId();
    if (nuevaId === null) return;

    this.sucursalSeleccionadaId.set(nuevaId);
    this.isBranchModalOpen.set(false);
    this.pendingBranchId.set(null);

    this.recalcularTicketContraSucursal(nuevaId);
  }

  cancelarCambioSucursal(): void {
    this.pendingBranchId.set(null);
    this.isBranchModalOpen.set(false);
  }

  private recalcularTicketContraSucursal(sucursalId: number): void {
    const items = this.ticketItems();
    const nuevosItems: PosTicketItem[] = [];
    const avisos: string[] = [];

    for (const item of items) {
      let variante: VarianteProducto | null = null;
      for (const prod of this.productos()) {
        const v = (prod.variantes || []).find(vr => vr.id === item.varianteId);
        if (v) {
          variante = v;
          break;
        }
      }

      if (!variante) continue;

      const st = variante.stocks?.find(s => Number(s.sucursalId) === Number(sucursalId));
      const disp = st ? Math.max(0, st.stockFisico - st.stockReservado) : 0;

      if (disp <= 0) {
        avisos.push(`"${item.productoNombre} (${item.varianteNombre})" fue retirado por falta de stock.`);
      } else {
        const cantAjustada = Math.min(item.cantidad, disp);
        if (cantAjustada < item.cantidad) {
          avisos.push(`"${item.productoNombre}" ajustado a ${cantAjustada} uds. por stock.`);
        }
        nuevosItems.push({
          ...item,
          cantidad: cantAjustada,
          stockDisponible: disp
        });
      }
    }

    this.ticketItems.set(nuevosItems);
    if (avisos.length > 0) {
      this.mostrarAlerta(avisos.join(' '));
    }
  }

  // ─── Helpers de Variantes y Stock ─────────────────────────────────────────

  getStockDisponible(variante?: VarianteProducto): number {
    if (!variante) return 0;
    const sucursalId = this.sucursalSeleccionadaId();
    if (!sucursalId) return 0;
    const st = variante.stocks?.find(s => Number(s.sucursalId) === Number(sucursalId));
    if (!st) return 0;
    return Math.max(0, st.stockFisico - st.stockReservado);
  }

  getCantidadEnTicket(varianteId: string): number {
    return this.ticketItems().find(item => item.varianteId === varianteId)?.cantidad || 0;
  }

  getStockRestante(variante?: VarianteProducto): number {
    if (!variante) return 0;
    const total = this.getStockDisponible(variante);
    const enTicket = this.getCantidadEnTicket(variante.id);
    return Math.max(0, total - enTicket);
  }

  obtenerInicial(nombre?: string | null): string {
    if (!nombre || !nombre.trim()) return 'P';
    return nombre.trim()[0].toUpperCase();
  }

  obtenerNombreCategoria(categoriaId: number | null): string {
    if (!categoriaId) return 'General';
    const cat = this.categorias().find(c => c.id === categoriaId);
    return cat?.nombre || 'General';
  }

  // ─── Búsqueda y Soporte de Lector de Código de Barras ─────────────────────

  onBuscarKeydown(event: KeyboardEvent): void {
    if (event.key === 'Enter') {
      event.preventDefault();
      this.procesarCodigoBarras();
    }
  }

  procesarCodigoBarras(): void {
    const code = this.busqueda().trim();
    if (!code) return;

    let matchedProducto: Producto | null = null;
    let matchedVariante: VarianteProducto | null = null;

    for (const prod of this.productos()) {
      if (prod.activo === false) continue;
      for (const v of prod.variantes || []) {
        if (v.activo === false) continue;
        if (v.sku && v.sku.trim().toLowerCase() === code.toLowerCase()) {
          matchedProducto = prod;
          matchedVariante = v;
          break;
        }
      }
      if (matchedVariante) break;
    }

    if (matchedProducto && matchedVariante) {
      const stockDisp = this.getStockDisponible(matchedVariante);
      const enTicket = this.getCantidadEnTicket(matchedVariante.id);

      if (stockDisp <= 0) {
        this.mostrarAlerta(`Agotado: "${matchedProducto.nombre} - ${matchedVariante.nombreVariante}" no tiene existencias en esta sucursal.`);
        return;
      }

      if (enTicket + 1 > stockDisp) {
        this.mostrarAlerta(`Stock máximo alcanzado (${stockDisp} uds.) para "${matchedProducto.nombre} (${matchedVariante.sku})".`);
        return;
      }

      this.agregarVarianteDirecto(matchedProducto, matchedVariante);
      this.busqueda.set('');
      this.mostrarToastTemporal(`¡Agregado!: ${matchedProducto.nombre} (${matchedVariante.sku})`);
    }
  }

  // ─── Operaciones del Ticket POS (1 Solo Clic Directo) ─────────────────────

  agregarVarianteDirecto(producto: Producto, variante: VarianteProducto): void {
    const sucursalId = this.sucursalSeleccionadaId();
    if (!sucursalId) {
      this.mostrarAlerta('Por favor seleccione una sucursal emisora antes de agregar productos.');
      return;
    }

    const stockDisp = this.getStockDisponible(variante);
    if (stockDisp <= 0) {
      this.mostrarAlerta(`"${producto.nombre} - ${variante.nombreVariante}" está agotado en esta sucursal.`);
      return;
    }

    const items = [...this.ticketItems()];
    const index = items.findIndex(i => i.varianteId === variante.id);

    if (index >= 0) {
      if (items[index].cantidad + 1 > stockDisp) {
        this.mostrarAlerta(`No puede agregar más unidades. Stock disponible: ${stockDisp} uds.`);
        return;
      }
      items[index] = {
        ...items[index],
        cantidad: items[index].cantidad + 1
      };
    } else {
      items.push({
        varianteId: variante.id,
        productoId: producto.id,
        productoNombre: producto.nombre,
        varianteNombre: variante.nombreVariante,
        sku: variante.sku,
        precioUnitario: Number(variante.precio) || 0,
        cantidad: 1,
        stockDisponible: stockDisp
      });
    }

    this.ticketItems.set(items);
  }

  incrementarCantidad(item: PosTicketItem): void {
    if (item.cantidad + 1 > item.stockDisponible) {
      this.mostrarAlerta(`Límite de stock alcanzado (${item.stockDisponible} uds.)`);
      return;
    }

    const items = this.ticketItems().map(i => {
      if (i.varianteId === item.varianteId) {
        return { ...i, cantidad: i.cantidad + 1 };
      }
      return i;
    });
    this.ticketItems.set(items);
  }

  decrementarCantidad(item: PosTicketItem): void {
    if (item.cantidad <= 1) {
      this.eliminarItem(item.varianteId);
      return;
    }

    const items = this.ticketItems().map(i => {
      if (i.varianteId === item.varianteId) {
        return { ...i, cantidad: i.cantidad - 1 };
      }
      return i;
    });
    this.ticketItems.set(items);
  }

  actualizarCantidadDirecta(item: PosTicketItem, event: Event): void {
    const input = event.target as HTMLInputElement;
    let valor = parseInt(input.value, 10);
    if (isNaN(valor) || valor < 1) valor = 1;
    if (valor > item.stockDisponible) {
      valor = item.stockDisponible;
      this.mostrarAlerta(`Cantidad ajustada al máximo disponible (${item.stockDisponible} uds.)`);
    }

    const items = this.ticketItems().map(i => {
      if (i.varianteId === item.varianteId) {
        return { ...i, cantidad: valor };
      }
      return i;
    });
    this.ticketItems.set(items);
  }

  eliminarItem(varianteId: string): void {
    const items = this.ticketItems().filter(i => i.varianteId !== varianteId);
    this.ticketItems.set(items);
  }

  vaciarTicket(): void {
    this.ticketItems.set([]);
    this.efectivoRecibido.set(null);
    this.errorVenta.set(null);
  }

  // ─── Selector Autocomplete de Cliente ─────────────────────────────────────

  abrirSelectorCliente(): void {
    this.isClienteDropdownOpen.set(true);
    this.busquedaCliente.set('');
  }

  cerrarSelectorCliente(): void {
    this.isClienteDropdownOpen.set(false);
  }

  seleccionarCliente(cliente: ClienteCRM | null): void {
    if (cliente === null) {
      this.clienteId.set(null);
    } else {
      this.clienteId.set(cliente.id);
    }
    this.isClienteDropdownOpen.set(false);
    this.busquedaCliente.set('');
  }

  deseleccionarCliente(): void {
    this.clienteId.set(null);
    this.busquedaCliente.set('');
  }

  // ─── Calculadora de Efectivo ──────────────────────────────────────────────

  seleccionarMetodoPago(metodo: 'EFECTIVO' | 'PAGO_QR' | 'TARJETA' | 'TRANSFERENCIA'): void {
    this.metodoPago.set(metodo);
    if (metodo === 'EFECTIVO' && this.efectivoRecibido() === null) {
      this.efectivoRecibido.set(this.totalTicket());
    }
  }

  setMontoExacto(): void {
    this.efectivoRecibido.set(this.totalTicket());
  }

  setMontoSugerido(monto: number): void {
    this.efectivoRecibido.set(monto);
  }

  // ─── Modal Cliente Rápido ─────────────────────────────────────────────────

  abrirModalClienteRapido(): void {
    this.isClienteDropdownOpen.set(false);
    this.nuevoClienteNombre.set('');
    this.nuevoClienteCiNit.set('');
    this.nuevoClienteTelefono.set('');
    this.nuevoClienteEmail.set('');
    this.nuevoClienteDireccion.set('');
    this.errorCliente.set(null);
    this.isQuickClienteModalOpen.set(true);
  }

  cerrarModalClienteRapido(): void {
    this.isQuickClienteModalOpen.set(false);
    this.errorCliente.set(null);
  }

  guardarClienteRapido(): void {
    const nombre = this.nuevoClienteNombre().trim();
    const ciNit = this.nuevoClienteCiNit().trim();

    if (!nombre) {
      this.errorCliente.set('La razón social o nombre completo es obligatoria.');
      return;
    }
    if (!ciNit) {
      this.errorCliente.set('El número de documento (CI/NIT) es obligatorio.');
      return;
    }

    this.guardandoCliente.set(true);
    this.errorCliente.set(null);

    const req: ClienteAdminCreateRequest = {
      razonSocialONombre: nombre,
      ciNit: ciNit,
      telefono: this.nuevoClienteTelefono().trim() || undefined,
      email: this.nuevoClienteEmail().trim() || undefined,
      direccion: this.nuevoClienteDireccion().trim() || undefined
    };

    this.clienteAdminService.crearCliente(req).subscribe({
      next: (creado) => {
        this.guardandoCliente.set(false);
        this.cerrarModalClienteRapido();

        const nuevo: ClienteCRM = {
          id: creado.id,
          razonSocialONombre: creado.razonSocialONombre,
          ciNit: creado.ciNit || '',
          email: creado.email || null
        };

        this.clientes.set([nuevo, ...this.clientes()]);
        this.clienteId.set(nuevo.id);
        this.mostrarToastTemporal(`¡Cliente "${creado.razonSocialONombre}" registrado y vinculado al ticket!`);
      },
      error: (err) => {
        this.guardandoCliente.set(false);
        const msg = err?.error?.detail || err?.error?.message || 'Error al registrar el cliente.';
        this.errorCliente.set(msg);
      }
    });
  }

  // ─── Emisión y Cobro de Venta ─────────────────────────────────────────────

  cobrarYEmitirVenta(): void {
    if (!this.puedeCobrar()) return;

    const sucursalId = this.sucursalSeleccionadaId();
    if (!sucursalId) {
      this.mostrarAlerta('Seleccione una sucursal de emisión.');
      return;
    }

    this.guardandoVenta.set(true);
    this.errorVenta.set(null);

    const payload: PedidoCreateRequest = {
      sucursalId: sucursalId,
      clienteId: this.clienteId() ? this.clienteId() : null,
      metodoPago: this.metodoPago(),
      items: this.ticketItems().map(item => ({
        varianteId: item.varianteId,
        cantidad: item.cantidad,
        precioUnitario: item.precioUnitario
      }))
    };

    this.pedidoService.crearPedido(payload).subscribe({
      next: (pedidoCreado) => {
        this.guardandoVenta.set(false);
        const vuelto = this.metodoPago() === 'EFECTIVO' ? this.cambioVuelto() : 0;
        this.vueltoEntregado.set(vuelto);
        this.ventaExitosa.set(pedidoCreado);
        this.isVentaExitosaModalOpen.set(true);
      },
      error: (err) => {
        console.error('Error al emitir venta POS:', err);
        this.guardandoVenta.set(false);
        const detalle = err?.error?.detail || err?.error?.mensaje || 'Error al registrar la venta. Verifique existencias de stock.';
        this.errorVenta.set(detalle);
      }
    });
  }

  nuevaVenta(): void {
    this.isVentaExitosaModalOpen.set(false);
    this.ventaExitosa.set(null);
    this.ticketItems.set([]);
    this.efectivoRecibido.set(null);
    this.clienteId.set(null);
    this.errorVenta.set(null);

    this.cargarProductos();
  }

  // ─── Impresión de Comprobantes ────────────────────────────────────────────

  imprimirTicket80mm(): void {
    const pedido = this.ventaExitosa();
    if (!pedido) return;

    const printWindow = window.open('', '_blank', 'width=420,height=700');
    if (!printWindow) {
      alert('Por favor permita ventanas emergentes (pop-ups) para imprimir el ticket térmico.');
      return;
    }

    const html = this.generarHtmlTicket80mm(pedido);
    printWindow.document.open();
    printWindow.document.write(html);
    printWindow.document.close();
    printWindow.focus();
    setTimeout(() => printWindow.print(), 250);
  }

  descargarNotaPDF(): void {
    const pedido = this.ventaExitosa();
    if (!pedido) return;

    const printWindow = window.open('', '_blank', 'width=900,height=800');
    if (!printWindow) {
      alert('Por favor permita ventanas emergentes (pop-ups) para descargar la nota de venta.');
      return;
    }

    const html = this.generarHtmlNotaVentaA4(pedido);
    printWindow.document.open();
    printWindow.document.write(html);
    printWindow.document.close();
    printWindow.focus();
    setTimeout(() => printWindow.print(), 250);
  }

  private generarHtmlTicket80mm(pedido: PedidoDetail): string {
    const nombreComercial = this.tenantConfigService?.configuracion()?.nombreComercial
      || this.authService.currentUser()?.nombreTenant
      || 'PUNTO DE VENTA';
    const logoUrl = this.tenantConfigService?.configuracion()?.logoUrl;
    const fechaHora = pedido.createdAt
      ? new Date(pedido.createdAt).toLocaleString('es-ES', { dateStyle: 'short', timeStyle: 'short' })
      : new Date().toLocaleString('es-ES');

    let itemsHtml = '';
    for (const item of (pedido.detalles || [])) {
      itemsHtml += `
        <tr>
          <td colspan="4" style="font-weight: bold; padding-top: 4px;">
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

    const cambioHtml = (pedido.metodoPago === 'EFECTIVO' && this.vueltoEntregado() > 0)
      ? `<tr>
           <td style="font-size: 10px;">Cambio / Vuelto:</td>
           <td class="text-right bold" style="font-size: 10px; color: #16a34a;">${this.brandingService.formatearMoneda(this.vueltoEntregado())}</td>
         </tr>`
      : '';

    return `
      <!DOCTYPE html>
      <html lang="es">
      <head>
        <meta charset="UTF-8">
        <title>Ticket - ${this.escapeHtml(pedido.numeroPedido)}</title>
        <style>
          @page { size: 80mm auto; margin: 0; }
          * { box-sizing: border-box; }
          body {
            font-family: 'Courier New', Courier, monospace, sans-serif;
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
          @media print { body { margin: 0; padding: 4mm; } }
        </style>
      </head>
      <body>
        <div class="text-center">
          ${logoUrl ? `<img src="${logoUrl}" class="logo" alt="Logo" />` : ''}
          <div class="bold" style="font-size: 14px; text-transform: uppercase;">${this.escapeHtml(nombreComercial)}</div>
          <div>Punto de Venta / Sucursal: ${this.escapeHtml(pedido.sucursalNombre || 'Casa Matriz')}</div>
          <div>Cajero: ${this.escapeHtml(pedido.vendedorNombre || 'Caja Mostrador')}</div>
          <div class="bold" style="font-size: 13px; margin-top: 4px;">VENTA POS: ${this.escapeHtml(pedido.numeroPedido)}</div>
          <div style="font-size: 10px; color: #444;">${fechaHora}</div>
        </div>

        <div class="divider"></div>

        <div>
          <div><span class="bold">Cliente:</span> ${this.escapeHtml(pedido.clienteNombre || 'Consumidor Final')}</div>
          ${pedido.clienteCiNit ? `<div><span class="bold">CI / NIT:</span> ${this.escapeHtml(pedido.clienteCiNit)}</div>` : ''}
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
            <td class="bold" style="font-size: 13px;">TOTAL COBRADO:</td>
            <td class="text-right bold" style="font-size: 14px;">${this.brandingService.formatearMoneda(pedido.total)}</td>
          </tr>
          <tr>
            <td style="font-size: 10px;">Método de Pago:</td>
            <td class="text-right bold" style="font-size: 10px;">${this.escapeHtml(pedido.metodoPago || 'EFECTIVO')}</td>
          </tr>
          ${cambioHtml}
        </table>

        <div class="divider"></div>

        <div class="text-center" style="margin-top: 8px; font-size: 10px;">
          <div class="bold">¡GRACIAS POR SU PREFERENCIA!</div>
          <div style="color: #444; margin-top: 2px;">Comprobante de Venta de Mostrador</div>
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
    const fechaHora = pedido.createdAt
      ? new Date(pedido.createdAt).toLocaleString('es-ES', { dateStyle: 'full', timeStyle: 'short' })
      : new Date().toLocaleString('es-ES');

    let rowsHtml = '';
    let index = 1;
    for (const item of (pedido.detalles || [])) {
      rowsHtml += `
        <tr style="border-bottom: 1px solid #e2e8f0; ${index % 2 === 0 ? 'background-color: #f8fafc;' : ''}">
          <td style="padding: 10px 12px; text-align: center; color: #64748b;">${index++}</td>
          <td style="padding: 10px 12px;">
            <div style="font-weight: 600; color: #1e293b;">${this.escapeHtml(item.productoNombre)}</div>
            ${item.varianteNombre ? `<div style="font-size: 11px; color: #64748b;">Variante: ${this.escapeHtml(item.varianteNombre)}</div>` : ''}
          </td>
          <td style="padding: 10px 12px; font-family: monospace; color: #475569; font-size: 12px;">${this.escapeHtml(item.sku || '—')}</td>
          <td style="padding: 10px 12px; text-align: center; font-weight: 600;">${item.cantidad}</td>
          <td style="padding: 10px 12px; text-align: right;">${this.brandingService.formatearMoneda(item.precioUnitario)}</td>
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
          @page { size: A4; margin: 12mm 15mm; }
          * { box-sizing: border-box; }
          body {
            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
            color: #1e293b;
            background: #fff;
            margin: 0;
            padding: 24px;
            font-size: 13px;
          }
          .header { display: flex; justify-content: space-between; align-items: flex-start; border-bottom: 2px solid #2563eb; padding-bottom: 16px; margin-bottom: 20px; }
          .title { font-size: 24px; font-weight: 800; color: #1e293b; margin: 0; }
          .order-number { font-size: 16px; font-weight: 700; color: #2563eb; margin-top: 4px; }
          .client-box { background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 14px; margin-bottom: 24px; display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
          table { width: 100%; border-collapse: collapse; margin-bottom: 24px; font-size: 13px; }
          th { background: #f1f5f9; padding: 10px 12px; text-align: left; font-weight: 600; color: #475569; border-bottom: 1px solid #cbd5e1; }
          .totals-table { width: 320px; margin-left: auto; border-collapse: collapse; }
          .totals-table td { padding: 8px 12px; }
          @media print { body { padding: 0; } }
        </style>
      </head>
      <body>
        <div class="header">
          <div>
            ${logoUrl ? `<img src="${logoUrl}" style="max-height: 50px; margin-bottom: 8px;" alt="Logo" />` : ''}
            <h1 class="title">${this.escapeHtml(nombreComercial)}</h1>
            <div style="color: #64748b; font-size: 12px; margin-top: 2px;">Sucursal: ${this.escapeHtml(pedido.sucursalNombre || 'Casa Matriz')}</div>
          </div>
          <div style="text-align: right;">
            <div style="font-size: 12px; color: #64748b; text-transform: uppercase; font-weight: 600;">Nota de Venta POS</div>
            <div class="order-number">${this.escapeHtml(pedido.numeroPedido)}</div>
            <div style="font-size: 12px; color: #64748b; margin-top: 4px;">${fechaHora}</div>
          </div>
        </div>

        <div class="client-box">
          <div>
            <div style="font-size: 11px; text-transform: uppercase; color: #64748b; font-weight: 600;">Cliente</div>
            <div style="font-size: 14px; font-weight: 700; color: #0f172a;">${this.escapeHtml(pedido.clienteNombre || 'Consumidor Final')}</div>
            ${pedido.clienteCiNit ? `<div style="color: #475569;">CI / NIT: ${this.escapeHtml(pedido.clienteCiNit)}</div>` : ''}
          </div>
          <div>
            <div style="font-size: 11px; text-transform: uppercase; color: #64748b; font-weight: 600;">Detalles de Caja</div>
            <div><span style="color: #64748b;">Atendido por:</span> ${this.escapeHtml(pedido.vendedorNombre || 'Caja')}</div>
            <div><span style="color: #64748b;">Forma de Pago:</span> <strong>${this.escapeHtml(pedido.metodoPago || 'EFECTIVO')}</strong></div>
          </div>
        </div>

        <table>
          <thead>
            <tr>
              <th style="width: 5%; text-align: center;">#</th>
              <th style="width: 45%;">Descripción del Producto</th>
              <th style="width: 15%;">SKU</th>
              <th style="width: 10%; text-align: center;">Cant</th>
              <th style="width: 12%; text-align: right;">P. Unit</th>
              <th style="width: 13%; text-align: right;">Subtotal</th>
            </tr>
          </thead>
          <tbody>
            ${rowsHtml}
          </tbody>
        </table>

        <table class="totals-table">
          <tr style="border-top: 2px solid #0f172a;">
            <td style="font-size: 15px; font-weight: 800; color: #0f172a;">TOTAL PAGADO:</td>
            <td style="font-size: 17px; font-weight: 800; text-align: right; color: #2563eb;">${this.brandingService.formatearMoneda(pedido.total)}</td>
          </tr>
        </table>
      </body>
      </html>
    `;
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

  // ─── Notificaciones en Pantalla ───────────────────────────────────────────

  mostrarAlerta(mensaje: string): void {
    this.alertaTicket.set(mensaje);
    setTimeout(() => {
      if (this.alertaTicket() === mensaje) {
        this.alertaTicket.set(null);
      }
    }, 4500);
  }

  mostrarToastTemporal(mensaje: string): void {
    this.toastExito.set(mensaje);
    setTimeout(() => {
      if (this.toastExito() === mensaje) {
        this.toastExito.set(null);
      }
    }, 3000);
  }
}

