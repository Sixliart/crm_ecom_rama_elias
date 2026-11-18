import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_BASE_V1 } from '../util';

export interface ChatRequest {
  message: string;
  conversationId?: string;
}

export interface ChatResponse {
  response: string;
  conversationId: string;
}

const API_BASE = `${API_BASE_V1}/public/chatbot/chat`;

@Injectable({
  providedIn: 'root'
})
export class ChatbotService {
  private readonly apiUrl = API_BASE;

  constructor(private http: HttpClient) {}

  /**
   * Envía un mensaje al chatbot y recibe una respuesta.
   * El subdominio se extrae automáticamente del hostname actual o de la ruta.
   *
   * @param request mensaje del usuario y conversation_id opcional
   * @returns respuesta del chatbot con conversation_id
   */
  chat(request: ChatRequest): Observable<ChatResponse> {
    const subdomain = this.extractSubdomain() || 'acmecorp';
    const headers = new HttpHeaders().set('X-Tenant-Subdomain', subdomain);
    return this.http.post<ChatResponse>(this.apiUrl, request, { headers });
  }

  /**
   * Extrae el subdominio del hostname actual o de la ruta URL.
   * Ejemplo: mitienda.tudominio.com → mitienda
   */
  extractSubdomain(): string | null {
    if (typeof window === 'undefined') return null;
    const hostname = window.location.hostname;

    // Si es localhost o IP, intentar extraer de la ruta /tienda/:slug
    if (hostname === 'localhost' || hostname === '127.0.0.1' || /^\d+\.\d+\.\d+\.\d+$/.test(hostname)) {
      const pathParts = window.location.pathname.split('/');
      const tiendaIdx = pathParts.indexOf('tienda');
      if (tiendaIdx !== -1 && pathParts[tiendaIdx + 1]) {
        return pathParts[tiendaIdx + 1];
      }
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
