export interface ClienteAdminList {
  id: string;
  razonSocialONombre: string;
  ciNit?: string | null;
  email?: string | null;
  telefono?: string | null;
  direccion?: string | null;
  clvAcumulado: number;
  totalPedidos: number;
  fechaUltimaCompra?: string | null;
  activo: boolean;
  origen: 'PORTAL_WEB' | 'TIENDA_ONLINE' | 'CRM_LEAD' | 'REGISTRO_MANUAL' | string;
  createdAt: string;
}

export interface ClienteAdminPedidoItem {
  id: string;
  numeroPedido: string;
  total: number;
  estado: string;
  metodoPago: string;
  canalOrigen: string;
  sucursalNombre: string;
  createdAt: string;
  cantidadItems: number;
  productosResumen: string;
}

export interface ClienteAdminDetail {
  id: string;
  razonSocialONombre: string;
  ciNit?: string | null;
  email?: string | null;
  telefono?: string | null;
  direccion?: string | null;
  clvAcumulado: number;
  totalPedidos: number;
  ticketPromedio: number;
  fechaUltimaCompra?: string | null;
  activo: boolean;
  origen: string;
  tienePortalAuth: boolean;
  createdAt: string;
  pedidos: ClienteAdminPedidoItem[];
}

export interface ClienteAdminEstadisticas {
  totalClientes: number;
  clientesActivos: number;
  clientesConCompras: number;
  totalFacturadoClientes: number;
  ticketPromedioGeneral: number;
}

export interface ClienteAdminCreateRequest {
  razonSocialONombre: string;
  ciNit?: string;
  email?: string;
  telefono?: string;
  direccion?: string;
}

export interface ClienteAdminUpdateRequest {
  razonSocialONombre: string;
  ciNit?: string;
  email?: string;
  telefono?: string;
  direccion?: string;
  activo?: boolean;
}
