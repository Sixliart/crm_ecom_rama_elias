/**
 * Payload enviado al endpoint POST /api/v1/public/onboarding/register
 * para registrar una nueva empresa de forma self-service.
 */
export interface OnboardingRequest {
  nombreComercial: string;
  subdominio: string;
  planSaaSId: number;
  adminNombreCompleto: string;
  adminEmail: string;
  adminPassword: string;
  metodoPago: 'TARJETA' | 'QR';
  /** Presente solo si metodoPago === 'TARJETA' */
  numeroTarjeta?: string;
  titular?: string;
  expiracion?: string;
  cvv?: string;
}

/**
 * Respuesta exitosa del endpoint de registro público de empresa.
 */
export interface OnboardingResponse {
  tenantId: string;
  nombreComercial: string;
  subdominio: string;
  adminEmail: string;
  planNombre: string;
  estadoSuscripcion: string;
  transaccionId: string;
  fechaVencimientoPlan: string;
  mensaje: string;
}

/**
 * Payload para iniciar una sesión de pago asíncrono con código QR.
 */
export interface IniciarPagoQRRequest {
  nombreComercial: string;
  subdominio: string;
  planSaaSId: number;
  adminNombreCompleto: string;
  adminEmail: string;
  adminPassword: string;
}

/**
 * Respuesta del backend al inicializar una sesión de pago con código QR.
 */
export interface IniciarPagoQRResponse {
  transaccionId: string;
  monto: number;
  planNombre: string;
  fechaExpiracion: string;
  qrPayload: string;
}

/**
 * Estado actual de la sesión de pago QR (soporte para polling).
 */
export interface EstadoPagoQRResponse {
  transaccionId: string;
  estado: string;
  aprobado: boolean;
  expirado: boolean;
  mensaje: string;
  onboardingResponse?: OnboardingResponse;
}
