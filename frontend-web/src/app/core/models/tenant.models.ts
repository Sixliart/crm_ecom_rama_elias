/**
 * Plan SaaS disponible para asignar a un tenant.
 * El id es numérico (PK autoincremental en el backend).
 */
export interface PlanSaaS {
  id: number;
  nombre: string;
  precioMensual: number;
  limiteUsuarios: number;
  limiteProductos: number;
  limiteSucursales?: number;
}

/**
 * Payload para solicitud de upgrade de plan SaaS por parte del tenant.
 */
export interface UpgradePlanRequest {
  nuevoPlanId: number;
  metodoPago: string;
  numeroTarjeta?: string;
  titular?: string;
  expiracion?: string;
  cvv?: string;
  referenciaQR?: string;
}

/**
 * Respuesta del endpoint POST /api/v1/admin/tenant/upgrade-plan
 */
export interface UpgradePlanResponse {
  planId: number;
  nombrePlan: string;
  nuevoMonto: number;
  estadoSuscripcion: string;
  fechaVencimiento: string;
}

/**
 * Tenant (empresa cliente) registrado en la plataforma.
 * El id es UUID generado por Spring Boot — se representa como string.
 */
export interface Tenant {
  id: string;
  nombreComercial: string;
  subdominio: string;
  estadoSuscripcion: string;
  planSaaSId?: number;
  planNombre: string;
  activo: boolean;
  fechaAlta?: string;
  ultimoAcceso?: string;
  fechaVencimientoPlan?: string;
}

/**
 * Payload enviado al endpoint POST /api/v1/tenants
 * para registrar una nueva empresa en la plataforma.
 */
export interface TenantCreateRequest {
  nombreComercial: string;
  subdominio: string;
  planSaaSId: number;
}

/**
 * Usuario interno de un tenant, devuelto por
 * GET /api/v1/tenants/{tenantId}/usuarios
 */
export interface UsuarioTenant {
  id: string;
  tenantId: string;
  nombreCompleto: string;
  email: string;
  rolNombre: string;
  activo: boolean;
  createdAt: string;
}

/**
 * Payload enviado al endpoint POST /api/v1/tenants/{tenantId}/usuarios
 * para dar de alta un usuario interno en una empresa.
 */
export interface UsuarioTenantCreateRequest {
  nombreCompleto: string;
  email: string;
  password: string;
  rolNombre: string;
}
