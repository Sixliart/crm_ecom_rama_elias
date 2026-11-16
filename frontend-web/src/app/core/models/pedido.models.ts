export interface PedidoList {
  id: string;
  numeroPedido: string;
  clienteId?: string | null;
  clienteNombre: string;
  clienteEmail?: string | null;
  sucursalId?: number | null;
  sucursalNombre: string;
  vendedorId?: string | null;
  vendedorNombre: string;
  metodoPago: string;
  total: number;
  utilidad?: number | null;
  estado: 'COMPLETADO' | 'PENDIENTE' | 'CANCELADO' | string;
  createdAt: string;
  nombreComprador?: string | null;
  emailComprador?: string | null;
  telefonoComprador?: string | null;
  ciNitComprador?: string | null;
  estadoEnvio?: string | null;
}

export interface PedidoDetalleItem {
  id: number;
  productoId?: string | null;
  productoNombre: string;
  varianteId?: string | null;
  varianteNombre?: string | null;
  sku?: string | null;
  cantidad: number;
  precioUnitario: number;
  subtotal: number;
}

export interface PedidoDetail {
  id: string;
  numeroPedido: string;
  clienteId?: string | null;
  clienteNombre: string;
  clienteEmail?: string | null;
  clienteCiNit?: string | null;
  clienteTelefono?: string | null;
  sucursalId?: number | null;
  sucursalNombre: string;
  vendedorId?: string | null;
  vendedorNombre: string;
  metodoPago: string;
  total: number;
  utilidad?: number | null;
  estado: 'COMPLETADO' | 'PENDIENTE' | 'CANCELADO' | string;
  createdAt: string;
  detalles: PedidoDetalleItem[];
  nombreComprador?: string | null;
  emailComprador?: string | null;
  telefonoComprador?: string | null;
  ciNitComprador?: string | null;
  envioId?: string | null;
  estadoEnvio?: 'PENDIENTE' | 'PREPARACION' | 'EN_CAMINO' | 'ENTREGADO' | 'DEVUELTO' | 'CANCELADO' | string;
  numeroGuia?: string | null;
  transportista?: string | null;
  direccionEntrega?: string | null;
  modalidadEntrega?: string | null;
  fechaActualizacion?: string | null;
}

export interface EnvioUpdateRequest {
  estadoEnvio?: string;
  numeroGuia?: string;
  transportista?: string;
  notasLogistica?: string;
}

export interface PedidoItemRequest {
  varianteId: string;
  cantidad: number;
  precioUnitario?: number;
}

export interface PedidoCreateRequest {
  sucursalId: number;
  clienteId?: string | null;
  metodoPago?: 'EFECTIVO' | 'QR' | 'TRANSFERENCIA' | 'TARJETA' | string;
  items: PedidoItemRequest[];
}
