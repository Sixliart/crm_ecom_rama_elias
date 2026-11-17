import {
  Component,
  inject,
  signal,
  computed,
  OnInit,
  DestroyRef,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, NavigationEnd } from '@angular/router';
import { filter } from 'rxjs';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormArray, Validators, AbstractControl } from '@angular/forms';
import { InventarioService } from '../../../core/services/inventario.service';
import {
  Sucursal,
  Categoria,
  Producto,
  VarianteProducto,
  VarianteUpdateRequest,
  StockSucursal,
  MovimientoInventario,
  TipoMovimientoInventario,
  TransferenciaLoteRequest,
} from '../../../core/models/inventario.models';

/** Tipo de pestaña activa */
export type ActiveTab = 'productos' | 'categorias' | 'sucursales' | 'kardex';

/** Categoría aplanada con nivel para render en selector */
interface CategoriaFlat {
  id: number;
  label: string;
  level: number;
}

import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { PermisoCampoService } from '../../../core/services/permiso-campo.service';
import { CampoProtegidoDirective } from '../../../core/directives/campo-protegido.directive';

@Component({
  selector: 'app-catalogo-dashboard',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, TenantCurrencyPipe, CampoProtegidoDirective],
  templateUrl: './catalogo-dashboard.component.html',
})
export class CatalogoDashboardComponent implements OnInit {

  // ── Dependencias ────────────────────────────────────────────────────────────
  private readonly svc = inject(InventarioService);
  readonly permisoService = inject(PermisoCampoService);
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  public readonly brandingService = inject(TenantBrandingService);

  // ── Estado general ──────────────────────────────────────────────────────────
  readonly activeTab = signal<ActiveTab>('productos');
  readonly isLoading = signal(false);
  readonly errorMsg = signal<string | null>(null);

  // ── Datos ───────────────────────────────────────────────────────────────────
  readonly productos = signal<Producto[]>([]);
  readonly categorias = signal<Categoria[]>([]);
  readonly sucursales = signal<Sucursal[]>([]);

  // ── Filtros de Entidades Activas (Reglas de Negocio) ────────────────────────
  readonly categoriasActivas = computed(() => this.categorias().filter(c => c.activo));
  readonly sucursalesActivas = computed(() => this.sucursales().filter(s => s.activo));

  // ── Modales existentes ───────────────────────────────────────────────────────
  readonly showModalProducto = signal(false);
  readonly showModalCategoria = signal(false);
  readonly showModalSucursal = signal(false);
  readonly isSaving = signal(false);
  readonly saveError = signal<string | null>(null);
  readonly sucursalError = signal<string | null>(null);
  readonly categoriaError = signal<string | null>(null);

  // ── Nuevos Signals para Módulo 4 ─────────────────────────────────────────────

  /** IDs de productos con la sub-fila acordeón abierta. */
  readonly expandedProductIds = signal<Set<string>>(new Set());

  /** Controla visibilidad del modal de añadir variante. */
  readonly showVarianteModal = signal<boolean>(false);

  /** Controla visibilidad del modal de ajuste de stock. */
  readonly showAjusteStockModal = signal<boolean>(false);

  /** Controla visibilidad del modal de editar producto. */
  readonly showEditarProductoModal = signal<boolean>(false);

  /** Producto seleccionado actualmente para operar sobre él. */
  readonly productoSeleccionado = signal<Producto | null>(null);

  // ── Señales para subida de imagen de producto ────────────────────────────────
  readonly previewImagenCrear = signal<string | null>(null);
  readonly isUploadingImagenCrear = signal<boolean>(false);
  readonly imagenCrearError = signal<string | null>(null);

  readonly previewImagenEditar = signal<string | null>(null);
  readonly isUploadingImagenEditar = signal<boolean>(false);
  readonly imagenEditarError = signal<string | null>(null);

  /** Variante seleccionada para el modal de ajuste de stock. */
  readonly varianteSeleccionada = signal<VarianteProducto | null>(null);

  // ── Signals de Edición de Variante ──────────────────────────────────────────
  readonly showEditarVarianteModal = signal<boolean>(false);
  readonly varianteAEditar = signal<VarianteProducto | null>(null);

  // ── Modales de Edición Categoría/Sucursal ───────────────────────────────────
  readonly showEditarCategoriaModal = signal<boolean>(false);
  readonly categoriaSeleccionada = signal<Categoria | null>(null);

  readonly showEditarSucursalModal = signal<boolean>(false);
  readonly sucursalSeleccionada = signal<Sucursal | null>(null);

  // ── Formulario: Añadir Variante Adicional ───────────────────────────────────
  readonly varianteAdicionalForm = this.fb.group({
    sku: ['', [Validators.required, Validators.maxLength(60)]],
    nombreVariante: ['', [Validators.required, Validators.maxLength(100)]],
    precio: [null as number | null, [Validators.required, Validators.min(0)]],
    costo: [null as number | null, [Validators.min(0)]],
    proveedorReferencia: ['', [Validators.maxLength(120)]],
    stockInicial: [null as number | null],
    sucursalId: [null as number | null],
  });

  // ── Formulario: Editar Variante ─────────────────────────────────────────────
  readonly editarVarianteForm = this.fb.group({
    nombreVariante: ['', [Validators.required, Validators.maxLength(100)]],
    precio: [null as number | null, [Validators.required, Validators.min(0)]],
    costo: [null as number | null, [Validators.min(0)]],
    proveedorReferencia: ['', [Validators.maxLength(120)]],
    activo: [true, [Validators.required]],
  });

  // ── Formulario: Ajustar Stock ───────────────────────────────────────────────
  readonly ajusteStockForm = this.fb.group({
    sucursalId: [null as number | null, Validators.required],
    nuevoStockFisico: [0, [Validators.required, Validators.min(0)]],
    stockMinimo: [0, [Validators.required, Validators.min(0)]],
  });

