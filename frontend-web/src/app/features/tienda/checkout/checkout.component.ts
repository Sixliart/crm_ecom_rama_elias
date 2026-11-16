import { Component, OnInit, OnDestroy, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule, FormBuilder, Validators, FormGroup } from '@angular/forms';
import { Router, RouterModule, ActivatedRoute } from '@angular/router';
import { TiendaService } from '../../../core/services/tienda.service';
import { ClienteAuthService } from '../../../core/services/cliente-auth.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { CheckoutRequest, CheckoutResponse, MetodoPago, ModalidadEnvio } from '../../../core/models/tienda.models';

@Component({
  selector: 'app-checkout-tienda',
  standalone: true,
  imports: [CommonModule, FormsModule, ReactiveFormsModule, RouterModule, TenantCurrencyPipe],
  template: `
    <div class="min-h-screen bg-slate-50 text-slate-800 flex flex-col font-sans" [style.--primary-color]="colorPrimario()">
      <!-- ─── HEADER ──────────────────────────────────────────────────────── -->
      <header class="bg-white border-b border-slate-200 shadow-xs">
        <div class="max-w-5xl mx-auto px-4 sm:px-6 h-18 flex items-center justify-between">
          <div class="flex items-center space-x-3 cursor-pointer" [routerLink]="['/tienda', slugActual()]">
            @if (infoTenant()?.logoUrl) {
              <img
                [src]="infoTenant()!.logoUrl"
                [alt]="infoTenant()?.nombreComercial || 'Logo'"
                class="w-10 h-10 rounded-xl object-contain shadow-xs border border-slate-100 bg-white p-1"
              />
            } @else {
              <div
                class="w-10 h-10 rounded-xl flex items-center justify-center text-white font-bold text-base shadow-sm"
                [style.backgroundColor]="colorPrimario()"
              >
                🛍️
              </div>
            }
            <div>
              <h1 class="text-lg font-bold text-slate-900 leading-none">
                {{ infoTenant()?.nombreComercial || tienda()?.nombreComercial || 'E-Commerce SaaS' }}
              </h1>
              <p class="text-[11px] text-slate-500 font-medium mt-0.5">Checkout Transaccional Seguro • {{ slugActual() }}</p>
            </div>
          </div>

          <button
            [routerLink]="['/tienda', slugActual()]"
            class="text-xs font-semibold text-slate-600 hover:text-slate-900 flex items-center space-x-1 cursor-pointer transition"
          >
            <span>←</span>
            <span>Volver al Catálogo</span>
          </button>
        </div>
      </header>

      <!-- ─── STEPPER BAR ────────────────────────────────────────────────── -->
      <div class="bg-white border-b border-slate-200">
        <div class="max-w-5xl mx-auto px-4 py-3 flex items-center justify-between text-xs font-semibold">
          <div class="flex items-center space-x-2" [style.color]="pasoActual() >= 1 ? colorPrimario() : '#94a3b8'">
            <span
              class="w-6 h-6 rounded-full flex items-center justify-center text-xs"
              [style.backgroundColor]="pasoActual() >= 1 ? colorPrimario() : '#e2e8f0'"
              [class]="pasoActual() >= 1 ? 'text-white font-bold' : 'text-slate-600'"
            >1</span>
            <span [class.font-bold]="pasoActual() >= 1">Despacho</span>
          </div>
          <div
            class="flex-1 h-0.5 mx-3"
            [style.backgroundColor]="pasoActual() >= 2 ? colorPrimario() : '#e2e8f0'"
          ></div>

          <div class="flex items-center space-x-2" [style.color]="pasoActual() >= 2 ? colorPrimario() : '#94a3b8'">
            <span
              class="w-6 h-6 rounded-full flex items-center justify-center text-xs"
              [style.backgroundColor]="pasoActual() >= 2 ? colorPrimario() : '#e2e8f0'"
              [class]="pasoActual() >= 2 ? 'text-white font-bold' : 'text-slate-600'"
            >2</span>
            <span [class.font-bold]="pasoActual() >= 2">Método de Pago</span>
          </div>
          <div
            class="flex-1 h-0.5 mx-3"
            [style.backgroundColor]="pasoActual() >= 3 ? colorPrimario() : '#e2e8f0'"
          ></div>

          <div class="flex items-center space-x-2" [style.color]="pasoActual() >= 3 ? colorPrimario() : '#94a3b8'">
            <span
              class="w-6 h-6 rounded-full flex items-center justify-center text-xs"
              [style.backgroundColor]="pasoActual() >= 3 ? colorPrimario() : '#e2e8f0'"
              [class]="pasoActual() >= 3 ? 'text-white font-bold' : 'text-slate-600'"
            >3</span>
            <span [class.font-bold]="pasoActual() >= 3">Reserva & Pago</span>
          </div>
        </div>
      </div>

      <!-- ─── ERROR ALERT ────────────────────────────────────────────────── -->
      @if (alertaError()) {
        <div class="max-w-5xl mx-auto px-4 mt-6 w-full">
          <div class="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm flex items-start justify-between shadow-xs">
            <div class="flex items-center space-x-2">
              <span class="text-rose-600 text-lg">⚠️</span>
              <span>{{ alertaError() }}</span>
            </div>
            <button (click)="alertaError.set(null)" class="text-rose-500 hover:text-rose-700 font-bold ml-4">✕</button>
          </div>
        </div>
      }

      <!-- ─── CONTENIDO PRINCIPAL POR PASOS ──────────────────────────────── -->
      <main class="max-w-5xl mx-auto px-4 sm:px-6 py-8 flex-1 w-full">
        <!-- ═════════════════════════════════════════════════════════════════ -->
        <!-- PASO 1: DATOS DE CONTACTO & DESPACHO                               -->
        <!-- ═════════════════════════════════════════════════════════════════ -->
        @if (pasoActual() === 1) {
          <div class="grid grid-cols-1 lg:grid-cols-3 gap-8">
            <!-- Formulario -->
            <div class="lg:col-span-2 space-y-6">
              <div class="bg-white p-6 rounded-2xl border border-slate-200 shadow-xs">
                <h2 class="text-base font-bold text-slate-900 mb-4 flex items-center space-x-2">
                  <span>👤</span>
                  <span>Datos del Comprador</span>
                </h2>

                <form [formGroup]="datosCompradorForm">
                  <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div class="sm:col-span-2">
                      <label class="block text-xs font-semibold text-slate-700 mb-1">
                        Nombre Completo <span class="text-rose-500 font-bold">*</span>
                      </label>
                      <input
                        type="text"
                        formControlName="nombreCompleto"
                        placeholder="Ej. Carlos Morales"
                        class="w-full text-xs px-3.5 py-2.5 rounded-xl border focus:outline-none focus:ring-2 transition"
                        [ngClass]="datosCompradorForm.get('nombreCompleto')?.invalid && datosCompradorForm.get('nombreCompleto')?.touched ? 'border-rose-400 bg-rose-50/20 focus:ring-rose-500' : 'border-slate-200 bg-white focus:ring-indigo-500'"
                      />
                      @if (datosCompradorForm.get('nombreCompleto')?.invalid && datosCompradorForm.get('nombreCompleto')?.touched) {
                        <div class="text-[11px] text-rose-500 mt-1 flex items-center space-x-1">
                          <span>⚠️</span>
                          @if (datosCompradorForm.get('nombreCompleto')?.errors?.['required']) {
                            <span>El nombre completo es obligatorio.</span>
                          } @else if (datosCompradorForm.get('nombreCompleto')?.errors?.['minlength']) {
                            <span>El nombre debe tener al menos 3 caracteres.</span>
                          }
                        </div>
                      }
                    </div>

                    <div>
                      <label class="block text-xs font-semibold text-slate-700 mb-1">
                        Correo Electrónico <span class="text-rose-500 font-bold">*</span>
                      </label>
                      <input
                        type="email"
                        formControlName="email"
                        placeholder="carlos@ejemplo.com"
                        class="w-full text-xs px-3.5 py-2.5 rounded-xl border focus:outline-none focus:ring-2 transition"
                        [ngClass]="datosCompradorForm.get('email')?.invalid && datosCompradorForm.get('email')?.touched ? 'border-rose-400 bg-rose-50/20 focus:ring-rose-500' : 'border-slate-200 bg-white focus:ring-indigo-500'"
                      />
                      @if (datosCompradorForm.get('email')?.invalid && datosCompradorForm.get('email')?.touched) {
                        <div class="text-[11px] text-rose-500 mt-1 flex items-center space-x-1">
                          <span>⚠️</span>
                          @if (datosCompradorForm.get('email')?.errors?.['required']) {
                            <span>El correo electrónico es obligatorio.</span>
                          } @else if (datosCompradorForm.get('email')?.errors?.['email']) {
                            <span>Ingresa un formato de correo electrónico válido.</span>
                          }
                        </div>
                      }
                    </div>

                    <div>
                      <label class="block text-xs font-semibold text-slate-700 mb-1">
                        Teléfono / WhatsApp <span class="text-rose-500 font-bold">*</span>
                      </label>
                      <input
                        type="tel"
                        formControlName="telefono"
                        placeholder="+591 70001122"
                        class="w-full text-xs px-3.5 py-2.5 rounded-xl border focus:outline-none focus:ring-2 transition"
                        [ngClass]="datosCompradorForm.get('telefono')?.invalid && datosCompradorForm.get('telefono')?.touched ? 'border-rose-400 bg-rose-50/20 focus:ring-rose-500' : 'border-slate-200 bg-white focus:ring-indigo-500'"
                      />
                      @if (datosCompradorForm.get('telefono')?.invalid && datosCompradorForm.get('telefono')?.touched) {
                        <div class="text-[11px] text-rose-500 mt-1 flex items-center space-x-1">
                          <span>⚠️</span>
                          @if (datosCompradorForm.get('telefono')?.errors?.['required']) {
                            <span>El teléfono / WhatsApp es obligatorio.</span>
                          } @else if (datosCompradorForm.get('telefono')?.errors?.['pattern']) {
                            <span>Ingresa un número telefónico válido (entre 7 y 15 dígitos).</span>
                          }
                        </div>
                      }
                    </div>

                    <div>
                      <label class="block text-xs font-semibold text-slate-700 mb-1">CI / NIT Facturación</label>
                      <input
                        type="text"
                        formControlName="ciNit"
                        placeholder="1029384019"
                        class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 bg-white focus:outline-none focus:ring-2"
                        [style.focusRingColor]="colorPrimario()"
                      />
                    </div>
                  </div>
                </form>
              </div>

              <!-- Modalidad de Despacho -->
              <div class="bg-white p-6 rounded-2xl border border-slate-200 shadow-xs">
                <h2 class="text-base font-bold text-slate-900 mb-4 flex items-center space-x-2">
                  <span>🚚</span>
                  <span>Modalidad de Despacho</span>
                </h2>

                <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 mb-4">
                  <!-- Opción Retiro en Sucursal -->
                  <div
                    (click)="setModalidadEnvio('RETIRO_SUCURSAL')"
                    [style.borderColor]="modalidadEnvio() === 'RETIRO_SUCURSAL' ? colorPrimario() : ''"
                    [class]="modalidadEnvio() === 'RETIRO_SUCURSAL' ? 'ring-2 bg-indigo-50/30' : 'border-slate-200 bg-white'"
                    class="p-4 rounded-xl border cursor-pointer transition hover:border-slate-300"
                  >
                    <div class="flex items-center justify-between mb-2">
                      <span class="text-lg">🏬</span>
                      <span class="text-xs font-bold text-emerald-600">GRATIS</span>
                    </div>
                    <h3 class="text-xs font-bold text-slate-900">Retiro en Sucursal</h3>
                    <p class="text-[11px] text-slate-500 mt-1">
                      Retira de inmediato en la sucursal emisora seleccionada.
                    </p>
                  </div>

                  <!-- Opción Delivery -->
                  <div
                    (click)="setModalidadEnvio('DELIVERY_DOMICILIO')"
                    [style.borderColor]="modalidadEnvio() === 'DELIVERY_DOMICILIO' ? colorPrimario() : ''"
                    [class]="modalidadEnvio() === 'DELIVERY_DOMICILIO' ? 'ring-2 bg-indigo-50/30' : 'border-slate-200 bg-white'"
                    class="p-4 rounded-xl border cursor-pointer transition hover:border-slate-300"
                  >
                    <div class="flex items-center justify-between mb-2">
                      <span class="text-lg">🛵</span>
                      <span class="text-xs font-bold" [style.color]="colorPrimario()">+{{ 15 | tenantCurrency }}</span>
                    </div>
                    <h3 class="text-xs font-bold text-slate-900">Envío a Domicilio</h3>
                    <p class="text-[11px] text-slate-500 mt-1">
                      Despacho express a tu dirección con guía de seguimiento.
                    </p>
                  </div>
                </div>

                <!-- Sucursal de Origen / Retiro -->
                <div class="mb-4">
                  <label class="block text-xs font-semibold text-slate-700 mb-1">
                    {{ modalidadEnvio() === 'RETIRO_SUCURSAL' ? 'Sucursal de Retiro en Persona *' : 'Sucursal de Despacho Preferente (Logística Inteligente)' }}
                  </label>
                  <select
                    [(ngModel)]="form.sucursalId"
                    class="w-full text-xs px-3.5 py-2.5 rounded-xl border border-slate-200 bg-white focus:outline-none focus:ring-2"
                    [style.focusRingColor]="colorPrimario()"
                  >
                    @for (suc of listaSucursales(); track suc.id) {
                      <option [ngValue]="suc.id">{{ suc.nombre }} — {{ suc.direccion }}</option>
                    }
                  </select>
                </div>

                <!-- Dirección de Destino si es Delivery -->
                @if (modalidadEnvio() === 'DELIVERY_DOMICILIO') {
                  <div>
                    <label class="block text-xs font-semibold text-slate-700 mb-1">
                      Dirección Completa de Entrega *
                    </label>
                    <textarea
                      [(ngModel)]="form.direccionDestino"
                      rows="2"
                      placeholder="Calle, número de casa/edificio, piso o referencias de entrega..."
                      class="w-full text-xs px-3.5 py-2 rounded-xl border border-slate-200 focus:outline-none focus:ring-2"
                      [style.focusRingColor]="colorPrimario()"
                    ></textarea>
                  </div>
                }
              </div>
            </div>

            <!-- Resumen Lateral -->
            <div>
              <ng-container *ngTemplateOutlet="resumenPedidoTmpl"></ng-container>

              <button
                (click)="avanzarAPaso2()"
                [disabled]="datosCompradorForm.invalid || (modalidadEnvio() === 'DELIVERY_DOMICILIO' && !form.direccionDestino)"
                [style.backgroundColor]="datosCompradorForm.invalid || (modalidadEnvio() === 'DELIVERY_DOMICILIO' && !form.direccionDestino) ? '' : colorPrimario()"
                class="w-full mt-4 py-3.5 text-white font-bold text-xs rounded-xl shadow-md transition active:scale-98 cursor-pointer disabled:bg-slate-200 disabled:text-slate-400 disabled:cursor-not-allowed hover:brightness-110"
              >
                Continuar a Selección de Pago →
              </button>
            </div>
          </div>
        }

        <!-- ═════════════════════════════════════════════════════════════════ -->
        <!-- PASO 2: SELECCIÓN DE MÉTODO DE PAGO                                -->
        <!-- ═════════════════════════════════════════════════════════════════ -->
        @if (pasoActual() === 2) {
          <div class="grid grid-cols-1 lg:grid-cols-3 gap-8">
            <div class="lg:col-span-2 space-y-6">
              <div class="bg-white p-6 rounded-2xl border border-slate-200 shadow-xs">
                <h2 class="text-base font-bold text-slate-900 mb-2 flex items-center space-x-2">
                  <span>💳</span>
                  <span>Selecciona tu Método de Pago</span>
                </h2>
                <p class="text-xs text-slate-500 mb-5">
                  Al confirmar, se bloqueará y reservará tu inventario en la tienda de forma atómica por 15 minutos exactos.
                </p>

                <div class="space-y-3">
                  <!-- QR Simple / BCP / BNB -->
                  <div
                    (click)="setMetodoPago('QR')"
                    [style.borderColor]="metodoPago() === 'QR' ? colorPrimario() : ''"
                    [class]="metodoPago() === 'QR' ? 'ring-2 bg-indigo-50/30' : 'border-slate-200 bg-white'"
                    class="p-4 rounded-xl border cursor-pointer transition flex items-center justify-between hover:border-slate-300"
                  >
                    <div class="flex items-center space-x-3">
                      <div class="w-10 h-10 rounded-xl bg-purple-100 text-purple-700 flex items-center justify-center text-xl font-bold">
                        📱
                      </div>
                      <div>
                        <h4 class="text-xs font-bold text-slate-900">Pago Inmediato con Código QR</h4>
                        <p class="text-[11px] text-slate-500">
                          Compatible con BCP, BNB, Banco Sol, Simple y todas las bancas móviles.
                        </p>
                      </div>
                    </div>
                    <span class="text-xs font-bold" [style.color]="colorPrimario()">Recomendado</span>
                  </div>

                  <!-- Tarjeta Débito / Crédito -->
                  <div
                    (click)="setMetodoPago('TARJETA')"
                    [style.borderColor]="metodoPago() === 'TARJETA' ? colorPrimario() : ''"
                    [class]="metodoPago() === 'TARJETA' ? 'ring-2 bg-indigo-50/30' : 'border-slate-200 bg-white'"
                    class="p-4 rounded-xl border cursor-pointer transition flex items-center justify-between hover:border-slate-300"
                  >
                    <div class="flex items-center space-x-3">
                      <div class="w-10 h-10 rounded-xl bg-blue-100 text-blue-700 flex items-center justify-center text-xl font-bold">
                        💳
                      </div>
                      <div>
                        <h4 class="text-xs font-bold text-slate-900">Tarjeta de Débito o Crédito</h4>
                        <p class="text-[11px] text-slate-500">
                          Visa, Mastercard y pasarelas de pago virtuales seguras.
                        </p>
                      </div>
                    </div>
                    <span class="text-xs font-bold text-slate-400">Simulación</span>
                  </div>
                </div>

                <!-- Garantía de Reserva Concurrente -->
                <div class="mt-6 p-4 rounded-xl bg-amber-50 border border-amber-200 text-amber-900 text-xs flex items-start space-x-3">
                  <span class="text-lg">⏱️</span>
                  <div>
                    <h5 class="font-bold">Reserva de Stock Concurrente de 15 Minutos</h5>
                    <p class="text-[11px] text-amber-800 mt-0.5">
                      Al hacer clic en "Confirmar Reserva", el sistema descontará la disponibilidad en la sucursal
                      para evitar sobreventas. Si no completas el pago en 15 minutos, el stock se liberará automáticamente.
                    </p>
                  </div>
                </div>
              </div>

              <div class="flex items-center justify-between">
                <button
                  (click)="pasoActual.set(1)"
                  class="px-4 py-2 text-xs font-semibold text-slate-600 hover:text-slate-900 cursor-pointer"
                >
                  ← Modificar Datos
                </button>

                <button
                  (click)="ejecutarReserva()"
                  [disabled]="procesandoReserva()"
                  class="px-6 py-3.5 bg-gradient-to-r from-emerald-600 to-teal-600 hover:from-emerald-700 hover:to-teal-700 text-white font-bold text-xs rounded-xl shadow-lg shadow-emerald-200 transition active:scale-98 flex items-center space-x-2 disabled:opacity-50 cursor-pointer"
                >
                  @if (procesandoReserva()) {
                    <span class="animate-spin">🔄</span>
                    <span>Reservando Stock en Sucursal...</span>
                  } @else {
                    <span>Confirmar y Reservar Stock (15 min)</span>
                    <span>🔒</span>
                  }
                </button>
              </div>
            </div>

            <!-- Resumen Lateral -->
            <div>
              <ng-container *ngTemplateOutlet="resumenPedidoTmpl"></ng-container>
            </div>
          </div>
        }

        <!-- ═════════════════════════════════════════════════════════════════ -->
        <!-- PASO 3: RESERVA ACTIVA, TEMPORIZADOR & SIMULADOR DE PAGO           -->
        <!-- ═════════════════════════════════════════════════════════════════ -->
        @if (pasoActual() === 3 && respuestaCheckout()) {
          @let resp = respuestaCheckout()!;
          <div class="max-w-2xl mx-auto space-y-6">
            <!-- Tarjeta Principal con Contador Regresivo -->
            <div class="bg-white rounded-3xl p-6 sm:p-8 border border-slate-200 shadow-xl text-center relative overflow-hidden">
              <div class="inline-flex items-center space-x-1.5 px-3 py-1 rounded-full bg-amber-100 text-amber-800 text-xs font-bold mb-4">
                <span class="w-2 h-2 rounded-full bg-amber-500 animate-pulse"></span>
                <span>RESERVA ACTIVA DE INVENTARIO</span>
              </div>

              <h2 class="text-2xl font-black text-slate-900">
                Orden #{{ resp.numeroPedido }}
              </h2>
              <p class="text-xs text-slate-500 mt-1">
                Guía de despacho / tracking: <strong class="text-slate-800">{{ resp.guiaTracking }}</strong>
              </p>

              <!-- Reloj Regresivo 15 Minutos -->
              <div class="my-6 p-4 rounded-2xl bg-slate-900 text-white max-w-sm mx-auto shadow-inner">
                <div class="text-[11px] uppercase tracking-wider text-slate-400 font-semibold mb-1">
                  Tiempo restante para concretar el pago:
                </div>
                <div class="text-4xl font-mono font-black text-amber-400 tracking-widest">
                  {{ tiempoFormateado() }}
                </div>
                <div class="w-full bg-slate-800 h-1.5 rounded-full mt-3 overflow-hidden">
                  <div
                    class="bg-amber-400 h-full transition-all duration-1000 ease-linear"
                    [style.width.%]="porcentajeTiempoRestante()"
                  ></div>
                </div>
              </div>

              <!-- Total a Pagar con Moneda del Tenant -->
              <div class="text-sm font-semibold text-slate-500">
                Total a abonar:
                <span class="text-2xl font-black ml-1" [style.color]="colorPrimario()">
                  {{ totalFinal() | tenantCurrency }}
                </span>
              </div>

              <!-- Área de Pago QR o Tarjeta -->
              @if (resp.metodoPago === 'QR' || metodoPago() === 'QR') {
                <div
                  class="mt-6 p-6 rounded-2xl bg-slate-50 border border-slate-200 flex flex-col items-center transition-all duration-300"
                  [class.opacity-30]="reservaExpirada()"
                  [class.pointer-events-none]="reservaExpirada()"
                >
                  <!-- QR Simulado con SVG Estilizado -->
                  <div class="w-48 h-48 bg-white p-3 rounded-2xl shadow-md border border-slate-200 flex flex-col items-center justify-center relative">
                    <div class="grid grid-cols-6 gap-1 w-full h-full p-2">
                      @for (i of [1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36]; track i) {
                        <div
                          class="rounded-xs"
                          [class]="(i % 2 === 0 || i % 7 === 0) ? 'bg-slate-900' : 'bg-slate-200'"
                        ></div>
                      }
                    </div>
                    <div class="absolute inset-0 flex items-center justify-center">
                      <div
                        class="w-9 h-9 rounded-lg flex items-center justify-center text-white text-base font-bold shadow-md"
                        [style.backgroundColor]="colorPrimario()"
                      >
                        📱
                      </div>
                    </div>
                  </div>

                  <p class="text-xs text-slate-600 mt-4 max-w-xs font-medium">
                    Abre la aplicación de tu banco preferido y escanea el código QR para autorizar el débito en {{ infoTenant()?.moneda || 'BOB' }}.
                  </p>
                  <p class="text-[10px] text-slate-400 mt-1 font-mono break-all max-w-sm">
                    {{ resp.qrPayload }}
                  </p>
                </div>
              } @else {
                <!-- Formulario de Tarjeta Simulada -->
                <div
                  class="mt-6 p-6 rounded-2xl bg-slate-50 border border-slate-200 text-left max-w-md mx-auto space-y-3 transition-all duration-300"
                  [class.opacity-30]="reservaExpirada()"
                  [class.pointer-events-none]="reservaExpirada()"
                >
                  <div class="h-28 rounded-xl bg-gradient-to-r from-slate-800 to-indigo-900 text-white p-4 flex flex-col justify-between shadow-md">
                    <div class="flex justify-between items-center text-xs">
                      <span class="font-mono">CRÉDITO / DÉBITO</span>
                      <span class="font-bold text-sm">VISA</span>
                    </div>
                    <div class="font-mono tracking-widest text-sm">•••• •••• •••• 4242</div>
                    <div class="flex justify-between items-end text-[10px]">
                      <span>TITULAR: {{ (datosCompradorForm.get('nombreCompleto')?.value || form.nombreCliente).toUpperCase() }}</span>
                      <span>EXP: 12/28</span>
                    </div>
                  </div>
                  <div class="text-[11px] text-slate-500 text-center">
                    Pasarela bancaria en modo de integración simulada.
                  </div>
                </div>
              }

              <!-- Botón para Simular Pago Exitoso y opciones de expiración -->
              <div class="mt-8 pt-6 border-t border-slate-100 flex flex-col items-center gap-3">
                @if (reservaExpirada()) {
                  <div class="w-full max-w-md p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs text-center font-semibold">
                    ⚠️ Tu tiempo de reserva de 15 minutos ha expirado y el stock fue liberado.
                  </div>
                }

                <button
                  (click)="simularPagoExitoso(resp.pedidoId)"
                  [disabled]="simulandoPago() || reservaExpirada()"
                  class="w-full sm:w-auto px-8 py-4 bg-gradient-to-r from-emerald-600 to-teal-600 hover:from-emerald-700 hover:to-teal-700 text-white font-extrabold text-sm rounded-2xl shadow-xl shadow-emerald-200 transition active:scale-95 flex items-center justify-center space-x-2 cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
                >
                  @if (simulandoPago()) {
                    <span class="animate-spin">🔄</span>
                    <span>Confirmando Pago y Consolidando Stock...</span>
                  } @else {
                    <span>✅ Simular Pago Exitoso Inmediato</span>
                  }
                </button>

                @if (reservaExpirada()) {
                  <button
                    [routerLink]="['/tienda', slugActual()]"
                    class="w-full sm:w-auto px-8 py-3.5 bg-slate-800 hover:bg-slate-900 text-white font-bold text-xs rounded-xl shadow-md transition flex items-center justify-center space-x-2 cursor-pointer active:scale-98"
                  >
                    <span>← Volver a la Tienda / Reintentar Compra</span>
                  </button>
                }

                <p class="text-[11px] text-slate-400 mt-1">
                  Prueba de aceptación transaccional en tiempo real para evaluadores y arquitectos.
                </p>
              </div>
            </div>
          </div>
        }

        <!-- ═════════════════════════════════════════════════════════════════ -->
        <!-- PASO 4: ÉXITO TOTAL & CONFIRMACIÓN FINAL                           -->
        <!-- ═════════════════════════════════════════════════════════════════ -->
        @if (pasoActual() === 4 && respuestaFinal()) {
          @let fin = respuestaFinal()!;
          <div class="max-w-xl mx-auto bg-white rounded-3xl p-8 border border-slate-200 shadow-xl text-center space-y-6">
            <div class="w-16 h-16 rounded-full bg-emerald-100 text-emerald-600 text-3xl flex items-center justify-center mx-auto shadow-md">
              ✓
            </div>

            <div>
              <span class="text-xs font-bold text-emerald-600 uppercase tracking-wider">Pago Aprobado con Éxito</span>
              <h2 class="text-2xl font-black text-slate-900 mt-1">
                ¡Gracias por tu compra, {{ form.nombreCliente }}!
              </h2>
              <p class="text-xs text-slate-500 mt-1">
                Tu orden ha sido confirmada en la tienda de {{ infoTenant()?.nombreComercial || tienda()?.nombreComercial }} y el inventario fue consolidado definitivamente.
              </p>
            </div>

            <div class="p-4 rounded-2xl bg-slate-50 border border-slate-200 text-left space-y-2 text-xs">
              <div class="flex justify-between">
                <span class="text-slate-500">Número de Pedido:</span>
                <span class="font-mono font-bold text-slate-900">{{ fin.numeroPedido }}</span>
              </div>
              <div class="flex justify-between">
                <span class="text-slate-500">Guía de Despacho (Tracking):</span>
                <span class="font-mono font-bold" [style.color]="colorPrimario()">{{ fin.guiaTracking }}</span>
              </div>
              <div class="flex justify-between">
                <span class="text-slate-500">Modalidad:</span>
                <span class="font-semibold text-slate-800">
                  {{ modalidadEnvio() === 'RETIRO_SUCURSAL' ? 'Retiro en Sucursal' : 'Delivery a Domicilio' }}
                </span>
              </div>
              @if (modalidadEnvio() === 'DELIVERY_DOMICILIO') {
                <div class="flex justify-between">
                  <span class="text-slate-500">Destino:</span>
                  <span class="font-semibold text-slate-800 text-right max-w-xs truncate">{{ form.direccionDestino }}</span>
                </div>
              }
              <div class="flex justify-between pt-2 border-t border-slate-200 text-sm font-bold">
                <span>Total Abonado:</span>
                <span class="text-emerald-700 font-black">{{ (respuestaFinal()?.total || totalFinal()) | tenantCurrency }}</span>
              </div>
            </div>

            <div class="pt-4 flex flex-col sm:flex-row gap-3 justify-center">
              <button
                [routerLink]="['/tienda', slugActual()]"
                [style.backgroundColor]="colorPrimario()"
                class="px-6 py-3 text-white font-bold text-xs rounded-xl shadow-md transition hover:brightness-110 cursor-pointer"
              >
                Volver a la Tienda
              </button>
            </div>
          </div>
        }
      </main>

      <!-- ─── TEMPLATE RESUMEN PEDIDO ────────────────────────────────────── -->
      <ng-template #resumenPedidoTmpl>
        <div class="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs space-y-4">
          <h3 class="text-xs font-bold text-slate-900 uppercase tracking-wider pb-2 border-b border-slate-100 flex items-center justify-between">
            <span>Resumen del Pedido</span>
            <span class="text-xs lowercase" [style.color]="colorPrimario()">({{ tiendaService.totalItems() }} ítems)</span>
          </h3>

          <div class="space-y-3 max-h-60 overflow-y-auto pr-1">
            @for (item of tiendaService.carrito()?.items || []; track item.id) {
              <div class="flex justify-between text-xs">
                <div class="pr-2">
                  <div class="font-semibold text-slate-800">{{ item.productoNombre }}</div>
                  <div class="text-[11px] text-slate-500">{{ item.cantidad }} × {{ item.precioUnitario | tenantCurrency }}</div>
                </div>
                <div class="font-bold text-slate-900">
                  {{ item.subtotal | tenantCurrency }}
                </div>
              </div>
            }
          </div>

          <div class="space-y-1.5 pt-3 border-t border-slate-100 text-xs">
            <div class="flex justify-between text-slate-500">
              <span>Subtotal</span>
              <span class="font-semibold text-slate-800">{{ subtotal() | tenantCurrency }}</span>
            </div>
            <div class="flex justify-between text-slate-500">
              <span>Costo Despacho</span>
              <span class="font-semibold text-slate-800">
                {{ modalidadEnvio() === 'DELIVERY_DOMICILIO' ? (costoEnvio() | tenantCurrency) : 'GRATIS' }}
              </span>
            </div>
            <div class="flex justify-between text-sm font-extrabold text-slate-900 pt-2 border-t border-slate-200">
              <span>Total Final</span>
              <span class="text-base font-black" [style.color]="colorPrimario()">{{ totalFinal() | tenantCurrency }}</span>
            </div>
          </div>
        </div>
      </ng-template>
    </div>
  `
})
export class CheckoutComponent implements OnInit, OnDestroy {
  readonly tiendaService = inject(TiendaService);
  readonly clienteAuthService = inject(ClienteAuthService);
  private readonly tenantBrandingService = inject(TenantBrandingService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  slugActual = signal<string>('acmecorp');
  pasoActual = signal<number>(1);
  alertaError = signal<string | null>(null);
  procesandoReserva = signal<boolean>(false);
  simulandoPago = signal<boolean>(false);

  // Señales reactivas para cálculo financiero
  readonly modalidadEnvio = signal<ModalidadEnvio>('RETIRO_SUCURSAL');
  readonly metodoPago = signal<MetodoPago>('QR');
  readonly costoEnvio = computed(() => this.modalidadEnvio() === 'DELIVERY_DOMICILIO' ? 15 : 0);
  readonly subtotal = computed(() => this.tiendaService.subtotal());

  readonly totalFinal = computed(() => {
    const sub = this.subtotal();
    const costo = this.modalidadEnvio() === 'DELIVERY_DOMICILIO' ? this.costoEnvio() : 0;
    return sub + costo;
  });

  // Alias para retrocompatibilidad
  readonly totalCalculado = this.totalFinal;

  respuestaCheckout = signal<CheckoutResponse | null>(null);
  respuestaFinal = signal<CheckoutResponse | null>(null);

  // Temporizador regresivo 15 minutos (900 segundos)
  segundosRestantes = signal<number>(900);
  private timerInterval: any = null;

  form: CheckoutRequest = {
    subdominio: 'acmecorp',
    sucursalId: 1,
    nombreCliente: '',
    emailCliente: '',
    telefonoCliente: '',
    ciNitCliente: '',
    modalidadEnvio: 'RETIRO_SUCURSAL',
    direccionDestino: '',
    metodoPago: 'QR'
  };

  readonly tienda = this.tiendaService.tiendaInfo;
  readonly infoTenant = this.tiendaService.infoTenant;

  readonly colorPrimario = computed(() => {
    return this.infoTenant()?.colorPrimario || this.tienda()?.colorPrimario || '#2563eb';
  });

  readonly listaSucursales = computed(() => {
    return this.tiendaService.sucursales().length > 0
      ? this.tiendaService.sucursales()
      : (this.tienda()?.sucursales || []);
  });

  readonly tiempoFormateado = computed(() => {
    const totalSegs = this.segundosRestantes();
    const min = Math.floor(totalSegs / 60);
    const seg = totalSegs % 60;
    return `${min.toString().padStart(2, '0')}:${seg.toString().padStart(2, '0')}`;
  });

  readonly porcentajeTiempoRestante = computed(() => {
    return (this.segundosRestantes() / 900) * 100;
  });

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      const slugParam = params.get('slug');
      const slug = slugParam ? slugParam.trim().toLowerCase() : 'acmecorp';
      this.slugActual.set(slug);
      this.form.subdominio = slug;
      this.tiendaService.setTenantSlug(slug);
      this.clienteAuthService.setSlug(slug);

      // Si el cliente no ha iniciado sesión en esta tienda, redirigir al catálogo para obligar login/registro
      if (!this.clienteAuthService.isAuthenticated()) {
        this.router.navigate(['/tienda', slug], { queryParams: { auth: 'required' } });
        return;
      }

      // Si el cliente está logueado en esta tienda, autocompletar sus datos
      const cliente = this.clienteAuthService.currentCliente();
      if (cliente) {
        if (cliente.nombre) {
          this.datosCompradorForm.patchValue({ nombreCompleto: cliente.nombre });
          this.form.nombreCliente = cliente.nombre;
        }
        if (cliente.email) {
          this.datosCompradorForm.patchValue({ email: cliente.email });
          this.form.emailCliente = cliente.email;
        }
        if (cliente.telefono) {
          this.datosCompradorForm.patchValue({ telefono: cliente.telefono });
          this.form.telefonoCliente = cliente.telefono;
        }
        if (cliente.ciNit) {
          this.datosCompradorForm.patchValue({ ciNit: cliente.ciNit });
          this.form.ciNitCliente = cliente.ciNit;
        }
        if (cliente.direccion && !this.form.direccionDestino) {
          this.form.direccionDestino = cliente.direccion;
        }
      }

      // Cargar info de marca y sucursales exclusivas de dicho tenant
      this.tiendaService.cargarInfoTenant(slug).subscribe();
      this.tiendaService.cargarSucursales(slug).subscribe(sucs => {
        if (sucs.length > 0) {
          const currentSel = this.tiendaService.sucursalSeleccionada();
          this.form.sucursalId = (currentSel && sucs.some(s => s.id === currentSel))
            ? currentSel
            : sucs[0].id;
        }
      });

      // Cargar carrito activo del tenant
      this.tiendaService.cargarCarrito(slug).subscribe(c => {
        if (!c || c.items.length === 0) {
          // Si la cesta está vacía y no está en paso 3/4, redirigir a catálogo
          if (this.pasoActual() === 1) {
            this.router.navigate(['/tienda', slug]);
          }
        }
      });
    });
  }

  ngOnDestroy(): void {
    this.detenerTemporizador();
  }

  setModalidadEnvio(modalidad: ModalidadEnvio): void {
    this.modalidadEnvio.set(modalidad);
    this.form.modalidadEnvio = modalidad;
  }

  setMetodoPago(metodo: MetodoPago): void {
    this.metodoPago.set(metodo);
    this.form.metodoPago = metodo;
  }

  private readonly fb = inject(FormBuilder);

  readonly datosCompradorForm: FormGroup = this.fb.group({
    nombreCompleto: ['', [Validators.required, Validators.minLength(3)]],
    email: ['', [Validators.required, Validators.email]],
    telefono: ['', [Validators.required, Validators.pattern(/^[0-9+ ]{7,15}$/)]],
    ciNit: ['']
  });

  readonly reservaExpirada = computed<boolean>(() => {
    return this.segundosRestantes() <= 0;
  });

  avanzarAPaso2(): void {
    if (!this.clienteAuthService.isAuthenticated()) {
      this.router.navigate(['/tienda', this.slugActual()], { queryParams: { auth: 'required' } });
      return;
    }
    if (this.datosCompradorForm.invalid) {
      this.datosCompradorForm.markAllAsTouched();
      this.alertaError.set('Por favor completa todos los campos requeridos correctamente.');
      return;
    }
    const val = this.datosCompradorForm.value;
    this.form.nombreCliente = val.nombreCompleto?.trim() || '';
    this.form.emailCliente = val.email?.trim() || '';
    this.form.telefonoCliente = val.telefono?.trim() || '';
    this.form.ciNitCliente = val.ciNit?.trim() || '';
    this.form.modalidadEnvio = this.modalidadEnvio();

    if (this.modalidadEnvio() === 'DELIVERY_DOMICILIO' && !this.form.direccionDestino?.trim()) {
      this.alertaError.set('Por favor ingresa la dirección de entrega a domicilio.');
      return;
    }
    this.alertaError.set(null);
    this.pasoActual.set(2);
  }

  ejecutarReserva(): void {
    if (!this.clienteAuthService.isAuthenticated()) {
      this.router.navigate(['/tienda', this.slugActual()], { queryParams: { auth: 'required' } });
      return;
    }
    if (this.datosCompradorForm.invalid) {
      this.datosCompradorForm.markAllAsTouched();
      this.pasoActual.set(1);
      this.alertaError.set('Por favor completa los datos obligatorios del comprador.');
      return;
    }
    const val = this.datosCompradorForm.value;
    this.form.nombreCliente = val.nombreCompleto?.trim() || '';
    this.form.emailCliente = val.email?.trim() || '';
    this.form.telefonoCliente = val.telefono?.trim() || '';
    this.form.ciNitCliente = val.ciNit?.trim() || '';
    this.form.subdominio = this.slugActual();
    this.form.modalidadEnvio = this.modalidadEnvio();
    this.form.metodoPago = this.metodoPago();
    this.form.total = this.totalFinal();
    this.form.montoTotal = this.totalFinal();

    this.procesandoReserva.set(true);
    this.alertaError.set(null);

    this.tiendaService.procesarCheckout(this.form).subscribe({
      next: (resp) => {
        this.procesandoReserva.set(false);
        this.respuestaCheckout.set(resp);
        this.pasoActual.set(3);
        this.iniciarTemporizador();
      },
      error: (err) => {
        this.procesandoReserva.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al procesar la reserva de stock.';
        this.alertaError.set(msg);
      }
    });
  }

  simularPagoExitoso(pedidoId: string): void {
    this.simulandoPago.set(true);
    this.alertaError.set(null);

    this.tiendaService.simularPago(pedidoId, this.slugActual()).subscribe({
      next: (resp) => {
        this.simulandoPago.set(false);
        this.detenerTemporizador();
        this.respuestaFinal.set(resp);
        this.pasoActual.set(4);
      },
      error: (err) => {
        this.simulandoPago.set(false);
        const msg = err.error?.detail || err.error?.message || 'Error al confirmar el pago simulado.';
        this.alertaError.set(msg);
      }
    });
  }

  private iniciarTemporizador(): void {
    this.detenerTemporizador();
    this.segundosRestantes.set(900); // 15 minutos
    this.timerInterval = setInterval(() => {
      this.segundosRestantes.update(s => {
        if (s <= 1) {
          this.detenerTemporizador();
          this.alertaError.set('Tu tiempo de reserva de 15 minutos ha expirado y el stock fue liberado.');
          return 0;
        }
        return s - 1;
      });
    }, 1000);
  }

  private detenerTemporizador(): void {
    if (this.timerInterval) {
      clearInterval(this.timerInterval);
      this.timerInterval = null;
    }
  }

  formatPrecio(val: number): string {
    const moneda = this.infoTenant()?.moneda || this.tienda()?.moneda || 'BOB';
    return this.tenantBrandingService.formatearMoneda(val, moneda);
  }
}

export { CheckoutComponent as TiendaCheckoutComponent };
