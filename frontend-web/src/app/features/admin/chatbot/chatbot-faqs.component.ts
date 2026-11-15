import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ChatbotAdminService, FaqTenantResponse, FaqTenantCreateRequest } from '../../../core/services/chatbot-admin.service';

@Component({
  selector: 'app-chatbot-faqs',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="p-6">
      <h2 class="text-2xl font-bold mb-6">Preguntas Frecuentes (FAQs)</h2>

      <!-- Formulario de nueva FAQ -->
      <div class="bg-white p-4 rounded-lg shadow mb-6">
        <h3 class="text-lg font-semibold mb-4">Agregar nueva FAQ</h3>
        <form (ngSubmit)="crearFaq()" class="space-y-4">
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-2">Pregunta</label>
            <input
              [(ngModel)]="nuevaFaq.pregunta"
              name="pregunta"
              type="text"
              required
              class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
              placeholder="¿Cuál es tu política de envíos?">
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-2">Respuesta</label>
            <textarea
              [(ngModel)]="nuevaFaq.respuesta"
              name="respuesta"
              rows="3"
              required
              class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
              placeholder="Nuestros envíos tardan 3-5 días hábiles..."></textarea>
          </div>
          <div class="flex gap-4">
            <div class="flex-1">
              <label class="block text-sm font-medium text-gray-700 mb-2">Orden</label>
              <input
                [(ngModel)]="nuevaFaq.orden"
                name="orden"
                type="number"
                required
                class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
                placeholder="1">
            </div>
            <div class="flex items-center pt-6">
              <input
                [(ngModel)]="nuevaFaq.activo"
                name="activo"
                type="checkbox"
                id="nuevoActivo"
                class="w-4 h-4 text-blue-600 border-gray-300 rounded focus:ring-blue-500">
              <label for="nuevoActivo" class="ml-2 text-sm text-gray-700">Activo</label>
            </div>
          </div>
          <button
            type="submit"
            [disabled]="guardando"
            class="px-4 py-2 bg-blue-600 hover:bg-blue-700 disabled:bg-gray-400 text-white rounded-lg transition-colors">
            {{ guardando ? 'Agregando...' : 'Agregar FAQ' }}
          </button>
        </form>
      </div>

      <!-- Lista de FAQs -->
      <div class="bg-white rounded-lg shadow">
        <div class="p-4 border-b border-gray-200">
          <h3 class="text-lg font-semibold">FAQs existentes</h3>
        </div>
        <div *ngIf="loading" class="p-4 text-center text-gray-500">
          Cargando FAQs...
        </div>
        <div *ngIf="!loading && faqs().length === 0" class="p-4 text-center text-gray-500">
          No hay FAQs configuradas
        </div>
        <div *ngFor="let faq of faqs()" class="p-4 border-b border-gray-200 last:border-b-0">
          <div *ngIf="faqEditandoId !== faq.id">
            <div class="flex justify-between items-start">
              <div class="flex-1">
                <p class="font-medium text-gray-900">{{ faq.pregunta }}</p>
                <p class="text-gray-600 mt-1">{{ faq.respuesta }}</p>
                <div class="flex gap-4 mt-2 text-sm text-gray-500">
                  <span>Orden: {{ faq.orden }}</span>
                  <span [class]="faq.activo ? 'text-green-600' : 'text-red-600'">
                    {{ faq.activo ? 'Activo' : 'Inactivo' }}
                  </span>
                </div>
              </div>
              <div class="flex gap-2 ml-4">
                <button
                  (click)="editarFaq(faq)"
                  class="px-3 py-1 text-sm bg-gray-100 hover:bg-gray-200 rounded transition-colors">
                  Editar
                </button>
                <button
                  (click)="eliminarFaq(faq.id)"
                  class="px-3 py-1 text-sm bg-red-100 hover:bg-red-200 text-red-700 rounded transition-colors">
                  Eliminar
                </button>
              </div>
            </div>
          </div>

          <!-- Formulario de edición -->
          <div *ngIf="faqEditandoId === faq.id" class="space-y-4 mt-4">
            <div>
              <label class="block text-sm font-medium text-gray-700 mb-2">Pregunta</label>
              <input
                [(ngModel)]="faqEditando.pregunta"
                name="preguntaEdit"
                type="text"
                class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500">
            </div>
            <div>
              <label class="block text-sm font-medium text-gray-700 mb-2">Respuesta</label>
              <textarea
                [(ngModel)]="faqEditando.respuesta"
                name="respuestaEdit"
                rows="3"
                class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"></textarea>
            </div>
            <div class="flex gap-4">
              <div class="flex-1">
                <label class="block text-sm font-medium text-gray-700 mb-2">Orden</label>
                <input
                  [(ngModel)]="faqEditando.orden"
                  name="ordenEdit"
                  type="number"
                  class="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500">
              </div>
              <div class="flex items-center pt-6">
                <input
                  [(ngModel)]="faqEditando.activo"
                  name="activoEdit"
                  type="checkbox"
                  id="activoEdit"
                  class="w-4 h-4 text-blue-600 border-gray-300 rounded focus:ring-blue-500">
                <label for="activoEdit" class="ml-2 text-sm text-gray-700">Activo</label>
              </div>
            </div>
            <div class="flex gap-2">
              <button
                (click)="guardarEdicion()"
                [disabled]="guardando"
                class="px-4 py-2 bg-blue-600 hover:bg-blue-700 disabled:bg-gray-400 text-white rounded-lg transition-colors">
                {{ guardando ? 'Guardando...' : 'Guardar' }}
              </button>
              <button
                (click)="cancelarEdicion()"
                class="px-4 py-2 bg-gray-100 hover:bg-gray-200 rounded-lg transition-colors">
                Cancelar
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    :host {
      display: block;
    }
  `]
})
export class ChatbotFaqsComponent implements OnInit {
  faqs = signal<FaqTenantResponse[]>([]);
  loading = false;
  guardando = false;

  nuevaFaq: FaqTenantCreateRequest = {
    pregunta: '',
    respuesta: '',
    orden: 0,
    activo: true
  };

  faqEditandoId: string | null = null;
  faqEditando: FaqTenantCreateRequest = {
    pregunta: '',
    respuesta: '',
    orden: 0,
    activo: true
  };

  constructor(private chatbotAdminService: ChatbotAdminService) {}

  ngOnInit(): void {
    this.cargarFaqs();
  }

  cargarFaqs(): void {
    this.loading = true;
    this.chatbotAdminService.listarFaqs().subscribe({
      next: (faqs) => {
        this.faqs.set(faqs);
        this.loading = false;
      },
      error: (error) => {
        console.error('Error cargando FAQs:', error);
        this.loading = false;
      }
    });
  }

  crearFaq(): void {
    this.guardando = true;
    this.chatbotAdminService.crearFaq(this.nuevaFaq).subscribe({
      next: () => {
        this.guardando = false;
        this.nuevaFaq = { pregunta: '', respuesta: '', orden: 0, activo: true };
        this.cargarFaqs();
      },
      error: (error) => {
        console.error('Error creando FAQ:', error);
        this.guardando = false;
      }
    });
  }

  editarFaq(faq: FaqTenantResponse): void {
    this.faqEditandoId = faq.id;
    this.faqEditando = {
      pregunta: faq.pregunta,
      respuesta: faq.respuesta,
      orden: faq.orden,
      activo: faq.activo
    };
  }

  guardarEdicion(): void {
    if (!this.faqEditandoId) return;

    this.guardando = true;
    this.chatbotAdminService.actualizarFaq(this.faqEditandoId, this.faqEditando).subscribe({
      next: () => {
        this.guardando = false;
        this.faqEditandoId = null;
        this.cargarFaqs();
      },
      error: (error) => {
        console.error('Error actualizando FAQ:', error);
        this.guardando = false;
      }
    });
  }

  cancelarEdicion(): void {
    this.faqEditandoId = null;
  }

  eliminarFaq(id: string): void {
    if (!confirm('¿Estás seguro de eliminar esta FAQ?')) return;

    this.chatbotAdminService.eliminarFaq(id).subscribe({
      next: () => {
        this.cargarFaqs();
      },
      error: (error) => {
        console.error('Error eliminando FAQ:', error);
      }
    });
  }
}