  // ── Formulario: Editar Producto ─────────────────────────────────────────────
  readonly editarProductoForm = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(150)]],
    descripcion: [''],
    categoriaId: [null as number | null],
    imagenUrl: [''],
  });

  // ── Formulario: Editar Categoría ────────────────────────────────────────────
  readonly editarCategoriaForm = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(100)]],
    descripcion: [''],
    categoriaPadreId: [null as number | null],
  });

  // ── Formulario: Editar Sucursal ─────────────────────────────────────────────
  readonly editarSucursalForm = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    direccion: ['', Validators.maxLength(250)],
    telefono: ['', Validators.maxLength(30)],
  });

  // ── Kardex Signals & State ──────────────────────────────────────────────────
  readonly kardexMovimientos = signal<MovimientoInventario[]>([]);
  readonly kardexTotalElements = signal<number>(0);
  readonly kardexTotalPages = signal<number>(0);
  readonly kardexCurrentPage = signal<number>(0);
  readonly kardexPageSize = signal<number>(15);
  readonly kardexCargando = signal<boolean>(false);
  readonly kardexFiltroSucursal = signal<number | null>(null);
  readonly kardexFiltroTipo = signal<string>('TODOS');

  // ── Modal de Transferencia entre Sucursales ─────────────────────────────────
  readonly showModalTransferencia = signal<boolean>(false);
  readonly isSavingTransferencia = signal<boolean>(false);
  readonly transferenciaError = signal<string | null>(null);
  readonly transferenciaSuccessMsg = signal<string | null>(null);

  readonly transferenciaForm = this.fb.group({
    sucursalOrigenId: [null as number | null, Validators.required],
    sucursalDestinoId: [null as number | null, Validators.required],
    motivo: ['', Validators.maxLength(255)],
    items: this.fb.array([this.buildTransferenciaItemGroup()]),
  });

  buildTransferenciaItemGroup(varianteProductoId: string | null = null, cantidad: number = 1) {
    return this.fb.group({
      varianteProductoId: [varianteProductoId, Validators.required],
      cantidad: [cantidad, [Validators.required, Validators.min(1)]],
    });
  }

  get transferenciaItemsArray(): FormArray {
    return this.transferenciaForm.get('items') as FormArray;
  }

  agregarItemTransferencia(): void {
    this.transferenciaItemsArray.push(this.buildTransferenciaItemGroup());
  }

  removerItemTransferencia(index: number): void {
    if (this.transferenciaItemsArray.length > 1) {
      this.transferenciaItemsArray.removeAt(index);
    }
  }

  /** Obtiene la disponibilidad en la sucursal de origen para una variante dada */
  obtenerDisponibleOrigen(varianteProductoId: string | null | undefined): number {
    if (!varianteProductoId) return 0;
    const variante = this.variantesParaTransferencia().find(v => v.id === varianteProductoId);
    return variante ? variante.disponibleOrigen : 0;
  }

  /** Valida si algún ítem excede la disponibilidad en origen o no tiene cantidad válida */
  tieneStockInsuficienteTransferencia(): boolean {
    const raw = this.transferenciaForm.getRawValue();
    const items = raw.items as Array<{ varianteProductoId: string; cantidad: number }>;
    if (!items || items.length === 0) return true;

    const cantidadesMap = new Map<string, number>();
    for (const it of items) {
      if (!it.varianteProductoId || !it.cantidad || Number(it.cantidad) < 1) return true;
      cantidadesMap.set(it.varianteProductoId, (cantidadesMap.get(it.varianteProductoId) || 0) + Number(it.cantidad));
    }

    for (const [varianteId, cant] of cantidadesMap.entries()) {
      const disp = this.obtenerDisponibleOrigen(varianteId);
      if (cant > disp || disp <= 0) return true;
    }
    return false;
  }

  /** Variantes activas enriquecidas con disponibilidad en origen */
  readonly variantesParaTransferencia = computed(() => {
    const origenId = this.transferenciaForm.get('sucursalOrigenId')?.value;
    return this.productos().flatMap(p =>
      p.variantes.filter(v => v.activo).map(v => {
        const stockOrigen = v.stocks?.find(s => s.sucursalId === Number(origenId));
        const disponible = stockOrigen ? stockOrigen.stockDisponible : 0;
        return {
          id: v.id,
          sku: v.sku,
          nombreVariante: v.nombreVariante,
          productoNombre: p.nombre,
          disponibleOrigen: disponible,
          stocks: v.stocks || [],
        };
      })
    );
  });

  // ── Categorías aplanadas (para selector en modal producto) ──────────────────
  readonly categoriasFlat = computed<CategoriaFlat[]>(() =>
    this.flattenCategorias(this.categoriasActivas(), 0)
  );

  /** Solo categorías de primer nivel (raíces) para el selector de categoría padre */
  readonly categoriasRaiz = computed<CategoriaFlat[]>(() =>
    this.categoriasFlat().filter(c => c.level === 0)
  );

  // ── Computed: stock total por producto ──────────────────────────────────────
  readonly productosConStock = computed(() =>
    this.productos().map(p => ({
      ...p,
      totalVariantes: p.variantes.length,
      totalStock: this.calcTotalStock(p),
      almacenesConStock: this.getAlmacenesConStock(p),
      tieneAlertaStock: this.tieneAlertaStock(p),
    }))
  );

  // ── Formularios ReactiveFormsModule ─────────────────────────────────────────

  readonly productoForm = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(150)]],
    descripcion: [''],
    categoriaId: [null as number | null],
    imagenUrl: [''],
    variantes: this.fb.array([this.buildVarianteGroup()]),
  });

  readonly categoriaForm = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(100)]],
    descripcion: [''],
    categoriaPadreId: [null as number | null],
  });

  readonly sucursalForm = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    direccion: ['', Validators.maxLength(250)],
    telefono: ['', Validators.maxLength(30)],
  });

  // ── Helpers de acceso a FormArray ───────────────────────────────────────────
  get variantesArray(): FormArray {
    return this.productoForm.get('variantes') as FormArray;
  }

  // ── Lifecycle ───────────────────────────────────────────────────────────────
  ngOnInit(): void {
    this.cargarDatos();
    this.cargarKardex(0);

    // Sincronización reactiva ante navegación del Sidebar (evitar datos desfasados en caché)
    this.router.events
      .pipe(
        filter(event => event instanceof NavigationEnd),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe(() => {
        this.cargarDatos();
        this.cargarKardex(0);
      });
  }

  // ── Carga de datos ──────────────────────────────────────────────────────────

  cargarDatos(): void {
    this.loadAll();
  }

  loadAll(): void {
    this.isLoading.set(true);
    this.errorMsg.set(null);

    this.svc.getProductos().subscribe({
      next: data => this.productos.set(data),
      error: () => this.errorMsg.set('No se pudieron cargar los productos.'),
    });

    this.svc.getCategorias().subscribe({
      next: data => this.categorias.set(data),
    });

    this.svc.getSucursales().subscribe({
      next: data => {
        this.sucursales.set(data);
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
      },
    });

    // Sincronizar recuento de Kardex para el badge
    this.cargarKardex(0);
  }

  // ── Navegación de pestañas ──────────────────────────────────────────────────

  setTab(tab: ActiveTab): void {
    this.activeTab.set(tab);
    if (tab === 'kardex') {
      this.cargarKardex(0);
    }
  }

  // ── Operaciones Kardex ──────────────────────────────────────────────────────

  cargarKardex(page: number = 0): void {
    this.kardexCargando.set(true);
    this.kardexCurrentPage.set(page);
    this.svc.getKardex(
      page,
      this.kardexPageSize(),
      this.kardexFiltroSucursal(),
      null,
      this.kardexFiltroTipo()
    ).subscribe({
      next: res => {
        this.kardexMovimientos.set(res.content || []);
        this.kardexTotalElements.set(res.totalElements || 0);
        this.kardexTotalPages.set(res.totalPages || 0);
        this.kardexCargando.set(false);
      },
      error: () => {
        this.kardexCargando.set(false);
      }
    });
  }

  onKardexFiltroSucursalChange(sucursalIdStr: string): void {
    const val = sucursalIdStr ? Number(sucursalIdStr) : null;
    this.kardexFiltroSucursal.set(val);
    this.cargarKardex(0);
  }

  onKardexFiltroTipoChange(tipo: string): void {
    this.kardexFiltroTipo.set(tipo);
    this.cargarKardex(0);
  }

  cambiarPaginaKardex(delta: number): void {
    const nuevaPagina = this.kardexCurrentPage() + delta;
    if (nuevaPagina >= 0 && nuevaPagina < this.kardexTotalPages()) {
      this.cargarKardex(nuevaPagina);
    }
  }

  // ── Modal de Transferencia entre Sucursales ─────────────────────────────────

  openModalTransferencia(): void {
    const activas = this.sucursalesActivas();
    const origenId = activas[0]?.id ?? null;
    const destinoId = activas.length > 1 ? activas[1].id : null;

    while (this.transferenciaItemsArray.length > 0) {
      this.transferenciaItemsArray.removeAt(0);
    }
    this.transferenciaItemsArray.push(this.buildTransferenciaItemGroup());

    this.transferenciaForm.reset({
      sucursalOrigenId: origenId,
      sucursalDestinoId: destinoId,
      motivo: '',
    });
    this.transferenciaError.set(null);
    this.showModalTransferencia.set(true);
  }

  /** Alias para abrirModalTransferencia */
  abrirModalTransferencia(): void {
    this.openModalTransferencia();
  }

  cerrarModalTransferencia(): void {
    this.showModalTransferencia.set(false);
    this.transferenciaError.set(null);
  }

  onOrigenChange(): void {
    const origen = this.transferenciaForm.get('sucursalOrigenId')?.value;
    const destino = this.transferenciaForm.get('sucursalDestinoId')?.value;
    if (origen && origen === destino) {
      const otra = this.sucursalesActivas().find(s => s.id !== origen);
      this.transferenciaForm.get('sucursalDestinoId')?.setValue(otra ? otra.id : null);
    }
  }

  submitTransferencia(): void {
    if (this.transferenciaForm.invalid) {
      this.transferenciaForm.markAllAsTouched();
      return;
    }

    const raw = this.transferenciaForm.getRawValue();
    const origenId = Number(raw.sucursalOrigenId);
    const destinoId = Number(raw.sucursalDestinoId);

    if (origenId === destinoId) {
      this.transferenciaError.set('La sucursal de origen y destino no pueden ser la misma.');
      return;
    }

    const rawItems = raw.items as Array<{ varianteProductoId: string; cantidad: number }>;
    if (!rawItems || rawItems.length === 0) {
      this.transferenciaError.set('Debe incluir al menos un artículo a transferir.');
      return;
    }

    // Validar existencias acumuladas por variante
    const cantidadesMap = new Map<string, number>();
    for (const it of rawItems) {
      if (!it.varianteProductoId || !it.cantidad || Number(it.cantidad) < 1) {
        this.transferenciaError.set('Todos los artículos deben tener producto y cantidad válida.');
        return;
      }
      cantidadesMap.set(it.varianteProductoId, (cantidadesMap.get(it.varianteProductoId) || 0) + Number(it.cantidad));
    }

    for (const [varianteId, cant] of cantidadesMap.entries()) {
      const disp = this.obtenerDisponibleOrigen(varianteId);
      if (cant > disp) {
        this.transferenciaError.set(`Stock insuficiente en origen para uno o más artículos seleccionados.`);
        return;
      }
    }

    this.isSavingTransferencia.set(true);
    this.transferenciaError.set(null);

    const payload: TransferenciaLoteRequest = {
      sucursalOrigenId: origenId,
      sucursalDestinoId: destinoId,
      motivo: raw.motivo?.trim() || undefined,
      items: rawItems.map(it => ({
        varianteProductoId: it.varianteProductoId,
        cantidad: Number(it.cantidad),
      })),
    };

    this.svc.transferirStock(payload).subscribe({
      next: res => {
        this.isSavingTransferencia.set(false);
        this.showModalTransferencia.set(false);
        this.transferenciaSuccessMsg.set(`Traspaso ${res.referenciaDocumento} realizado exitosamente.`);
        setTimeout(() => this.transferenciaSuccessMsg.set(null), 5000);
        this.cargarKardex(0);
        this.loadAll();
      },
      error: err => {
        this.isSavingTransferencia.set(false);
        this.transferenciaError.set(this.extractErrorMessage(err, 'Error al ejecutar la transferencia.'));
      }
    });
  }

  // ── Acordeón (Expand / Collapse) ────────────────────────────────────────────

  /**
   * Abre o cierra la sub-fila de detalle de variantes para el producto indicado.
   * Usa inmutabilidad creando un nuevo Set en cada toggleado.
   */
  toggleExpand(prodId: string): void {
    this.expandedProductIds.update(set => {
      const next = new Set(set);
      if (next.has(prodId)) {
        next.delete(prodId);
      } else {
        next.add(prodId);
      }
      return next;
    });
  }

  isExpanded(prodId: string): boolean {
    return this.expandedProductIds().has(prodId);
  }

  // ── Modal: Añadir Variante Adicional ───────────────────────────────────────

  abrirModalVariante(prod: Producto): void {
    this.productoSeleccionado.set(prod);
    this.varianteAdicionalForm.reset({
      sku: '',
      nombreVariante: '',
      precio: null,
      costo: null,
      proveedorReferencia: '',
      stockInicial: null,
      sucursalId: null,
    });
    this.saveError.set(null);
    this.showVarianteModal.set(true);
  }

  cerrarModalVariante(): void {
    this.showVarianteModal.set(false);
    this.productoSeleccionado.set(null);
  }

  submitVariante(): void {
    if (this.varianteAdicionalForm.invalid) {
      this.varianteAdicionalForm.markAllAsTouched();
      return;
    }
    const prod = this.productoSeleccionado();
    if (!prod) return;

    this.isSaving.set(true);
    this.saveError.set(null);

    const raw = this.varianteAdicionalForm.getRawValue();
    this.svc.agregarVariante(prod.id, {
      sku: raw.sku!,
      nombreVariante: raw.nombreVariante!,
      precio: Number(raw.precio),
      costo: Number(raw.costo ?? 0),
      proveedorReferencia: raw.proveedorReferencia?.trim() || null,
      stockInicial: raw.stockInicial ? Number(raw.stockInicial) : undefined,
      sucursalId: raw.sucursalId ? Number(raw.sucursalId) : undefined,
    }).subscribe({
      next: _nuevaVariante => {
        // Recargar la lista de productos para obtener datos actualizados
        this.svc.getProductos().subscribe({ next: data => this.productos.set(data) });
        this.isSaving.set(false);
        this.showVarianteModal.set(false);
      },
      error: err => {
        this.saveError.set(this.extractErrorMessage(err, 'Error al procesar el producto o variante.'));
        this.isSaving.set(false);
      },
    });
  }

  // ── Modal: Editar Variante ──────────────────────────────────────────────────

  abrirEditarVariante(variante: VarianteProducto): void {
    this.varianteAEditar.set(variante);
    this.editarVarianteForm.patchValue({
      nombreVariante: variante.nombreVariante,
      precio: variante.precio,
      costo: variante.costo ?? 0,
      proveedorReferencia: variante.proveedorReferencia ?? '',
      activo: variante.activo,
    });
    this.saveError.set(null);
    this.showEditarVarianteModal.set(true);
  }

  cerrarEditarVarianteModal(): void {
    this.showEditarVarianteModal.set(false);
    this.varianteAEditar.set(null);
    this.editarVarianteForm.reset({
      nombreVariante: '',
      precio: null,
      costo: 0,
      proveedorReferencia: '',
      activo: true,
    });
  }

  submitEditarVariante(): void {
    if (this.editarVarianteForm.invalid) {
      this.editarVarianteForm.markAllAsTouched();
      return;
    }
    const variante = this.varianteAEditar();
    if (!variante) return;

    this.isSaving.set(true);
    this.saveError.set(null);

    const raw = this.editarVarianteForm.getRawValue();
    const payload: VarianteUpdateRequest = {
      nombreVariante: raw.nombreVariante!,
      precio: Number(raw.precio),
      costo: Number(raw.costo ?? 0),
      proveedorReferencia: raw.proveedorReferencia?.trim() || null,
      activo: Boolean(raw.activo),
    };

    this.svc.actualizarVariante(variante.id, payload).subscribe({
      next: () => {
        this.svc.getProductos().subscribe({ next: data => this.productos.set(data) });
        this.isSaving.set(false);
        this.cerrarEditarVarianteModal();
      },
      error: err => {
        this.saveError.set(this.extractErrorMessage(err, 'Error al actualizar la variante.'));
        this.isSaving.set(false);
      },
    });
  }

  // ── Modal: Ajustar Stock ────────────────────────────────────────────────────

  abrirModalAjusteStock(prod: Producto, variante: VarianteProducto): void {
    this.productoSeleccionado.set(prod);
    this.varianteSeleccionada.set(variante);

    // Sugerir la primera sucursal disponible (y activa) si existe
    const primeraSucursalId = this.sucursalesActivas().length > 0 ? this.sucursalesActivas()[0].id : null;

    this.ajusteStockForm.patchValue({
      sucursalId: primeraSucursalId,
      nuevoStockFisico: 0,
      stockMinimo: 5
    });
    this.saveError.set(null);
    this.showAjusteStockModal.set(true);
  }

  cerrarModalAjusteStock(): void {
    this.showAjusteStockModal.set(false);
    this.varianteSeleccionada.set(null);
    this.productoSeleccionado.set(null);
  }

  submitAjusteStock(): void {
    if (this.ajusteStockForm.invalid) {
      this.ajusteStockForm.markAllAsTouched();
      return;
    }
    const variante = this.varianteSeleccionada();
    if (!variante) return;

    this.isSaving.set(true);
    this.saveError.set(null);

    const raw = this.ajusteStockForm.getRawValue();
    this.svc.ajustarStock(variante.id, Number(raw.sucursalId), {
      nuevoStockFisico: Number(raw.nuevoStockFisico),
      stockMinimo: Number(raw.stockMinimo),
    }).subscribe({
      next: _stockActualizado => {
        this.isSaving.set(false);
        this.showAjusteStockModal.set(false);
        // Recargar lista completa para reflejar stock actualizado
        this.svc.getProductos().subscribe({ next: data => this.productos.set(data) });
      },
      error: err => {
        this.saveError.set(this.extractErrorMessage(err, 'Error al ajustar el inventario.'));
        this.isSaving.set(false);
      },
    });
  }

  // ── Modal: Editar Producto ──────────────────────────────────────────────────

  abrirModalEditar(prod: Producto): void {
    this.productoSeleccionado.set(prod);
    this.previewImagenEditar.set(this.resolverImagenUrl(prod.imagenUrl) || null);
    this.imagenEditarError.set(null);
    this.isUploadingImagenEditar.set(false);
    this.editarProductoForm.reset({
      nombre: prod.nombre,
      descripcion: prod.descripcion ?? '',
      categoriaId: prod.categoriaId,
      imagenUrl: prod.imagenUrl ?? '',
    });
    this.saveError.set(null);
    this.showEditarProductoModal.set(true);
  }

  cerrarModalEditar(): void {
    this.showEditarProductoModal.set(false);
    this.productoSeleccionado.set(null);
    this.previewImagenEditar.set(null);
    this.imagenEditarError.set(null);
    this.isUploadingImagenEditar.set(false);
  }

  submitEditar(): void {
    if (this.editarProductoForm.invalid) {
      this.editarProductoForm.markAllAsTouched();
      return;
    }
    const prod = this.productoSeleccionado();
    if (!prod) return;

    this.isSaving.set(true);
    this.saveError.set(null);

    const raw = this.editarProductoForm.getRawValue();
    this.svc.actualizarProducto(prod.id, {
      nombre: raw.nombre!,
      descripcion: raw.descripcion || undefined,
      categoriaId: raw.categoriaId ?? undefined,
      imagenUrl: raw.imagenUrl !== undefined ? (raw.imagenUrl?.trim() || null) : undefined,
    }).subscribe({
      next: updated => {
        this.productos.update(list =>
          list.map(p => p.id === updated.id ? { ...updated, variantes: p.variantes } : p)
        );
        this.isSaving.set(false);
        this.showEditarProductoModal.set(false);
      },
      error: err => {
        this.saveError.set(this.extractErrorMessage(err, 'Error al actualizar el producto.'));
        this.isSaving.set(false);
      },
    });
  }

  // ── Toggle Estado Producto ──────────────────────────────────────────────────

  toggleEstadoProducto(prod: Producto): void {
    this.svc.toggleActivoProducto(prod.id).subscribe({
      next: updated => {
        this.productos.update(list =>
          list.map(p => p.id === updated.id ? { ...updated, variantes: p.variantes } : p)
        );
      },
      error: err => {
        this.errorMsg.set(this.extractErrorMessage(err, 'Error al cambiar estado.'));
      },
    });
  }

  // ── Modal Producto (crear nuevo) ────────────────────────────────────────────

  openModalProducto(): void {
    this.productoForm.reset({ nombre: '', descripcion: '', categoriaId: null, imagenUrl: '' });
    this.previewImagenCrear.set(null);
    this.imagenCrearError.set(null);
    this.isUploadingImagenCrear.set(false);
    while (this.variantesArray.length > 0) this.variantesArray.removeAt(0);
    this.variantesArray.push(this.buildVarianteGroup());
    this.saveError.set(null);
    this.showModalProducto.set(true);
  }

  closeModalProducto(): void {
    this.showModalProducto.set(false);
    this.previewImagenCrear.set(null);
    this.imagenCrearError.set(null);
    this.isUploadingImagenCrear.set(false);
  }

  addVariante(): void {
    this.variantesArray.push(this.buildVarianteGroup());
  }

  removeVariante(index: number): void {
    if (this.variantesArray.length > 1) this.variantesArray.removeAt(index);
  }

  submitProducto(): void {
    this.guardarProducto();
  }

  guardarProducto(): void {
    if (this.productoForm.invalid) {
      this.productoForm.markAllAsTouched();
      return;
    }
    this.isSaving.set(true);
    this.saveError.set(null);

    const raw = this.productoForm.getRawValue();
    const payload = {
      nombre: raw.nombre!,
      descripcion: raw.descripcion || undefined,
      categoriaId: raw.categoriaId ?? undefined,
      imagenUrl: raw.imagenUrl?.trim() || undefined,
      variantes: raw.variantes.map((v: any) => ({
        sku: v.sku,
        nombreVariante: v.nombreVariante,
        precio: Number(v.precio),
        costo: Number(v.costo ?? 0),
        proveedorReferencia: v.proveedorReferencia?.trim() || null,
        stockInicial: v.stockInicial ? Number(v.stockInicial) : undefined,
        sucursalIdInicial: v.sucursalIdInicial ? Number(v.sucursalIdInicial) : undefined,
      })),
    };

    this.svc.crearProducto(payload).subscribe({
      next: prod => {
        this.productos.update(list => [prod, ...list]);
        this.isSaving.set(false);
        this.showModalProducto.set(false);
      },
      error: (err) => {
        this.saveError.set(this.extractErrorMessage(err, 'Error al procesar el producto o variante.'));
        this.isSaving.set(false);
      },
    });
  }

  // ── Manejo de Archivo de Imagen (PNG, JPG, JPEG) ─────────────────────────────

  onImagenCrearSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) return;
    this.procesarArchivoImagen(input.files[0], 'crear');
    input.value = '';
  }

  onImagenEditarSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) return;
    this.procesarArchivoImagen(input.files[0], 'editar');
    input.value = '';
  }

  quitarImagenCrear(): void {
    this.previewImagenCrear.set(null);
    this.productoForm.patchValue({ imagenUrl: '' });
    this.imagenCrearError.set(null);
  }

  quitarImagenEditar(): void {
    this.previewImagenEditar.set(null);
    this.editarProductoForm.patchValue({ imagenUrl: '' });
    this.imagenEditarError.set(null);
  }

  private procesarArchivoImagen(file: File, modo: 'crear' | 'editar'): void {
    const setError = modo === 'crear' ? this.imagenCrearError : this.imagenEditarError;
    const setUploading = modo === 'crear' ? this.isUploadingImagenCrear : this.isUploadingImagenEditar;
    const setPreview = modo === 'crear' ? this.previewImagenCrear : this.previewImagenEditar;
    const form = modo === 'crear' ? this.productoForm : this.editarProductoForm;

    setError.set(null);

    const validExtensions = ['.png', '.jpg', '.jpeg'];
    const fileNameLower = file.name.toLowerCase();
    const hasValidExt = validExtensions.some(ext => fileNameLower.endsWith(ext));
    const validMimeTypes = ['image/png', 'image/jpeg', 'image/jpg'];
    const hasValidMime = validMimeTypes.includes(file.type.toLowerCase()) || file.type === '';

    if (!hasValidExt || !hasValidMime) {
      setError.set('Solo se aceptan archivos de imagen en formato PNG, JPG o JPEG.');
      return;
    }

    const MAX_MB = 5;
    if (file.size > MAX_MB * 1024 * 1024) {
      setError.set(`La imagen supera el tamaño máximo permitido de ${MAX_MB}MB.`);
      return;
    }

    // Lectura local inmediata para preview instantáneo y fallback Base64
    const reader = new FileReader();
    reader.onload = () => {
      const base64 = reader.result as string;
      setPreview.set(base64);
      form.patchValue({ imagenUrl: base64 });
    };
    reader.readAsDataURL(file);

    // Subida al backend mediante endpoint multipart
    setUploading.set(true);
    this.svc.subirImagenProducto(file).subscribe({
      next: (res) => {
        setUploading.set(false);
        form.patchValue({ imagenUrl: res.url });
        setPreview.set(this.resolverImagenUrl(res.url));
      },
      error: (err) => {
        setUploading.set(false);
        // Mantenemos la imagen en Base64 para no bloquear al usuario si el servidor tuvo algún fallo transitorio
        if (err?.error?.detail || err?.error?.message) {
          setError.set(err?.error?.detail || err?.error?.message);
        } else {
          console.warn('La subida multipart falló, se conservará la imagen en formato directo:', err);
        }
      }
    });
  }

  /**
   * Resuelve la URL de la imagen anteponiendo el host del backend (http://localhost:8080)
   * si se trata de una ruta relativa /uploads/...
   */
  resolverImagenUrl(url?: string | null): string | null {
    return this.svc.resolverImagenUrl(url);
  }

  // ── Modal Categoría ─────────────────────────────────────────────────────────

  openModalCategoria(): void {
    this.categoriaForm.reset({ nombre: '', descripcion: '', categoriaPadreId: null });
    this.categoriaError.set(null);
    this.saveError.set(null);
    this.showModalCategoria.set(true);
  }

  closeModalCategoria(): void {
    this.categoriaError.set(null);
    this.showModalCategoria.set(false);
  }

  submitCategoria(): void {
    this.guardarCategoria();
  }

  guardarCategoria(): void {
    if (this.categoriaForm.invalid) {
      this.categoriaForm.markAllAsTouched();
      return;
    }
    this.isSaving.set(true);
    this.categoriaError.set(null);
    this.saveError.set(null);

    const raw = this.categoriaForm.getRawValue();
    this.svc.crearCategoria({
      nombre: raw.nombre!,
      descripcion: raw.descripcion || undefined,
      categoriaPadreId: raw.categoriaPadreId ?? undefined,
    }).subscribe({
      next: cat => {
        // Recargar categorías para reconstruir el árbol
        this.svc.getCategorias().subscribe(data => this.categorias.set(data));
        this.isSaving.set(false);
        this.showModalCategoria.set(false);
      },
      error: (err) => {
        this.categoriaError.set(this.extractErrorMessage(err, 'Error al registrar la categoría.'));
        this.isSaving.set(false);
      },
    });
  }

  // ── Acciones Categoría (Editar/Toggle) ──────────────────────────────────────

  abrirEditarCategoria(cat: Categoria): void {
    this.categoriaSeleccionada.set(cat);
    this.editarCategoriaForm.patchValue({
      nombre: cat.nombre,
      descripcion: cat.descripcion || '',
      categoriaPadreId: cat.categoriaPadreId ?? null,
    });
    this.saveError.set(null);
    this.showEditarCategoriaModal.set(true);
  }

  cerrarModalEditarCategoria(): void {
    this.showEditarCategoriaModal.set(false);
    this.categoriaSeleccionada.set(null);
  }

  guardarEdicionCategoria(): void {
    if (this.editarCategoriaForm.invalid) {
      this.editarCategoriaForm.markAllAsTouched();
      return;
    }
    const cat = this.categoriaSeleccionada();
    if (!cat) return;

    this.isSaving.set(true);
    this.saveError.set(null);

    const raw = this.editarCategoriaForm.getRawValue();
    this.svc.actualizarCategoria(cat.id, {
      nombre: raw.nombre!,
      descripcion: raw.descripcion || undefined,
      categoriaPadreId: raw.categoriaPadreId ?? undefined,
    }).subscribe({
      next: () => {
        this.svc.getCategorias().subscribe(data => this.categorias.set(data));
        this.isSaving.set(false);
        this.showEditarCategoriaModal.set(false);
      },
      error: (err) => {
        this.saveError.set(this.extractErrorMessage(err, 'Error al actualizar la categoría.'));
        this.isSaving.set(false);
      },
    });
  }

  toggleEstadoCategoria(cat: Categoria): void {
    this.svc.toggleActivoCategoria(cat.id).subscribe({
      next: () => {
        this.svc.getCategorias().subscribe(data => this.categorias.set(data));
      },
      error: err => {
        this.errorMsg.set(this.extractErrorMessage(err, 'Error al cambiar estado.'));
      },
    });
  }

  // ── Modal Sucursal ──────────────────────────────────────────────────────────

  openModalSucursal(): void {
    this.sucursalForm.reset({ nombre: '', direccion: '', telefono: '' });
    this.sucursalError.set(null);
    this.saveError.set(null);
    this.showModalSucursal.set(true);
  }

  closeModalSucursal(): void {
    this.sucursalError.set(null);
    this.showModalSucursal.set(false);
  }

  submitSucursal(): void {
    this.guardarSucursal();
  }

  guardarSucursal(): void {
    if (this.sucursalForm.invalid) {
      this.sucursalForm.markAllAsTouched();
      return;
    }
    this.isSaving.set(true);
    this.sucursalError.set(null);
    this.saveError.set(null);

    const raw = this.sucursalForm.getRawValue();
    this.svc.crearSucursal({
      nombre: raw.nombre!,
      direccion: raw.direccion || undefined,
      telefono: raw.telefono || undefined,
    }).subscribe({
      next: suc => {
        this.sucursales.update(list => [...list, suc].sort((a, b) => a.nombre.localeCompare(b.nombre)));
        this.isSaving.set(false);
        this.showModalSucursal.set(false);
      },
      error: (err) => {
        this.sucursalError.set(this.extractErrorMessage(err, 'Error al registrar la sucursal.'));
        this.isSaving.set(false);
      },
    });
  }

  // ── Acciones Sucursal (Editar/Toggle) ───────────────────────────────────────

  abrirEditarSucursal(suc: Sucursal): void {
    this.sucursalSeleccionada.set(suc);
    this.editarSucursalForm.patchValue({
      nombre: suc.nombre,
      direccion: suc.direccion || '',
      telefono: suc.telefono || '',
    });
    this.saveError.set(null);
    this.showEditarSucursalModal.set(true);
  }

  cerrarModalEditarSucursal(): void {
    this.showEditarSucursalModal.set(false);
    this.sucursalSeleccionada.set(null);
  }

  guardarEdicionSucursal(): void {
    if (this.editarSucursalForm.invalid) {
      this.editarSucursalForm.markAllAsTouched();
      return;
    }
    const suc = this.sucursalSeleccionada();
    if (!suc) return;

    this.isSaving.set(true);
    this.saveError.set(null);

    const raw = this.editarSucursalForm.getRawValue();
    this.svc.actualizarSucursal(suc.id, {
      nombre: raw.nombre!,
      direccion: raw.direccion || undefined,
      telefono: raw.telefono || undefined,
    }).subscribe({
      next: updated => {
        this.sucursales.update(list => list.map(s => s.id === updated.id ? updated : s).sort((a, b) => a.nombre.localeCompare(b.nombre)));
        this.isSaving.set(false);
        this.showEditarSucursalModal.set(false);
      },
      error: (err) => {
        this.saveError.set(this.extractErrorMessage(err, 'Error al actualizar la sucursal.'));
        this.isSaving.set(false);
      },
    });
  }

  toggleEstadoSucursal(suc: Sucursal): void {
    this.svc.toggleActivoSucursal(suc.id).subscribe({
      next: updated => {
        this.sucursales.update(list => list.map(s => s.id === updated.id ? updated : s));
      },
      error: err => {
        this.errorMsg.set(this.extractErrorMessage(err, 'Error al cambiar estado.'));
      },
    });
  }

  // ── Helpers UI ──────────────────────────────────────────────────────────────

  formatPrecio(n: number): string {
    return this.brandingService.formatearMoneda(n);
  }

  /**
   * Helper para visualización de precio base dinámico con la moneda del tenant.
   * - Sin variantes: "$ 0" / "Bs. 0"
   * - Mismo precio en todas: "$ X,XX" / "Bs. X,XX"
   * - Distintos precios: "Desde $ X,XX" / "Desde Bs. X,XX"
   */
  obtenerTextoPrecio(prod: Producto): string {
    if (!prod.variantes || prod.variantes.length === 0) {
      return this.brandingService.formatearMoneda(0);
    }
    const precios = prod.variantes.map(v => Number(v.precio));
    const minPrecio = Math.min(...precios);
    const maxPrecio = Math.max(...precios);

    const minFormateado = this.brandingService.formatearMoneda(minPrecio);

    if (minPrecio === maxPrecio) {
      return minFormateado;
    }
    return `Desde ${minFormateado}`;
  }

  trackById(_: number, item: { id: string | number }): string | number {
    return item.id;
  }

  /** Controles de un grupo de variante */
  getVarianteControls(i: number): { [key: string]: AbstractControl } {
    return (this.variantesArray.at(i) as any).controls;
  }

  /**
   * Nombre de sucursal por ID para mostrar en el badge de stock.
   */
  getNombreSucursal(sucursalId: number): string {
    return this.sucursales().find(s => s.id === sucursalId)?.nombre ?? `Suc. ${sucursalId}`;
  }

  getSucursalNombre(sucursalId: number): string {
    return this.getNombreSucursal(sucursalId);
  }

  /**
   * Calcula el stock total disponible de un producto sumando el stockDisponible
   * de cada variante a través de todos los almacenes.
   */
  calcTotalStock(p: Producto): number {
    return p.variantes.reduce((sum, v) => {
      const stockVariante = v.stocks?.reduce((acc, st) => acc + (st.stockFisico - st.stockReservado), 0) ?? 0;
      return sum + stockVariante;
    }, 0);
  }

  /**
   * Devuelve los nombres de almacenes que tienen existencias para el producto.
   */
  getAlmacenesConStock(p: Producto): string[] {
    const sucursalesIds = new Set<number>();
    p.variantes.forEach(v => {
      v.stocks?.forEach(st => {
        if ((st.stockFisico - st.stockReservado) > 0) {
          sucursalesIds.add(st.sucursalId);
        }
      });
    });
    return Array.from(sucursalesIds).map(id => this.getNombreSucursal(id));
  }

  /**
   * Alerta preventiva temprana: Determina si alguna variante del producto tiene
   * stockDisponible menor o igual a su stockMinimo configurado en cualquier almacén.
   */
  tieneAlertaStock(p: Producto): boolean {
    if (!p.variantes || p.variantes.length === 0) return false;
    return p.variantes.some(v =>
      v.stocks && v.stocks.length > 0 && v.stocks.some(st => (st.stockDisponible ?? 0) <= (st.stockMinimo ?? 0))
    );
  }

  /**
   * Devuelve el precio mínimo entre todas las variantes del producto.
   */
  obtenerPrecioMinimo(prod: Producto): number {
    if (!prod.variantes || prod.variantes.length === 0) return 0;
    return Math.min(...prod.variantes.map(v => Number(v.precio)));
  }

  /**
   * Devuelve el precio máximo entre todas las variantes del producto.
   */
  obtenerPrecioMaximo(prod: Producto): number {
    if (!prod.variantes || prod.variantes.length === 0) return 0;
    return Math.max(...prod.variantes.map(v => Number(v.precio)));
  }

  /**
   * Verifica si alguna variante del formulario tiene stockInicial > 0
   * pero sin sucursalIdInicial asignada.
   */
  hasVariantesSinSucursal(): boolean {
    return this.variantesArray.controls.some(ctrl => {
      const stock = ctrl.get('stockInicial')?.value;
      const sucursal = ctrl.get('sucursalIdInicial')?.value;
      return (stock !== null && Number(stock) > 0) && !sucursal;
    });
  }

  /**
   * Determina si el campo sucursalIdInicial de una variante es inválido
   * (stockInicial > 0 pero sucursal vacía y el campo fue tocado o el form fue enviado).
   */
  isSucursalRequerida(index: number): boolean {
    const ctrl = this.variantesArray.at(index);
    const stock = ctrl.get('stockInicial')?.value;
    const sucursal = ctrl.get('sucursalIdInicial')?.value;
    return (stock !== null && Number(stock) > 0) && !sucursal;
  }

  /** Convierte árbol recursivo a lista plana con nivel de indentación */
  private flattenCategorias(cats: Categoria[], level: number): CategoriaFlat[] {
    const result: CategoriaFlat[] = [];
    for (const c of cats) {
      result.push({ id: c.id, label: c.nombre, level });
      if (c.subcategorias?.length) {
        result.push(...this.flattenCategorias(c.subcategorias, level + 1));
      }
    }
    return result;
  }

  getPrecio(ctrl: AbstractControl | null): number {
    const val = ctrl?.value;
    return val != null && val !== '' ? Number(val) : 0;
  }

  getCosto(ctrl: AbstractControl | null): number {
    const val = ctrl?.value;
    return val != null && val !== '' ? Number(val) : 0;
  }

  tieneMargenValido(ctrlPrecio: AbstractControl | null, ctrlCosto: AbstractControl | null): boolean {
    const p = ctrlPrecio?.value;
    const c = ctrlCosto?.value;
    return p !== null && p !== undefined && p !== '' && Number(p) > 0 &&
      c !== null && c !== undefined && c !== '' && Number(c) >= 0;
  }

  private buildVarianteGroup() {
    return this.fb.group({
      sku: ['', [Validators.required, Validators.maxLength(60)]],
      nombreVariante: ['', [Validators.required, Validators.maxLength(100)]],
      precio: [null as number | null, [Validators.required, Validators.min(0)]],
      costo: [null as number | null, [Validators.min(0)]],
      proveedorReferencia: ['', [Validators.maxLength(120)]],
      stockInicial: [null as number | null],
      sucursalIdInicial: [null as number | null],
    });
  }

  private insertSubcategoria(parent: Categoria, child: Categoria): Categoria {
    if (parent.id === child.categoriaPadreId) {
      return { ...parent, subcategorias: [...(parent.subcategorias ?? []), child] };
    }
    return {
      ...parent,
      subcategorias: (parent.subcategorias ?? []).map(s => this.insertSubcategoria(s, child)),
    };
  }

  private extractErrorMessage(err: any, defaultMsg: string): string {
    return err?.error?.detail || err?.error?.message || defaultMsg;
  }
}
