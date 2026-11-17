export interface RegistroClienteRequest {
  nombre: string;
  email: string;
  telefono?: string;
  password: string;
}

export interface LoginClienteRequest {
  email: string;
  password: string;
}

export interface ClienteAuthResponse {
  token: string;
  id: string;
  nombre: string;
  email: string;
  telefono?: string;
  direccion?: string;
  tenantId: string;
  slug: string;
  emailVerificado?: boolean;
  mensaje?: string;
}

export interface ClientePerfil {
  id: string;
  nombre: string;
  email: string;
  telefono?: string;
  direccion?: string;
  ciNit?: string;
}

export interface ClienteActualizarPerfilRequest {
  nombre: string;
  telefono?: string;
  direccion?: string;
  ciNit?: string;
}

export interface ClientePedidoResumen {
  id: string;
  numeroPedido: string;
  fecha: string;
  total: number;
  estado: 'PENDIENTE' | 'PAGADO' | 'EN_PREPARACION' | 'ENTREGADO' | 'CANCELADO' | string;
  metodoPago: string;
  modalidadEntrega: string;
  cantidadItems: number;
}

export interface ClientePedidoItem {
  productoId?: string;
  productoNombre: string;
  varianteId?: string;
  varianteNombre?: string;
  sku?: string;
  cantidad: number;
  precioUnitario: number;
  subtotal: number;
}

export interface ClientePedidoTimelineEvent {
  estado: string;
  titulo: string;
  descripcion: string;
  fecha: string | null;
  completado: boolean;
  actual: boolean;
}

export interface ClientePedidoDetalle {
  id: string;
  numeroPedido: string;
  fecha: string;
  total: number;
  estado: string;
  metodoPago: string;
  modalidadEntrega: string;
  direccionEntrega?: string;
  sucursalNombre?: string;
  guiaTracking?: string;
  transportista?: string;
  productos: ClientePedidoItem[];
  lineaDeTiempo: ClientePedidoTimelineEvent[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

