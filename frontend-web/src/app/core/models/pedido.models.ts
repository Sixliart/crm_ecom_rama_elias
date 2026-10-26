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
  estado: 'COMPLETADO' | 'PENDIENTE' | 'CANCELADO' | string;
  createdAt: string;
  nombreComprador?: string | null;
  emailComprador?: string | null;
  telefonoComprador?: string | null;
  ciNitComprador?: string | null;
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
  estado: 'COMPLETADO' | 'PENDIENTE' | 'CANCELADO' | string;
  createdAt: string;
  detalles: PedidoDetalleItem[];
  nombreComprador?: string | null;
  emailComprador?: string | null;
  telefonoComprador?: string | null;
  ciNitComprador?: string | null;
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

