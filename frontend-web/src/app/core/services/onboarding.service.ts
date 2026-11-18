import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { PlanSaaS } from '../models/tenant.models';
import {
  OnboardingRequest,
  OnboardingResponse,
  IniciarPagoQRRequest,
  IniciarPagoQRResponse,
  EstadoPagoQRResponse
} from '../models/onboarding.models';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/public/onboarding`;

/**
 * Servicio para el flujo público de registro Self-Service (Onboarding).
 *
 * Estos endpoints son completamente públicos y NO requieren JWT ni
 * el interceptor de autenticación.
 */
@Injectable({ providedIn: 'root' })
export class OnboardingService {
  private readonly http = inject(HttpClient);

  /**
   * Obtiene la lista de planes SaaS disponibles para el registro público.
   * Endpoint: GET /api/v1/public/onboarding/planes
   */
  getPlanesPublicos(): Observable<PlanSaaS[]> {
    return this.http.get<PlanSaaS[]>(`${API_BASE}/planes`);
  }

  /**
   * Registra una nueva empresa a través del flujo de onboarding público.
   * Endpoint: POST /api/v1/public/onboarding/register
   */
  registrarEmpresa(req: OnboardingRequest): Observable<OnboardingResponse> {
    return this.http.post<OnboardingResponse>(`${API_BASE}/register`, req);
  }

  /**
   * Inicia una sesión asíncrona de pago con código QR.
   * Endpoint: POST /api/v1/public/onboarding/qr-iniciar
   */
  iniciarPagoQR(req: IniciarPagoQRRequest): Observable<IniciarPagoQRResponse> {
    return this.http.post<IniciarPagoQRResponse>(`${API_BASE}/qr-iniciar`, req);
  }

  /**
   * Consulta el estado de una sesión de pago QR (soporte de polling).
   * Endpoint: GET /api/v1/public/onboarding/qr-status/{txId}
   */
  verificarEstadoPagoQR(txId: string): Observable<EstadoPagoQRResponse> {
    return this.http.get<EstadoPagoQRResponse>(`${API_BASE}/qr-status/${txId}`);
  }

  /**
   * Confirma remotamente el pago QR desde el celular del cliente.
   * Endpoint: POST /api/v1/public/onboarding/qr-confirmar-movil/{txId}
   */
  confirmarPagoQRMovil(txId: string): Observable<OnboardingResponse> {
    return this.http.post<OnboardingResponse>(`${API_BASE}/qr-confirmar-movil/${txId}`, {});
  }

  /**
   * Envía un código OTP de 6 dígitos a través de Mailtrap antes de pagar.
   * Endpoint: POST /api/v1/public/onboarding/enviar-codigo-verificacion
   */
  enviarCodigoVerificacion(email: string, nombreCompleto: string, subdominio: string): Observable<{ valido: boolean; mensaje: string }> {
    return this.http.post<{ valido: boolean; mensaje: string }>(`${API_BASE}/enviar-codigo-verificacion`, {
      email,
      nombreCompleto,
      subdominio
    });
  }

  /**
   * Valida el código OTP de 6 dígitos ingresado por el usuario.
   * Endpoint: POST /api/v1/public/onboarding/validar-codigo-verificacion
   */
  validarCodigoVerificacion(email: string, codigo: string): Observable<{ valido: boolean; mensaje: string; verificationToken?: string }> {
    return this.http.post<{ valido: boolean; mensaje: string; verificationToken?: string }>(`${API_BASE}/validar-codigo-verificacion`, {
      email,
      codigo
    });
  }
}
