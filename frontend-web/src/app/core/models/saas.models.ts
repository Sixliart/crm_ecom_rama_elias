export interface TenantPorPlan {
  planId: number;
  planNombre: string;
  cantidadTenants: number;
  porcentaje: number;
  mrrAportado: number;
}

export interface SuscripcionPorVencer {
  tenantId: string;
  tenantNombre: string;
  subdominio: string;
  planNombre: string;
  fechaVencimiento: string;
  diasRestantes: number;
  precioPlan: number;
}

export interface MrrHistoricoMes {
  mes: string;
  montoMrr: number;
  cobrosRealizados: number;
}

export interface SaasDashboardMetricas {
  mrr: number;
  mrrAnterior: number;
  crecimientoMrrPorcentaje: number;
  totalTenants: number;
  tenantsActivos: number;
  tenantsNuevosMes: number;
  tenantsCancelados: number;
  tasaChurn: number;
  tenantsPorPlan: TenantPorPlan[];
  suscripcionesPorVencer: SuscripcionPorVencer[];
  mrrHistorico6Meses: MrrHistoricoMes[];
}

export interface PlanSaaSAdmin {
  id: number;
  nombre: string;
  precioMensual: number;
  limiteUsuarios: number;
  limiteProductos: number;
  limiteSucursales: number;
  limiteConsultasIa: number;
  activo: boolean;
  cantidadTenants: number;
}

export interface PlanSaaSSaveRequest {
  nombre: string;
  precioMensual: number;
  limiteUsuarios: number;
  limiteProductos: number;
  limiteSucursales?: number;
  limiteConsultasIa?: number;
  activo?: boolean;
}

export interface PagoSaaS {
  id: string;
  tenantId: string;
  tenantNombre: string;
  tenantSubdominio: string;
  planNombre: string;
  monto: number;
  metodoPago: string;
  transaccionId: string;
  estado: 'PAGADO' | 'PENDIENTE' | 'VENCIDO' | string;
  createdAt: string;
}

export interface SimularPagoSaaSRequest {
  tenantId: string;
  planId?: number | null;
  monto: number;
  metodoPago: string;
  estado: string;
  mesesExtender?: number;
}

