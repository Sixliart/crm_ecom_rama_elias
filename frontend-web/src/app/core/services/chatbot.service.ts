import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface ChatRequest {
  message: string;
  conversationId?: string;
}

export interface ChatResponse {
  response: string;
  conversationId: string;
}

@Injectable({
  providedIn: 'root'
})
export class ChatbotService {
  private readonly apiUrl = '/api/v1/public/chatbot/chat';

  constructor(private http: HttpClient) {}

  /**
   * Envía un mensaje al chatbot y recibe una respuesta.
   * El subdominio se extrae automáticamente del hostname actual.
   *
   * @param request mensaje del usuario y conversation_id opcional
   * @returns respuesta del chatbot con conversation_id
   */
  chat(request: ChatRequest): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(this.apiUrl, request);
  }

  /**
   * Extrae el subdominio del hostname actual.
   * Ejemplo: mitienda.tudominio.com → mitienda
   */
  extractSubdomain(): string | null {
    const hostname = window.location.hostname;

    // Si es localhost o IP, no hay subdominio
    if (hostname === 'localhost' || hostname === '127.0.0.1' || /^\d+\.\d+\.\d+\.\d+$/.test(hostname)) {
      return null;
    }

    // Extraer primera parte antes del primer punto
    const parts = hostname.split('.');
    if (parts.length >= 2) {
      return parts[0];
    }

    return null;
  }
}
