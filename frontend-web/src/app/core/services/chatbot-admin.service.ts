import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_BASE_V1 } from '../util';

export interface ConfiguracionChatbotResponse {
  id: string;
  mensajeBienvenida: string;
  politicaEnvios: string;
  politicaDevoluciones: string;
  politicaPagos: string;
  horarioAtencion: string;
  activo: boolean;
}

export interface ConfiguracionChatbotCreateRequest {
  mensajeBienvenida?: string;
  politicaEnvios?: string;
  politicaDevoluciones?: string;
  politicaPagos?: string;
  horarioAtencion?: string;
  activo: boolean;
}

export interface FaqTenantResponse {
  id: string;
  pregunta: string;
  respuesta: string;
  orden: number;
  activo: boolean;
}

export interface FaqTenantCreateRequest {
  pregunta: string;
  respuesta: string;
  orden: number;
  activo?: boolean;
}

const API_BASE = `${API_BASE_V1}/admin/chatbot`;

@Injectable({
  providedIn: 'root'
})
export class ChatbotAdminService {
  private readonly apiUrl = API_BASE;

  constructor(private http: HttpClient) {}

  /**
   * Obtiene la configuración del chatbot del tenant.
   */
  getConfiguracion(): Observable<ConfiguracionChatbotResponse> {
    return this.http.get<ConfiguracionChatbotResponse>(`${this.apiUrl}/config`);
  }

  /**
   * Guarda la configuración del chatbot.
   */
  guardarConfiguracion(request: ConfiguracionChatbotCreateRequest): Observable<ConfiguracionChatbotResponse> {
    return this.http.put<ConfiguracionChatbotResponse>(`${this.apiUrl}/config`, request);
  }

  /**
   * Lista las FAQs del tenant.
   */
  listarFaqs(): Observable<FaqTenantResponse[]> {
    return this.http.get<FaqTenantResponse[]>(`${this.apiUrl}/faqs`);
  }

  /**
   * Crea una nueva FAQ.
   */
  crearFaq(request: FaqTenantCreateRequest): Observable<FaqTenantResponse> {
    return this.http.post<FaqTenantResponse>(`${this.apiUrl}/faqs`, request);
  }

  /**
   * Actualiza una FAQ existente.
   */
  actualizarFaq(id: string, request: FaqTenantCreateRequest): Observable<FaqTenantResponse> {
    return this.http.put<FaqTenantResponse>(`${this.apiUrl}/faqs/${id}`, request);
  }

  /**
   * Elimina una FAQ.
   */
  eliminarFaq(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/faqs/${id}`);
  }
}
