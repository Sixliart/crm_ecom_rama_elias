import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { TiendaService } from '../../../core/services/tienda.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { RastreoPedidoPublico, TenantPublicInfo } from '../../../core/models/tienda.models';

@Component({
  selector: 'app-rastreo-pedido',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, TenantCurrencyPipe],
  template: `
    <div class="min-h-screen bg-slate-50 text-slate-800 flex flex-col font-sans" [style.--primary-color]="colorPrimario()">
      <!-- ─── HEADER / BRAND BAR ────────────────────────────────────────── -->
      <header class="sticky top-0 z-40 bg-white/95 backdrop-blur-md border-b border-slate-200 shadow-xs">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-20 flex items-center justify-between">
          <!-- Logo & Brand Info -->
          <a [routerLink]="['/tienda', slug()]" class="flex items-center space-x-3 cursor-pointer group">
            @if (infoTenant()?.logoUrl) {
              <img
                [src]="infoTenant()!.logoUrl"
                [alt]="infoTenant()?.nombreComercial || 'Logo'"
                class="w-11 h-11 rounded-xl object-contain shadow-xs border border-slate-100 bg-white p-1"
              />
            } @else {
              <div
                class="w-11 h-11 rounded-xl flex items-center justify-center text-white font-bold text-lg shadow-xs transition-colors"
                [style.backgroundColor]="colorPrimario()"
              >
                {{ getIniciales(infoTenant()?.nombreComercial) }}
              </div>
            }
            <div>
              <h1 class="text-xl font-bold bg-gradient-to-r from-slate-900 to-slate-800 bg-clip-text text-transparent leading-none">
                {{ infoTenant()?.nombreComercial || 'Portal de Rastreo' }}
              </h1>
              <p class="text-xs text-slate-500 font-medium mt-1 flex items-center space-x-1">
                <span class="inline-block w-2 h-2 rounded-full bg-blue-500"></span>
                <span>Trazabilidad de Envíos • {{ slug() }}</span>
              </p>
            </div>
          </a>

          <!-- Botón Volver a la Tienda -->
          <a
            [routerLink]="['/tienda', slug()]"
            class="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 text-xs font-semibold shadow-xs transition">
            <svg class="w-4 h-4 text-slate-500" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
              <path stroke-linecap="round" stroke-linejoin="round" d="M10.5 19.5L3 12m0 0l7.5-7.5M3 12h18" />
            </svg>
            <span>Volver a la Tienda</span>
          </a>
        </div>
      </header>

      <!-- ─── CUERPO PRINCIPAL ─────────────────────────────────────────── -->
      <main class="flex-1 max-w-4xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-8">

        <!-- Banner de Encabezado y Buscador -->
        <div class="rounded-3xl bg-gradient-to-br from-slate-900 via-slate-800 to-blue-950 p-6 sm:p-10 text-white shadow-xl relative overflow-hidden">
          <div class="absolute inset-0 opacity-10 bg-[radial-gradient(#38bdf8_1px,transparent_1px)] [background-size:16px_16px]"></div>
          
          <div class="relative z-10 max-w-2xl">
            <span class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-blue-500/20 border border-blue-400/30 text-blue-200 text-xs font-semibold mb-3">
              <svg class="w-3.5 h-3.5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                <path stroke-linecap="round" stroke-linejoin="round" d="M8.25 18.75a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h6m-9 0H3.375a1.125 1.125 0 01-1.125-1.125V14.25m17.25 4.5a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h1.125c.621 0 1.129-.504 1.09-1.124a17.902 17.902 0 00-3.213-9.193 2.056 2.056 0 00-1.58-.86H14.25M16.5 18.75h-2.25m0-11.25V3.75m0 3.75a2.25 2.25 0 01-2.25 2.25H9M14.25 3.75h-4.5A2.25 2.25 0 007.5 6v1.5" />
              </svg>
              <span>Consulta Pública de Rastreo</span>
            </span>
            <h2 class="text-2xl sm:text-3xl font-extrabold tracking-tight">
              Rastrea el Estado de tu Pedido
            </h2>
            <p class="mt-2 text-slate-300 text-xs sm:text-sm leading-relaxed">
              Ingresa el código o número de orden entregado al finalizar tu compra para conocer en tiempo real la preparación y despacho de tu paquete.
            </p>
          </div>

          <!-- Formulario de Búsqueda -->
          <div class="relative z-10 mt-6 grid grid-cols-1 sm:grid-cols-12 gap-3 max-w-2xl">
            <div class="sm:col-span-7">
              <label class="block text-[10px] font-bold uppercase tracking-wider text-slate-300 mb-1">
                N° de Orden / Pedido *
              </label>
              <div class="relative">
                <span class="absolute inset-y-0 left-0 pl-3 flex items-center text-slate-400 pointer-events-none">
                  <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M21 21l-5.197-5.197m0 0A7.5 7.5 0 105.196 5.196a7.5 7.5 0 0010.607 10.607z" />
                  </svg>
                </span>
                <input
                  type="text"
                  [(ngModel)]="codigoOrden"
                  (keyup.enter)="consultarRastreo()"
                  placeholder="Ej: PED-2026-001"
                  class="w-full pl-9 pr-3 py-2.5 bg-white/10 text-white placeholder-slate-400 rounded-xl border border-white/20 focus:outline-none focus:ring-2 focus:ring-blue-400 text-xs font-mono"
                />
              </div>
            </div>

            <div class="sm:col-span-5 flex items-end">
              <button
                type="button"
                (click)="consultarRastreo()"
                [disabled]="cargando() || !codigoOrden().trim()"
                class="w-full inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 active:bg-blue-800 text-white font-semibold text-xs shadow-md transition disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer">
                @if (cargando()) {
                  <svg class="animate-spin h-4 w-4 text-white" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v8H4z"></path>
                  </svg>
                  <span>Buscando...</span>
                } @else {
                  <svg class="w-4 h-4 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M21 21l-5.197-5.197m0 0A7.5 7.5 0 105.196 5.196a7.5 7.5 0 0010.607 10.607z" />
                  </svg>
                  <span>Rastrear Pedido</span>
                }
              </button>
            </div>
          </div>
        </div>

        <!-- Banner de Error 404 o Not Found -->
        @if (errorMensaje()) {
          <div class="rounded-2xl border border-rose-200 bg-rose-50/80 p-5 text-rose-800 text-xs shadow-xs flex items-start gap-3 animate-fade-in">
            <div class="p-2 rounded-xl bg-rose-100 text-rose-600 shrink-0">
              <svg class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                <path stroke-linecap="round" stroke-linejoin="round" d="M12 9v3.75m9-.75a9 9 0 11-18 0 9 9 0 0118 0zm-9 3.75h.008v.008H12v-.008z" />
              </svg>
            </div>
            <div>
              <h4 class="font-bold text-rose-900 text-sm">Orden no encontrada</h4>
              <p class="mt-0.5 text-rose-700 leading-relaxed">{{ errorMensaje() }}</p>
              <p class="mt-2 text-[11px] text-rose-600">Verifica que el código corresponda exactamente a la tienda oficial <strong>{{ infoTenant()?.nombreComercial || slug() }}</strong>.</p>
            </div>
          </div>
        }

        <!-- ─── RESULTADO DEL RASTREO ──────────────────────────────────── -->
        @if (resultadoRastreo(); as pedido) {
          <div class="rounded-3xl bg-white border border-slate-200 shadow-xl overflow-hidden space-y-6 p-6 sm:p-8 animate-fade-in">
            
            <!-- Encabezado de la Orden -->
            <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-100 pb-6">
              <div>
                <div class="flex items-center gap-3">
                  <h3 class="text-xl font-extrabold text-slate-900 tracking-tight">
                    Orden {{ pedido.numeroPedido }}
                  </h3>
                  <span 
                    class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold border"
                    [ngClass]="obtenerBadgeEstadoPedido(pedido.estadoPedido, pedido.estadoEnvio)">
                    <span class="w-2 h-2 rounded-full" [ngClass]="obtenerPuntoEstado(pedido.estadoPedido, pedido.estadoEnvio)"></span>
                    {{ pedido.estadoEnvio === 'ENTREGADO' ? 'ENTREGADO' : (pedido.estadoPedido === 'CANCELADO' ? 'CANCELADO' : pedido.estadoEnvio) }}
                  </span>
                </div>
                <p class="text-xs text-slate-500 mt-1">
                  Registrada el {{ pedido.fechaCreacion | date:'dd/MM/yyyy HH:mm' }}
                </p>
              </div>

              <div class="flex items-center gap-2">
                <span class="text-xs text-slate-500 font-medium">Modalidad:</span>
                <span class="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-slate-100 text-slate-700 text-xs font-bold border border-slate-200">
                  @if (pedido.modalidadEntrega === 'DELIVERY_DOMICILIO') {
                    <svg class="w-3.5 h-3.5 text-blue-600" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                      <path stroke-linecap="round" stroke-linejoin="round" d="M8.25 18.75a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h6m-9 0H3.375a1.125 1.125 0 01-1.125-1.125V14.25m17.25 4.5a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h1.125c.621 0 1.129-.504 1.09-1.124a17.902 17.902 0 00-3.213-9.193 2.056 2.056 0 00-1.58-.86H14.25M16.5 18.75h-2.25m0-11.25V3.75m0 3.75a2.25 2.25 0 01-2.25 2.25H9M14.25 3.75h-4.5A2.25 2.25 0 007.5 6v1.5" />
                    </svg>
                    <span>Delivery a Domicilio</span>
                  } @else {
                    <svg class="w-3.5 h-3.5 text-emerald-600" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                      <path stroke-linecap="round" stroke-linejoin="round" d="M13.5 21v-7.5a.75.75 0 01.75-.75h3a.75.75 0 01.75.75V21m-4.5 0H2.25A2.25 2.25 0 010 18.75V10.5m18 10.5h3.75A2.25 2.25 0 0024 18.75V10.5M12 3l12 7.5H0L12 3z" />
                    </svg>
                    <span>Retiro en Sucursal</span>
                  }
                </span>
              </div>
            </div>

            <!-- Stepper Visual Horizontal del Estado (4 Pasos) -->
            @if (!['CANCELADO', 'CANCELADO_EXPIRADO'].includes(pedido.estadoPedido)) {
              <div class="py-4 px-2">
                <div class="relative flex items-center justify-between">
                  <!-- Barra base de fondo -->
                  <div class="absolute left-6 right-6 top-1/2 -translate-y-1/2 h-1 bg-slate-100 z-0"></div>
                  <!-- Barra de avance dinámica -->
                  <div 
                    class="absolute left-6 top-1/2 -translate-y-1/2 h-1 bg-blue-600 transition-all duration-500 z-0"
                    [style.width]="calcularProgresoStepper(pedido.estadoEnvio)">
                  </div>

                  <!-- Paso 1: Orden Confirmada -->
                  <div class="relative z-10 flex flex-col items-center">
                    <div class="w-9 h-9 rounded-full flex items-center justify-center text-xs font-bold bg-blue-600 text-white ring-4 ring-blue-100 shadow-sm">
                      <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5">
                        <path stroke-linecap="round" stroke-linejoin="round" d="M4.5 12.75l6 6 9-13.5" />
                      </svg>
                    </div>
                    <span class="text-xs font-bold text-blue-800 mt-2 text-center">
                      Orden Confirmada
                    </span>
                  </div>

                  <!-- Paso 2: En Preparación -->
                  <div class="relative z-10 flex flex-col items-center">
                    <div 
                      class="w-9 h-9 rounded-full flex items-center justify-center text-xs font-bold transition shadow-sm"
                      [ngClass]="esPasoStepperActivo(pedido.estadoEnvio, 2) ? 'bg-blue-600 text-white ring-4 ring-blue-100' : 'bg-slate-100 text-slate-400'">
                      @if (esPasoStepperActivo(pedido.estadoEnvio, 3)) {
                        <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5">
                          <path stroke-linecap="round" stroke-linejoin="round" d="M4.5 12.75l6 6 9-13.5" />
                        </svg>
                      } @else {
                        <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                          <path stroke-linecap="round" stroke-linejoin="round" d="M20.25 7.5l-.625 10.632a2.25 2.25 0 01-2.247 2.118H6.622a2.25 2.25 0 01-2.247-2.118L3.75 7.5M10 11.25h4M3.375 7.5h17.25c.621 0 1.125-.504 1.125-1.125v-1.5c0-.621-.504-1.125-1.125-1.125H3.375c-.621 0-1.125.504-1.125 1.125v1.5c0 .621.504 1.125 1.125 1.125z" />
                        </svg>
                      }
                    </div>
                    <span class="text-xs font-bold mt-2 text-center" [ngClass]="esPasoStepperActivo(pedido.estadoEnvio, 2) ? 'text-blue-800' : 'text-slate-400'">
                      En Preparación
                    </span>
                  </div>

                  <!-- Paso 3: En Camino -->
                  <div class="relative z-10 flex flex-col items-center">
                    <div 
                      class="w-9 h-9 rounded-full flex items-center justify-center text-xs font-bold transition shadow-sm"
                      [ngClass]="esPasoStepperActivo(pedido.estadoEnvio, 3) ? 'bg-blue-600 text-white ring-4 ring-blue-100' : 'bg-slate-100 text-slate-400'">
                      @if (esPasoStepperActivo(pedido.estadoEnvio, 4)) {
                        <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5">
                          <path stroke-linecap="round" stroke-linejoin="round" d="M4.5 12.75l6 6 9-13.5" />
                        </svg>
                      } @else {
                        <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                          <path stroke-linecap="round" stroke-linejoin="round" d="M8.25 18.75a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h6m-9 0H3.375a1.125 1.125 0 01-1.125-1.125V14.25m17.25 4.5a1.5 1.5 0 01-3 0m3 0a1.5 1.5 0 00-3 0m3 0h1.125c.621 0 1.129-.504 1.09-1.124a17.902 17.902 0 00-3.213-9.193 2.056 2.056 0 00-1.58-.86H14.25M16.5 18.75h-2.25m0-11.25V3.75m0 3.75a2.25 2.25 0 01-2.25 2.25H9M14.25 3.75h-4.5A2.25 2.25 0 007.5 6v1.5" />
                        </svg>
                      }
                    </div>
                    <span class="text-xs font-bold mt-2 text-center" [ngClass]="esPasoStepperActivo(pedido.estadoEnvio, 3) ? 'text-blue-800' : 'text-slate-400'">
                      En Camino
                    </span>
                  </div>

                  <!-- Paso 4: Entregado -->
                  <div class="relative z-10 flex flex-col items-center">
                    <div 
                      class="w-9 h-9 rounded-full flex items-center justify-center text-xs font-bold transition shadow-sm"
                      [ngClass]="esPasoStepperActivo(pedido.estadoEnvio, 4) ? 'bg-emerald-600 text-white ring-4 ring-emerald-100' : 'bg-slate-100 text-slate-400'">
                      <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5">
                        <path stroke-linecap="round" stroke-linejoin="round" d="M4.5 12.75l6 6 9-13.5" />
                      </svg>
                    </div>
                    <span class="text-xs font-bold mt-2 text-center" [ngClass]="esPasoStepperActivo(pedido.estadoEnvio, 4) ? 'text-emerald-700' : 'text-slate-400'">
                      Entregado
                    </span>
                  </div>
                </div>
              </div>
            } @else {
              <div class="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-xs text-rose-700 flex items-center gap-2.5">
                <svg class="w-4 h-4 text-rose-500 shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 9v3.75m9-.75a9 9 0 11-18 0 9 9 0 0118 0zm-9 3.75h.008v.008H12v-.008z" />
                </svg>
                <span>Esta orden se encuentra cancelada. Los importes o reservas asociadas han sido cancelados.</span>
              </div>
            }

            <!-- Tarjeta de Logística & Courier -->
            <div class="grid grid-cols-1 sm:grid-cols-3 gap-4 bg-slate-50 rounded-2xl p-4 border border-slate-200 text-xs">
              <div>
                <span class="text-[10px] font-bold text-slate-400 uppercase tracking-wider">Transportista / Courier</span>
                <p class="font-bold text-slate-800 text-sm mt-0.5">
                  {{ pedido.transportista || (pedido.modalidadEntrega === 'RETIRO_SUCURSAL' ? 'No aplica (Retiro en tienda)' : 'Asignando Courier') }}
                </p>
              </div>

              <div>
                <span class="text-[10px] font-bold text-slate-400 uppercase tracking-wider">N° Guía / Tracking</span>
                <p class="font-mono font-bold text-slate-800 text-sm mt-0.5">
                  {{ pedido.numeroGuia || 'Pendiente de emisión' }}
                </p>
              </div>

              <div>
                <span class="text-[10px] font-bold text-slate-400 uppercase tracking-wider">Punto de Despacho / Retiro</span>
                <p class="font-bold text-slate-800 text-sm mt-0.5">
                  {{ pedido.sucursalRetiroNombre || 'Almacén Central' }}
                </p>
              </div>
            </div>

            <!-- Resumen de Artículos de la Orden -->
            <div class="space-y-3">
              <h4 class="text-xs font-bold text-slate-900 uppercase tracking-wider">
                Artículos Comprados
              </h4>

              <div class="overflow-hidden rounded-2xl border border-slate-200">
                <table class="w-full text-left text-xs">
                  <thead class="bg-slate-50 border-b border-slate-200 text-[10px] font-semibold text-slate-500 uppercase tracking-wider">
                    <tr>
                      <th scope="col" class="py-3 px-4">Producto</th>
                      <th scope="col" class="py-3 px-4 text-center">Cant.</th>
                      <th scope="col" class="py-3 px-4 text-right">Subtotal</th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-slate-100">
                    @for (item of pedido.items; track $index) {
                      <tr>
                        <td class="py-3 px-4">
                          <p class="font-bold text-slate-900">{{ item.productoNombre }}</p>
                          @if (item.varianteNombre) {
                            <p class="text-[11px] text-slate-500">{{ item.varianteNombre }}</p>
                          }
                        </td>
                        <td class="py-3 px-4 text-center font-semibold text-slate-700">
                          {{ item.cantidad }}
                        </td>
                        <td class="py-3 px-4 text-right font-bold text-slate-900">
                          {{ item.subtotal | tenantCurrency }}
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>

              <!-- Total General -->
              <div class="flex justify-end pt-2">
                <div class="w-64 space-y-1 text-right">
                  <span class="text-xs text-slate-500 block">Total de la Orden:</span>
                  <span class="text-xl font-black text-blue-700 block">
                    {{ pedido.total | tenantCurrency }}
                  </span>
                </div>
              </div>
            </div>

            <!-- ─── CONTENEDOR ESTRUCTURADO PARA PASO 5 (RECLAMOS / POSTVENTA) ─── -->
            <div id="seccion-postventa-reclamo" class="mt-6 pt-5 border-t border-slate-100 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-slate-500">
              <div class="flex items-center gap-2">
                <svg class="w-4 h-4 text-slate-400 shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                  <path stroke-linecap="round" stroke-linejoin="round" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
                <span>¿Tienes algún inconveniente con el despacho o tu pedido?</span>
              </div>

              <!-- Slot reservado para botón interactivo de Reclamo / Reportar Problema en Paso 5 -->
              <div id="slot-accion-reclamo" class="shrink-0">
                <span class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-200 bg-slate-50 text-slate-600 font-medium text-[11px]">
                  <svg class="w-3.5 h-3.5 text-slate-400" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M9 12.75L11.25 15 15 9.75m-3-7.036A11.959 11.959 0 013.598 6 11.99 11.99 0 003 9.749c0 5.592 3.824 10.29 9 11.623 5.176-1.332 9-6.03 9-11.622 0-1.31-.21-2.571-.598-3.751h-.152c-3.196 0-6.1-1.248-8.25-3.285z" />
                  </svg>
                  <span>Soporte Oficial Tienda</span>
                </span>
              </div>
            </div>

          </div>
        }

      </main>

      <!-- ─── FOOTER ───────────────────────────────────────────────────── -->
      <footer class="mt-auto border-t border-slate-200 bg-white py-6 text-center text-xs text-slate-500">
        <div class="max-w-7xl mx-auto px-4">
          <p>© 2026 {{ infoTenant()?.nombreComercial || 'E-Commerce SaaS' }}. Todos los derechos reservados.</p>
        </div>
      </footer>
    </div>
  `
})
export class RastreoPedidoComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  protected readonly tiendaService = inject(TiendaService);
  protected readonly brandingService = inject(TenantBrandingService);

  readonly slug = signal<string>('acmecorp');
  readonly codigoOrden = signal<string>('');
  readonly emailConsulta = signal<string>('');
  readonly cargando = signal<boolean>(false);
  readonly errorMensaje = signal<string | null>(null);
  readonly resultadoRastreo = signal<RastreoPedidoPublico | null>(null);

  readonly infoTenant = computed(() => this.tiendaService.infoTenant());
  readonly colorPrimario = computed(() => this.infoTenant()?.colorPrimario || '#2563eb');

  ngOnInit(): void {
    // 1. Resolver slug desde la ruta activa
    this.route.paramMap.subscribe(params => {
      const slugParam = params.get('slug');
      if (slugParam && slugParam.trim()) {
        const cleanSlug = slugParam.trim().toLowerCase();
        this.slug.set(cleanSlug);
        this.tiendaService.setTenantSlug(cleanSlug);
        this.tiendaService.cargarInfoTenant(cleanSlug).subscribe();
      }
    });

    // 2. Precargar orden si llega como queryParam (?orden=... o ?numeroPedido=...)
    this.route.queryParamMap.subscribe(queryParams => {
      const ordenParam = queryParams.get('orden') || queryParams.get('numeroPedido');
      if (ordenParam && ordenParam.trim()) {
        this.codigoOrden.set(ordenParam.trim());
        this.consultarRastreo();
      }
    });
  }

  consultarRastreo(): void {
    const orden = this.codigoOrden().trim();
    if (!orden) return;

    this.cargando.set(true);
    this.errorMensaje.set(null);
    this.resultadoRastreo.set(null);

    this.tiendaService.obtenerRastreo(this.slug(), orden, this.emailConsulta().trim()).subscribe({
      next: (resultado) => {
        this.resultadoRastreo.set(resultado);
        this.cargando.set(false);
      },
      error: (err) => {
        this.cargando.set(false);
        const mensaje = err?.error?.message || err?.error?.detail || 'No encontramos ninguna orden con ese código en esta tienda.';
        this.errorMensaje.set(mensaje);
      }
    });
  }

  calcularProgresoStepper(estadoEnvio: string | undefined): string {
    const est = (estadoEnvio || 'PREPARACION').toUpperCase();
    if (est === 'ENTREGADO') return 'calc(100% - 3rem)';
    if (est === 'EN_CAMINO') return '66%';
    if (est === 'PREPARACION') return '33%';
    return '0%';
  }

  esPasoStepperActivo(estadoEnvio: string | undefined, paso: number): boolean {
    const est = (estadoEnvio || 'PREPARACION').toUpperCase();
    if (paso === 1) return true; // Siempre confirmada
    if (paso === 2) return ['PREPARACION', 'EN_CAMINO', 'ENTREGADO'].includes(est);
    if (paso === 3) return ['EN_CAMINO', 'ENTREGADO'].includes(est);
    if (paso === 4) return est === 'ENTREGADO';
    return false;
  }

  obtenerBadgeEstadoPedido(estadoPedido: string, estadoEnvio: string): string {
    if (['CANCELADO', 'CANCELADO_EXPIRADO'].includes(estadoPedido)) {
      return 'bg-rose-50 text-rose-700 border-rose-200';
    }
    if (estadoEnvio === 'ENTREGADO') {
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    }
    if (estadoEnvio === 'EN_CAMINO') {
      return 'bg-blue-50 text-blue-700 border-blue-200';
    }
    return 'bg-amber-50 text-amber-700 border-amber-200';
  }

  obtenerPuntoEstado(estadoPedido: string, estadoEnvio: string): string {
    if (['CANCELADO', 'CANCELADO_EXPIRADO'].includes(estadoPedido)) {
      return 'bg-rose-500';
    }
    if (estadoEnvio === 'ENTREGADO') {
      return 'bg-emerald-500';
    }
    if (estadoEnvio === 'EN_CAMINO') {
      return 'bg-blue-500';
    }
    return 'bg-amber-500';
  }

  getIniciales(nombre: string | undefined): string {
    if (!nombre) return 'SA';
    return nombre
      .split(' ')
      .map(p => p[0])
      .slice(0, 2)
      .join('')
      .toUpperCase();
  }
}

