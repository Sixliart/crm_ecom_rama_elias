import { Component, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ChatbotService, ChatRequest, ChatResponse } from '../../core/services/chatbot.service';

interface Message {
  role: 'user' | 'assistant';
  content: string;
}

@Component({
  selector: 'app-chatbot-widget',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <!-- Botón flotante minimizado (pequeño cuadradito con bordes redondeados) -->
    <button
      *ngIf="!isOpen()"
      (click)="toggleChat()"
      class="fixed bottom-6 right-6 w-12 h-12 bg-blue-600 hover:bg-blue-700 text-white rounded-xl shadow-lg flex items-center justify-center transition-all duration-300 z-50 hover:scale-105 active:scale-95"
      title="Abrir chat">
      <svg xmlns="http://www.w3.org/2000/svg" class="w-6 h-6" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z" />
      </svg>
    </button>

    <!-- Panel de chat -->
    <div
      *ngIf="isOpen()"
      class="fixed bottom-6 right-6 w-96 h-[500px] bg-white rounded-2xl shadow-2xl flex flex-col z-50 transition-all duration-300">
      
      <!-- Header -->
      <div class="bg-blue-600 text-white p-4 rounded-t-2xl flex items-center justify-between">
        <div class="flex items-center gap-3">
          <div class="w-10 h-10 bg-white/20 rounded-full flex items-center justify-center">
            <svg xmlns="http://www.w3.org/2000/svg" class="w-6 h-6" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z" />
            </svg>
          </div>
          <div>
            <h3 class="font-semibold">Asistente Virtual</h3>
            <p class="text-xs text-blue-100">Formal y amistoso</p>
          </div>
        </div>
        <button
          (click)="toggleChat()"
          class="text-white hover:text-blue-100 p-1.5 rounded-lg hover:bg-white/10 transition-colors flex items-center justify-center"
          title="Minimizar">
          <svg xmlns="http://www.w3.org/2000/svg" class="w-6 h-6" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M20 12H4" />
          </svg>
        </button>
      </div>

      <!-- Mensajes -->
      <div class="flex-1 overflow-y-auto p-4 space-y-4 bg-gray-50">
        <div *ngIf="messages().length === 0" class="text-center text-gray-500 py-8">
          <p class="text-sm">¡Hola! ¿En qué puedo ayudarte hoy?</p>
        </div>

        <div *ngFor="let msg of messages()" [ngClass]="{
          'flex justify-end': msg.role === 'user',
          'flex justify-start': msg.role === 'assistant'
        }">
          <div [ngClass]="{
            'bg-blue-600 text-white rounded-2xl rounded-br-md max-w-[80%]': msg.role === 'user',
            'bg-white border border-gray-200 rounded-2xl rounded-bl-md max-w-[80%]': msg.role === 'assistant'
          }" class="px-4 py-2 shadow-sm">
            <p class="text-sm whitespace-pre-wrap">{{ msg.content }}</p>
          </div>
        </div>

        <div *ngIf="isLoading" class="flex justify-start">
          <div class="bg-white border border-gray-200 rounded-2xl rounded-bl-md px-4 py-2">
            <div class="flex space-x-2">
              <div class="w-2 h-2 bg-gray-400 rounded-full animate-bounce"></div>
              <div class="w-2 h-2 bg-gray-400 rounded-full animate-bounce" style="animation-delay: 0.1s"></div>
              <div class="w-2 h-2 bg-gray-400 rounded-full animate-bounce" style="animation-delay: 0.2s"></div>
            </div>
          </div>
        </div>
      </div>

      <!-- Input -->
      <div class="p-4 border-t border-gray-200 bg-white rounded-b-2xl">
        <form (ngSubmit)="sendMessage()" class="flex gap-2">
          <input
            [(ngModel)]="userMessage"
            name="userMessage"
            (keyup.enter)="sendMessage()"
            type="text"
            placeholder="Escribe tu mensaje..."
            [disabled]="isLoading"
            class="flex-1 px-4 py-2 border border-gray-300 rounded-full focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent disabled:bg-gray-100"
          />
          <button
            type="submit"
            [disabled]="isLoading || !userMessage.trim()"
            class="px-4 py-2 bg-blue-600 hover:bg-blue-700 disabled:bg-gray-300 text-white rounded-full transition-colors">
            <svg xmlns="http://www.w3.org/2000/svg" class="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 19l9 2-9-18-9 18 9-2zm0 0v-8" />
            </svg>
          </button>
        </form>
      </div>
    </div>
  `,
  styles: [`
    :host {
      display: block;
    }
  `]
})
export class ChatbotWidgetComponent {
  isOpen = signal(false);
  messages = signal<Message[]>([]);
  userMessage = '';
  isLoading = false;
  conversationId: string | null = null;

  constructor(private chatbotService: ChatbotService) {}

  toggleChat(): void {
    this.isOpen.set(!this.isOpen());
  }

  sendMessage(): void {
    const message = this.userMessage.trim();
    if (!message || this.isLoading) {
      return;
    }

    // Agregar mensaje del usuario
    this.messages.update(m => [...m, { role: 'user', content: message }]);
    this.userMessage = '';
    this.isLoading = true;

    // Enviar al backend
    const request: ChatRequest = {
      message,
      conversationId: this.conversationId || undefined
    };

    this.chatbotService.chat(request).subscribe({
      next: (response: ChatResponse) => {
        // Guardar conversation_id
        this.conversationId = response.conversationId;

        // Agregar respuesta del asistente
        this.messages.update(m => [...m, { role: 'assistant', content: response.response }]);
        this.isLoading = false;
      },
      error: (error) => {
        console.error('Error en chatbot:', error);
        this.messages.update(m => [...m, {
          role: 'assistant',
          content: 'Lo siento, hubo un error al procesar tu mensaje. Por favor intenta nuevamente.'
        }]);
        this.isLoading = false;
      }
    });
  }
}
