import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TiendaTemaService } from '../../../core/services/tienda-tema.service';
import { TenantConfigService } from '../../../core/services/tenant-config.service';
import { AuthService } from '../../../core/services/auth.service';
import { TiendaTema, TEMA_DEFAULT, GOOGLE_FONTS_WHITELIST } from '../../../core/models/tienda-tema.models';

@Component({
  selector: 'app-personalizar-tienda',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './personalizar-tienda.component.html',
  styleUrls: ['./personalizar-tienda.component.css']
})
export class PersonalizarTiendaComponent implements OnInit {
  private readonly temaService = inject(TiendaTemaService);
  private readonly tenantConfigService = inject(TenantConfigService);
  private readonly authService = inject(AuthService);

  readonly fontsList = GOOGLE_FONTS_WHITELIST;

  // Estado del formulario editable
  readonly tema = signal<TiendaTema>({ ...TEMA_DEFAULT });

  // Estados de interfaz
  readonly cargando = signal<boolean>(true);
  readonly guardando = signal<boolean>(false);
  readonly subiendoLogo = signal<boolean>(false);
  readonly subiendoBanner = signal<boolean>(false);
  readonly mensajeExito = signal<string | null>(null);
  readonly mensajeError = signal<string | null>(null);

  // Slug de la tienda
  readonly tenantSlug = computed(() => {
    const config = this.tenantConfigService.configuracion();
    if (config?.subdominio) return config.subdominio;
    const user = this.authService.currentUser();
    if (user?.nombreTenant) {
      return user.nombreTenant.toLowerCase().replace(/[^a-z0-9]/g, '');
    }
    return 'acmecorp';
  });

  // Vista previa activa (desktop / mobile)
  readonly previewMode = signal<'desktop' | 'mobile'>('desktop');

  readonly logoUrlResuelto = computed(() => {
    return this.temaService.resolverUrl(this.tema().logoUrl);
  });

  readonly heroImagenUrlResuelta = computed(() => {
    return this.temaService.resolverUrl(this.tema().heroImagenUrl);
  });

  ngOnInit(): void {
    this.cargarTema();
  }

  cargarTema(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);

    this.temaService.obtenerTemaAdmin().subscribe({
      next: (data) => {
        this.tema.set({ ...data });
        this.cargando.set(false);
        this.actualizarFuentesPreview();
      },
      error: (err) => {
        this.cargando.set(false);
        this.mensajeError.set(err.error?.detail || err.error?.message || 'Error al cargar la personalización de la tienda.');
      }
    });
  }

  guardar(): void {
    this.guardando.set(true);
    this.mensajeExito.set(null);
    this.mensajeError.set(null);

    this.temaService.actualizarTemaAdmin(this.tema()).subscribe({
      next: (data) => {
        this.tema.set({ ...data });
        this.guardando.set(false);
        this.mensajeExito.set('¡Personalización de tienda guardada exitosamente!');
        this.actualizarFuentesPreview();
        setTimeout(() => this.mensajeExito.set(null), 4000);
      },
      error: (err) => {
        this.guardando.set(false);
        this.mensajeError.set(err.error?.detail || err.error?.message || 'Error al guardar los cambios.');
      }
    });
  }

  restablecerValores(): void {
    if (confirm('¿Estás seguro de restablecer los estilos por defecto de la tienda?')) {
      const actual = this.tema();
      this.tema.set({
        ...TEMA_DEFAULT,
        id: actual.id,
        tenantId: actual.tenantId,
        logoUrl: actual.logoUrl,
        heroImagenUrl: actual.heroImagenUrl
      });
      this.actualizarFuentesPreview();
    }
  }

  abrirTiendaPublica(): void {
    const slug = this.tenantSlug();
    window.open(`/tienda/${slug}`, '_blank');
  }

  onLogoSeleccionado(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) return;

    const file = input.files[0];
    if (file.size > 2 * 1024 * 1024) {
      this.mensajeError.set('El logo supera el límite de 2 MB.');
      input.value = '';
      return;
    }

    this.subiendoLogo.set(true);
    this.mensajeError.set(null);

    this.temaService.subirLogo(file).subscribe({
      next: (res) => {
        this.subiendoLogo.set(false);
        this.tema.update(t => ({ ...t, logoUrl: res.url }));
        this.mensajeExito.set('Logo subido y actualizado con éxito.');
        input.value = '';
        setTimeout(() => this.mensajeExito.set(null), 3000);
      },
      error: (err) => {
        this.subiendoLogo.set(false);
        input.value = '';
        this.mensajeError.set(err.error?.detail || err.error?.message || 'Error al subir el logo.');
      }
    });
  }

  onBannerSeleccionado(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) return;

    const file = input.files[0];
    if (file.size > 2 * 1024 * 1024) {
      this.mensajeError.set('El banner supera el límite de 2 MB.');
      input.value = '';
      return;
    }

    this.subiendoBanner.set(true);
    this.mensajeError.set(null);

    this.temaService.subirBanner(file).subscribe({
      next: (res) => {
        this.subiendoBanner.set(false);
        this.tema.update(t => ({ ...t, heroImagenUrl: res.url }));
        this.mensajeExito.set('Banner subido y actualizado con éxito.');
        input.value = '';
        setTimeout(() => this.mensajeExito.set(null), 3000);
      },
      error: (err) => {
        this.subiendoBanner.set(false);
        input.value = '';
        this.mensajeError.set(err.error?.detail || err.error?.message || 'Error al subir el banner.');
      }
    });
  }

  eliminarLogo(): void {
    this.tema.update(t => ({ ...t, logoUrl: null }));
  }

  eliminarBanner(): void {
    this.tema.update(t => ({ ...t, heroImagenUrl: null }));
  }

  actualizarColor(campo: keyof TiendaTema, valor: string): void {
    this.tema.update(t => ({ ...t, [campo]: valor }));
  }

  onFuenteChange(): void {
    this.actualizarFuentesPreview();
  }

  private actualizarFuentesPreview(): void {
    const t = this.tema();
    this.temaService.cargarGoogleFont(t.fuenteTitulos);
    this.temaService.cargarGoogleFont(t.fuenteTexto);
  }
}
