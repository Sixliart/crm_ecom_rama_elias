import { Component, signal, computed, inject, ElementRef, ViewChild, AfterViewChecked, OnInit, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { TenantConfigService } from '../../../core/services/tenant-config.service';

export interface GuideOption {
  id: string;
  label: string;
  icon?: string;
  action: () => void;
  primary?: boolean;
}

export interface ActionLink {
  label: string;
  route?: string;
  externalUrl?: string;
  icon?: string;
}

export interface ModuleItem {
  name: string;
  icon: string;
  route: string;
  description: string;
  badge?: string;
}

export interface ChatMessage {
  id: string;
  role: 'assistant' | 'user';
  text: string;
  step?: { current: number; total: number; title: string };
  modules?: ModuleItem[];
  actionLinks?: ActionLink[];
  options?: GuideOption[];
  timestamp: Date;
}

@Component({
  selector: 'app-tenant-guide-chatbot',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <!-- ░░░░░░░░░ CONTENEDOR FLOTANTE ARRASTRABLE DEL BOTÓN Y GLOBO ░░░░░░░░░ -->
    <div
      *ngIf="!isOpen()"
      class="fixed z-40 select-none touch-none transition-none"
      [class.bottom-6]="!buttonPosition()"
      [class.right-6]="!buttonPosition()"
      [style.left.px]="buttonPosition()?.x ?? null"
      [style.top.px]="buttonPosition()?.y ?? null">

      <!-- GLOBO INFORMATIVO FLOTANTE (Solo cuando está cerrado) -->
      <div
        *ngIf="showBadge()"
        class="absolute pointer-events-auto transition-opacity duration-300 animate-fade-in"
        [ngClass]="badgePlacementClass">
        <div class="relative bg-slate-900 text-white text-xs px-4 py-2.5 rounded-2xl shadow-xl border border-slate-700/80 flex items-center gap-2.5">
          <span class="text-base cursor-pointer" (click)="toggleChat()">🧭</span>
          <div class="cursor-pointer" (click)="toggleChat()">
            <p class="font-semibold text-blue-400">¿Creando tu tienda?</p>
            <p class="text-slate-300 text-[11px] leading-tight">Haz clic para ver el manual interactivo paso a paso.</p>
          </div>
          <button
            type="button"
            (pointerdown)="$event.stopPropagation()"
            (click)="dismissBadge($event)"
            class="ml-1 text-slate-400 hover:text-white p-0.5 rounded transition-colors"
            title="Ocultar aviso">
            ✕
          </button>
          <!-- Flechita decorativa apuntando al botón -->
          <div
            class="absolute w-3 h-3 bg-slate-900 border-slate-700/80 transform rotate-45"
            [ngClass]="badgeArrowClass"></div>
        </div>
      </div>

      <!-- BOTÓN FLOTANTE DISPARADOR ARRASTRABLE -->
      <button
        #draggableBtn
        type="button"
        (pointerdown)="onPointerDown($event)"
        (pointermove)="onPointerMove($event)"
        (pointerup)="onPointerUp($event)"
        (pointercancel)="onPointerCancel($event)"
        (click)="onButtonClick($event)"
        class="group flex items-center gap-2 bg-gradient-to-r from-blue-600 to-indigo-600 hover:from-blue-500 hover:to-indigo-500 text-white pl-2.5 pr-4 py-3 rounded-2xl shadow-xl shadow-blue-900/20 hover:shadow-2xl active:scale-95 border border-white/20 select-none touch-none transition-shadow"
        [class.cursor-grab]="!isDragging()"
        [class.cursor-grabbing]="isDragging()"
        [class.scale-105]="isDragging()"
        [class.ring-2]="isDragging()"
        [class.ring-blue-300]="isDragging()"
        [class.shadow-2xl]="isDragging()"
        aria-label="Abrir manual y guía interactiva"
        title="Arrastra para mover por la pantalla o haz clic para abrir la guía">

        <!-- Grip indicator (icono sutil de arrastre) -->
        <div class="flex items-center text-blue-200/60 group-hover:text-white/90 transition-colors" title="Arrastrar para mover">
          <svg class="w-3.5 h-4" viewBox="0 0 10 16" fill="currentColor">
            <circle cx="2" cy="2" r="1.5" />
            <circle cx="8" cy="2" r="1.5" />
            <circle cx="2" cy="8" r="1.5" />
            <circle cx="8" cy="8" r="1.5" />
            <circle cx="2" cy="14" r="1.5" />
            <circle cx="8" cy="14" r="1.5" />
          </svg>
        </div>

        <div class="relative">
          <svg xmlns="http://www.w3.org/2000/svg" class="w-6 h-6 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" />
          </svg>
          <span class="absolute -top-1 -right-1 w-2.5 h-2.5 bg-emerald-400 rounded-full animate-pulse border-2 border-slate-900"></span>
        </div>
        <div class="text-left hidden sm:block">
          <p class="text-xs font-bold leading-none tracking-wide uppercase text-blue-100">Guía de Tienda</p>
          <p class="text-[11px] text-blue-200 opacity-90 leading-tight">Manual de usuario</p>
        </div>
      </button>
    </div>

    <!-- ░░░░░░░░░ VENTANA / MODAL DEL CHATBOT GUÍA ░░░░░░░░░ -->
    <div
      *ngIf="isOpen()"
      class="fixed bottom-6 right-6 z-50 w-[410px] h-[580px] max-w-[calc(100vw-2rem)] max-h-[calc(100vh-2rem)] bg-white rounded-3xl shadow-2xl border border-slate-200/90 flex flex-col overflow-hidden animate-slide-up font-sans">
      
      <!-- HEADER CON INFORMACIÓN Y BOTONES DE CONTROL -->
      <header class="bg-gradient-to-r from-slate-900 via-indigo-950 to-blue-900 text-white p-4 shrink-0 flex items-center justify-between border-b border-white/10 shadow-sm">
        <div class="flex items-center gap-3">
          <div class="w-10 h-10 rounded-2xl bg-gradient-to-br from-blue-500 to-indigo-600 flex items-center justify-center text-white shadow-md shadow-blue-500/20">
            <svg xmlns="http://www.w3.org/2000/svg" class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" />
            </svg>
          </div>
          <div>
            <div class="flex items-center gap-2">
              <h3 class="font-bold text-sm tracking-tight text-white">Guía de Inicio</h3>
              <span class="text-[9px] bg-blue-500/30 text-blue-200 font-semibold px-2 py-0.5 rounded-full border border-blue-400/30">Manual</span>
            </div>
            <p class="text-[11px] text-slate-300">Asistente estructurado para tu tienda</p>
          </div>
        </div>

        <div class="flex items-center gap-1">
          <!-- Reiniciar recorrido -->
          <button
            (click)="resetToHome()"
            class="text-slate-300 hover:text-white p-2 rounded-xl hover:bg-white/10 transition-colors"
            title="Volver al menú principal">
            <svg xmlns="http://www.w3.org/2000/svg" class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6" />
            </svg>
          </button>
          <!-- Minimizar / Cerrar -->
          <button
            (click)="toggleChat()"
            class="text-slate-300 hover:text-white p-2 rounded-xl hover:bg-white/10 transition-colors"
            title="Minimizar chat">
            <svg xmlns="http://www.w3.org/2000/svg" class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7" />
            </svg>
          </button>
        </div>
      </header>

      <!-- ░░░░░░░░░ CUERPO DE MENSAJES Y CONVERSACIÓN ░░░░░░░░░ -->
      <div #messagesContainer class="flex-1 overflow-y-auto p-4 space-y-4 bg-slate-50/80 scroll-smooth">
        
        <div *ngFor="let msg of messages(); trackBy: trackByMsgId" class="space-y-3">
          
          <!-- Mensaje de usuario -->
          <div *ngIf="msg.role === 'user'" class="flex justify-end">
            <div class="bg-blue-600 text-white rounded-2xl rounded-tr-none px-4 py-2.5 max-w-[85%] shadow-sm">
              <p class="text-xs font-medium leading-relaxed">{{ msg.text }}</p>
            </div>
          </div>

          <!-- Mensaje de asistente -->
          <div *ngIf="msg.role === 'assistant'" class="flex flex-col gap-2.5 items-start">
            
            <!-- Burbuja principal de texto -->
            <div class="bg-white border border-slate-200/90 rounded-2xl rounded-tl-none p-3.5 max-w-[95%] shadow-sm text-slate-800 space-y-2">
              
              <!-- Badge indicador de paso si aplica -->
              <div *ngIf="msg.step" class="flex items-center justify-between pb-1.5 border-b border-slate-100">
                <span class="text-[10px] font-bold uppercase tracking-wider text-blue-600 bg-blue-50 px-2 py-0.5 rounded-md border border-blue-100">
                  Paso {{ msg.step.current }} de {{ msg.step.total }}
                </span>
                <span class="text-[11px] font-medium text-slate-500">{{ msg.step.title }}</span>
              </div>

              <!-- Contenido textual con soporte a saltos de línea -->
              <p class="text-xs leading-relaxed text-slate-700 whitespace-pre-line">{{ msg.text }}</p>

              <!-- Enlaces rápidos de acción directa (navegación a pantallas) -->
              <div *ngIf="msg.actionLinks && msg.actionLinks.length > 0" class="pt-2 flex flex-wrap gap-2">
                <button
                  *ngFor="let link of msg.actionLinks"
                  (click)="handleActionLink(link)"
                  class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-[11px] font-semibold bg-blue-50 hover:bg-blue-100 text-blue-700 border border-blue-200 transition-colors">
                  <span>{{ link.icon || '🚀' }}</span>
                  <span>{{ link.label }}</span>
                  <svg xmlns="http://www.w3.org/2000/svg" class="w-3 h-3 opacity-70" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M14 5l7 7m0 0l-7 7m7-7H3" />
                  </svg>
                </button>
              </div>

            </div>

            <!-- Listado de módulos destacados si el mensaje los incluye -->
            <div *ngIf="msg.modules && msg.modules.length > 0" class="w-full space-y-2 pr-2">
              <div
                *ngFor="let mod of msg.modules"
                (click)="navigateTo(mod.route)"
                class="group bg-white hover:bg-blue-50/60 border border-slate-200 hover:border-blue-300 rounded-xl p-2.5 transition-all duration-150 cursor-pointer shadow-xs flex items-start gap-2.5">
                <span class="text-xl p-1 bg-slate-100 group-hover:bg-blue-100 rounded-lg shrink-0 transition-colors">{{ mod.icon }}</span>
                <div class="min-w-0 flex-1">
                  <div class="flex items-center justify-between">
                    <h4 class="text-xs font-bold text-slate-800 group-hover:text-blue-700">{{ mod.name }}</h4>
                    <span class="text-[10px] text-blue-600 font-medium group-hover:underline">Ir al módulo →</span>
                  </div>
                  <p class="text-[11px] text-slate-500 leading-snug mt-0.5">{{ mod.description }}</p>
                </div>
              </div>
            </div>

            <!-- Botones de Opciones Rápidas (Interacciones estructuradas) -->
            <div *ngIf="msg.options && msg.options.length > 0" class="w-full flex flex-col gap-1.5 pt-1 pr-2">
              <button
                *ngFor="let opt of msg.options"
                (click)="executeOption(opt)"
                [ngClass]="{
                  'bg-gradient-to-r from-blue-600 to-indigo-600 hover:from-blue-700 hover:to-indigo-700 text-white font-semibold shadow-sm': opt.primary,
                  'bg-white hover:bg-slate-100/90 text-slate-700 border border-slate-200 hover:border-slate-300': !opt.primary
                }"
                class="w-full text-left px-3.5 py-2 rounded-xl text-xs flex items-center justify-between transition-all duration-150">
                <div class="flex items-center gap-2 truncate">
                  <span *ngIf="opt.icon">{{ opt.icon }}</span>
                  <span class="truncate">{{ opt.label }}</span>
                </div>
                <svg xmlns="http://www.w3.org/2000/svg" class="w-3.5 h-3.5 opacity-60 shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7" />
                </svg>
              </button>
            </div>

          </div>

        </div>

      </div>

      <!-- ░░░░░░░░░ BARRA INFERIOR DE BÚSQUEDA RÁPIDA DE TEMAS ░░░░░░░░░ -->
      <footer class="p-3 bg-white border-t border-slate-200/90 shrink-0 space-y-2">
        <form (ngSubmit)="handleSearchSubmit()" class="flex items-center gap-2">
          <div class="relative flex-1">
            <input
              [(ngModel)]="searchQuery"
              name="searchQuery"
              type="text"
              placeholder="Buscar tema (ej: productos, colores, pedidos...)"
              class="w-full pl-8 pr-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500 focus:bg-white transition-all text-slate-800 placeholder-slate-400"
            />
            <svg xmlns="http://www.w3.org/2000/svg" class="w-4 h-4 text-slate-400 absolute left-2.5 top-2.5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
            </svg>
          </div>
          <button
            type="submit"
            [disabled]="!searchQuery.trim()"
            class="px-3 py-2 bg-blue-600 hover:bg-blue-700 disabled:opacity-40 text-white rounded-xl text-xs font-semibold transition-colors flex items-center justify-center"
            title="Consultar guía">
            <svg xmlns="http://www.w3.org/2000/svg" class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M14 5l7 7m0 0l-7 7m7-7H3" />
            </svg>
          </button>
        </form>

        <!-- Atajos rápidos al pie -->
        <div class="flex items-center justify-between text-[11px] text-slate-500 px-1">
          <button (click)="startTour()" class="hover:text-blue-600 flex items-center gap-1 font-medium transition-colors">
            <span>🚀</span> <span>Ver Recorrido</span>
          </button>
          <span class="text-slate-300">•</span>
          <button (click)="showAllModules()" class="hover:text-blue-600 flex items-center gap-1 font-medium transition-colors">
            <span>📦</span> <span>Módulos</span>
          </button>
          <span class="text-slate-300">•</span>
          <button (click)="openStorefront()" class="hover:text-blue-600 flex items-center gap-1 font-medium transition-colors">
            <span>🌐</span> <span>Mi Tienda</span>
          </button>
        </div>
      </footer>

    </div>
  `,
  styles: [`
    @keyframes slideUp {
      from {
        opacity: 0;
        transform: translateY(16px) scale(0.96);
      }
      to {
        opacity: 1;
        transform: translateY(0) scale(1);
      }
    }
    .animate-slide-up {
      animation: slideUp 0.22s cubic-bezier(0.16, 1, 0.3, 1) forwards;
    }
  `]
})
export class TenantGuideChatbotComponent implements OnInit, AfterViewChecked {
  @ViewChild('messagesContainer') private messagesContainer?: ElementRef<HTMLDivElement>;
  @ViewChild('draggableBtn') private draggableBtn?: ElementRef<HTMLButtonElement>;

  private readonly router = inject(Router);
  private readonly authService = inject(AuthService);
  private readonly tenantConfigService = inject(TenantConfigService);

  private readonly STORAGE_KEY = 'tenant_guide_button_pos';

  readonly isOpen = signal(false);
  readonly showBadge = signal(true);
  readonly messages = signal<ChatMessage[]>([]);
  searchQuery = '';

  // Posicionamiento y estado de arrastre del botón
  readonly buttonPosition = signal<{ x: number; y: number } | null>(null);
  readonly isDragging = signal(false);

  private dragStartPointer = { x: 0, y: 0 };
  private dragStartPos = { x: 0, y: 0 };
  private hasMoved = false;
  private isPointerActive = false;

  private shouldScrollToBottom = false;

  constructor() {
    // Inicializar conversación con el saludo y menú principal
    this.initWelcomeMessage();
  }

  ngOnInit(): void {
    this.loadSavedPosition();
  }

  get badgePlacementClass(): string {
    const pos = this.buttonPosition();
    if (!pos) {
      return 'bottom-full mb-3 right-0 w-72 max-w-xs';
    }
    const isNearTop = pos.y < 110;
    const isNearLeft = pos.x < 180;
    const vClass = isNearTop ? 'top-full mt-3' : 'bottom-full mb-3';
    const hClass = isNearLeft ? 'left-0' : 'right-0';
    return `${vClass} ${hClass} w-72 max-w-xs`;
  }

  get badgeArrowClass(): string {
    const pos = this.buttonPosition();
    const isNearTop = pos ? pos.y < 110 : false;
    const isNearLeft = pos ? pos.x < 180 : false;

    const vClass = isNearTop ? '-top-1.5 border-l border-t' : '-bottom-1.5 border-r border-b';
    const hClass = isNearLeft ? 'left-6' : 'right-6';
    return `${vClass} ${hClass}`;
  }

  @HostListener('window:resize')
  onWindowResize(): void {
    const pos = this.buttonPosition();
    if (pos) {
      this.clampAndSetPosition(pos.x, pos.y);
    }
  }

  // ─────────────────────────────────────────────────────────────────────────────
  // MANIPULADORES DE ARRASTRE (DRAG & DROP)
  // ─────────────────────────────────────────────────────────────────────────────

  onPointerDown(event: PointerEvent): void {
    if (event.button !== 0) return;

    const btnEl = this.draggableBtn?.nativeElement;
    if (!btnEl) return;

    const rect = btnEl.getBoundingClientRect();
    this.isPointerActive = true;
    this.hasMoved = false;
    this.dragStartPointer = { x: event.clientX, y: event.clientY };

    const currentPos = this.buttonPosition() || { x: rect.left, y: rect.top };
    this.dragStartPos = { ...currentPos };

    if (!this.buttonPosition()) {
      this.buttonPosition.set({ x: rect.left, y: rect.top });
    }

    try {
      btnEl.setPointerCapture(event.pointerId);
    } catch {}
  }

  onPointerMove(event: PointerEvent): void {
    if (!this.isPointerActive) return;

    const dx = event.clientX - this.dragStartPointer.x;
    const dy = event.clientY - this.dragStartPointer.y;

    if (!this.hasMoved && Math.hypot(dx, dy) > 5) {
      this.hasMoved = true;
      this.isDragging.set(true);
    }

    if (this.hasMoved) {
      const rawX = this.dragStartPos.x + dx;
      const rawY = this.dragStartPos.y + dy;
      this.clampAndSetPosition(rawX, rawY);
    }
  }

  onPointerUp(event: PointerEvent): void {
    if (!this.isPointerActive) return;
    this.isPointerActive = false;

    const btnEl = this.draggableBtn?.nativeElement;
    if (btnEl) {
      try {
        if (btnEl.hasPointerCapture(event.pointerId)) {
          btnEl.releasePointerCapture(event.pointerId);
        }
      } catch {}
    }

    if (this.hasMoved) {
      this.isDragging.set(false);
      this.savePosition();
      // Evitar que el evento click subsecuente abra el chat tras soltar el arrastre
      setTimeout(() => {
        this.hasMoved = false;
      }, 50);
    } else {
      this.isDragging.set(false);
    }
  }

  onPointerCancel(event: PointerEvent): void {
    this.isPointerActive = false;
    this.isDragging.set(false);
    this.hasMoved = false;
  }

  onButtonClick(event: MouseEvent): void {
    if (this.hasMoved || this.isDragging()) {
      event.preventDefault();
      event.stopPropagation();
      return;
    }
    this.toggleChat();
  }

  private clampAndSetPosition(rawX: number, rawY: number): void {
    if (typeof window === 'undefined') return;

    const btnEl = this.draggableBtn?.nativeElement;
    const btnWidth = btnEl ? btnEl.offsetWidth : 180;
    const btnHeight = btnEl ? btnEl.offsetHeight : 52;

    const margin = 12;
    const minX = margin;
    const maxX = Math.max(margin, window.innerWidth - btnWidth - margin);
    const minY = margin;
    const maxY = Math.max(margin, window.innerHeight - btnHeight - margin);

    const clampedX = Math.round(Math.min(Math.max(minX, rawX), maxX));
    const clampedY = Math.round(Math.min(Math.max(minY, rawY), maxY));

    this.buttonPosition.set({ x: clampedX, y: clampedY });
  }

  private loadSavedPosition(): void {
    if (typeof window === 'undefined') return;
    try {
      const saved = localStorage.getItem(this.STORAGE_KEY);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (typeof parsed?.x === 'number' && typeof parsed?.y === 'number') {
          this.clampAndSetPosition(parsed.x, parsed.y);
        }
      }
    } catch {}
  }

  private savePosition(): void {
    if (typeof window === 'undefined') return;
    try {
      const pos = this.buttonPosition();
      if (pos) {
        localStorage.setItem(this.STORAGE_KEY, JSON.stringify(pos));
      }
    } catch {}
  }

  ngAfterViewChecked(): void {
    if (this.shouldScrollToBottom) {
      this.scrollToBottom();
      this.shouldScrollToBottom = false;
    }
  }

  trackByMsgId(_index: number, msg: ChatMessage): string {
    return msg.id;
  }

  toggleChat(): void {
    const nextState = !this.isOpen();
    this.isOpen.set(nextState);
    if (nextState) {
      this.showBadge.set(false);
      this.shouldScrollToBottom = true;
    }
  }

  dismissBadge(event: MouseEvent): void {
    event.stopPropagation();
    this.showBadge.set(false);
  }

  resetToHome(): void {
    this.initWelcomeMessage();
    this.shouldScrollToBottom = true;
  }

  private scrollToBottom(): void {
    try {
      if (this.messagesContainer) {
        this.messagesContainer.nativeElement.scrollTop = this.messagesContainer.nativeElement.scrollHeight;
      }
    } catch {
      // Ignorar error si aún no está renderizado
    }
  }

  // ─────────────────────────────────────────────────────────────────────────────
  // RUTAS Y ENLACES
  // ─────────────────────────────────────────────────────────────────────────────

  navigateTo(route: string): void {
    this.router.navigateByUrl(route);
  }

  handleActionLink(link: ActionLink): void {
    if (link.externalUrl) {
      window.open(link.externalUrl, '_blank');
    } else if (link.route) {
      this.router.navigateByUrl(link.route);
    }
  }

  openStorefront(): void {
    const config = this.tenantConfigService.configuracion();
    const slug = config?.subdominio || 'acmecorp';
    window.open(`/tienda/${slug}`, '_blank');
  }

  // ─────────────────────────────────────────────────────────────────────────────
  // MENSAJE DE BIENVENIDA Y MENÚ PRINCIPAL
  // ─────────────────────────────────────────────────────────────────────────────

  private initWelcomeMessage(): void {
    const user = this.authService.currentUser();
    const nombre = user?.nombreCompleto ? user.nombreCompleto.split(' ')[0] : 'Administrador';

    const welcomeMsg: ChatMessage = {
      id: 'welcome-' + Date.now(),
      role: 'assistant',
      text: `¡Hola, ${nombre}! 👋 Soy tu Guía interactiva.\n\nEstoy aquí para acompañarte paso a paso a poner en marcha tu tienda online y resolver tus dudas sobre cada módulo del sistema.\n\n¿Por dónde deseas empezar hoy?`,
      options: [
        {
          id: 'opt-tour',
          label: '🚀 Hacer recorrido guiado paso a paso',
          icon: '✨',
          primary: true,
          action: () => this.startTour()
        },
        {
          id: 'opt-modules',
          label: '📦 Conocer todos los módulos del sistema',
          icon: '📋',
          action: () => this.showAllModules()
        },
        {
          id: 'opt-products',
          label: '🛍️ ¿Cómo subir mis productos y stock?',
          icon: '🏷️',
          action: () => this.explainProducts()
        },
        {
          id: 'opt-theme',
          label: '🎨 ¿Cómo personalizar el diseño de mi tienda?',
          icon: '🖌️',
          action: () => this.explainTheme()
        },
        {
          id: 'opt-orders',
          label: '💳 ¿Cómo funcionan las ventas y pedidos?',
          icon: '💰',
          action: () => this.explainOrders()
        },
        {
          id: 'opt-storefront',
          label: '🌐 ¿Dónde ven mis clientes la tienda pública?',
          icon: '🔗',
          action: () => this.explainStorefront()
        }
      ],
      timestamp: new Date()
    };

    this.messages.set([welcomeMsg]);
  }

  // ─────────────────────────────────────────────────────────────────────────────
  // RECORRIDO GUIADO LINEAL (5 PASOS)
  // ─────────────────────────────────────────────────────────────────────────────

  startTour(): void {
    this.pushUserMessage('🚀 Quiero hacer el recorrido guiado paso a paso');
    this.goToTourStep(1);
  }

  private goToTourStep(stepNumber: number): void {
    this.shouldScrollToBottom = true;

    switch (stepNumber) {
      case 1:
        this.messages.update(m => [
          ...m,
          {
            id: 'step-1-' + Date.now(),
            role: 'assistant',
            step: { current: 1, total: 5, title: 'Identidad y Configuración' },
            text: `1️⃣ **Paso 1: Configura los datos de tu empresa**\n\nEl primer paso es darle identidad a tu tienda. En el módulo **Configuración** podrás establecer:\n• Nombre comercial de tu negocio.\n• Logotipo oficial de tu marca.\n• Moneda principal de cobro (USD, VES, etc.).\n• Correo y datos de contacto.\n\nUna vez configurado esto, tus clientes verán el nombre y logo de tu negocio en todo el catálogo.`,
            actionLinks: [
              { label: 'Ir a Configuración', route: '/admin/config', icon: '⚙️' }
            ],
            options: [
              {
                id: 'next-1',
                label: 'Siguiente: Cargar productos y stock ➡️',
                primary: true,
                action: () => this.goToTourStep(2)
              },
              {
                id: 'home-1',
                label: '🏠 Volver al Menú Principal',
                action: () => this.initWelcomeMessage()
              }
            ],
            timestamp: new Date()
          }
        ]);
        break;

      case 2:
        this.pushUserMessage('➡️ Siguiente: Cargar productos y stock');
        this.messages.update(m => [
          ...m,
          {
            id: 'step-2-' + Date.now(),
            role: 'assistant',
            step: { current: 2, total: 5, title: 'Catálogo de Productos' },
            text: `2️⃣ **Paso 2: Carga tus categorías y productos**\n\nTu tienda necesita productos para empezar a vender:\n• Ve a **Catálogo & Stock** y crea tus categorías (ej: Calzado, Accesorios, Bebidas).\n• Añade cada producto con su nombre, precio, descripción, fotos y cantidad en stock.\n\n💡 *Tip pro:* Si tienes una lista en Excel, entra a **Importar datos** y sube todos tus productos juntos en un solo archivo CSV.`,
            actionLinks: [
              { label: 'Ir a Catálogo & Stock', route: '/admin/catalogo', icon: '📦' },
              { label: 'Importar vía CSV', route: '/admin/importar', icon: '📥' }
            ],
            options: [
              {
                id: 'next-2',
                label: 'Siguiente: Personalizar apariencia ➡️',
                primary: true,
                action: () => this.goToTourStep(3)
              },
              {
                id: 'prev-2',
                label: '⬅️ Paso anterior (Configuración)',
                action: () => this.goToTourStep(1)
              }
            ],
            timestamp: new Date()
          }
        ]);
        break;

      case 3:
        this.pushUserMessage('➡️ Siguiente: Personalizar apariencia');
        this.messages.update(m => [
          ...m,
          {
            id: 'step-3-' + Date.now(),
            role: 'assistant',
            step: { current: 3, total: 5, title: 'Personalización Visual' },
            text: `3️⃣ **Paso 3: Personaliza la apariencia de tu tienda**\n\n¡Haz que tu tienda luzca profesional e identifique a tu marca!\nEn **Personalizar tienda** puedes:\n• Seleccionar tu color primario y secundario.\n• Cargar un banner publicitario de bienvenida.\n• Configurar el eslogan o mensaje principal.\n\nLos cambios se reflejan al instante en la tienda pública que verán tus compradores.`,
            actionLinks: [
              { label: 'Ir a Personalizar Tienda', route: '/admin/personalizar-tienda', icon: '🎨' }
            ],
            options: [
              {
                id: 'next-3',
                label: 'Siguiente: Chatbot de atención al cliente ➡️',
                primary: true,
                action: () => this.goToTourStep(4)
              },
              {
                id: 'prev-3',
                label: '⬅️ Paso anterior (Catálogo)',
                action: () => this.goToTourStep(2)
              }
            ],
            timestamp: new Date()
          }
        ]);
        break;

      case 4:
        this.pushUserMessage('➡️ Siguiente: Chatbot de atención');
        this.messages.update(m => [
          ...m,
          {
            id: 'step-4-' + Date.now(),
            role: 'assistant',
            step: { current: 4, total: 5, title: 'Atención 24/7' },
            text: `4️⃣ **Paso 4: Configura el Asistente Virtual para tus clientes**\n\nTu tienda incluye un chatbot inteligente para responder a tus clientes mientras navegan:\n• En **Chatbot Config** define tus políticas de envíos, métodos de pago y devoluciones.\n• En **Chatbot FAQs** agrega preguntas y respuestas frecuentes.\n\nAsí, tus clientes resolverán sus dudas al instante antes de comprar.`,
            actionLinks: [
              { label: 'Configurar Chatbot Tienda', route: '/admin/chatbot/config', icon: '🤖' },
              { label: 'Gestionar FAQs', route: '/admin/chatbot/faqs', icon: '❓' }
            ],
            options: [
              {
                id: 'next-4',
                label: 'Siguiente: Lanzar tienda y recibir pedidos 🎉',
                primary: true,
                action: () => this.goToTourStep(5)
              },
              {
                id: 'prev-4',
                label: '⬅️ Paso anterior (Diseño)',
                action: () => this.goToTourStep(3)
              }
            ],
            timestamp: new Date()
          }
        ]);
        break;

      case 5:
        this.pushUserMessage('🎉 Siguiente: Lanzar tienda');
        const config = this.tenantConfigService.configuracion();
        const slug = config?.subdominio || 'acmecorp';

        this.messages.update(m => [
          ...m,
          {
            id: 'step-5-' + Date.now(),
            role: 'assistant',
            step: { current: 5, total: 5, title: '¡Lista para Vender!' },
            text: `🎉 **¡Felicidades! Tu tienda online está lista.**\n\n• Tus clientes ya pueden ingresar, ver tu catálogo y comprar en tu enlace público:\n**/tienda/${slug}**\n\n• Cuando un cliente compre, el pedido aparecerá de inmediato en **Ventas & Pedidos**. Desde allí podrás confirmar el pago (Pago Móvil / Transferencia) y actualizar el envío.\n\n¿Quieres abrir tu tienda ahora o explorar los módulos?`,
            actionLinks: [
              { label: 'Abrir mi Tienda Pública', externalUrl: `/tienda/${slug}`, icon: '🛒' },
              { label: 'Ir a Ventas & Pedidos', route: '/admin/pedidos', icon: '🛍️' }
            ],
            options: [
              {
                id: 'view-modules',
                label: '📋 Explorar todos los módulos del sistema',
                primary: true,
                action: () => this.showAllModules()
              },
              {
                id: 'repeat-tour',
                label: '🔄 Repetir recorrido desde el inicio',
                action: () => this.goToTourStep(1)
              },
              {
                id: 'home-5',
                label: '🏠 Volver al Menú Principal',
                action: () => this.initWelcomeMessage()
              }
            ],
            timestamp: new Date()
          }
        ]);
        break;
    }
  }

  // ─────────────────────────────────────────────────────────────────────────────
  // GUÍA Y DESCRIPCIÓN DE MÓDULOS
  // ─────────────────────────────────────────────────────────────────────────────

  showAllModules(): void {
    this.pushUserMessage('📋 Quiero conocer los módulos del sistema');
    this.shouldScrollToBottom = true;

    const modules: ModuleItem[] = [
      {
        name: 'Dashboard',
        icon: '📊',
        route: '/admin/dashboard',
        description: 'Resumen con gráficos de ventas, pedidos recientes, ingresos y alertas de stock.'
      },
      {
        name: 'Catálogo & Stock',
        icon: '📦',
        route: '/admin/catalogo',
        description: 'Crea y gestiona productos, categorías, imágenes, precios e inventario por almacén.'
      },
      {
        name: 'Personalizar Tienda',
        icon: '🎨',
        route: '/admin/personalizar-tienda',
        description: 'Edita la apariencia visual: colores de marca, banner publicitario y textos de portada.'
      },
      {
        name: 'Ventas & Pedidos',
        icon: '🛍️',
        route: '/admin/pedidos',
        description: 'Control de compras de clientes, verificación de pagos, estados y despacho.'
      },
      {
        name: 'Clientes',
        icon: '👥',
        route: '/admin/clientes',
        description: 'Base de datos de compradores, historial de órdenes y datos de facturación.'
      },
      {
        name: 'CRM & Prospectos',
        icon: '🎯',
        route: '/admin/crm/leads',
        description: 'Seguimiento de leads, clientes potenciales y pipeline comercial kanban.'
      },
      {
        name: 'Soporte & Tickets',
        icon: '🎫',
        route: '/admin/soporte',
        description: 'Canal de atención postventa para responder reclamos y preguntas de compradores.'
      },
      {
        name: 'Reportes & Analítica',
        icon: '📈',
        route: '/admin/reportes',
        description: 'Estadísticas detalladas, productos más vendidos y rendimiento financiero.'
      },
      {
        name: 'Configuración',
        icon: '⚙️',
        route: '/admin/config',
        description: 'Nombre comercial, subdominio, logo oficial, moneda base y zona horaria.'
      },
      {
        name: 'Chatbot Tienda',
        icon: '🤖',
        route: '/admin/chatbot/config',
        description: 'Configura el asistente virtual inteligente y las FAQs para atender tu tienda 24/7.'
      },
      {
        name: 'Importar Datos CSV',
        icon: '📥',
        route: '/admin/importar',
        description: 'Carga masiva rápida de catálogo e inventario mediante archivos CSV.'
      },
      {
        name: 'Usuarios & Roles',
        icon: '🛡️',
        route: '/admin/usuarios',
        description: 'Invita a vendedores y miembros de tu equipo con permisos controlados.'
      }
    ];

    this.messages.update(m => [
      ...m,
      {
        id: 'modules-' + Date.now(),
        role: 'assistant',
        text: `Aquí tienes la lista completa de los módulos disponibles en tu panel. Haz clic en cualquiera para navegar directamente:`,
        modules: modules,
        options: [
          {
            id: 'tour-from-modules',
            label: '🚀 ¿Prefieres hacer el recorrido paso a paso?',
            primary: true,
            action: () => this.startTour()
          },
          {
            id: 'home-modules',
            label: '🏠 Volver al Menú Principal',
            action: () => this.initWelcomeMessage()
          }
        ],
        timestamp: new Date()
      }
    ]);
  }

  // ─────────────────────────────────────────────────────────────────────────────
  // RESPUESTAS Y GUÍAS ESPECÍFICAS
  // ─────────────────────────────────────────────────────────────────────────────

  explainProducts(): void {
    this.pushUserMessage('🛍️ ¿Cómo subir mis productos y stock?');
    this.shouldScrollToBottom = true;

    this.messages.update(m => [
      ...m,
      {
        id: 'faq-prod-' + Date.now(),
        role: 'assistant',
        text: `Para gestionar tus productos tienes dos formas sencillas:\n\n1. **De forma manual:**\nIngresa a **Catálogo & Stock** → Haz clic en "+ Nuevo Producto", asigna nombre, categoría, precio de venta, imagen y cantidad disponible.\n\n2. **De forma masiva con Excel / CSV:**\nSi tienes muchos artículos, ve a **Importar datos**, descarga la plantilla CSV de ejemplo, pega tus productos y súbelos todos de una vez.\n\n*Nota:* Cuando un producto llega a 0 de stock, el sistema avisa en el Dashboard.`,
        actionLinks: [
          { label: 'Ir a Catálogo & Stock', route: '/admin/catalogo', icon: '📦' },
          { label: 'Importar datos CSV', route: '/admin/importar', icon: '📥' }
        ],
        options: [
          {
            id: 'prod-to-theme',
            label: '🎨 ¿Cómo personalizar la apariencia de la tienda?',
            action: () => this.explainTheme()
          },
          {
            id: 'prod-to-home',
            label: '🏠 Volver al Menú Principal',
            action: () => this.initWelcomeMessage()
          }
        ],
        timestamp: new Date()
      }
    ]);
  }

  explainTheme(): void {
    this.pushUserMessage('🎨 ¿Cómo personalizar el diseño de mi tienda?');
    this.shouldScrollToBottom = true;

    this.messages.update(m => [
      ...m,
      {
        id: 'faq-theme-' + Date.now(),
        role: 'assistant',
        text: `Puedes adaptar la tienda al estilo visual de tu marca en **Personalizar tienda**:\n\n• **Colores:** Cambia el color primario (botones, cabeceras) y secundario.\n• **Banner publicitario:** Carga una imagen llamativa para la portada.\n• **Textos:** Escribe el título de bienvenida y el eslogan de tu negocio.\n\nAl hacer clic en "Guardar Cambios", tu tienda pública se actualizará automáticamente sin necesidad de programar.`,
        actionLinks: [
          { label: 'Ir a Personalizar Tienda', route: '/admin/personalizar-tienda', icon: '🎨' }
        ],
        options: [
          {
            id: 'theme-to-store',
            label: '🌐 ¿Dónde ven mis clientes la tienda?',
            action: () => this.explainStorefront()
          },
          {
            id: 'theme-to-home',
            label: '🏠 Volver al Menú Principal',
            action: () => this.initWelcomeMessage()
          }
        ],
        timestamp: new Date()
      }
    ]);
  }

  explainOrders(): void {
    this.pushUserMessage('💳 ¿Cómo funcionan las ventas y pedidos?');
    this.shouldScrollToBottom = true;

    this.messages.update(m => [
      ...m,
      {
        id: 'faq-orders-' + Date.now(),
        role: 'assistant',
        text: `El flujo de ventas es totalmente automático:\n\n1. El cliente entra a tu tienda, agrega productos al carrito y hace checkout.\n2. El cliente selecciona su método de pago (Pago Móvil o Transferencia bancaria) y registra su referencia.\n3. En tu módulo **Ventas & Pedidos** recibes la orden con estatus "Pendiente".\n4. Revisas la referencia de pago y marcas el pedido como **Pagado** y luego **Enviado**.\n5. El cliente puede consultar el estado de su envío con su código de rastreo.`,
        actionLinks: [
          { label: 'Ir a Ventas & Pedidos', route: '/admin/pedidos', icon: '🛍️' }
        ],
        options: [
          {
            id: 'orders-to-tour',
            label: '🚀 Ver el recorrido guiado completo',
            primary: true,
            action: () => this.startTour()
          },
          {
            id: 'orders-to-home',
            label: '🏠 Volver al Menú Principal',
            action: () => this.initWelcomeMessage()
          }
        ],
        timestamp: new Date()
      }
    ]);
  }

  explainStorefront(): void {
    this.pushUserMessage('🌐 ¿Dónde ven mis clientes la tienda pública?');
    this.shouldScrollToBottom = true;

    const config = this.tenantConfigService.configuracion();
    const slug = config?.subdominio || 'acmecorp';
    const storeUrl = `/tienda/${slug}`;

    this.messages.update(m => [
      ...m,
      {
        id: 'faq-store-' + Date.now(),
        role: 'assistant',
        text: `Tu tienda online pública ya tiene una dirección web asignada:\n\n🔗 **${storeUrl}**\n\nPuedes compartir este enlace en tus redes sociales (Instagram, WhatsApp, TikTok) o con tus clientes para que hagan compras en cualquier momento.\n\n¡Los pedidos llegarán directamente a tu panel!`,
        actionLinks: [
          { label: 'Abrir mi Tienda en otra pestaña', externalUrl: storeUrl, icon: '🛒' }
        ],
        options: [
          {
            id: 'store-to-modules',
            label: '📦 Ver todos los módulos del panel',
            action: () => this.showAllModules()
          },
          {
            id: 'store-to-home',
            label: '🏠 Volver al Menú Principal',
            action: () => this.initWelcomeMessage()
          }
        ],
        timestamp: new Date()
      }
    ]);
  }

  // ─────────────────────────────────────────────────────────────────────────────
  // BÚSQUEDA INTERACTIVA POR PALABRAS CLAVE LOCALES
  // ─────────────────────────────────────────────────────────────────────────────

  handleSearchSubmit(): void {
    const query = this.searchQuery.trim().toLowerCase();
    if (!query) return;

    this.pushUserMessage(this.searchQuery);
    this.searchQuery = '';
    this.shouldScrollToBottom = true;

    // Reconocimiento de intención estructurada sin llamadas externas ni IA
    if (query.includes('recorrido') || query.includes('tour') || query.includes('paso') || query.includes('inicio') || query.includes('empezar') || query.includes('hola')) {
      this.goToTourStep(1);
    } else if (query.includes('producto') || query.includes('stock') || query.includes('inventario') || query.includes('precio') || query.includes('articulo')) {
      this.explainProducts();
    } else if (query.includes('tema') || query.includes('color') || query.includes('diseño') || query.includes('banner') || query.includes('logo') || query.includes('personalizar')) {
      this.explainTheme();
    } else if (query.includes('pedido') || query.includes('venta') || query.includes('orden') || query.includes('pago') || query.includes('transferencia')) {
      this.explainOrders();
    } else if (query.includes('modulo') || query.includes('menu') || query.includes('seccion') || query.includes('opciones')) {
      this.showAllModules();
    } else if (query.includes('tienda') || query.includes('publica') || query.includes('link') || query.includes('url') || query.includes('cliente')) {
      this.explainStorefront();
    } else if (query.includes('excel') || query.includes('csv') || query.includes('importar') || query.includes('masivo')) {
      this.messages.update(m => [
        ...m,
        {
          id: 'search-import-' + Date.now(),
          role: 'assistant',
          text: `Para importar productos o clientes desde Excel:\n\n1. Ve al módulo **Importar datos**.\n2. Descarga la plantilla CSV oficial.\n3. Rellena los datos y súbela.\nEl sistema validará los registros y los creará al instante.`,
          actionLinks: [
            { label: 'Ir a Importar datos', route: '/admin/importar', icon: '📥' }
          ],
          options: [
            { id: 'opt-h', label: '🏠 Menú Principal', action: () => this.initWelcomeMessage() }
          ],
          timestamp: new Date()
        }
      ]);
    } else if (query.includes('usuario') || query.includes('vendedor') || query.includes('rol') || query.includes('permiso')) {
      this.messages.update(m => [
        ...m,
        {
          id: 'search-users-' + Date.now(),
          role: 'assistant',
          text: `En el módulo **Usuarios** puedes registrar a tus vendedores o colaboradores, y en **Roles** definir qué pantallas pueden consultar o editar para mantener tu información segura.`,
          actionLinks: [
            { label: 'Ir a Usuarios', route: '/admin/usuarios', icon: '👥' },
            { label: 'Ir a Roles', route: '/admin/roles', icon: '🛡️' }
          ],
          options: [
            { id: 'opt-h', label: '🏠 Menú Principal', action: () => this.initWelcomeMessage() }
          ],
          timestamp: new Date()
        }
      ]);
    } else {
      // Respuesta de fallback pedagógica
      this.messages.update(m => [
        ...m,
        {
          id: 'search-fallback-' + Date.now(),
          role: 'assistant',
          text: `Como soy un manual interactivo estructurado, te puedo guiar mejor a través de las opciones paso a paso o por los temas principales.\n\n¿Qué te gustaría hacer ahora?`,
          options: [
            {
              id: 'fb-tour',
              label: '🚀 Recorrido paso a paso para crear tu tienda',
              primary: true,
              action: () => this.startTour()
            },
            {
              id: 'fb-modules',
              label: '📋 Explorar todos los módulos del sistema',
              action: () => this.showAllModules()
            },
            {
              id: 'fb-home',
              label: '🏠 Volver al Menú Principal',
              action: () => this.initWelcomeMessage()
            }
          ],
          timestamp: new Date()
        }
      ]);
    }
  }

  executeOption(option: GuideOption): void {
    option.action();
  }

  private pushUserMessage(text: string): void {
    this.messages.update(m => [
      ...m,
      {
        id: 'user-' + Date.now(),
        role: 'user',
        text,
        timestamp: new Date()
      }
    ]);
  }
}
