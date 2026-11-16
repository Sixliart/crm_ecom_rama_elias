export type ModalidadEnvio = 'RETIRO_SUCURSAL' | 'DELIVERY_DOMICILIO';
export type MetodoPago = 'QR' | 'TARJETA' | 'TRANSFERENCIA' | 'EFECTIVO';

export interface CatalogoVariante {
  id: string;
  sku: string;
  nombreVariante: string;
  precio: number;
  stockDisponible: number;
  disponible: boolean;
}

export interface CatalogoProducto {
  id: string;
  nombre: string;
  descripcion: string;
  categoriaNombre: string;
  imagenUrl?: string | null;
  variantes: CatalogoVariante[];
}

export interface SucursalInfo {
  id: number;
  nombre: string;
  direccion: string;
  telefono: string;
}

export interface TenantPublicInfo {
  tenantId?: string;
  nombreComercial: string;
  subdominio: string;
  logoUrl?: string | null;
  colorPrimario?: string;
  colorSecundario?: string;
  moneda?: string;
}

export interface TiendaPublicaInfo {
  tenantId: string;
  subdominio: string;
  nombreComercial: string;
  logoUrl?: string | null;
  moneda: string;
  colorPrimario: string;
  sucursales: SucursalInfo[];
  productos: CatalogoProducto[];
}

export interface CarritoItem {
  id: number;
  varianteId: string;
  productoNombre: string;
  varianteNombre: string;
  sku: string;
  precioUnitario: number;
  cantidad: number;
  subtotal: number;
  stockDisponible: number;
}

export interface Carrito {
  id: string | null;
  sessionToken: string;
  items: CarritoItem[];
  subtotal: number;
  totalItems: number;
}

export interface AgregarItemRequest {
  varianteId: string;
  cantidad: number;
}

export interface ActualizarCantidadRequest {
  cantidad: number;
}

export interface CheckoutRequest {
  subdominio?: string;
  sucursalId: number;
  nombreCliente: string;
  emailCliente?: string;
  telefonoCliente?: string;
  ciNitCliente?: string;
  modalidadEnvio: ModalidadEnvio;
  direccionDestino?: string;
  metodoPago: MetodoPago;
  sessionToken?: string;
  total?: number;
  montoTotal?: number;
}

export interface CheckoutResponse {
  pedidoId: string;
  numeroPedido: string;
  total: number;
  fechaExpiracionReserva: string;
  qrPayload?: string;
  estado: string;
  guiaTracking?: string;
  metodoPago?: string;
}

export interface ConfirmarPagoRequest {
  transaccionId?: string;
}

export interface RastreoItem {
  productoNombre: string;
  varianteNombre?: string | null;
  cantidad: number;
  subtotal: number;
}

export interface RastreoPedidoPublico {
  numeroPedido: string;
  estadoPedido: string;
  fechaCreacion: string;
  modalidadEntrega: string;
  estadoEnvio: string;
  numeroGuia?: string | null;
  transportista?: string | null;
  sucursalRetiroNombre?: string | null;
  items: RastreoItem[];
  total: number;
  moneda: string;
}
