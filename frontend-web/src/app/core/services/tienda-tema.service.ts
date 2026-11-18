import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { TiendaTema, ImagenUploadResponse, TEMA_DEFAULT } from '../models/tienda-tema.models';
import { API_BASE_GLOGAL } from '../util';

const API_ADMIN = `${API_BASE_GLOGAL}/api/admin/tema`;
const API_PUBLIC = `${API_BASE_GLOGAL}/api/public/tiendas`;

@Injectable({
  providedIn: 'root'
})
export class TiendaTemaService {
  private readonly http = inject(HttpClient);

  readonly temaActual = signal<TiendaTema>(TEMA_DEFAULT);
  private fuentesCargadas = new Set<string>();

  /**
   * Resuelve URLs relativas de uploads (/uploads/...) anteponiendo el host del backend http://localhost:8080
   * para que las imágenes carguen sin importar si se navega desde Angular (puerto 4200) o producción.
   */
  resolverUrl(url?: string | null): string | null {
    if (!url || !url.trim()) return null;
    const trimmed = url.trim();
    if (trimmed.startsWith('/uploads/')) {
      return `${API_BASE_GLOGAL}${trimmed}`;
    }
    return trimmed;
  }

  /**
   * Obtiene la configuración del tema visual para el administrador del tenant.
   */
  obtenerTemaAdmin(): Observable<TiendaTema> {
    return this.http.get<TiendaTema>(API_ADMIN).pipe(
      tap(tema => this.temaActual.set(tema))
    );
  }

  /**
   * Actualiza el tema de la tienda para el administrador del tenant.
   */
  actualizarTemaAdmin(tema: TiendaTema): Observable<TiendaTema> {
    return this.http.put<TiendaTema>(API_ADMIN, tema).pipe(
      tap(actualizado => this.temaActual.set(actualizado))
    );
  }

  /**
   * Sube el logotipo de la tienda.
   */
  subirLogo(archivo: File): Observable<ImagenUploadResponse> {
    const formData = new FormData();
    formData.append('archivo', archivo);
    return this.http.post<ImagenUploadResponse>(`${API_ADMIN}/logo`, formData);
  }

  /**
   * Sube la imagen del banner / hero de la tienda.
   */
  subirBanner(archivo: File): Observable<ImagenUploadResponse> {
    const formData = new FormData();
    formData.append('archivo', archivo);
    return this.http.post<ImagenUploadResponse>(`${API_ADMIN}/banner`, formData);
  }

  /**
   * Obtiene el tema público de una tienda por su slug.
   */
  obtenerTemaPublico(slug: string): Observable<TiendaTema> {
    return this.http.get<TiendaTema>(`${API_PUBLIC}/${slug}/tema`).pipe(
      tap(tema => {
        this.temaActual.set(tema);
        this.aplicarVariablesCss(tema);
      })
    );
  }

  /**
   * Aplica dinámicamente las variables CSS y carga las fuentes de Google Fonts.
   */
  aplicarVariablesCss(tema: TiendaTema, element?: HTMLElement): void {
    const target = element || (typeof document !== 'undefined' ? document.documentElement : null);
    if (!target) return;

    target.style.setProperty('--color-primario', tema.colorPrimario);
    target.style.setProperty('--color-secundario', tema.colorSecundario);
    target.style.setProperty('--color-acento', tema.colorAcento);
    target.style.setProperty('--color-fondo', tema.colorFondo);
    target.style.setProperty('--color-texto', tema.colorTexto);
    target.style.setProperty('--hero-inicio', tema.heroColorInicio);
    target.style.setProperty('--hero-fin', tema.heroColorFin);
    target.style.setProperty('--fuente-titulos', `'${tema.fuenteTitulos}', sans-serif`);
    target.style.setProperty('--fuente-texto', `'${tema.fuenteTexto}', sans-serif`);

    // Mantener compatibilidad con clases de catálogo anteriores si usan --primary-color
    target.style.setProperty('--primary-color', tema.colorPrimario);

    this.cargarGoogleFont(tema.fuenteTitulos);
    this.cargarGoogleFont(tema.fuenteTexto);
  }

  /**
   * Inyecta dinámicamente la etiqueta <link> para cargar Google Fonts si aún no se ha cargado.
   */
  cargarGoogleFont(nombreFuente: string): void {
    if (!nombreFuente || typeof document === 'undefined') return;
    const fontName = nombreFuente.trim();
    if (this.fuentesCargadas.has(fontName)) return;

    this.fuentesCargadas.add(fontName);
    const id = `google-font-${fontName.replace(/\s+/g, '-').toLowerCase()}`;
    if (document.getElementById(id)) return;

    const link = document.createElement('link');
    link.id = id;
    link.rel = 'stylesheet';
    const formattedName = fontName.replace(/\s+/g, '+');
    // Para fuentes que solo admiten peso específico como Bebas Neue o Anton
    if (fontName === 'Bebas Neue' || fontName === 'Anton') {
      link.href = `https://fonts.googleapis.com/css2?family=${formattedName}&display=swap`;
    } else {
      link.href = `https://fonts.googleapis.com/css2?family=${formattedName}:wght@300;400;500;600;700;800;900&display=swap`;
    }
    document.head.appendChild(link);
  }
}

