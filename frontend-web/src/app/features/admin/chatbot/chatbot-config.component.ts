import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ChatbotAdminService, ConfiguracionChatbotResponse, ConfiguracionChatbotCreateRequest } from '../../../core/services/chatbot-admin.service';

@Component({
  selector: 'app-chatbot-config',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="p-6">
      <h2 class="text-2xl font-bold mb-6">Configuración del Chatbot</h2>

      <form (ngSubmit)="guardarConfiguracion()" class="space-y-6 max-w-2xl">
        <!-- Mensaje de bienvenida -->
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">Mensaje de bienvenida</label>
          <textarea
            [(ngModel)]="config.mensajeBienvenida"
            name="mensajeBienvenida"
            rows="3"
            class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
            placeholder="¡Hola! ¿En qué puedo ayudarte hoy?"></textarea>
        </div>

        <!-- Política de envíos -->
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">Política de envíos</label>
          <textarea
            [(ngModel)]="config.politicaEnvios"
            name="politicaEnvios"
            rows="4"
            class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
            placeholder="Describe tu política de envíos..."></textarea>
        </div>

        <!-- Política de devoluciones -->
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">Política de devoluciones</label>
          <textarea
            [(ngModel)]="config.politicaDevoluciones"
            name="politicaDevoluciones"
            rows="4"
            class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
            placeholder="Describe tu política de devoluciones..."></textarea>
        </div>

        <!-- Política de pagos -->
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">Política de pagos</label>
          <textarea
            [(ngModel)]="config.politicaPagos"
            name="politicaPagos"
            rows="4"
            class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
            placeholder="Describe tus métodos de pago aceptados..."></textarea>
        </div>

        <!-- Horario de atención -->
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">Horario de atención</label>
          <input
            [(ngModel)]="config.horarioAtencion"
            name="horarioAtencion"
            type="text"
            class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
            placeholder="Lunes a Viernes 9:00 - 18:00">
        </div>

        <!-- Activo -->
        <div class="flex items-center">
          <input
            [(ngModel)]="config.activo"
            name="activo"
            type="checkbox"
            id="activo"
            class="w-4 h-4 text-blue-600 border-gray-300 rounded focus:ring-blue-500">
          <label for="activo" class="ml-2 text-sm text-gray-700">Chatbot activo</label>
        </div>

        <!-- Botones -->
        <div class="flex gap-4">
          <button
            type="submit"
            [disabled]="guardando"
            class="px-6 py-2 bg-blue-600 hover:bg-blue-700 disabled:bg-gray-400 text-white rounded-lg transition-colors">
            {{ guardando ? 'Guardando...' : 'Guardar configuración' }}
          </button>
        </div>
      </form>

      <div *ngIf="mensajeExito" class="mt-4 p-4 bg-green-100 text-green-700 rounded-lg">
        {{ mensajeExito }}
      </div>
    </div>
  `,
  styles: [`
    :host {
      display: block;
    }
  `]
})
export class ChatbotConfigComponent implements OnInit {
  config: ConfiguracionChatbotCreateRequest = {
    activo: true
  };
  guardando = false;
  mensajeExito = '';

  constructor(private chatbotAdminService: ChatbotAdminService) {}

  ngOnInit(): void {
    this.cargarConfiguracion();
  }

  cargarConfiguracion(): void {
    this.chatbotAdminService.getConfiguracion().subscribe({
      next: (config) => {
        if (config) {
          this.config = {
            mensajeBienvenida: config.mensajeBienvenida || '',
            politicaEnvios: config.politicaEnvios || '',
            politicaDevoluciones: config.politicaDevoluciones || '',
            politicaPagos: config.politicaPagos || '',
            horarioAtencion: config.horarioAtencion || '',
            activo: config.activo
          };
        }
      },
      error: (error) => {
        console.error('Error cargando configuración:', error);
      }
    });
  }

  guardarConfiguracion(): void {
    this.guardando = true;
    this.mensajeExito = '';

    this.chatbotAdminService.guardarConfiguracion(this.config).subscribe({
      next: () => {
        this.guardando = false;
        this.mensajeExito = 'Configuración guardada exitosamente';
        setTimeout(() => this.mensajeExito = '', 3000);
      },
      error: (error) => {
        console.error('Error guardando configuración:', error);
        this.guardando = false;
      }
    });
  }
}
