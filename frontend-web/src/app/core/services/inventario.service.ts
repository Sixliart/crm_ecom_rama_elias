import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Sucursal,
  SucursalCreateRequest,
  SucursalUpdateRequest,
  Categoria,
  CategoriaCreateRequest,
  CategoriaUpdateRequest,
  Producto,
  ProductoCreateRequest,
  ProductoUpdateRequest,
  VarianteProducto,
  VarianteAdicionalRequest,
  VarianteUpdateRequest,
  StockSucursal,
  AjusteStockRequest,
  MovimientoInventario,
  KardexPageResponse,
  TransferenciaItemRequest,
  TransferenciaLoteRequest,
  TransferenciaStockRequest,
  TransferenciaStockResponse,
} from '../models/inventario.models';
import { API_BASE_GLOGAL, API_BASE_V1 } from '../util';

const BASE = `${API_BASE_V1}/admin`;

/**
 * Servicio HTTP para el Módulo 4: Catálogo e Inventario Multi-Sucursal.
 *
 * El header `Authorization: Bearer <token>` es inyectado automáticamente
 * por el interceptor funcional `jwtInterceptor` configurado en `app.config.ts`.
 */
@Injectable({ providedIn: 'root' })
export class InventarioService {
  private readonly http = inject(HttpClient);

  // ─── Sucursales ─────────────────────────────────────────────────────────────

  /**
   * Lista todas las sucursales del tenant autenticado ordenadas por nombre.
   * GET /api/v1/admin/sucursales
   */
  getSucursales(): Observable<Sucursal[]> {
    return this.http.get<Sucursal[]>(`${BASE}/sucursales`);
  }

  /**
   * Registra una nueva sucursal para el tenant autenticado.
   * POST /api/v1/admin/sucursales
   */
  crearSucursal(data: SucursalCreateRequest): Observable<Sucursal> {
    return this.http.post<Sucursal>(`${BASE}/sucursales`, data);
  }

  /**
   * Actualiza los datos de una sucursal existente.
   * PUT /api/v1/admin/sucursales/{id}
   */
  actualizarSucursal(id: number, data: SucursalUpdateRequest): Observable<Sucursal> {
    return this.http.put<Sucursal>(`${BASE}/sucursales/${id}`, data);
  }

  /**
   * Alterna el estado activo/inactivo de una sucursal.
   * PATCH /api/v1/admin/sucursales/{id}/toggle-activo
   */
  toggleActivoSucursal(id: number): Observable<Sucursal> {
    return this.http.patch<Sucursal>(`${BASE}/sucursales/${id}/toggle-activo`, {});
  }

  // ─── Categorías ─────────────────────────────────────────────────────────────

  /**
   * Devuelve el árbol de categorías raíz con sus subcategorías anidadas.
   * GET /api/v1/admin/categorias
   */
  getCategorias(): Observable<Categoria[]> {
    return this.http.get<Categoria[]>(`${BASE}/categorias`);
  }

  /**
   * Registra una nueva categoría (raíz o hija) para el tenant autenticado.
   * POST /api/v1/admin/categorias
   */
  crearCategoria(data: CategoriaCreateRequest): Observable<Categoria> {
    return this.http.post<Categoria>(`${BASE}/categorias`, data);
  }

  /**
   * Actualiza los datos de una categoría existente.
   * PUT /api/v1/admin/categorias/{id}
   */
  actualizarCategoria(id: number, data: CategoriaUpdateRequest): Observable<Categoria> {
    return this.http.put<Categoria>(`${BASE}/categorias/${id}`, data);
  }

  /**
   * Alterna el estado activo/inactivo de una categoría.
   * PATCH /api/v1/admin/categorias/{id}/toggle-activo
   */
  toggleActivoCategoria(id: number): Observable<Categoria> {
    return this.http.patch<Categoria>(`${BASE}/categorias/${id}/toggle-activo`, {});
  }

  // ─── Productos ──────────────────────────────────────────────────────────────

  /**
   * Lista todos los productos del tenant del más reciente al más antiguo.
   * GET /api/v1/admin/productos
   */
  getProductos(): Observable<Producto[]> {
    return this.http.get<Producto[]>(`${BASE}/productos`);
  }

