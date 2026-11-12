import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule, ActivatedRoute } from '@angular/router';
import { TiendaService } from '../../../core/services/tienda.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { CatalogoProducto, CatalogoVariante, SucursalInfo } from '../../../core/models/tienda.models';

@Component({
  selector: 'app-catalogo-tienda',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, TenantCurrencyPipe],
  template: `
    <div class="min-h-screen bg-slate-50 text-slate-800 flex flex-col font-sans" [style.--primary-color]="colorPrimario()">
      <!-- ─── HEADER / NAVBAR ────────────────────────────────────────────── -->
      <header class="sticky top-0 z-40 bg-white/90 backdrop-blur-md border-b border-slate-200 shadow-sm">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-20 flex items-center justify-between">
          <!-- Logo & Brand -->
          <div class="flex items-center space-x-3 cursor-pointer" (click)="recargarCatalogo()">
            @if (infoTenant()?.logoUrl) {
              <img
                [src]="infoTenant()!.logoUrl"
                [alt]="infoTenant()?.nombreComercial || 'Logo'"
                class="w-11 h-11 rounded-xl object-contain shadow-md border border-slate-100 bg-white p-1"
              />
            } @else {
              <div
                class="w-11 h-11 rounded-xl flex items-center justify-center text-white font-bold text-lg shadow-md transition-colors"
                [style.backgroundColor]="colorPrimario()"
              >
                {{ getIniciales(infoTenant()?.nombreComercial || tienda()?.nombreComercial) }}
              </div>
            }
            <div>
              <h1 class="text-xl font-bold bg-gradient-to-r from-slate-900 to-indigo-900 bg-clip-text text-transparent leading-none">
                {{ infoTenant()?.nombreComercial || tienda()?.nombreComercial || 'E-Commerce SaaS' }}
              </h1>
              <p class="text-xs text-slate-500 font-medium mt-1 flex items-center space-x-1">
                <span class="inline-block w-2 h-2 rounded-full bg-emerald-500 animate-pulse"></span>
                <span>Tienda Oficial Online • {{ slugActual() }}</span>
              </p>
            </div>
          </div>

          <!-- Selector de Sucursal & Botón de Carrito -->
          <div class="flex items-center space-x-3 sm:space-x-5">
            <!-- Enlace Discreto de Rastreo de Pedido -->
            <a
              [routerLink]="['/tienda', slugActual(), 'rastreo']"
              class="hidden sm:inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold text-slate-600 hover:text-slate-900 hover:bg-slate-100 border border-slate-200/80 transition shadow-2xs"
            >
              <svg class="w-4 h-4 text-blue-600" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                <path stroke-linecap="round" stroke-linejoin="round" d="M8.25 18.75a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h6m-9 0H3.375a1.125 1.125 0 01-1.125-1.125V14.25m17.25 4.5a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h1.125c.621 0 1.129-.504 1.09-1.124a17.902 17.902 0 00-3.213-9.193 2.056 2.056 0 00-1.58-.86H14.25M16.5 18.75h-2.25m0-11.25V3.75m0 3.75a2.25 2.25 0 01-2.25 2.25H9M14.25 3.75h-4.5A2.25 2.25 0 007.5 6v1.5" />
              </svg>
              <span>Rastrear mi pedido</span>
            </a>

            <!-- Sucursal Selector -->
            <div class="flex items-center space-x-2 bg-slate-100 hover:bg-slate-200/80 transition-colors px-3 py-1.5 rounded-xl border border-slate-200">
              <span class="text-sm" [style.color]="colorPrimario()">📍</span>
              <div class="flex flex-col">
                <span class="text-[10px] uppercase font-bold text-slate-600 tracking-wider">Sucursal / Stock</span>
                <select
                  class="bg-transparent text-xs font-semibold text-slate-800 focus:outline-none cursor-pointer pr-2"
                  [ngModel]="tiendaService.sucursalSeleccionada()"
                  (ngModelChange)="onCambiarSucursal($event)"
                >
                  @for (suc of tienda()?.sucursales || []; track suc.id) {
                    <option [value]="suc.id">{{ suc.nombre }}</option>
                  }
                </select>
              </div>
            </div>

            <!-- Botón Carrito con Badge y Color Primario -->
            <button
              (click)="tiendaService.toggleDrawer(true)"
              [style.backgroundColor]="colorPrimario()"
              class="relative flex items-center space-x-2.5 px-4 py-2.5 rounded-xl text-white font-semibold text-sm transition-all duration-200 shadow-md hover:brightness-110 active:scale-95 cursor-pointer"
            >
              <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z"/>
              </svg>
              <span class="hidden md:inline font-medium">Cesta</span>
              <span class="font-bold text-white/95">
                {{ formatPrecio(tiendaService.subtotal()) }}
              </span>

              <!-- Badge Flotante -->
              @if (tiendaService.totalItems() > 0) {
                <span class="absolute -top-2 -right-2 bg-rose-500 text-white text-xs font-black rounded-full h-5.5 min-w-[22px] px-1 flex items-center justify-center border-2 border-white shadow-sm animate-bounce">
                  {{ tiendaService.totalItems() }}
                </span>
              }
            </button>
          </div>
        </div>
      </header>

      <!-- ─── HERO BANNER ────────────────────────────────────────────────── -->
      <section class="bg-gradient-to-br from-indigo-900 via-slate-900 to-indigo-950 text-white py-12 px-4 sm:px-6 lg:px-8 relative overflow-hidden">
        <div class="absolute inset-0 opacity-10 bg-[radial-gradient(#818cf8_1px,transparent_1px)] [background-size:16px_16px]"></div>
        <div class="max-w-7xl mx-auto relative z-10">
          <div class="max-w-2xl">
            <span class="inline-flex items-center space-x-2 px-3 py-1 rounded-full bg-indigo-500/20 border border-indigo-400/30 text-indigo-200 text-xs font-semibold mb-4">
              <span>⚡ Reserva Concurrente de Stock</span>
              <span>•</span>
              <span>Checkout Garantizado</span>
            </span>
            <h2 class="text-3xl sm:text-4xl font-extrabold tracking-tight leading-tight">
              Explora el Catálogo Oficial de {{ infoTenant()?.nombreComercial || tienda()?.nombreComercial || 'nuestra Tienda' }}
            </h2>
            <p class="mt-3 text-slate-300 text-sm sm:text-base leading-relaxed">
              Disponibilidad en tiempo real verificada en nuestra sucursal. Reserva tus productos al instante con 15 minutos garantizados para concretar tu pago seguro por QR o tarjeta.
            </p>
          </div>

          <!-- Barra de Filtros y Búsqueda -->
          <div class="mt-8 flex flex-col sm:flex-row gap-3 max-w-3xl">
            <div class="relative flex-1">
              <span class="absolute inset-y-0 left-0 pl-3.5 flex items-center text-slate-400 pointer-events-none">
                🔍
              </span>
              <input
                type="text"
                placeholder="Buscar productos por nombre, descripción o SKU..."
                [(ngModel)]="busqueda"
                class="w-full pl-10 pr-4 py-3 bg-white/10 text-white placeholder-slate-400 rounded-xl border border-white/20 focus:outline-none focus:ring-2 focus:ring-indigo-400 backdrop-blur-md text-sm"
              />
            </div>
            
            <div class="flex items-center gap-2 overflow-x-auto pb-1 sm:pb-0">
              <button
                (click)="categoriaSeleccionada.set('')"
                [style.backgroundColor]="categoriaSeleccionada() === '' ? colorPrimario() : ''"
                [class]="categoriaSeleccionada() === '' ? 'text-white shadow-sm' : 'bg-white/10 text-slate-300 hover:bg-white/20'"
                class="px-4 py-3 rounded-xl text-xs font-semibold whitespace-nowrap transition-colors cursor-pointer"
              >
                Todas las categorías
              </button>
              @for (cat of categorias(); track cat) {
                <button
                  (click)="categoriaSeleccionada.set(cat)"
                  [style.backgroundColor]="categoriaSeleccionada() === cat ? colorPrimario() : ''"
                  [class]="categoriaSeleccionada() === cat ? 'text-white shadow-sm' : 'bg-white/10 text-slate-300 hover:bg-white/20'"
                  class="px-4 py-3 rounded-xl text-xs font-semibold whitespace-nowrap transition-colors cursor-pointer"
                >
                  {{ cat }}
                </button>
              }
            </div>
          </div>
        </div>
      </section>

      <!-- ─── FEEDBACK ALERTS ────────────────────────────────────────────── -->
      @if (alertaError()) {
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 mt-6 w-full">
          <div class="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm flex items-start justify-between shadow-sm">
            <div class="flex items-center space-x-2">
              <span class="text-rose-600 text-base">⚠️</span>
              <span>{{ alertaError() }}</span>
            </div>
            <button (click)="alertaError.set(null)" class="text-rose-500 hover:text-rose-700 font-bold ml-4">✕</button>
          </div>
        </div>
      }

      <!-- ─── CATÁLOGO GRID ──────────────────────────────────────────────── -->
      <main class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 flex-1 w-full">
        @if (cargando()) {
          <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6 animate-pulse">
            @for (i of [1,2,3,4,5,6,7,8]; track i) {
              <div class="bg-white rounded-2xl p-5 border border-slate-200 h-96 flex flex-col justify-between">
                <div class="h-44 bg-slate-200 rounded-xl mb-4"></div>
                <div class="h-5 bg-slate-200 rounded w-3/4 mb-2"></div>
                <div class="h-4 bg-slate-200 rounded w-1/2 mb-4"></div>
                <div class="h-10 bg-slate-200 rounded-xl"></div>
              </div>
            }
          </div>
        } @else if (productosFiltrados().length === 0) {
          <div class="text-center py-20 bg-white rounded-3xl border border-slate-200 shadow-sm max-w-lg mx-auto">
            <div class="text-5xl mb-3">🔍</div>
            <h3 class="text-lg font-bold text-slate-800">No encontramos productos</h3>
            <p class="text-sm text-slate-500 mt-1 max-w-sm mx-auto">
              Intenta cambiar tu término de búsqueda o selecciona otra categoría.
            </p>
            <button
              (click)="busqueda = ''; categoriaSeleccionada.set('')"
              [style.backgroundColor]="colorPrimario()"
              class="mt-4 px-4 py-2 text-white rounded-xl text-xs font-semibold hover:brightness-110 transition cursor-pointer"
            >
              Restablecer filtros
            </button>
          </div>
        } @else {
          <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-6">
            @for (prod of productosFiltrados(); track prod.id) {
              <div class="bg-white rounded-2xl border border-slate-200 hover:shadow-xl transition-all duration-300 flex flex-col overflow-hidden group">
                <!-- Imagen / Placeholder Representativo -->
                <div class="h-48 bg-gradient-to-br from-slate-100 to-slate-200 relative flex items-center justify-center overflow-hidden p-6">
                  <div class="w-20 h-20 rounded-2xl bg-white shadow-md flex items-center justify-center text-3xl group-hover:scale-110 transition-transform duration-300">
                    📦
                  </div>
                  <!-- Tag de Categoría -->
                  <span class="absolute top-3 left-3 bg-white/90 backdrop-blur-sm text-slate-700 text-[10px] font-bold uppercase tracking-wider px-2.5 py-1 rounded-lg border border-slate-200 shadow-xs">
                    {{ prod.categoriaNombre }}
                  </span>
                </div>

                <!-- Info Producto -->
                <div class="p-5 flex-1 flex flex-col justify-between">
                  <div>
                    <h3 class="font-bold text-slate-900 text-base leading-snug transition-colors">
                      {{ prod.nombre }}
                    </h3>
                    <p class="text-xs text-slate-500 mt-1.5 line-clamp-2">
                      {{ prod.descripcion || 'Sin descripción detallada disponible.' }}
                    </p>

                    <!-- Selector de Variante -->
                    <div class="mt-4">
                      <label class="block text-[11px] font-semibold text-slate-600 uppercase mb-1">
                        Variante / Presentación:
                      </label>
                      <select
                        class="w-full text-xs font-medium bg-slate-50 border border-slate-200 rounded-lg px-2.5 py-2 text-slate-800 focus:outline-none focus:ring-2"
                        [style.focusRingColor]="colorPrimario()"
                        [ngModel]="varianteSeleccionadaPorProducto[prod.id]"
                        (ngModelChange)="onSeleccionarVariante(prod.id, $event)"
                      >
                        @for (v of prod.variantes; track v.id) {
                          <option [value]="v.id">
                            {{ v.nombreVariante }} — {{ formatPrecio(v.precio) }}
                          </option>
                        }
                      </select>
                    </div>
                  </div>

                  <!-- Precio, Stock y Botón Añadir -->
                  <div class="mt-5 pt-4 border-t border-slate-100 flex items-center justify-between">
                    <div>
                      @let selectedVar = getVarianteActual(prod);
                      <div class="text-lg font-black text-slate-900">
                        {{ formatPrecio(selectedVar?.precio || 0) }}
                      </div>
                      <div class="flex items-center space-x-1 mt-0.5">
                        <span
                          class="w-2 h-2 rounded-full"
                          [class]="(selectedVar?.stockDisponible || 0) > 5 ? 'bg-emerald-500' : (selectedVar?.stockDisponible || 0) > 0 ? 'bg-amber-500' : 'bg-rose-500'"
                        ></span>
                        <span class="text-[10px] font-medium text-slate-500">
                          @if ((selectedVar?.stockDisponible || 0) > 0) {
                            {{ selectedVar?.stockDisponible }} disponibles
                          } @else {
                            Sin stock
                          }
                        </span>
                      </div>
                    </div>

                    <!-- Botón Agregar con Color Primario -->
                    @let currentVar = getVarianteActual(prod);
                    <button
                      (click)="agregarAlCarrito(currentVar)"
                      [disabled]="!currentVar || currentVar.stockDisponible <= 0 || tiendaService.cargandoCarrito()"
                      [style.backgroundColor]="(!currentVar || currentVar.stockDisponible <= 0 || tiendaService.cargandoCarrito()) ? '' : colorPrimario()"
                      class="px-3.5 py-2.5 rounded-xl text-white font-semibold text-xs flex items-center space-x-1.5 transition-all shadow-sm active:scale-95 cursor-pointer disabled:bg-slate-200 disabled:text-slate-400 disabled:cursor-not-allowed hover:brightness-110"
                    >
                      <span>Añadir</span>
                      <span>+</span>
                    </button>
                  </div>
                </div>
              </div>
            }
          </div>
        }
      </main>

      <!-- ─── DRAWER LATERAL DE LA CESTA DE COMPRA ────────────────────────── -->
      @if (tiendaService.drawerAbierto()) {
        <div class="fixed inset-0 z-50 overflow-hidden">
          <!-- Backdrop -->
          <div
            (click)="tiendaService.toggleDrawer(false)"
            class="absolute inset-0 bg-slate-900/50 backdrop-blur-xs transition-opacity animate-fade-in"
          ></div>

          <div class="fixed inset-y-0 right-0 pl-10 max-w-full flex">
            <div class="w-screen max-w-md bg-white shadow-2xl flex flex-col">
              <!-- Header Drawer -->
              <div class="p-6 border-b border-slate-200 flex items-center justify-between bg-slate-50">
                <div class="flex items-center space-x-2">
                  <span class="text-xl">🛒</span>
                  <h3 class="text-base font-bold text-slate-900">Tu Cesta de Compras</h3>
                  <span
                    class="text-xs px-2.5 py-0.5 rounded-full font-bold"
                    [style.backgroundColor]="colorPrimario() + '20'"
                    [style.color]="colorPrimario()"
                  >
                    {{ tiendaService.totalItems() }}
                  </span>
                </div>
                <button
                  (click)="tiendaService.toggleDrawer(false)"
                  class="w-8 h-8 rounded-lg hover:bg-slate-200 text-slate-500 hover:text-slate-800 flex items-center justify-center transition cursor-pointer"
                >
                  ✕
                </button>
              </div>

              <!-- Lista de Ítems del Carrito -->
              <div class="flex-1 overflow-y-auto p-6 space-y-4">
                @if (tiendaService.cargandoCarrito()) {
                  <div class="flex flex-col items-center justify-center py-12 text-slate-400">
                    <div class="animate-spin text-3xl mb-2">🔄</div>
                    <span class="text-xs font-semibold">Actualizando cesta...</span>
                  </div>
                } @else if (!tiendaService.carrito() || tiendaService.carrito()?.items?.length === 0) {
                  <div class="text-center py-16">
                    <div class="text-5xl mb-3">🛍️</div>
                    <h4 class="font-bold text-slate-800 text-sm">Tu cesta está vacía</h4>
                    <p class="text-xs text-slate-500 mt-1 max-w-xs mx-auto">
                      Explora el catálogo y añade productos para iniciar tu compra y reservar tu stock.
                    </p>
                  </div>
                } @else {
                  @for (item of tiendaService.carrito()?.items; track item.id) {
                    <div class="flex items-center justify-between p-3.5 rounded-xl border border-slate-200 bg-white hover:border-indigo-200 transition">
                      <div class="flex-1 min-w-0 pr-3">
                        <h4 class="text-xs font-bold text-slate-900 truncate">
                          {{ item.productoNombre }}
                        </h4>
                        <p class="text-[11px] text-slate-500">
                          {{ item.varianteNombre }} • SKU: {{ item.sku }}
                        </p>
                        <div class="text-xs font-black mt-1" [style.color]="colorPrimario()">
                          {{ formatPrecio(item.precioUnitario) }}
                        </div>
                      </div>

                      <!-- Control Cantidad & Subtotal -->
                      <div class="flex flex-col items-end space-y-1.5">
                        <div class="flex items-center space-x-1.5 bg-slate-100 rounded-lg p-0.5 border border-slate-200">
                          <button
                            (click)="actualizarCantidad(item, item.cantidad - 1)"
                            class="w-6 h-6 rounded flex items-center justify-center bg-white hover:bg-slate-200 text-slate-700 text-xs font-bold shadow-xs active:scale-95 cursor-pointer"
                          >
                            -
                          </button>
                          <span class="text-xs font-bold text-slate-800 px-1 min-w-[16px] text-center">
                            {{ item.cantidad }}
                          </span>
                          <button
                            (click)="actualizarCantidad(item, item.cantidad + 1)"
                            class="w-6 h-6 rounded flex items-center justify-center bg-white hover:bg-slate-200 text-slate-700 text-xs font-bold shadow-xs active:scale-95 cursor-pointer"
                          >
                            +
                          </button>
                        </div>

                        <div class="text-xs font-extrabold text-slate-900">
                          {{ formatPrecio(item.subtotal) }}
                        </div>
                      </div>

                      <!-- Botón Eliminar -->
                      <button
                        (click)="eliminarItem(item)"
                        class="ml-2 text-slate-400 hover:text-rose-500 p-1 transition cursor-pointer"
                        title="Eliminar de la cesta"
                      >
                        🗑️
                      </button>
                    </div>
                  }
                }
              </div>

              <!-- Footer Drawer con Resumen & Botón Checkout -->
              @if (tiendaService.totalItems() > 0) {
                <div class="p-6 border-t border-slate-200 bg-slate-50 space-y-4">
                  <div class="space-y-1.5 text-xs">
                    <div class="flex justify-between text-slate-500">
                      <span>Subtotal Productos</span>
                      <span class="font-semibold text-slate-800">{{ formatPrecio(tiendaService.subtotal()) }}</span>
                    </div>
                    <div class="flex justify-between text-slate-500">
                      <span>Reserva Concurrente (15 min)</span>
                      <span class="font-semibold text-emerald-600">INCLUIDA</span>
                    </div>
                    <div class="flex justify-between text-sm font-bold text-slate-900 pt-2 border-t border-slate-200">
                      <span>Total Estimado</span>
                      <span class="text-base font-black" [style.color]="colorPrimario()">
                        {{ formatPrecio(tiendaService.subtotal()) }}
                      </span>
                    </div>
                  </div>

                  <button
                    (click)="irAlCheckout()"
                    [style.backgroundColor]="colorPrimario()"
                    class="w-full py-3.5 hover:brightness-110 text-white font-bold text-sm rounded-xl shadow-lg transition-all active:scale-98 flex items-center justify-center space-x-2 cursor-pointer"
                  >
                    <span>Continuar al Checkout Seguro</span>
                    <span>→</span>
                  </button>
                </div>
              }
            </div>
          </div>
        </div>
      }

      <!-- ─── FOOTER ─────────────────────────────────────────────────────── -->
      <footer class="bg-white border-t border-slate-200 py-6 text-center text-xs text-slate-400">
        <p>© 2026 {{ infoTenant()?.nombreComercial || tienda()?.nombreComercial || 'E-Commerce SaaS' }}. Catálogo Público con Reserva Concurrente de Stock.</p>
      </footer>
    </div>
  `
})
export class CatalogoTiendaComponent implements OnInit {
  readonly tiendaService = inject(TiendaService);
  private readonly tenantBrandingService = inject(TenantBrandingService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  slugActual = signal<string>('acmecorp');
  cargando = signal<boolean>(true);
  alertaError = signal<string | null>(null);
  busqueda = '';
  categoriaSeleccionada = signal<string>('');
  varianteSeleccionadaPorProducto: Record<string, string> = {};

  readonly tienda = this.tiendaService.tiendaInfo;
  readonly infoTenant = this.tiendaService.infoTenant;

  readonly colorPrimario = computed(() => {
    return this.infoTenant()?.colorPrimario || this.tienda()?.colorPrimario || '#2563eb';
  });

  readonly categorias = computed(() => {
    const prods = this.tienda()?.productos || [];
    const set = new Set<string>();
    prods.forEach(p => {
      if (p.categoriaNombre) set.add(p.categoriaNombre);
    });
    return Array.from(set);
  });

  readonly productosFiltrados = computed(() => {
    const prods = this.tienda()?.productos || [];
    const term = this.busqueda.trim().toLowerCase();
    const cat = this.categoriaSeleccionada();

    return prods.filter(p => {
      const matchCat = !cat || p.categoriaNombre === cat;
      const matchTerm = !term ||
        p.nombre.toLowerCase().includes(term) ||
        (p.descripcion && p.descripcion.toLowerCase().includes(term)) ||
        p.variantes.some(v => v.sku.toLowerCase().includes(term) || v.nombreVariante.toLowerCase().includes(term));
      return matchCat && matchTerm;
    });
  });

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      const slugParam = params.get('slug');
      const slug = slugParam ? slugParam.trim().toLowerCase() : 'acmecorp';
      this.slugActual.set(slug);
      this.tiendaService.setTenantSlug(slug);

      // Cargar marca y catálogo para el slug
      this.tiendaService.cargarInfoTenant(slug).subscribe({
        error: () => { /* Manejado en cargarCatalogo */ }
      });

      this.recargarCatalogo();
      this.tiendaService.cargarCarrito(slug).subscribe({
        error: () => { /* Carrito nuevo silencioso */ }
      });
    });
  }

  recargarCatalogo(): void {
    this.cargando.set(true);
    this.alertaError.set(null);
    const slug = this.slugActual();

    this.tiendaService.cargarCatalogo(slug, this.tiendaService.sucursalSeleccionada() ?? undefined).subscribe({
      next: (info) => {
        // Inicializar variantes seleccionadas por defecto
        info.productos.forEach(p => {
          if (p.variantes.length > 0 && !this.varianteSeleccionadaPorProducto[p.id]) {
            this.varianteSeleccionadaPorProducto[p.id] = p.variantes[0].id;
          }
        });
        this.cargando.set(false);
      },
      error: (err) => {
        this.cargando.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al conectar con el catálogo de la tienda.';
        this.alertaError.set(msg);
      }
    });
  }

  onCambiarSucursal(sucursalId: number): void {
    this.tiendaService.setSucursalSeleccionada(sucursalId);
    this.recargarCatalogo();
    this.tiendaService.cargarCarrito(this.slugActual(), sucursalId).subscribe();
  }

  onSeleccionarVariante(productoId: string, varianteId: string): void {
    this.varianteSeleccionadaPorProducto[productoId] = varianteId;
  }

  getVarianteActual(prod: CatalogoProducto): CatalogoVariante | undefined {
    const selectedId = this.varianteSeleccionadaPorProducto[prod.id];
    if (selectedId) {
      const found = prod.variantes.find(v => v.id === selectedId);
      if (found) return found;
    }
    return prod.variantes[0];
  }

  agregarAlCarrito(variante?: CatalogoVariante): void {
    if (!variante || variante.stockDisponible <= 0) return;
    this.alertaError.set(null);
    this.tiendaService.agregarItem(variante.id, 1, this.slugActual()).subscribe({
      error: (err) => {
        const msg = err.error?.detail || err.error?.message || 'No se pudo agregar el ítem al carrito.';
        this.alertaError.set(msg);
      }
    });
  }

  actualizarCantidad(item: any, nuevaCantidad: number): void {
    this.alertaError.set(null);
    this.tiendaService.actualizarCantidad(item.id, nuevaCantidad, this.slugActual()).subscribe({
      error: (err) => {
        const msg = err.error?.detail || err.error?.message || 'Error al actualizar cantidad.';
        this.alertaError.set(msg);
      }
    });
  }

  eliminarItem(item: any): void {
    this.alertaError.set(null);
    this.tiendaService.eliminarItem(item.id, this.slugActual()).subscribe({
      error: (err) => {
        const msg = err.error?.detail || err.error?.message || 'Error al eliminar ítem.';
        this.alertaError.set(msg);
      }
    });
  }

  irAlCheckout(): void {
    this.tiendaService.toggleDrawer(false);
    this.router.navigate(['/tienda', this.slugActual(), 'checkout']);
  }

  formatPrecio(val: number): string {
    const moneda = this.infoTenant()?.moneda || this.tienda()?.moneda || 'BOB';
    return this.tenantBrandingService.formatearMoneda(val, moneda);
  }

  getIniciales(nombre?: string | null): string {
    if (!nombre || !nombre.trim()) return '🛍️';
    const words = nombre.trim().split(/\s+/);
    if (words.length >= 2) {
      return (words[0][0] + words[1][0]).toUpperCase();
    }
    return nombre.substring(0, 2).toUpperCase();
  }
}

export { CatalogoTiendaComponent as TiendaCatalogoComponent };
