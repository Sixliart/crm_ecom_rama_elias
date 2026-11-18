import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule, ActivatedRoute } from '@angular/router';
import { TiendaService } from '../../../core/services/tienda.service';
import { TiendaTemaService } from '../../../core/services/tienda-tema.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { CatalogoProducto, CatalogoVariante, SucursalInfo } from '../../../core/models/tienda.models';
import { TiendaTema, TEMA_DEFAULT } from '../../../core/models/tienda-tema.models';
import { ClienteAuthService } from '../../../core/services/cliente-auth.service';
import { ClientePedidoResumen, ClientePedidoDetalle, ClientePerfil } from '../../../core/models/cliente.models';
import { TicketSoporte } from '../../../core/models/soporte.models';

@Component({
  selector: 'app-catalogo-tienda',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, TenantCurrencyPipe],
  template: `
    <div
      class="min-h-screen flex flex-col transition-colors duration-200"
      [style.--color-primario]="tema().colorPrimario"
      [style.--color-secundario]="tema().colorSecundario"
      [style.--color-acento]="tema().colorAcento"
      [style.--color-fondo]="tema().colorFondo"
      [style.--color-texto]="tema().colorTexto"
      [style.--hero-inicio]="tema().heroColorInicio"
      [style.--hero-fin]="tema().heroColorFin"
      [style.--fuente-titulos]="tema().fuenteTitulos + ', sans-serif'"
      [style.--fuente-texto]="tema().fuenteTexto + ', sans-serif'"
      [style.backgroundColor]="tema().colorFondo"
      [style.color]="tema().colorTexto"
      [style.fontFamily]="'var(--fuente-texto)'"
    >
      <!-- ─── HEADER / NAVBAR ────────────────────────────────────────────── -->
      <header class="sticky top-0 z-40 bg-white/90 backdrop-blur-md border-b border-slate-200 shadow-sm">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-20 flex items-center justify-between">
          <!-- Logo & Brand -->
          <div class="flex items-center space-x-3 cursor-pointer" (click)="recargarCatalogo()">
            @if (logoEfectivo()) {
              <img
                [src]="logoEfectivo()!"
                [alt]="infoTenant()?.nombreComercial || 'Logo'"
                class="w-11 h-11 rounded-xl object-contain shadow-md border border-slate-100 bg-white p-1"
              />
            } @else {
              <div
                class="w-11 h-11 rounded-xl flex items-center justify-center text-white font-bold text-lg shadow-md transition-colors"
                [style.backgroundColor]="'var(--color-primario)'"
              >
                {{ getIniciales(infoTenant()?.nombreComercial || tienda()?.nombreComercial) }}
              </div>
            }
            <div>
              <h1
                class="text-xl font-bold leading-none"
                [style.fontFamily]="'var(--fuente-titulos)'"
                [style.color]="'var(--color-texto)'"
              >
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
              <svg class="w-4 h-4" [style.color]="'var(--color-primario)'" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                <path stroke-linecap="round" stroke-linejoin="round" d="M8.25 18.75a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h6m-9 0H3.375a1.125 1.125 0 01-1.125-1.125V14.25m17.25 4.5a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h1.125c.621 0 1.129-.504 1.09-1.124a17.902 17.902 0 00-3.213-9.193 2.056 2.056 0 00-1.58-.86H14.25M16.5 18.75h-2.25m0-11.25V3.75m0 3.75a2.25 2.25 0 01-2.25 2.25H9M14.25 3.75h-4.5A2.25 2.25 0 007.5 6v1.5" />
              </svg>
              <span>Rastrear mi pedido</span>
            </a>

            <!-- Sucursal Selector -->
            <div class="flex items-center space-x-2 bg-slate-100 hover:bg-slate-200/80 transition-colors px-3 py-1.5 rounded-xl border border-slate-200">
              <span class="text-sm" [style.color]="'var(--color-primario)'">📍</span>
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
              [style.backgroundColor]="'var(--color-primario)'"
              [class.scale-105]="tiendaService.animandoCesta()"
              [class.ring-4]="tiendaService.animandoCesta()"
              [class.ring-emerald-400]="tiendaService.animandoCesta()"
              class="relative flex items-center space-x-2.5 px-4 py-2.5 rounded-xl text-white font-semibold text-sm transition-all duration-300 shadow-md hover:brightness-110 active:scale-95 cursor-pointer"
            >
              <svg class="w-5 h-5 transition-transform duration-300" [class.rotate-12]="tiendaService.animandoCesta()" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z"/>
              </svg>
              <span class="hidden md:inline font-medium">Cesta</span>
              <span class="font-bold text-white/95">
                {{ formatPrecio(tiendaService.subtotal()) }}
              </span>

              <!-- Badge Flotante con animación en adición -->
              @if (tiendaService.totalItems() > 0) {
                <span
                  class="absolute -top-2 -right-2 bg-rose-500 text-white text-xs font-black rounded-full h-5.5 min-w-[22px] px-1 flex items-center justify-center border-2 border-white shadow-sm"
                  [class.animate-bounce]="!tiendaService.animandoCesta()"
                  [class.scale-125]="tiendaService.animandoCesta()"
                >
                  {{ tiendaService.totalItems() }}
                </span>
              }
            </button>

            <!-- Botón Mi cuenta -->
            @if (!clienteAuthService.isAuthenticated()) {
              <button
                (click)="abrirAuthModal('login')"
                class="flex items-center space-x-1.5 px-3 sm:px-3.5 py-2 sm:py-2.5 rounded-xl border border-slate-200 hover:border-slate-300 bg-white hover:bg-slate-50 text-slate-800 font-semibold text-xs transition shadow-2xs cursor-pointer"
              >
                <svg class="w-4 h-4 text-slate-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
                </svg>
                <span>Mi cuenta</span>
              </button>
            } @else {
              <!-- Menú de Cliente Autenticado -->
              <div class="relative">
                <button
                  (click)="toggleMenuCuenta()"
                  class="flex items-center space-x-2 px-2.5 sm:px-3.5 py-2 sm:py-2.5 rounded-xl border border-slate-200 hover:border-slate-300 bg-white hover:bg-slate-50 text-slate-800 font-semibold text-xs transition shadow-2xs cursor-pointer"
                >
                  <div
                    class="w-6 h-6 rounded-full flex items-center justify-center text-white text-[11px] font-bold"
                    [style.backgroundColor]="'var(--color-primario)'"
                  >
                    {{ getIniciales(clienteAuthService.currentCliente()?.nombre) }}
                  </div>
                  <span class="max-w-[90px] sm:max-w-[120px] truncate hidden sm:inline">
                    {{ clienteAuthService.currentCliente()?.nombre?.split(' ')?.[0] || 'Mi cuenta' }}
                  </span>
                  <svg class="w-3.5 h-3.5 text-slate-500" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7" />
                  </svg>
                </button>

                <!-- Dropdown Menú -->
                @if (menuCuentaAbierto()) {
                  <div class="absolute right-0 mt-2 w-56 bg-white rounded-2xl shadow-xl border border-slate-100 py-2 z-50 animate-in fade-in duration-150">
                    <div class="px-4 py-2 border-b border-slate-100">
                      <p class="text-xs font-bold text-slate-900 truncate">
                        {{ clienteAuthService.currentCliente()?.nombre }}
                      </p>
                      <p class="text-[11px] text-slate-500 truncate">
                        {{ clienteAuthService.currentCliente()?.email }}
                      </p>
                    </div>

                    <button
                      (click)="abrirMisPedidos()"
                      class="w-full text-left px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 hover:text-slate-900 flex items-center space-x-2 cursor-pointer transition"
                    >
                      <span class="text-sm">📦</span>
                      <span>Mis pedidos</span>
                    </button>

                    <button
                      (click)="abrirMisTickets()"
                      class="w-full text-left px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 hover:text-slate-900 flex items-center space-x-2 cursor-pointer transition"
                    >
                      <span class="text-sm">🎫</span>
                      <span>Mis tickets</span>
                    </button>

                    <button
                      (click)="abrirMisDatos()"
                      class="w-full text-left px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 hover:text-slate-900 flex items-center space-x-2 cursor-pointer transition"
                    >
                      <span class="text-sm">👤</span>
                      <span>Mis datos</span>
                    </button>

                    <div class="border-t border-slate-100 my-1"></div>

                    <button
                      (click)="onLogout()"
                      class="w-full text-left px-4 py-2 text-xs font-semibold text-rose-600 hover:bg-rose-50 flex items-center space-x-2 cursor-pointer transition"
                    >
                      <span class="text-sm">🚪</span>
                      <span>Cerrar sesión</span>
                    </button>
                  </div>
                }
              </div>
            }
          </div>
        </div>
      </header>

      <!-- ─── HERO BANNER ────────────────────────────────────────────────── -->
      <section
        class="text-white py-14 sm:py-18 px-4 sm:px-6 lg:px-8 relative overflow-hidden transition-all duration-300 min-h-[280px] sm:min-h-[340px] flex items-center"
        [style.background]="bannerEfectivo() ? 'transparent' : 'linear-gradient(135deg, var(--hero-inicio), var(--hero-fin))'"
      >
        @if (bannerEfectivo()) {
          <!-- Banner con Imagen de Fondo y Overlay oscuro para legibilidad garantizada -->
          <!-- Soporta imágenes panorámicas, cuadradas o verticales mediante cover y centrado dinámico -->
          <div
            class="absolute inset-0 bg-cover bg-center bg-no-repeat transition-all duration-500 transform scale-100"
            [style.backgroundImage]="'url(&quot;' + bannerEfectivo() + '&quot;)'"
          ></div>
          <div class="absolute inset-0 bg-gradient-to-r from-slate-950/85 via-slate-950/70 to-slate-900/60 backdrop-blur-2xs"></div>
        } @else {
          <div class="absolute inset-0 opacity-10 bg-[radial-gradient(#818cf8_1px,transparent_1px)] [background-size:16px_16px]"></div>
        }

        <div class="max-w-7xl mx-auto relative z-10 w-full">
          <div class="max-w-2xl">
            <span
              class="inline-flex items-center space-x-2 px-3 py-1 rounded-full text-xs font-semibold mb-4 border"
              [style.backgroundColor]="'rgba(255, 255, 255, 0.15)'"
              [style.borderColor]="'var(--color-acento)'"
              [style.color]="'#ffffff'"
            >
              <span>⚡ Reserva Concurrente de Stock</span>
              <span>•</span>
              <span>Checkout Garantizado</span>
            </span>
            <h2
              class="text-3xl sm:text-4xl font-extrabold tracking-tight leading-tight"
              [style.fontFamily]="'var(--fuente-titulos)'"
            >
              Explora el Catálogo Oficial de {{ infoTenant()?.nombreComercial || tienda()?.nombreComercial || 'nuestra Tienda' }}
            </h2>
            <p class="mt-3 text-slate-200 text-sm sm:text-base leading-relaxed">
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
                class="w-full pl-10 pr-4 py-3 bg-white/10 text-white placeholder-slate-400 rounded-xl border border-white/20 focus:outline-none focus:ring-2 backdrop-blur-md text-sm"
                [style.focusRingColor]="'var(--color-acento)'"
              />
            </div>
            
            <div class="flex items-center gap-2 overflow-x-auto pb-1 sm:pb-0">
              <button
                (click)="categoriaSeleccionada.set('')"
                [style.backgroundColor]="categoriaSeleccionada() === '' ? 'var(--color-primario)' : ''"
                [class]="categoriaSeleccionada() === '' ? 'text-white shadow-sm' : 'bg-white/10 text-slate-300 hover:bg-white/20'"
                class="px-4 py-3 rounded-xl text-xs font-semibold whitespace-nowrap transition-colors cursor-pointer"
              >
                Todas las categorías
              </button>
              @for (cat of categorias(); track cat) {
                <button
                  (click)="categoriaSeleccionada.set(cat)"
                  [style.backgroundColor]="categoriaSeleccionada() === cat ? 'var(--color-primario)' : ''"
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
      <main class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 flex-1 w-full" [style.backgroundColor]="'var(--color-fondo)'">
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
            <h3 class="text-lg font-bold" [style.fontFamily]="'var(--fuente-titulos)'" [style.color]="'var(--color-texto)'">No encontramos productos</h3>
            <p class="text-sm text-slate-500 mt-1 max-w-sm mx-auto">
              Intenta cambiar tu término de búsqueda o selecciona otra categoría.
            </p>
            <button
              (click)="busqueda = ''; categoriaSeleccionada.set('')"
              [style.backgroundColor]="'var(--color-primario)'"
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
                  @if (prod.imagenUrl) {
                    <img [src]="temaService.resolverUrl(prod.imagenUrl) || prod.imagenUrl" [alt]="prod.nombre" class="h-full w-full object-contain group-hover:scale-105 transition-transform duration-300" />
                  } @else {
                    <div class="w-20 h-20 rounded-2xl bg-white shadow-md flex items-center justify-center text-3xl group-hover:scale-110 transition-transform duration-300">
                      📦
                    </div>
                  }
                  <!-- Tag de Categoría -->
                  <span class="absolute top-3 left-3 bg-white/90 backdrop-blur-sm text-slate-700 text-[10px] font-bold uppercase tracking-wider px-2.5 py-1 rounded-lg border border-slate-200 shadow-xs">
                    {{ prod.categoriaNombre }}
                  </span>
                </div>

                <!-- Info Producto -->
                <div class="p-5 flex-1 flex flex-col justify-between">
                  <div>
                    <h3
                      class="font-bold text-base leading-snug transition-colors"
                      [style.fontFamily]="'var(--fuente-titulos)'"
                      [style.color]="'var(--color-texto)'"
                    >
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
                      <div class="text-lg font-black" [style.color]="'var(--color-texto)'">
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

                    <!-- Botón Añadir o Selector de Cantidad si ya está en la cesta -->
                    @let currentVar = getVarianteActual(prod);
                    @let itemEnCesta = getItemEnCarrito(currentVar?.id);

                    @if (itemEnCesta) {
                      <div class="flex items-center border border-slate-200 rounded-xl bg-slate-50 p-1 shadow-2xs space-x-1">
                        <button
                          (click)="decrementarCantidad(itemEnCesta)"
                          [disabled]="tiendaService.cargandoCarrito()"
                          class="w-7 h-7 rounded-lg flex items-center justify-center bg-white hover:bg-slate-200 text-slate-700 text-xs font-black shadow-xs active:scale-90 cursor-pointer disabled:opacity-40 transition-all"
                          title="Disminuir unidades"
                        >
                          -
                        </button>
                        <span class="text-xs font-black text-slate-900 px-2 min-w-[20px] text-center">
                          {{ itemEnCesta.cantidad }}
                        </span>
                        <button
                          (click)="incrementarCantidad(itemEnCesta, currentVar)"
                          [disabled]="tiendaService.cargandoCarrito() || (currentVar && itemEnCesta.cantidad >= currentVar.stockDisponible)"
                          class="w-7 h-7 rounded-lg flex items-center justify-center bg-white hover:bg-slate-200 text-slate-700 text-xs font-black shadow-xs active:scale-90 cursor-pointer disabled:opacity-30 disabled:cursor-not-allowed transition-all"
                          title="Aumentar unidades"
                        >
                          +
                        </button>
                      </div>
                    } @else {
                      <button
                        (click)="agregarAlCarrito(currentVar)"
                        [disabled]="!currentVar || currentVar.stockDisponible <= 0 || tiendaService.cargandoCarrito()"
                        [style.backgroundColor]="(!currentVar || currentVar.stockDisponible <= 0 || tiendaService.cargandoCarrito()) ? '' : 'var(--color-primario)'"
                        class="px-3.5 py-2.5 rounded-xl text-white font-semibold text-xs flex items-center space-x-1.5 transition-all shadow-sm active:scale-95 cursor-pointer disabled:bg-slate-200 disabled:text-slate-400 disabled:cursor-not-allowed hover:brightness-110"
                      >
                        <span>Añadir</span>
                        <span>+</span>
                      </button>
                    }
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
                  <h3 class="text-base font-bold text-slate-900" [style.fontFamily]="'var(--fuente-titulos)'">Tu Cesta de Compras</h3>
                  <span
                    class="text-xs px-2.5 py-0.5 rounded-full font-bold text-white"
                    [style.backgroundColor]="'var(--color-primario)'"
                  >
                    {{ tiendaService.totalItems() }}
                  </span>
                </div>
                <button
                  (click)="tiendaService.toggleDrawer(false)"
                  class="text-slate-400 hover:text-slate-600 p-1 rounded-lg text-lg font-bold cursor-pointer"
                >
                  ✕
                </button>
              </div>

              <!-- Lista de Ítems en Cesta -->
              <div class="flex-1 overflow-y-auto p-6 space-y-4">
                @if (tiendaService.totalItems() === 0) {
                  <div class="text-center py-16 text-slate-400">
                    <div class="text-5xl mb-3">🛒</div>
                    <p class="text-sm font-semibold text-slate-600">Tu cesta está vacía</p>
                    <p class="text-xs text-slate-400 mt-1">Explora el catálogo y añade los productos que deseas.</p>
                  </div>
                } @else {
                  @for (item of tiendaService.carrito()?.items || []; track item.id) {
                    <div class="flex items-center justify-between p-3.5 bg-slate-50 rounded-xl border border-slate-100">
                      <div class="flex-1 min-w-0 pr-3">
                        <h4 class="text-xs font-bold text-slate-900 truncate">{{ item.productoNombre }}</h4>
                        <p class="text-[11px] text-slate-500">{{ item.varianteNombre }}</p>
                        <p class="text-xs font-extrabold text-slate-800 mt-1">{{ formatPrecio(item.precioUnitario) }}</p>
                      </div>

                      <div class="flex items-center space-x-3">
                        <div class="flex items-center border border-slate-200 rounded-lg bg-white p-0.5">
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
                      <span class="text-base font-black" [style.color]="'var(--color-primario)'">
                        {{ formatPrecio(tiendaService.subtotal()) }}
                      </span>
                    </div>
                  </div>

                  <button
                    (click)="irAlCheckout()"
                    [style.backgroundColor]="'var(--color-primario)'"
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

      <!-- ─── MODAL AUTENTICACIÓN (LOGIN / REGISTRO) ─────────────────────── -->
      @if (modalAuthAbierto()) {
        <div class="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
          <div class="bg-white rounded-3xl max-w-md w-full shadow-2xl border border-slate-100 overflow-hidden relative">
            <!-- Botón Cerrar -->
            <button
              (click)="cerrarAuthModal()"
              class="absolute top-4 right-4 w-8 h-8 rounded-full bg-slate-100 hover:bg-slate-200 text-slate-500 hover:text-slate-800 flex items-center justify-center font-bold text-sm cursor-pointer transition z-10"
            >
              ✕
            </button>

            <!-- Encabezado con Marca -->
            <div class="p-6 pb-4 border-b border-slate-100 text-center">
              <h3 class="text-lg font-bold text-slate-900" [style.fontFamily]="'var(--fuente-titulos)'">
                Tu Cuenta en {{ infoTenant()?.nombreComercial || 'la Tienda' }}
              </h3>
              <p class="text-xs text-slate-500 mt-1">Gestiona tus pedidos y mantén tus datos de entrega actualizados.</p>

              @if (authPendienteCheckout()) {
                <div class="mt-3 p-3 rounded-xl bg-amber-50 border border-amber-200 text-amber-900 text-xs flex items-center gap-2 text-left">
                  <span class="text-base">🛒</span>
                  <span><strong>Identificación requerida:</strong> Inicia sesión o crea tu cuenta para continuar al checkout de tu compra.</span>
                </div>
              }

              <!-- Tabs Ingresar / Registrarme -->
              @if (tabAuth() !== 'verificacion') {
                <div class="flex mt-4 p-1 rounded-2xl bg-slate-100 border border-slate-200/80">
                  <button
                    type="button"
                    (click)="tabAuth.set('login')"
                    [class]="tabAuth() === 'login' ? 'bg-white text-slate-900 shadow-xs font-bold' : 'text-slate-600 hover:text-slate-900 font-semibold'"
                    class="flex-1 py-2 text-xs rounded-xl transition cursor-pointer"
                  >
                    Ingresar
                  </button>
                  <button
                    type="button"
                    (click)="tabAuth.set('registro')"
                    [class]="tabAuth() === 'registro' ? 'bg-white text-slate-900 shadow-xs font-bold' : 'text-slate-600 hover:text-slate-900 font-semibold'"
                    class="flex-1 py-2 text-xs rounded-xl transition cursor-pointer"
                  >
                    Registrarme
                  </button>
                </div>
              }
            </div>

            <!-- Contenido según Tab -->
            <div class="p-6">
              @if (tabAuth() === 'login') {
                <!-- Formulario Login -->
                <form (ngSubmit)="onLoginSubmit()" class="space-y-4">
                  @if (loginError()) {
                    <div class="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs flex flex-col gap-2">
                      <div class="flex items-center gap-2">
                        <span>⚠️</span>
                        <span class="font-medium">{{ loginError() }}</span>
                      </div>
                      @if (loginRequiereVerificacion()) {
                        <div class="pt-1 border-t border-rose-200/60">
                          <button
                            type="button"
                            (click)="solicitarReenvioCliente()"
                            [disabled]="reenviandoVerificacion()"
                            class="text-left text-xs font-bold text-indigo-700 hover:text-indigo-900 underline cursor-pointer"
                          >
                            {{ reenviandoVerificacion() ? 'Reenviando a Mailtrap...' : 'Reenviar enlace de activación a Mailtrap' }}
                          </button>
                          @if (mensajeReenvioVerificacion()) {
                            <p class="text-[11px] text-emerald-700 font-semibold mt-1">{{ mensajeReenvioVerificacion() }}</p>
                          }
                        </div>
                      }
                    </div>
                  }

                  <div>
                    <label class="block text-xs font-semibold text-slate-700 mb-1">Correo electrónico</label>
                    <input
                      type="email"
                      [(ngModel)]="loginEmail"
                      name="loginEmail"
                      required
                      placeholder="tu@email.com"
                      class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                      [style.focusRingColor]="'var(--color-primario)'"
                    />
                  </div>

                  <div>
                    <label class="block text-xs font-semibold text-slate-700 mb-1">Contraseña</label>
                    <input
                      type="password"
                      [(ngModel)]="loginPassword"
                      name="loginPassword"
                      required
                      placeholder="••••••••"
                      class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                      [style.focusRingColor]="'var(--color-primario)'"
                    />
                  </div>

                  <button
                    type="submit"
                    [disabled]="loginCargando()"
                    [style.backgroundColor]="'var(--color-primario)'"
                    class="w-full py-2.5 rounded-xl text-white font-bold text-xs shadow-md hover:brightness-110 active:scale-98 transition flex items-center justify-center space-x-2 cursor-pointer disabled:opacity-50"
                  >
                    @if (loginCargando()) {
                      <span class="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin"></span>
                      <span>Verificando...</span>
                    } @else {
                      <span>Iniciar Sesión</span>
                    }
                  </button>

                  <p class="text-center text-xs text-slate-500 pt-2">
                    ¿Aún no tienes cuenta?
                    <button
                      type="button"
                      (click)="tabAuth.set('registro')"
                      class="font-bold underline hover:opacity-80 cursor-pointer ml-1"
                      [style.color]="'var(--color-primario)'"
                    >
                      Regístrate gratis
                    </button>
                  </p>
                </form>
              } @else if (tabAuth() === 'registro') {
                <!-- Formulario Registro -->
                <form (ngSubmit)="onRegistroSubmit()" class="space-y-3.5">
                  @if (regError()) {
                    <div class="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs flex items-center gap-2">
                      <span>⚠️</span>
                      <span>{{ regError() }}</span>
                    </div>
                  }

                  <div>
                    <label class="block text-xs font-semibold text-slate-700 mb-1">Nombre completo *</label>
                    <input
                      type="text"
                      [(ngModel)]="regNombre"
                      name="regNombre"
                      required
                      placeholder="Ej. Carlos Mendoza"
                      class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                      [style.focusRingColor]="'var(--color-primario)'"
                    />
                  </div>

                  <div>
                    <label class="block text-xs font-semibold text-slate-700 mb-1">Correo electrónico *</label>
                    <input
                      type="email"
                      [(ngModel)]="regEmail"
                      name="regEmail"
                      required
                      placeholder="tu@email.com"
                      class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                      [style.focusRingColor]="'var(--color-primario)'"
                    />
                  </div>

                  <div>
                    <label class="block text-xs font-semibold text-slate-700 mb-1">Teléfono / WhatsApp</label>
                    <input
                      type="tel"
                      [(ngModel)]="regTelefono"
                      name="regTelefono"
                      placeholder="+591 70001122"
                      class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                      [style.focusRingColor]="'var(--color-primario)'"
                    />
                  </div>

                  <div>
                    <label class="block text-xs font-semibold text-slate-700 mb-1">Contraseña *</label>
                    <input
                      type="password"
                      [(ngModel)]="regPassword"
                      name="regPassword"
                      required
                      placeholder="Mínimo 6 caracteres, letras y números"
                      class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                      [style.focusRingColor]="'var(--color-primario)'"
                    />
                    <p class="text-[10px] text-slate-500 mt-1">Debe contener al menos 6 caracteres y combinar letras y números.</p>
                  </div>

                  <button
                    type="submit"
                    [disabled]="regCargando()"
                    [style.backgroundColor]="'var(--color-primario)'"
                    class="w-full py-2.5 rounded-xl text-white font-bold text-xs shadow-md hover:brightness-110 active:scale-98 transition flex items-center justify-center space-x-2 cursor-pointer disabled:opacity-50 mt-2"
                  >
                    @if (regCargando()) {
                      <span class="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin"></span>
                      <span>Creando cuenta...</span>
                    } @else {
                      <span>Crear Cuenta</span>
                    }
                  </button>

                  <p class="text-center text-xs text-slate-500 pt-1">
                    ¿Ya tienes cuenta?
                    <button
                      type="button"
                      (click)="tabAuth.set('login')"
                      class="font-bold underline hover:opacity-80 cursor-pointer ml-1"
                      [style.color]="'var(--color-primario)'"
                    >
                      Inicia sesión
                    </button>
                  </p>
                </form>
              } @else if (tabAuth() === 'verificacion') {
                <!-- Pantallita de verificación requerida -->
                <div class="py-2 text-center space-y-4">
                  <div class="w-16 h-16 mx-auto rounded-2xl bg-indigo-50 border border-indigo-100 flex items-center justify-center text-3xl shadow-sm">
                    ✉️
                  </div>
                  <div>
                    <h4 class="text-base font-bold text-slate-900">¡Verifica tu Correo Electrónico!</h4>
                    <p class="text-xs text-slate-500 mt-1">
                      Hemos enviado un correo de confirmación a:
                    </p>
                    <p class="text-xs font-bold text-indigo-600 mt-0.5">
                      {{ emailVerificacionPendiente() }}
                    </p>
                  </div>

                  <div class="p-3.5 rounded-xl bg-slate-50 border border-slate-200 text-left text-xs text-slate-600 space-y-2">
                    <div class="flex items-start gap-2">
                      <span class="text-indigo-500 font-bold">1.</span>
                      <span>Abre tu bandeja de entrada en <strong>Mailtrap</strong>.</span>
                    </div>
                    <div class="flex items-start gap-2">
                      <span class="text-indigo-500 font-bold">2.</span>
                      <span>Haz clic en el botón <strong>"Verificar mi Correo Electrónico"</strong>.</span>
                    </div>
                    <div class="flex items-start gap-2">
                      <span class="text-indigo-500 font-bold">3.</span>
                      <span>Serás redirigido directamente a la tienda para continuar con tu compra.</span>
                    </div>
                  </div>

                  @if (mensajeReenvioVerificacion()) {
                    <div class="p-2.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs font-medium">
                      {{ mensajeReenvioVerificacion() }}
                    </div>
                  }

                  <div class="space-y-2 pt-2">
                    <button
                      type="button"
                      (click)="solicitarReenvioCliente()"
                      [disabled]="reenviandoVerificacion()"
                      class="w-full py-2.5 rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-700 font-semibold text-xs transition cursor-pointer flex items-center justify-center gap-2"
                    >
                      @if (reenviandoVerificacion()) {
                        <span class="w-3.5 h-3.5 border-2 border-slate-500 border-t-transparent rounded-full animate-spin"></span>
                        <span>Reenviando...</span>
                      } @else {
                        <span>Reenviar correo de verificación a Mailtrap</span>
                      }
                    </button>

                    <button
                      type="button"
                      (click)="tabAuth.set('login')"
                      class="w-full py-2.5 rounded-xl text-white font-bold text-xs shadow-md transition cursor-pointer"
                      [style.backgroundColor]="'var(--color-primario)'"
                    >
                      Ya verifiqué mi correo, Iniciar Sesión
                    </button>
                  </div>
                </div>
              }
            </div>
          </div>
        </div>
      }

      <!-- ─── MODAL MIS DATOS ────────────────────────────────────────────── -->
      @if (modalDatosAbierto()) {
        <div class="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
          <div class="bg-white rounded-3xl max-w-lg w-full shadow-2xl border border-slate-100 overflow-hidden relative">
            <button
              (click)="modalDatosAbierto.set(false)"
              class="absolute top-4 right-4 w-8 h-8 rounded-full bg-slate-100 hover:bg-slate-200 text-slate-500 hover:text-slate-800 flex items-center justify-center font-bold text-sm cursor-pointer transition z-10"
            >
              ✕
            </button>

            <div class="p-6 border-b border-slate-100">
              <div class="flex items-center space-x-3">
                <span class="text-2xl">👤</span>
                <div>
                  <h3 class="text-base font-bold text-slate-900" [style.fontFamily]="'var(--fuente-titulos)'">
                    Mis Datos Personales
                  </h3>
                  <p class="text-xs text-slate-500">Configuración de contacto y dirección para tus pedidos en {{ slugActual() }}.</p>
                </div>
              </div>
            </div>

            <form (ngSubmit)="guardarMisDatos()" class="p-6 space-y-4">
              @if (perfilMensaje()) {
                <div
                  [class]="perfilMensaje()!.tipo === 'ok' ? 'bg-emerald-50 text-emerald-800 border-emerald-200' : 'bg-rose-50 text-rose-800 border-rose-200'"
                  class="p-3 rounded-xl border text-xs flex items-center gap-2"
                >
                  <span>{{ perfilMensaje()!.tipo === 'ok' ? '✅' : '⚠️' }}</span>
                  <span>{{ perfilMensaje()!.texto }}</span>
                </div>
              }

              <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label class="block text-xs font-semibold text-slate-700 mb-1">Nombre completo *</label>
                  <input
                    type="text"
                    [(ngModel)]="perfilNombre"
                    name="perfilNombre"
                    required
                    class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                    [style.focusRingColor]="'var(--color-primario)'"
                  />
                </div>

                <div>
                  <label class="block text-xs font-semibold text-slate-700 mb-1">Correo electrónico</label>
                  <input
                    type="email"
                    [value]="clienteAuthService.currentCliente()?.email"
                    disabled
                    class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-100 text-slate-500 cursor-not-allowed"
                  />
                  <p class="text-[10px] text-slate-400 mt-1">Identificador de cuenta en esta tienda.</p>
                </div>

                <div>
                  <label class="block text-xs font-semibold text-slate-700 mb-1">Teléfono / WhatsApp</label>
                  <input
                    type="tel"
                    [(ngModel)]="perfilTelefono"
                    name="perfilTelefono"
                    placeholder="+591 70001122"
                    class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                    [style.focusRingColor]="'var(--color-primario)'"
                  />
                </div>

                <div>
                  <label class="block text-xs font-semibold text-slate-700 mb-1">CI / NIT</label>
                  <input
                    type="text"
                    [(ngModel)]="perfilCiNit"
                    name="perfilCiNit"
                    placeholder="1029384019"
                    class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                    [style.focusRingColor]="'var(--color-primario)'"
                  />
                </div>
              </div>

              <div>
                <label class="block text-xs font-semibold text-slate-700 mb-1">Dirección de entrega habitual</label>
                <textarea
                  [(ngModel)]="perfilDireccion"
                  name="perfilDireccion"
                  rows="2"
                  placeholder="Calle, número de casa/departamento, zona o referencias de entrega..."
                  class="w-full text-xs px-3.5 py-2 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 bg-slate-50/50"
                  [style.focusRingColor]="'var(--color-primario)'"
                ></textarea>
              </div>

              <div class="flex justify-end space-x-3 pt-2 border-t border-slate-100">
                <button
                  type="button"
                  (click)="modalDatosAbierto.set(false)"
                  class="px-4 py-2.5 rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-700 font-semibold text-xs transition cursor-pointer"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  [disabled]="perfilCargando()"
                  [style.backgroundColor]="'var(--color-primario)'"
                  class="px-5 py-2.5 rounded-xl text-white font-bold text-xs shadow-md hover:brightness-110 active:scale-98 transition flex items-center space-x-2 cursor-pointer disabled:opacity-50"
                >
                  @if (perfilCargando()) {
                    <span class="w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin"></span>
                    <span>Guardando...</span>
                  } @else {
                    <span>Guardar Cambios</span>
                  }
                </button>
              </div>
            </form>
          </div>
        </div>
      }

      <!-- ─── MODAL MIS PEDIDOS & DETALLE ─────────────────────────────────── -->
      @if (modalPedidosAbierto()) {
        <div class="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
          <div class="bg-white rounded-3xl max-w-3xl w-full max-h-[90vh] shadow-2xl border border-slate-100 flex flex-col overflow-hidden relative">
            <!-- Header Modal Pedidos -->
            <div class="p-5 sm:p-6 border-b border-slate-100 flex items-center justify-between bg-white shrink-0">
              <div class="flex items-center space-x-3">
                <span class="text-2xl">📦</span>
                <div>
                  <h3 class="text-base sm:text-lg font-bold text-slate-900" [style.fontFamily]="'var(--fuente-titulos)'">
                    @if (pedidoSeleccionado()) {
                      <span>Detalle del Pedido #{{ pedidoSeleccionado()!.numeroPedido }}</span>
                    } @else {
                      <span>Mis Pedidos en {{ infoTenant()?.nombreComercial || 'la Tienda' }}</span>
                    }
                  </h3>
                  <p class="text-xs text-slate-500">
                    @if (pedidoSeleccionado()) {
                      <span>Historial y trazabilidad en tiempo real de tu compra.</span>
                    } @else {
                      <span>Consulta el estado de tus compras y entregas.</span>
                    }
                  </p>
                </div>
              </div>

              <button
                (click)="modalPedidosAbierto.set(false)"
                class="w-8 h-8 rounded-full bg-slate-100 hover:bg-slate-200 text-slate-500 hover:text-slate-800 flex items-center justify-center font-bold text-sm cursor-pointer transition"
              >
                ✕
              </button>
            </div>

            <!-- Contenido Scrollable -->
            <div class="flex-1 overflow-y-auto p-5 sm:p-6 space-y-6">
              <!-- CASO A: VISTA DETALLE DE UN PEDIDO -->
              @if (pedidoSeleccionado()) {
                @let p = pedidoSeleccionado()!;
                <div class="space-y-6">
                  <!-- Botón Volver -->
                  <button
                    (click)="cerrarDetallePedido()"
                    class="inline-flex items-center space-x-1.5 text-xs font-bold hover:underline cursor-pointer"
                    [style.color]="'var(--color-primario)'"
                  >
                    <span>←</span>
                    <span>Volver a mis pedidos</span>
                  </button>

                  <!-- Encabezado Resumen con Badge -->
                  <div class="p-4 sm:p-5 rounded-2xl bg-slate-50 border border-slate-200/80 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div>
                      <div class="flex items-center space-x-2">
                        <span class="text-base font-black text-slate-900 font-mono">#{{ p.numeroPedido }}</span>
                        <span
                          class="px-2.5 py-0.5 rounded-full text-[10px] font-black uppercase tracking-wider border"
                          [class]="getEstadoBadgeClase(p.estado)"
                        >
                          {{ getEstadoLabel(p.estado) }}
                        </span>
                      </div>
                      <p class="text-xs text-slate-500 mt-1">
                        Fecha de orden: {{ p.fecha | date:'d/MM/yyyy, HH:mm' }}
                      </p>
                    </div>

                    <div class="text-left sm:text-right">
                      <span class="text-[11px] uppercase font-bold text-slate-400 block">Total abonado</span>
                      <span class="text-xl font-black" [style.color]="'var(--color-primario)'">
                        {{ formatPrecio(p.total) }}
                      </span>
                    </div>
                  </div>

                  <!-- LÍNEA DE TIEMPO DEL ESTADO (Pendiente -> Pagado -> En preparación -> Entregado) -->
                  <div class="p-5 sm:p-6 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
                    <h4 class="text-xs font-bold uppercase tracking-wider text-slate-400 mb-4 flex items-center space-x-1.5">
                      <span>⏱️</span>
                      <span>Línea de Tiempo del Pedido</span>
                    </h4>

                    <div class="grid grid-cols-2 sm:grid-cols-4 gap-4 relative">
                      @for (ev of p.lineaDeTiempo; track ev.estado; let idx = $index) {
                        <div class="flex flex-col items-center text-center relative p-3 rounded-xl transition" [class.bg-slate-50]="ev.actual">
                          <div
                            class="w-9 h-9 rounded-full flex items-center justify-center text-xs font-black shadow-xs mb-2 transition"
                            [style.backgroundColor]="ev.completado ? 'var(--color-primario)' : '#e2e8f0'"
                            [class]="ev.completado ? 'text-white' : 'text-slate-400'"
                          >
                            @if (ev.completado && !ev.actual) {
                              <span>✓</span>
                            } @else if (ev.actual) {
                              <span class="w-3 h-3 bg-white rounded-full animate-ping"></span>
                            } @else {
                              <span>{{ idx + 1 }}</span>
                            }
                          </div>
                          <span class="text-xs font-bold text-slate-900 leading-tight">{{ ev.titulo }}</span>
                          <span class="text-[10px] text-slate-500 mt-1 leading-normal">{{ ev.descripcion }}</span>
                          @if (ev.fecha) {
                            <span class="text-[9px] text-slate-400 font-mono mt-1 bg-white px-2 py-0.5 rounded-md border border-slate-100">
                              {{ ev.fecha | date:'d/MM HH:mm' }}
                            </span>
                          }
                        </div>
                      }
                    </div>
                  </div>

                  <!-- PRODUCTOS DEL PEDIDO -->
                  <div class="space-y-3">
                    <h4 class="text-xs font-bold uppercase tracking-wider text-slate-400 flex items-center space-x-1.5">
                      <span>🛍️</span>
                      <span>Artículos Adquiridos ({{ p.productos.length }})</span>
                    </h4>

                    <div class="divide-y divide-slate-100 border border-slate-200/80 rounded-2xl overflow-hidden bg-white">
                      @for (prod of p.productos; track prod.sku || prod.productoNombre) {
                        <div class="p-3.5 sm:p-4 flex items-center justify-between text-xs hover:bg-slate-50/50 transition">
                          <div>
                            <p class="font-bold text-slate-900">{{ prod.productoNombre }}</p>
                            <p class="text-[11px] text-slate-500 mt-0.5">
                              {{ prod.varianteNombre }} • SKU: <span class="font-mono">{{ prod.sku || 'N/A' }}</span>
                            </p>
                            <span class="inline-block mt-1 text-[10px] bg-slate-100 px-2 py-0.5 rounded-md text-slate-600 font-semibold">
                              Cantidad: {{ prod.cantidad }}
                            </span>
                          </div>
                          <div class="text-right">
                            <p class="font-bold text-slate-900 text-sm">{{ formatPrecio(prod.subtotal) }}</p>
                            <p class="text-[10px] text-slate-400">{{ formatPrecio(prod.precioUnitario) }} c/u</p>
                          </div>
                        </div>
                      }
                    </div>
                  </div>

                  <!-- DATOS DE DESPACHO Y PAGO -->
                  <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs bg-slate-50 p-4 sm:p-5 rounded-2xl border border-slate-200/80">
                    <div>
                      <span class="text-[10px] uppercase font-bold text-slate-400 block mb-0.5">Forma de Pago</span>
                      <span class="font-bold text-slate-800">{{ p.metodoPago }}</span>
                    </div>

                    <div>
                      <span class="text-[10px] uppercase font-bold text-slate-400 block mb-0.5">Modalidad de Despacho</span>
                      <span class="font-bold text-slate-800">
                        {{ p.modalidadEntrega === 'DELIVERY_DOMICILIO' ? '🛵 Envío Express a Domicilio' : '🏬 Retiro en Sucursal' }}
                      </span>
                    </div>

                    @if (p.direccionEntrega) {
                      <div class="sm:col-span-2">
                        <span class="text-[10px] uppercase font-bold text-slate-400 block mb-0.5">Dirección de Entrega</span>
                        <span class="font-medium text-slate-700">{{ p.direccionEntrega }}</span>
                      </div>
                    }

                    @if (p.sucursalNombre) {
                      <div>
                        <span class="text-[10px] uppercase font-bold text-slate-400 block mb-0.5">Sucursal Emisora</span>
                        <span class="font-medium text-slate-700">{{ p.sucursalNombre }}</span>
                      </div>
                    }

                    @if (p.guiaTracking) {
                      <div>
                        <span class="text-[10px] uppercase font-bold text-slate-400 block mb-0.5">Número de Guía / Tracking</span>
                        <span class="font-mono font-bold text-slate-900 bg-white px-2 py-0.5 rounded border border-slate-200">
                          {{ p.guiaTracking }}
                        </span>
                      </div>
                    }
                  </div>
                </div>
              } @else {
                <!-- CASO B: LISTADO DE PEDIDOS (EN CURSO vs HISTORIAL) -->
                <div class="space-y-6">
                  <!-- Pestañas Filtro -->
                  <div class="flex space-x-2 border-b border-slate-100 pb-3">
                    <button
                      (click)="filtroPedidos.set('TODOS')"
                      [class]="filtroPedidos() === 'TODOS' ? 'bg-slate-900 text-white' : 'bg-slate-100 text-slate-600 hover:text-slate-900'"
                      class="px-3.5 py-1.5 rounded-xl text-xs font-semibold transition cursor-pointer"
                    >
                      Todos ({{ pedidosLista().length }})
                    </button>
                    <button
                      (click)="filtroPedidos.set('EN_CURSO')"
                      [class]="filtroPedidos() === 'EN_CURSO' ? 'bg-slate-900 text-white' : 'bg-slate-100 text-slate-600 hover:text-slate-900'"
                      class="px-3.5 py-1.5 rounded-xl text-xs font-semibold transition cursor-pointer"
                    >
                      En Curso ({{ pedidosEnCurso().length }})
                    </button>
                    <button
                      (click)="filtroPedidos.set('HISTORIAL')"
                      [class]="filtroPedidos() === 'HISTORIAL' ? 'bg-slate-900 text-white' : 'bg-slate-100 text-slate-600 hover:text-slate-900'"
                      class="px-3.5 py-1.5 rounded-xl text-xs font-semibold transition cursor-pointer"
                    >
                      Historial ({{ pedidosHistorial().length }})
                    </button>
                  </div>

                  <!-- Cargando Spinner -->
                  @if (cargandoPedidos()) {
                    <div class="py-12 flex flex-col items-center justify-center space-y-3">
                      <div class="w-8 h-8 border-3 border-slate-200 border-t-slate-800 rounded-full animate-spin"></div>
                      <span class="text-xs text-slate-500 font-medium">Cargando tus pedidos...</span>
                    </div>
                  } @else if (pedidosLista().length === 0) {
                    <!-- Estado Vacío Amigable -->
                    <div class="py-14 text-center px-4">
                      <div class="w-16 h-16 rounded-3xl bg-slate-100 text-3xl flex items-center justify-center mx-auto mb-4">
                        🛍️
                      </div>
                      <h4 class="text-sm font-bold text-slate-800">Aún no tienes pedidos registrados</h4>
                      <p class="text-xs text-slate-500 max-w-sm mx-auto mt-1 mb-5">
                        Tus compras realizadas en {{ infoTenant()?.nombreComercial || 'esta tienda' }} aparecerán aquí con su estado y seguimiento en tiempo real.
                      </p>
                      <button
                        (click)="modalPedidosAbierto.set(false)"
                        [style.backgroundColor]="'var(--color-primario)'"
                        class="px-5 py-2.5 rounded-xl text-white font-bold text-xs shadow-md hover:brightness-110 active:scale-98 transition cursor-pointer"
                      >
                        Explorar Catálogo de Productos
                      </button>
                    </div>
                  } @else {
                    <!-- SECCIÓN 1: PEDIDOS EN CURSO (con entrega/recojo pendiente) -->
                    @if ((filtroPedidos() === 'TODOS' || filtroPedidos() === 'EN_CURSO') && pedidosEnCurso().length > 0) {
                      <div class="space-y-3">
                        <div class="flex items-center space-x-2">
                          <span class="w-2 h-2 rounded-full bg-amber-500 animate-pulse"></span>
                          <h4 class="text-xs font-bold uppercase tracking-wider text-slate-700">
                            Pedidos en Curso ({{ pedidosEnCurso().length }})
                          </h4>
                        </div>

                        <div class="grid grid-cols-1 gap-3">
                          @for (p of pedidosEnCurso(); track p.id) {
                            <div
                              (click)="verDetallePedido(p.id)"
                              class="p-4 rounded-2xl border border-amber-200/80 bg-amber-50/20 hover:bg-amber-50/50 hover:border-amber-300 hover:shadow-md transition cursor-pointer flex flex-col sm:flex-row sm:items-center justify-between gap-3 group"
                            >
                              <div class="space-y-1">
                                <div class="flex items-center space-x-2">
                                  <span class="font-mono font-black text-slate-900 text-sm group-hover:text-blue-600 transition">
                                    #{{ p.numeroPedido }}
                                  </span>
                                  <span
                                    class="px-2.5 py-0.5 rounded-full text-[10px] font-black uppercase tracking-wider border"
                                    [class]="getEstadoBadgeClase(p.estado)"
                                  >
                                    {{ getEstadoLabel(p.estado) }}
                                  </span>
                                </div>
                                <div class="text-[11px] text-slate-500 flex items-center space-x-3">
                                  <span>📅 {{ p.fecha | date:'d/MM/yyyy HH:mm' }}</span>
                                  <span>•</span>
                                  <span>{{ p.modalidadEntrega === 'DELIVERY_DOMICILIO' ? '🛵 A Domicilio' : '🏬 En Sucursal' }}</span>
                                  <span>•</span>
                                  <span>{{ p.cantidadItems }} ítem(s)</span>
                                </div>
                              </div>

                              <div class="flex items-center justify-between sm:justify-end space-x-4 pt-2 sm:pt-0 border-t sm:border-t-0 border-slate-100">
                                <span class="text-base font-black text-slate-900">
                                  {{ formatPrecio(p.total) }}
                                </span>
                                <span class="w-7 h-7 rounded-xl bg-white border border-slate-200 text-slate-500 group-hover:border-slate-400 group-hover:text-slate-800 flex items-center justify-center text-xs font-bold transition">
                                  →
                                </span>
                              </div>
                            </div>
                          }
                        </div>
                      </div>
                    }

                    <!-- SECCIÓN 2: HISTORIAL DE PEDIDOS -->
                    @if ((filtroPedidos() === 'TODOS' || filtroPedidos() === 'HISTORIAL') && pedidosHistorial().length > 0) {
                      <div class="space-y-3 pt-2">
                        <h4 class="text-xs font-bold uppercase tracking-wider text-slate-500">
                          Historial de Pedidos ({{ pedidosHistorial().length }})
                        </h4>

                        <div class="grid grid-cols-1 gap-3">
                          @for (p of pedidosHistorial(); track p.id) {
                            <div
                              (click)="verDetallePedido(p.id)"
                              class="p-4 rounded-2xl border border-slate-200 bg-white hover:border-slate-300 hover:shadow-md transition cursor-pointer flex flex-col sm:flex-row sm:items-center justify-between gap-3 group"
                            >
                              <div class="space-y-1">
                                <div class="flex items-center space-x-2">
                                  <span class="font-mono font-black text-slate-900 text-sm group-hover:text-blue-600 transition">
                                    #{{ p.numeroPedido }}
                                  </span>
                                  <span
                                    class="px-2.5 py-0.5 rounded-full text-[10px] font-black uppercase tracking-wider border"
                                    [class]="getEstadoBadgeClase(p.estado)"
                                  >
                                    {{ getEstadoLabel(p.estado) }}
                                  </span>
                                </div>
                                <div class="text-[11px] text-slate-500 flex items-center space-x-3">
                                  <span>📅 {{ p.fecha | date:'d/MM/yyyy HH:mm' }}</span>
                                  <span>•</span>
                                  <span>{{ p.modalidadEntrega === 'DELIVERY_DOMICILIO' ? '🛵 A Domicilio' : '🏬 En Sucursal' }}</span>
                                  <span>•</span>
                                  <span>{{ p.cantidadItems }} ítem(s)</span>
                                </div>
                              </div>

                              <div class="flex items-center justify-between sm:justify-end space-x-4 pt-2 sm:pt-0 border-t sm:border-t-0 border-slate-100">
                                <span class="text-base font-black text-slate-900">
                                  {{ formatPrecio(p.total) }}
                                </span>
                                <span class="w-7 h-7 rounded-xl bg-slate-50 border border-slate-200 text-slate-400 group-hover:border-slate-400 group-hover:text-slate-700 flex items-center justify-center text-xs font-bold transition">
                                  →
                                </span>
                              </div>
                            </div>
                          }
                        </div>
                      </div>
                    }
                  }
                </div>
              }
            </div>
          </div>
        </div>
      }

      <!-- ─── MODAL MIS TICKETS & POSTVENTA ──────────────────────────────── -->
      @if (modalTicketsAbierto()) {
        <div class="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
          <div class="bg-white rounded-3xl max-w-3xl w-full max-h-[90vh] shadow-2xl border border-slate-100 flex flex-col overflow-hidden relative">
            <!-- Header Modal Tickets -->
            <div class="p-5 sm:p-6 border-b border-slate-100 flex items-center justify-between bg-white shrink-0">
              <div class="flex items-center space-x-3">
                <div class="w-10 h-10 rounded-2xl bg-amber-50 text-amber-600 flex items-center justify-center text-lg shadow-2xs border border-amber-100">
                  🎫
                </div>
                <div>
                  <h3 class="text-base sm:text-lg font-black text-slate-900 tracking-tight">
                    Mis Tickets de Soporte
                  </h3>
                  <p class="text-xs text-slate-500">
                    Atención postventa, reclamos y consultas de tu cuenta
                  </p>
                </div>
              </div>

              <div class="flex items-center space-x-2">
                <!-- Botón Tengo un problema -->
                <button
                  type="button"
                  (click)="abrirModalReclamo()"
                  class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-rose-200 bg-rose-50 hover:bg-rose-100 text-rose-700 font-bold text-xs shadow-2xs transition cursor-pointer"
                >
                  <svg class="w-4 h-4 text-rose-600" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M12 9v3.75m9-.75a9 9 0 11-18 0 9 9 0 0118 0zm-9 3.75h.008v.008H12v-.008z" />
                  </svg>
                  <span>Tengo un problema</span>
                </button>

                <button
                  (click)="modalTicketsAbierto.set(false)"
                  class="w-8 h-8 rounded-full bg-slate-100 hover:bg-slate-200 text-slate-500 hover:text-slate-800 flex items-center justify-center font-bold text-sm cursor-pointer transition"
                >
                  ✕
                </button>
              </div>
            </div>

            <!-- Filtros de Estado de Tickets -->
            <div class="px-5 sm:px-6 py-2.5 bg-slate-50/70 border-b border-slate-100 flex items-center justify-between gap-2 overflow-x-auto shrink-0">
              <div class="flex items-center space-x-1.5">
                <button
                  (click)="filtroEstadoTicket.set('TODOS')"
                  [class]="filtroEstadoTicket() === 'TODOS' ? 'bg-slate-900 text-white shadow-xs font-bold' : 'text-slate-600 hover:bg-slate-200 font-semibold'"
                  class="px-3 py-1 rounded-xl text-xs transition cursor-pointer"
                >
                  Todos ({{ misTickets().length }})
                </button>
                <button
                  (click)="filtroEstadoTicket.set('ABIERTO')"
                  [class]="filtroEstadoTicket() === 'ABIERTO' ? 'bg-amber-600 text-white shadow-xs font-bold' : 'text-slate-600 hover:bg-slate-200 font-semibold'"
                  class="px-3 py-1 rounded-xl text-xs transition cursor-pointer"
                >
                  Abiertos ({{ conteoTicketsAbiertos() }})
                </button>
                <button
                  (click)="filtroEstadoTicket.set('RESUELTO')"
                  [class]="filtroEstadoTicket() === 'RESUELTO' ? 'bg-emerald-600 text-white shadow-xs font-bold' : 'text-slate-600 hover:bg-slate-200 font-semibold'"
                  class="px-3 py-1 rounded-xl text-xs transition cursor-pointer"
                >
                  Resueltos ({{ conteoTicketsResueltos() }})
                </button>
              </div>

              <button
                (click)="cargarMisTickets()"
                title="Actualizar lista de tickets"
                class="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 hover:bg-slate-100 transition cursor-pointer"
              >
                🔄
              </button>
            </div>

            <!-- Lista de Tickets -->
            <div class="p-5 sm:p-6 overflow-y-auto space-y-4 flex-1">
              @if (cargandoTickets()) {
                <div class="space-y-3 animate-pulse">
                  <div class="h-20 bg-slate-100 rounded-2xl"></div>
                  <div class="h-20 bg-slate-100 rounded-2xl"></div>
                  <div class="h-20 bg-slate-100 rounded-2xl"></div>
                </div>
              } @else if (ticketsFiltrados().length === 0) {
                <div class="py-12 text-center space-y-3">
                  <div class="w-14 h-14 mx-auto rounded-3xl bg-slate-100 text-slate-400 flex items-center justify-center text-2xl">
                    🎫
                  </div>
                  <p class="text-sm font-bold text-slate-700">No tienes tickets de soporte en esta categoría</p>
                  <p class="text-xs text-slate-400 max-w-sm mx-auto">
                    Si tienes algún problema con un pedido o consulta con tu cuenta, estamos para ayudarte.
                  </p>
                  <button
                    type="button"
                    (click)="abrirModalReclamo()"
                    class="mt-2 inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white font-bold text-xs shadow-sm transition cursor-pointer"
                  >
                    <span>Reportar un problema</span>
                  </button>
                </div>
              } @else {
                <div class="space-y-3">
                  @for (ticket of ticketsFiltrados(); track ticket.id) {
                    <div class="p-4 rounded-2xl border border-slate-200 bg-white hover:border-slate-300 hover:shadow-xs transition space-y-3">
                      <!-- Fila Superior: Código, Estado, Fecha -->
                      <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-1.5">
                        <div class="flex items-center space-x-2">
                          <span class="font-mono font-black text-slate-900 text-xs bg-slate-100 px-2.5 py-0.5 rounded-lg border border-slate-200">
                            {{ ticket.numeroTicket }}
                          </span>
                          <span
                            class="px-2.5 py-0.5 rounded-full text-[10px] font-black uppercase tracking-wider border"
                            [class]="getTicketEstadoClase(ticket.estado)"
                          >
                            {{ getTicketEstadoLabel(ticket.estado) }}
                          </span>
                          @if (ticket.numeroPedido) {
                            <span class="text-[11px] font-bold text-blue-600 bg-blue-50 border border-blue-100 px-2 py-0.5 rounded-md">
                              📦 Orden: #{{ ticket.numeroPedido }}
                            </span>
                          }
                        </div>
                        <span class="text-[11px] text-slate-400">
                          📅 {{ ticket.createdAt | date:'d/MM/yyyy HH:mm' }}
                        </span>
                      </div>

                      <!-- Asunto y Descripción -->
                      <div>
                        <h4 class="text-xs font-bold text-slate-900">
                          {{ ticket.asunto }}
                        </h4>
                        <p class="text-xs text-slate-600 mt-1 leading-relaxed">
                          {{ ticket.descripcion }}
                        </p>
                      </div>

                      <!-- Respuesta del Soporte si existe -->
                      @if (ticket.respuestaResolucion) {
                        <div class="p-3.5 rounded-xl bg-emerald-50/80 border border-emerald-200/80 text-xs space-y-1">
                          <div class="flex items-center space-x-1.5 text-emerald-800 font-bold text-[11px]">
                            <span>💬 Respuesta del Equipo de Soporte:</span>
                            @if (ticket.fechaCierre) {
                              <span class="text-emerald-600 font-normal">({{ ticket.fechaCierre | date:'d/MM/yyyy HH:mm' }})</span>
                            }
                          </div>
                          <p class="text-emerald-900 leading-relaxed">
                            {{ ticket.respuestaResolucion }}
                          </p>
                        </div>
                      } @else {
                        <div class="flex items-center space-x-1.5 text-[11px] text-amber-700 bg-amber-50 px-3 py-1.5 rounded-lg border border-amber-100">
                          <span>⏳</span>
                          <span>Un agente de soporte está revisando tu caso. Te notificaremos a {{ ticket.emailContacto || 'tu correo' }}.</span>
                        </div>
                      }
                    </div>
                  }
                </div>
              }
            </div>
          </div>
        </div>
      }

      <!-- ─── MODAL RECLAMO "TENGO UN PROBLEMA" ─────────────────────────── -->
      @if (isModalReclamoOpen()) {
        <div 
          class="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 animate-in fade-in duration-200"
          (click)="cerrarModalReclamo()">
          
          <div 
            class="relative w-full max-w-lg rounded-3xl bg-white shadow-2xl border border-slate-100 overflow-hidden flex flex-col max-h-[90vh]"
            (click)="$event.stopPropagation()">

            @if (ticketGenerado(); as tck) {
              <!-- Confirmación de Ticket Generado -->
              <div class="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
                <div class="flex items-center gap-2.5">
                  <div class="p-2 rounded-xl bg-emerald-50 text-emerald-600 border border-emerald-100">
                    <svg class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                      <path stroke-linecap="round" stroke-linejoin="round" d="M9 12.75L11.25 15 15 9.75M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
                    </svg>
                  </div>
                  <div>
                    <h3 class="text-base font-bold text-slate-900 tracking-tight">¡Ticket Generado con Éxito!</h3>
                    <p class="text-xs text-slate-500">Tu caso fue derivado al equipo de atención al cliente</p>
                  </div>
                </div>

                <button
                  type="button"
                  (click)="cerrarModalReclamo()"
                  class="rounded-lg p-1.5 text-slate-400 hover:text-slate-600 hover:bg-slate-100 transition cursor-pointer">
                  <svg class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
                  </svg>
                </button>
              </div>

              <div class="p-6 space-y-4 overflow-y-auto text-xs text-center">
                <div class="p-5 rounded-2xl bg-emerald-50 border border-emerald-100 space-y-2">
                  <span class="text-[10px] font-bold uppercase tracking-wider text-emerald-700">Código de Seguimiento</span>
                  <p class="text-3xl font-extrabold font-mono text-emerald-800 tracking-wider">
                    {{ tck.numeroTicket }}
                  </p>
                  <p class="text-emerald-700 text-xs">
                    Puedes consultar el estado de este ticket en cualquier momento desde <strong>Mis tickets</strong>.
                  </p>
                </div>

                <div class="text-left bg-slate-50 border border-slate-200/80 rounded-xl p-4 space-y-1.5">
                  @if (tck.numeroPedido) {
                    <p class="text-slate-700"><strong>Orden vinculada:</strong> <span class="font-mono text-blue-700 font-bold">#{{ tck.numeroPedido }}</span></p>
                  }
                  <p class="text-slate-700"><strong>Contacto:</strong> {{ tck.nombreContacto }}</p>
                  @if (tck.emailContacto) {
                    <p class="text-slate-700"><strong>Correo:</strong> {{ tck.emailContacto }}</p>
                  }
                  <p class="text-slate-700"><strong>Motivo:</strong> {{ tck.asunto }}</p>
                </div>
              </div>

              <div class="px-6 py-4 border-t border-slate-100 bg-slate-50/80 flex items-center justify-end shrink-0">
                <button
                  type="button"
                  (click)="cerrarModalReclamo()"
                  class="w-full sm:w-auto px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-semibold text-xs shadow-md transition cursor-pointer">
                  Ver en Mis Tickets
                </button>
              </div>

            } @else {

              <!-- Formulario de Reclamo -->
              <div class="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
                <div class="flex items-center gap-2.5">
                  <div class="p-2 rounded-xl bg-rose-50 text-rose-600 border border-rose-100">
                    <svg class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                      <path stroke-linecap="round" stroke-linejoin="round" d="M12 9v3.75m9-.75a9 9 0 11-18 0 9 9 0 0118 0zm-9 3.75h.008v.008H12v-.008z" />
                    </svg>
                  </div>
                  <div>
                    <h3 class="text-base font-bold text-slate-900 tracking-tight">Reportar Problema / Reclamo</h3>
                    <p class="text-xs text-slate-500">
                      Soporte de {{ infoTenant()?.nombreComercial || tienda()?.nombreComercial || 'la tienda' }}
                    </p>
                  </div>
                </div>

                <button
                  type="button"
                  (click)="cerrarModalReclamo()"
                  class="rounded-lg p-1.5 text-slate-400 hover:text-slate-600 hover:bg-slate-100 transition cursor-pointer">
                  <svg class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
                  </svg>
                </button>
              </div>

              <!-- Cuerpo del Formulario -->
              <div class="p-6 space-y-4 overflow-y-auto text-xs">
                @if (reclamoError()) {
                  <div class="rounded-xl border border-rose-200 bg-rose-50 p-3.5 text-rose-700 flex items-center gap-2.5">
                    <svg class="h-4 w-4 text-rose-500 shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 9v3.75m9-.75a9 9 0 11-18 0 9 9 0 0118 0zm-9 3.75h.008v.008H12v-.008z" />
                    </svg>
                    <span>{{ reclamoError() }}</span>
                  </div>
                }

                <!-- Selector de Pedido / Orden Opcional -->
                <div>
                  <label class="block text-[10px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                    Vincular a un Pedido (Opcional)
                  </label>
                  <select
                    [ngModel]="reclamoOrden()"
                    (ngModelChange)="reclamoOrden.set($event)"
                    class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-medium text-slate-800 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500 cursor-pointer text-xs">
                    <option value="">Consulta general (Sin pedido específico)</option>
                    @for (ped of pedidosEnCurso(); track ped.id) {
                      <option [value]="ped.numeroPedido">#{{ ped.numeroPedido }} - {{ formatPrecio(ped.total) }} (En curso)</option>
                    }
                    @for (ped of pedidosHistorial(); track ped.id) {
                      <option [value]="ped.numeroPedido">#{{ ped.numeroPedido }} - {{ formatPrecio(ped.total) }} (Entregado)</option>
                    }
                  </select>
                </div>

                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label class="block text-[10px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                      Nombre Completo *
                    </label>
                    <input
                      type="text"
                      [ngModel]="reclamoNombre()"
                      (ngModelChange)="reclamoNombre.set($event)"
                      placeholder="Tu nombre y apellido"
                      class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500 text-xs"
                    />
                  </div>

                  <div>
                    <label class="block text-[10px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                      Correo Electrónico *
                    </label>
                    <input
                      type="email"
                      [ngModel]="reclamoEmail()"
                      (ngModelChange)="reclamoEmail.set($event)"
                      placeholder="correo@ejemplo.com"
                      class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500 text-xs"
                    />
                  </div>
                </div>

                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label class="block text-[10px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                      Teléfono / WhatsApp
                    </label>
                    <input
                      type="text"
                      [ngModel]="reclamoTelefono()"
                      (ngModelChange)="reclamoTelefono.set($event)"
                      placeholder="Ej: +591 70000000"
                      class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500 text-xs"
                    />
                  </div>

                  <div>
                    <label class="block text-[10px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                      Motivo / Asunto *
                    </label>
                    <select
                      [ngModel]="reclamoMotivo()"
                      (ngModelChange)="reclamoMotivo.set($event)"
                      class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-semibold text-slate-800 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500 cursor-pointer text-xs">
                      @for (opc of opcionesMotivo; track opc) {
                        <option [value]="opc">{{ opc }}</option>
                      }
                    </select>
                  </div>
                </div>

                @if (reclamoMotivo() === 'Otro') {
                  <div>
                    <label class="block text-[10px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                      Especifica el Motivo *
                    </label>
                    <input
                      type="text"
                      [ngModel]="reclamoOtroMotivo()"
                      (ngModelChange)="reclamoOtroMotivo.set($event)"
                      placeholder="Describe brevemente el motivo"
                      class="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500 text-xs"
                    />
                  </div>
                }

                <div>
                  <label class="block text-[10px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                    Descripción del Problema *
                  </label>
                  <textarea
                    rows="4"
                    [ngModel]="reclamoDescripcion()"
                    (ngModelChange)="reclamoDescripcion.set($event)"
                    placeholder="Cuéntanos con el mayor detalle posible lo ocurrido..."
                    class="w-full rounded-xl border border-slate-300 bg-white p-3 text-slate-800 placeholder-slate-400 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500 text-xs"
                  ></textarea>
                </div>
              </div>

              <!-- Footer con botones -->
              <div class="px-6 py-4 border-t border-slate-100 bg-slate-50/80 flex items-center justify-end gap-3 shrink-0">
                <button
                  type="button"
                  (click)="cerrarModalReclamo()"
                  [disabled]="enviandoReclamo()"
                  class="rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition cursor-pointer">
                  Cancelar
                </button>
                <button
                  type="button"
                  (click)="enviarReclamoTicket()"
                  [disabled]="enviandoReclamo()"
                  class="inline-flex items-center gap-1.5 rounded-lg bg-rose-600 hover:bg-rose-700 text-white font-semibold text-xs px-4 py-2 shadow-sm transition disabled:opacity-50 cursor-pointer">
                  @if (enviandoReclamo()) {
                    <svg class="animate-spin h-3.5 w-3.5 text-white" fill="none" viewBox="0 0 24 24">
                      <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                      <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z"></path>
                    </svg>
                    <span>Enviando Reclamo...</span>
                  } @else {
                    <svg class="h-3.5 w-3.5 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                      <path stroke-linecap="round" stroke-linejoin="round" d="M6 12L3.269 3.126A59.768 59.768 0 0121.485 12 59.77 59.77 0 013.27 20.876L5.999 12zm0 0h7.5" />
                    </svg>
                    <span>Enviar Reclamo</span>
                  }
                </button>
              </div>

            }
          </div>
        </div>
      }

      <!-- ─── TOAST DISCRETO PRODUCTO AGREGADO ───────────────────────────── -->
      @if (tiendaService.toastMensaje()) {
        <div class="fixed bottom-6 right-6 z-50 flex items-center space-x-2.5 bg-slate-900/95 text-white text-xs font-semibold px-4 py-3 rounded-2xl shadow-2xl border border-slate-700 backdrop-blur-md animate-bounce">
          <span class="w-5 h-5 rounded-full bg-emerald-500/20 text-emerald-400 flex items-center justify-center font-black text-xs">✓</span>
          <span>{{ tiendaService.toastMensaje() }}</span>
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
  readonly temaService = inject(TiendaTemaService);
  readonly clienteAuthService = inject(ClienteAuthService);
  private readonly tenantBrandingService = inject(TenantBrandingService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  slugActual = signal<string>('acmecorp');
  cargando = signal<boolean>(true);
  alertaError = signal<string | null>(null);
  busqueda = '';
  categoriaSeleccionada = signal<string>('');
  varianteSeleccionadaPorProducto: Record<string, string> = {};

  // Estado del Portal de Cliente en Tienda Pública
  menuCuentaAbierto = signal<boolean>(false);
  modalAuthAbierto = signal<boolean>(false);
  authPendienteCheckout = signal<boolean>(false);
  tabAuth = signal<'login' | 'registro' | 'verificacion'>('login');
  emailVerificacionPendiente = signal<string>('');
  loginRequiereVerificacion = signal<boolean>(false);
  reenviandoVerificacion = signal<boolean>(false);
  mensajeReenvioVerificacion = signal<string | null>(null);
  modalDatosAbierto = signal<boolean>(false);
  modalPedidosAbierto = signal<boolean>(false);

  // Detalle de Pedido y Trazabilidad
  pedidoSeleccionado = signal<ClientePedidoDetalle | null>(null);
  cargandoPedidoDetalle = signal<boolean>(false);

  // Formulario de Login
  loginEmail = '';
  loginPassword = '';
  loginError = signal<string | null>(null);
  loginCargando = signal<boolean>(false);

  // Formulario de Registro
  regNombre = '';
  regEmail = '';
  regTelefono = '';
  regPassword = '';
  regError = signal<string | null>(null);
  regCargando = signal<boolean>(false);

  // Formulario de Perfil
  perfilNombre = '';
  perfilTelefono = '';
  perfilDireccion = '';
  perfilCiNit = '';
  perfilMensaje = signal<{ tipo: 'ok' | 'error'; texto: string } | null>(null);
  perfilCargando = signal<boolean>(false);

  // Pedidos e Historial
  pedidosLista = signal<ClientePedidoResumen[]>([]);
  cargandoPedidos = signal<boolean>(false);
  filtroPedidos = signal<'TODOS' | 'EN_CURSO' | 'HISTORIAL'>('TODOS');

  readonly pedidosEnCurso = computed(() => {
    return this.pedidosLista().filter(p => ['PENDIENTE', 'PAGADO', 'EN_PREPARACION'].includes(p.estado));
  });

  readonly pedidosHistorial = computed(() => {
    return this.pedidosLista().filter(p => ['ENTREGADO', 'CANCELADO'].includes(p.estado));
  });

  // Estado de Tickets y Postventa
  modalTicketsAbierto = signal<boolean>(false);
  cargandoTickets = signal<boolean>(false);
  misTickets = signal<TicketSoporte[]>([]);
  filtroEstadoTicket = signal<'TODOS' | 'ABIERTO' | 'RESUELTO'>('TODOS');

  readonly conteoTicketsAbiertos = computed(() => {
    return this.misTickets().filter(t => ['ABIERTO', 'EN_PROCESO'].includes(t.estado)).length;
  });

  readonly conteoTicketsResueltos = computed(() => {
    return this.misTickets().filter(t => ['RESUELTO', 'CERRADO'].includes(t.estado)).length;
  });

  readonly ticketsFiltrados = computed(() => {
    const f = this.filtroEstadoTicket();
    if (f === 'ABIERTO') {
      return this.misTickets().filter(t => ['ABIERTO', 'EN_PROCESO'].includes(t.estado));
    }
    if (f === 'RESUELTO') {
      return this.misTickets().filter(t => ['RESUELTO', 'CERRADO'].includes(t.estado));
    }
    return this.misTickets();
  });

  // Modal Reportar Problema / Reclamo ("Tengo un problema")
  isModalReclamoOpen = signal<boolean>(false);
  ticketGenerado = signal<TicketSoporte | null>(null);
  enviandoReclamo = signal<boolean>(false);
  reclamoError = signal<string | null>(null);
  reclamoOrden = signal<string>('');
  reclamoNombre = signal<string>('');
  reclamoEmail = signal<string>('');
  reclamoTelefono = signal<string>('');
  reclamoMotivo = signal<string>('Demora en entrega');
  reclamoOtroMotivo = signal<string>('');
  reclamoDescripcion = signal<string>('');
  opcionesMotivo = [
    'Demora en entrega',
    'Producto dañado / defectuoso',
    'Producto incorrecto',
    'Paquete no recibido',
    'Consulta sobre garantía',
    'Facturación o cobro',
    'Otro'
  ];

  readonly tienda = this.tiendaService.tiendaInfo;
  readonly infoTenant = this.tiendaService.infoTenant;
  readonly tema = this.temaService.temaActual;

  readonly colorPrimario = computed(() => {
    return this.tema().colorPrimario || this.infoTenant()?.colorPrimario || this.tienda()?.colorPrimario || '#2563eb';
  });

  readonly logoEfectivo = computed(() => {
    const raw = this.tema().logoUrl || this.infoTenant()?.logoUrl || this.tienda()?.logoUrl || null;
    return this.temaService.resolverUrl(raw);
  });

  readonly bannerEfectivo = computed(() => {
    const raw = this.tema().heroImagenUrl || null;
    return this.temaService.resolverUrl(raw);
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
      this.clienteAuthService.setSlug(slug);

      // Cargar marca y catálogo para el slug primero
      this.tiendaService.cargarInfoTenant(slug).subscribe({
        next: (infoTenant) => {
          // Si el tema aún no tiene color o logo específico, sincronizar con la info del tenant
          this.temaService.obtenerTemaPublico(slug).subscribe({
            next: (temaObtenido) => {
              // Si el tema tiene valores por defecto azules pero el tenant tiene colores personalizados, usarlos
              if (temaObtenido.colorPrimario === '#2563eb' && infoTenant.colorPrimario && infoTenant.colorPrimario !== '#2563eb') {
                temaObtenido.colorPrimario = infoTenant.colorPrimario;
                temaObtenido.heroColorInicio = infoTenant.colorPrimario;
              }
              if (temaObtenido.colorSecundario === '#0f172a' && infoTenant.colorSecundario && infoTenant.colorSecundario !== '#0f172a') {
                temaObtenido.colorSecundario = infoTenant.colorSecundario;
                temaObtenido.heroColorFin = infoTenant.colorSecundario;
              }
              if (!temaObtenido.logoUrl && infoTenant.logoUrl) {
                temaObtenido.logoUrl = infoTenant.logoUrl;
              }
              this.temaService.temaActual.set(temaObtenido);
              this.temaService.aplicarVariablesCss(temaObtenido);
            },
            error: () => {
              const fallbackTema: TiendaTema = {
                ...TEMA_DEFAULT,
                colorPrimario: infoTenant.colorPrimario || '#2563eb',
                colorSecundario: infoTenant.colorSecundario || '#0f172a',
                heroColorInicio: infoTenant.colorPrimario || '#2563eb',
                heroColorFin: infoTenant.colorSecundario || '#0f172a',
                logoUrl: infoTenant.logoUrl || null
              };
              this.temaService.temaActual.set(fallbackTema);
              this.temaService.aplicarVariablesCss(fallbackTema);
            }
          });
        },
        error: () => {
          this.temaService.obtenerTemaPublico(slug).subscribe({
            error: () => this.temaService.aplicarVariablesCss(TEMA_DEFAULT)
          });
        }
      });

      this.recargarCatalogo();
      this.tiendaService.cargarCarrito(slug).subscribe({
        error: () => { /* Carrito nuevo silencioso */ }
      });

      this.route.queryParams.subscribe(qp => {
        if (qp['auth'] === 'required' && !this.clienteAuthService.isAuthenticated()) {
          this.authPendienteCheckout.set(true);
          this.abrirAuthModal('login');
        }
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

  getItemEnCarrito(varianteId?: string) {
    if (!varianteId) return undefined;
    return this.tiendaService.carrito()?.items.find(i => i.varianteId === varianteId);
  }

  incrementarCantidad(item: any, variante?: CatalogoVariante): void {
    if (!variante || item.cantidad >= variante.stockDisponible) return;
    this.actualizarCantidad(item, item.cantidad + 1);
  }

  decrementarCantidad(item: any): void {
    if (item.cantidad <= 1) {
      this.eliminarItem(item);
    } else {
      this.actualizarCantidad(item, item.cantidad - 1);
    }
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
    if (!this.clienteAuthService.isAuthenticated()) {
      this.authPendienteCheckout.set(true);
      this.abrirAuthModal('login');
      return;
    }
    this.router.navigate(['/tienda', this.slugActual(), 'checkout']);
  }

  formatPrecio(val: number): string {
    const moneda = this.infoTenant()?.moneda || this.tienda()?.moneda || 'BOB';
    return this.tenantBrandingService.formatearMoneda(val, moneda);
  }

  toggleMenuCuenta(): void {
    this.menuCuentaAbierto.update(v => !v);
  }

  abrirAuthModal(tab: 'login' | 'registro' | 'verificacion' = 'login'): void {
    this.menuCuentaAbierto.set(false);
    this.tabAuth.set(tab);
    this.loginError.set(null);
    this.regError.set(null);
    this.loginRequiereVerificacion.set(false);
    this.mensajeReenvioVerificacion.set(null);
    this.modalAuthAbierto.set(true);
  }

  cerrarAuthModal(): void {
    this.modalAuthAbierto.set(false);
    this.authPendienteCheckout.set(false);
  }

  solicitarReenvioCliente(): void {
    const email = this.emailVerificacionPendiente() || this.loginEmail;
    if (!email || !email.includes('@')) {
      this.mensajeReenvioVerificacion.set('Por favor ingresa o revisa tu correo electrónico.');
      return;
    }
    this.reenviandoVerificacion.set(true);
    this.mensajeReenvioVerificacion.set(null);

    this.clienteAuthService.reenviarVerificacion(this.slugActual(), email).subscribe({
      next: (res: any) => {
        this.reenviandoVerificacion.set(false);
        this.mensajeReenvioVerificacion.set(res?.mensaje || 'Se ha enviado un nuevo enlace de activación a tu bandeja en Mailtrap.');
      },
      error: (err) => {
        this.reenviandoVerificacion.set(false);
        const msg = err.error?.message || err.error?.detail || 'Error al reenviar el correo de verificación.';
        this.mensajeReenvioVerificacion.set(msg);
      }
    });
  }

  onLoginSubmit(): void {
    if (!this.loginEmail || !this.loginPassword) {
      this.loginError.set('Ingresa tu correo y contraseña.');
      return;
    }
    this.loginCargando.set(true);
    this.loginError.set(null);
    this.loginRequiereVerificacion.set(false);

    this.clienteAuthService.login(this.slugActual(), {
      email: this.loginEmail,
      password: this.loginPassword
    }).subscribe({
      next: () => {
        this.loginCargando.set(false);
        this.modalAuthAbierto.set(false);
        this.loginPassword = '';
        this.loginRequiereVerificacion.set(false);
        if (this.authPendienteCheckout()) {
          this.authPendienteCheckout.set(false);
          this.router.navigate(['/tienda', this.slugActual(), 'checkout']);
        }
      },
      error: (err) => {
        this.loginCargando.set(false);
        if (err.status === 403) {
          const msg = err.error?.message || err.error?.detail || 'Tu cuenta requiere verificación de correo. Revisa tu buzón de Mailtrap para activarla.';
          this.loginError.set(msg);
          this.loginRequiereVerificacion.set(true);
          this.emailVerificacionPendiente.set(this.loginEmail);
        } else {
          const msg = err.error?.message || err.error?.detail || (err.status === 429 ? 'Cuenta bloqueada temporalmente por demasiados intentos.' : 'Credenciales inválidas.');
          this.loginError.set(msg);
          this.loginRequiereVerificacion.set(false);
        }
      }
    });
  }

  onRegistroSubmit(): void {
    if (!this.regNombre || !this.regEmail || !this.regPassword) {
      this.regError.set('Por favor completa todos los campos requeridos.');
      return;
    }
    if (this.regPassword.length < 6) {
      this.regError.set('La contraseña debe tener al menos 6 caracteres.');
      return;
    }
    this.regCargando.set(true);
    this.regError.set(null);

    const emailRegistrado = this.regEmail;
    this.clienteAuthService.registro(this.slugActual(), {
      nombre: this.regNombre,
      email: this.regEmail,
      telefono: this.regTelefono,
      password: this.regPassword
    }).subscribe({
      next: (resp) => {
        this.regCargando.set(false);
        this.emailVerificacionPendiente.set(emailRegistrado);
        this.mensajeReenvioVerificacion.set(null);
        this.regPassword = '';
        this.regNombre = '';
        this.regTelefono = '';
        this.regEmail = '';

        if (resp.emailVerificado === false) {
          this.tabAuth.set('verificacion');
        } else {
          this.modalAuthAbierto.set(false);
          if (this.authPendienteCheckout()) {
            this.authPendienteCheckout.set(false);
            this.router.navigate(['/tienda', this.slugActual(), 'checkout']);
          }
        }
      },
      error: (err) => {
        this.regCargando.set(false);
        const msg = err.error?.message || err.error?.detail || 'No se pudo crear la cuenta. Verifica los datos.';
        this.regError.set(msg);
      }
    });
  }

  onLogout(): void {
    this.clienteAuthService.logout(this.slugActual());
    this.menuCuentaAbierto.set(false);
    this.modalPedidosAbierto.set(false);
    this.modalDatosAbierto.set(false);
    this.modalTicketsAbierto.set(false);
    this.isModalReclamoOpen.set(false);
    this.ticketGenerado.set(null);
    this.pedidoSeleccionado.set(null);
  }

  abrirMisDatos(): void {
    this.menuCuentaAbierto.set(false);
    this.perfilMensaje.set(null);
    const cliente = this.clienteAuthService.currentCliente();
    if (cliente) {
      this.perfilNombre = cliente.nombre || '';
      this.perfilTelefono = cliente.telefono || '';
      this.perfilDireccion = cliente.direccion || '';
      this.perfilCiNit = cliente.ciNit || '';
    }
    this.modalDatosAbierto.set(true);

    this.clienteAuthService.obtenerPerfil(this.slugActual()).subscribe({
      next: (perfil) => {
        this.perfilNombre = perfil.nombre || '';
        this.perfilTelefono = perfil.telefono || '';
        this.perfilDireccion = perfil.direccion || '';
        this.perfilCiNit = perfil.ciNit || '';
      }
    });
  }

  guardarMisDatos(): void {
    if (!this.perfilNombre.trim()) {
      this.perfilMensaje.set({ tipo: 'error', texto: 'El nombre es obligatorio.' });
      return;
    }
    this.perfilCargando.set(true);
    this.perfilMensaje.set(null);

    this.clienteAuthService.actualizarPerfil({
      nombre: this.perfilNombre.trim(),
      telefono: this.perfilTelefono?.trim() || undefined,
      direccion: this.perfilDireccion?.trim() || undefined,
      ciNit: this.perfilCiNit?.trim() || undefined
    }, this.slugActual()).subscribe({
      next: (perfil) => {
        this.perfilCargando.set(false);
        this.perfilMensaje.set({ tipo: 'ok', texto: 'Tus datos se actualizaron correctamente.' });
        if (perfil) {
          this.perfilNombre = perfil.nombre || '';
          this.perfilTelefono = perfil.telefono || '';
          this.perfilDireccion = perfil.direccion || '';
          this.perfilCiNit = perfil.ciNit || '';
        }
      },
      error: (err) => {
        console.error('Error al actualizar datos de cliente:', err);
        this.perfilCargando.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al actualizar tus datos.';
        this.perfilMensaje.set({ tipo: 'error', texto: msg });
      }
    });
  }

  abrirMisPedidos(): void {
    this.menuCuentaAbierto.set(false);
    this.pedidoSeleccionado.set(null);
    this.modalPedidosAbierto.set(true);
    this.cargarMisPedidos();
  }

  cargarMisPedidos(): void {
    this.cargandoPedidos.set(true);
    this.clienteAuthService.listarPedidos(undefined, 0, 50, this.slugActual()).subscribe({
      next: (res) => {
        this.pedidosLista.set(res.content || []);
        this.cargandoPedidos.set(false);
      },
      error: (err) => {
        console.error('Error cargando pedidos del cliente:', err);
        this.cargandoPedidos.set(false);
      }
    });
  }

  verDetallePedido(pedidoId: string): void {
    this.cargandoPedidoDetalle.set(true);
    this.clienteAuthService.obtenerDetallePedido(pedidoId, this.slugActual()).subscribe({
      next: (detalle) => {
        this.pedidoSeleccionado.set(detalle);
        this.cargandoPedidoDetalle.set(false);
      },
      error: (err) => {
        console.error('Error cargando detalle del pedido:', err);
        this.cargandoPedidoDetalle.set(false);
      }
    });
  }

  cerrarDetallePedido(): void {
    this.pedidoSeleccionado.set(null);
  }

  abrirMisTickets(): void {
    this.menuCuentaAbierto.set(false);
    this.modalTicketsAbierto.set(true);
    this.cargarMisTickets();
  }

  cargarMisTickets(): void {
    this.cargandoTickets.set(true);
    this.clienteAuthService.listarTickets(this.slugActual()).subscribe({
      next: (tickets) => {
        this.misTickets.set(tickets || []);
        this.cargandoTickets.set(false);
      },
      error: (err) => {
        console.error('Error al cargar tickets del cliente:', err);
        this.cargandoTickets.set(false);
      }
    });
  }

  abrirModalReclamo(ordenDefault?: string): void {
    this.ticketGenerado.set(null);
    this.reclamoError.set(null);
    const cliente = this.clienteAuthService.currentCliente();
    this.reclamoNombre.set(cliente?.nombre || '');
    this.reclamoEmail.set(cliente?.email || '');
    this.reclamoTelefono.set(cliente?.telefono || '');
    this.reclamoOrden.set(ordenDefault || '');
    this.reclamoMotivo.set('Demora en entrega');
    this.reclamoOtroMotivo.set('');
    this.reclamoDescripcion.set('');
    this.isModalReclamoOpen.set(true);
  }

  cerrarModalReclamo(): void {
    const habiaTicket = this.ticketGenerado() !== null;
    this.isModalReclamoOpen.set(false);
    this.ticketGenerado.set(null);
    this.reclamoError.set(null);
    if (habiaTicket) {
      this.cargarMisTickets();
    }
  }

  enviarReclamoTicket(): void {
    if (!this.reclamoNombre().trim()) {
      this.reclamoError.set('El nombre completo es obligatorio.');
      return;
    }
    if (!this.reclamoEmail().trim() || !this.reclamoEmail().includes('@')) {
      this.reclamoError.set('Ingresa un correo electrónico válido.');
      return;
    }
    const motivoFinal = this.reclamoMotivo() === 'Otro'
      ? (this.reclamoOtroMotivo().trim() || 'Otro reclamo')
      : this.reclamoMotivo();

    if (!this.reclamoDescripcion().trim()) {
      this.reclamoError.set('Por favor describe el inconveniente presentado.');
      return;
    }

    this.enviandoReclamo.set(true);
    this.reclamoError.set(null);

    const payload = {
      numeroPedido: this.reclamoOrden().trim() || undefined,
      nombreContacto: this.reclamoNombre().trim(),
      emailContacto: this.reclamoEmail().trim(),
      telefonoContacto: this.reclamoTelefono().trim() || undefined,
      asunto: motivoFinal,
      descripcion: this.reclamoDescripcion().trim()
    };

    this.clienteAuthService.crearTicket(payload, this.slugActual()).subscribe({
      next: (ticket) => {
        this.enviandoReclamo.set(false);
        this.ticketGenerado.set(ticket);
        this.cargarMisTickets();
      },
      error: (err) => {
        this.enviandoReclamo.set(false);
        this.reclamoError.set(err.error?.detail || err.error?.message || 'Error al registrar tu ticket. Intenta nuevamente.');
      }
    });
  }

  getTicketEstadoLabel(estado: string): string {
    switch (estado?.toUpperCase()) {
      case 'ABIERTO':
        return 'Abierto';
      case 'EN_PROCESO':
        return 'En Proceso';
      case 'RESUELTO':
        return 'Resuelto';
      case 'CERRADO':
        return 'Cerrado';
      default:
        return estado;
    }
  }

  getTicketEstadoClase(estado: string): string {
    switch (estado?.toUpperCase()) {
      case 'ABIERTO':
        return 'bg-amber-100 text-amber-800 border-amber-200';
      case 'EN_PROCESO':
        return 'bg-blue-100 text-blue-800 border-blue-200';
      case 'RESUELTO':
        return 'bg-emerald-100 text-emerald-800 border-emerald-200';
      case 'CERRADO':
        return 'bg-slate-100 text-slate-800 border-slate-200';
      default:
        return 'bg-slate-100 text-slate-800 border-slate-200';
    }
  }

  getEstadoBadgeClase(estado: string): string {
    switch (estado?.toUpperCase()) {
      case 'PENDIENTE':
        return 'bg-amber-100 text-amber-800 border-amber-200';
      case 'PAGADO':
        return 'bg-blue-100 text-blue-800 border-blue-200';
      case 'EN_PREPARACION':
        return 'bg-purple-100 text-purple-800 border-purple-200';
      case 'ENTREGADO':
        return 'bg-emerald-100 text-emerald-800 border-emerald-200';
      case 'CANCELADO':
        return 'bg-rose-100 text-rose-800 border-rose-200';
      default:
        return 'bg-slate-100 text-slate-800 border-slate-200';
    }
  }

  getEstadoLabel(estado: string): string {
    switch (estado?.toUpperCase()) {
      case 'PENDIENTE':
        return 'Pendiente';
      case 'PAGADO':
        return 'Pagado';
      case 'EN_PREPARACION':
        return 'En preparación';
      case 'ENTREGADO':
        return 'Entregado';
      case 'CANCELADO':
        return 'Cancelado';
      default:
        return estado;
    }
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
