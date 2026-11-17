// ─── Sucursal ─────────────────────────────────────────────────────────────────

/**
 * Representación de una Sucursal (punto de venta / bodega) devuelta por el backend.
 * Mapea el record SucursalResponse de Java.
 */
export interface Sucursal {
  id: number;
  tenantId: string;
  nombre: string;
  direccion: string | null;
  telefono: string | null;
  activo: boolean;
  createdAt: string; // ISO-8601
  updatedAt: string; // ISO-8601
}

/**
 * Payload para POST /api/v1/admin/sucursales.
 */
export interface SucursalCreateRequest {
  nombre: string;
  direccion?: string;
  telefono?: string;
}

export interface SucursalUpdateRequest {
  nombre: string;
  direccion?: string;
  telefono?: string;
}

// ─── Categoria ────────────────────────────────────────────────────────────────

/**
 * Nodo de la jerarquía de categorías del catálogo.
 * Las subcategorías vienen anidadas en la propiedad `subcategorias`.
 * Mapea el record CategoriaResponse de Java.
 */
export interface Categoria {
  id: number;
  tenantId: string;
  categoriaPadreId: number | null;
  nombre: string;
  descripcion: string | null;
  activo: boolean;
  subcategorias: Categoria[];
  createdAt: string; // ISO-8601
}

/**
 * Payload para POST /api/v1/admin/categorias.
 */
export interface CategoriaCreateRequest {
  nombre: string;
  descripcion?: string;
  /** null o ausente para categorías raíz. */
  categoriaPadreId?: number | null;
}

export interface CategoriaUpdateRequest {
  nombre: string;
  descripcion?: string;
  categoriaPadreId?: number | null;
}

// ─── Variante de Producto ─────────────────────────────────────────────────────

/**
 * Variante de compra de un producto (talla, color, capacidad, etc.).
 * Mapea el record VarianteResponse de Java.
 * `stocks` es populado opcionalmente al expandir la fila del acordeón.
 */
export interface VarianteProducto {
  id: string;
  productoId: string;
  sku: string;
  nombreVariante: string;
  precio: number;
  costo?: number;
  proveedorReferencia?: string;
  activo: boolean;
  createdAt: string; // ISO-8601
  updatedAt: string; // ISO-8601
  /** Desglose de existencias por sucursal (cargado bajo demanda). */
  stocks?: StockSucursal[];
}

/** Alias para compatibilidad de nomenclatura */
export type Variante = VarianteProducto;

/**
 * Payload para una variante dentro de ProductoCreateRequest.
 */
export interface VarianteCreateRequest {
  sku: string;
  nombreVariante: string;
  precio: number;
  costo?: number | null;
  proveedorReferencia?: string | null;
  /** Unidades físicas iniciales (opcional). */
  stockInicial?: number;
  /** Sucursal donde registrar el stock inicial (requerido si stockInicial > 0). */
  sucursalIdInicial?: number;
}

/**
 * Payload para POST /api/v1/admin/productos/{id}/variantes.
 * Agrega una variante adicional a un producto existente.
 */
export interface VarianteAdicionalRequest {
  sku: string;
  nombreVariante: string;
  precio: number;
  costo?: number | null;
  proveedorReferencia?: string | null;
  stockInicial?: number;
  sucursalId?: number;
}

/**
 * Payload para PUT /api/v1/admin/productos/variantes/{varianteId}.
 * Actualiza los datos comerciales de una variante existente.
 */
export interface VarianteUpdateRequest {
  nombreVariante: string;
  precio: number;
  costo?: number | null;
  proveedorReferencia?: string | null;
  activo: boolean;
}

// ─── Producto ─────────────────────────────────────────────────────────────────

/**
 * Producto del catálogo con sus variantes.
 * Mapea el record ProductoResponse de Java.
 */
export interface Producto {
  id: string;
  tenantId: string;
  categoriaId: number | null;
  nombre: string;
  descripcion: string | null;
  imagenUrl?: string | null;
  activo: boolean;
  variantes: VarianteProducto[];
  createdAt: string; // ISO-8601
  updatedAt: string; // ISO-8601
}

/**
 * Payload para POST /api/v1/admin/productos.
 */
export interface ProductoCreateRequest {
  nombre: string;
  descripcion?: string;
  categoriaId?: number | null;
  imagenUrl?: string | null;
  variantes: VarianteCreateRequest[];
}

/**
 * Payload para PUT /api/v1/admin/productos/{id}.
 * Actualiza únicamente los datos descriptivos del producto.
 */
export interface ProductoUpdateRequest {
  nombre: string;
  descripcion?: string;
  categoriaId?: number | null;
  imagenUrl?: string | null;
}

// ─── Stock por Sucursal ───────────────────────────────────────────────────────

/**
 * Estado de stock de una variante en una sucursal concreta.
 * Mapea el record StockResponse de Java.
 */
export interface StockSucursal {
  id: number;
  sucursalId: number;
  varianteProductoId: string;
  stockFisico: number;
  stockReservado: number;
  stockDisponible: number;
  stockMinimo: number;
  updatedAt: string; // ISO-8601
}

/**
 * Payload para ajustar el stock de una variante en una sucursal.
 */
export interface AjusteStockRequest {
  nuevoStockFisico: number;
  stockMinimo: number;
}

// ─── Kardex & Movimientos de Inventario ──────────────────────────────────────

export type TipoMovimientoInventario =
  | 'ENTRADA_MANUAL'
  | 'SALIDA_MANUAL'
  | 'VENTA'
  | 'ANULACION_VENTA'
  | 'TRANSFERENCIA_SALIDA'
  | 'TRANSFERENCIA_ENTRADA';

/**
 * Representa una fila del historial de movimientos de inventario (Kardex).
 * Mapea MovimientoInventarioResponse de Java.
 */
export interface MovimientoInventario {
  id: string;
  sucursalId: number;
  sucursalNombre: string;
  productoNombre: string;
  varianteNombre: string;
  sku: string;
  tipoMovimiento: TipoMovimientoInventario;
  cantidad: number;
  stockAnterior: number;
  stockNuevo: number;
  referenciaDocumento: string | null;
  motivo: string | null;
  usuarioNombre: string | null;
  fechaHora: string; // ISO-8601
}

/**
 * Paginación devuelta por Spring Data Page<MovimientoInventarioResponse>.
 */
export interface KardexPageResponse {
  content: MovimientoInventario[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}

/**
 * Ítem individual en una solicitud de transferencia multi-producto.
 */
export interface TransferenciaItemRequest {
  varianteProductoId: string;
  cantidad: number;
}

/**
 * Payload para transferir uno o múltiples productos en lote entre sucursales.
 */
export interface TransferenciaLoteRequest {
  sucursalOrigenId: number;
  sucursalDestinoId: number;
  motivo?: string;
  items: TransferenciaItemRequest[];
}

/**
 * Payload para POST /api/v1/admin/inventario/transferencias.
 */
export interface TransferenciaStockRequest {
  sucursalOrigenId: number;
  sucursalDestinoId: number;
  varianteProductoId?: string;
  cantidad?: number;
  motivo?: string;
  items?: TransferenciaItemRequest[];
}

/**
 * Respuesta de POST /api/v1/admin/inventario/transferencias.
 */
export interface TransferenciaStockResponse {
  referenciaDocumento: string;
  mensaje: string;
  salida?: MovimientoInventario;
  entrada?: MovimientoInventario;
  movimientos?: MovimientoInventario[];
}