  /**
   * Resuelve URLs relativas de uploads (/uploads/...) anteponiendo el host del backend http://localhost:8080
   * para que las imágenes carguen sin importar si se navega desde Angular (puerto 4200) o producción.
   */
  resolverImagenUrl(url?: string | null): string | null {
    if (!url || !url.trim()) return null;
    const trimmed = url.trim();
    if (trimmed.startsWith('data:') || trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
      return trimmed;
    }
    if (trimmed.startsWith('/uploads/')) {
      return `${API_BASE_GLOGAL}${trimmed}`;
    }
    if (trimmed.startsWith('uploads/')) {
      return `${API_BASE_GLOGAL}/${trimmed}`;
    }
    return `${API_BASE_GLOGAL}/${trimmed}`;
  }

  /**
   * Sube una imagen de producto (acepta PNG, JPG y JPEG).
   * POST /api/v1/admin/productos/imagen
   */
  subirImagenProducto(file: File): Observable<{ url: string; fileName: string; size: number; contentType: string }> {
    const formData = new FormData();
    formData.append('archivo', file);
    return this.http.post<{ url: string; fileName: string; size: number; contentType: string }>(
      `${BASE}/productos/imagen`,
      formData
    );
  }

  /**
   * Crea un producto con sus variantes e inicializa el stock si se especifica.
   * Aplica el candado SaaS en el backend (HTTP 400 si se supera el límite).
   * POST /api/v1/admin/productos
   */
  crearProducto(data: ProductoCreateRequest): Observable<Producto> {
    return this.http.post<Producto>(`${BASE}/productos`, data);
  }

  /**
   * Actualiza los datos descriptivos de un producto existente.
   * Solo modifica nombre, descripción y categoría; no afecta variantes ni stock.
   * PUT /api/v1/admin/productos/{id}
   */
  actualizarProducto(id: string, data: ProductoUpdateRequest): Observable<Producto> {
    return this.http.put<Producto>(`${BASE}/productos/${id}`, data);
  }

  /**
   * Alterna el estado activo/inactivo de un producto (baja lógica).
   * PATCH /api/v1/admin/productos/{id}/toggle-activo
   */
  toggleActivoProducto(id: string): Observable<Producto> {
    return this.http.patch<Producto>(`${BASE}/productos/${id}/toggle-activo`, {});
  }

  /**
   * Agrega una variante adicional a un producto existente sin duplicar el base.
   * POST /api/v1/admin/productos/{id}/variantes
   */
  agregarVariante(productoId: string, data: VarianteAdicionalRequest): Observable<VarianteProducto> {
    return this.http.post<VarianteProducto>(`${BASE}/productos/${productoId}/variantes`, data);
  }

  /**
   * Ajusta el stock físico y mínimo de una variante en una sucursal específica.
   * POST /api/v1/admin/productos/variantes/{varianteId}/stock/sucursales/{sucursalId}
   */
  ajustarStock(varianteId: string, sucursalId: number, data: AjusteStockRequest): Observable<StockSucursal> {
    return this.http.post<StockSucursal>(
      `${BASE}/productos/variantes/${varianteId}/stock/sucursales/${sucursalId}`,
      data
    );
  }

  /**
   * Actualiza los datos comerciales de una variante de producto existente.
   * PUT /api/v1/admin/productos/variantes/{varianteId}
   */
  actualizarVariante(varianteId: string, req: VarianteUpdateRequest): Observable<VarianteProducto> {
    return this.http.put<VarianteProducto>(`${BASE}/productos/variantes/${varianteId}`, req);
  }

  // ─── Kardex & Transferencias ────────────────────────────────────────────────

  /**
   * Obtiene el listado paginado del Kardex de inventario con filtros opcionales.
   * GET /api/v1/admin/inventario/kardex
   */
  getKardex(
    page: number = 0,
    size: number = 15,
    sucursalId?: number | null,
    varianteId?: string | null,
    tipoMovimiento?: string | null
  ): Observable<KardexPageResponse> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (sucursalId !== undefined && sucursalId !== null) {
      params = params.set('sucursalId', sucursalId.toString());
    }
    if (varianteId) {
      params = params.set('varianteId', varianteId);
    }
    if (tipoMovimiento && tipoMovimiento !== 'TODOS') {
      params = params.set('tipoMovimiento', tipoMovimiento);
    }

    return this.http.get<KardexPageResponse>(`${BASE}/inventario/kardex`, { params });
  }

  /**
   * Ejecuta un traspaso atómico de uno o varios productos entre dos sucursales.
   * POST /api/v1/admin/inventario/transferencias
   */
  transferirStock(data: TransferenciaStockRequest | TransferenciaLoteRequest): Observable<TransferenciaStockResponse> {
    return this.http.post<TransferenciaStockResponse>(`${BASE}/inventario/transferencias`, data);
  }
}
