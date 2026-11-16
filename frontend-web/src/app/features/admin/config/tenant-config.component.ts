import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs/operators';
import { TenantConfigService } from '../../../core/services/tenant-config.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { TenantConfig, TenantConfigUpdate } from '../../../core/models/perfil-config.models';
import { AuthService } from '../../../core/services/auth.service';
import { TenantService } from '../../../core/services/tenant.service';
import { Tenant } from '../../../core/models/tenant.models';

interface ColorPreset {
  nombre: string;
  primario: string;
  secundario: string;
}

@Component({
  selector: 'app-tenant-config',
  standalone: true,
  imports: [CommonModule, RouterLink, ReactiveFormsModule, TenantCurrencyPipe],
  templateUrl: './tenant-config.component.html'
})
export class TenantConfigComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  protected readonly tenantConfigService = inject(TenantConfigService);
  protected readonly tenantThemeService = inject(TenantConfigService);
  protected readonly tenantBrandingService = inject(TenantBrandingService);
  protected readonly authService = inject(AuthService);
  protected readonly tenantService = inject(TenantService);

  readonly isSuperAdmin = computed(() => this.authService.currentUser()?.rol === 'ROLE_SUPER_ADMIN');
  readonly tenantsList = signal<Tenant[]>([]);
  readonly selectedTenantId = signal<string | null>(null);

  // ─── Estado reactivo ───────────────────────────────────────
  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);
  readonly mensajeExito = signal<string | null>(null);
  readonly successMessage = this.mensajeExito;
  readonly errorMessage = signal<string | null>(null);

  // Datos originales
  readonly configActual = signal<TenantConfig | null>(null);
  configuracionOriginal: TenantConfig | null = null;

  // Logo reactivo para vista previa interactiva en vivo (SOLO PREVIEW)
  readonly previewLogo = signal<string | null>(null);
  readonly logoErrorMsg = signal<string | null>(null);
  readonly isDragging = signal<boolean>(false);

  // Colores reactivos para la vista previa en vivo (SOLO PREVIEW)
  readonly previewColorPrimario = signal<string>('#2563eb');
  readonly previewColorSecundario = signal<string>('#0f172a');

  // Moneda reactiva para la vista previa en vivo (SOLO PREVIEW)
  readonly previewMoneda = signal<string>('BOB');

  // Paletas de diseño predefinidas (presets)
  readonly colorPresets: ColorPreset[] = [
    { nombre: 'Azul Corporativo', primario: '#2563eb', secundario: '#0f172a' },
    { nombre: 'Índigo Moderno', primario: '#4f46e5', secundario: '#1e1b4b' },
    { nombre: 'Esmeralda Finanzas', primario: '#059669', secundario: '#064e3b' },
    { nombre: 'Violeta Tecnológico', primario: '#7c3aed', secundario: '#2e1065' },
    { nombre: 'Océano Cyan', primario: '#0284c7', secundario: '#082f49' },
    { nombre: 'Ámbar Energía', primario: '#d97706', secundario: '#451a03' },
  ];

  readonly monedas = [
    { codigo: 'BOB', nombre: 'BOB - Boliviano (Bs.)' },
    { codigo: 'USD', nombre: 'USD - Dólar Estadounidense ($)' },
    { codigo: 'EUR', nombre: 'EUR - Euro (€)' },
  ];

  readonly zonasHorarias = [
    { valor: 'America/La_Paz', etiqueta: 'América/La Paz (GMT-4)' },
    { valor: 'America/Bogota', etiqueta: 'América/Bogotá (GMT-5)' },
    { valor: 'America/Lima', etiqueta: 'América/Lima (GMT-5)' },
    { valor: 'America/Santiago', etiqueta: 'América/Santiago (GMT-4 / GMT-3)' },
    { valor: 'America/Buenos_Aires', etiqueta: 'América/Buenos Aires (GMT-3)' },
    { valor: 'America/Sao_Paulo', etiqueta: 'América/São Paulo (GMT-3)' },
    { valor: 'America/Mexico_City', etiqueta: 'América/Ciudad de México (GMT-6)' },
    { valor: 'Europe/Madrid', etiqueta: 'Europa/Madrid (GMT+1 / GMT+2)' },
    { valor: 'UTC', etiqueta: 'UTC - Tiempo Universal Coordinado' },
  ];

  readonly idiomas = [
    { codigo: 'es', nombre: 'Español' },
    { codigo: 'en', nombre: 'English (Inglés)' },
    { codigo: 'pt', nombre: 'Português (Portugués)' },
  ];

  // ─── Formulario reactivo ───────────────────────────────────
  configForm: FormGroup = this.fb.group({
    nombreComercial: ['', [Validators.required, Validators.maxLength(100)]],
    subdominio: [{ value: '', disabled: true }],
    logoUrl: [''],
    colorPrimario: ['#2563eb', [Validators.required, Validators.pattern(/^#([A-Fa-f0-9]{6})$/)]],
    colorSecundario: ['#0f172a', [Validators.required, Validators.pattern(/^#([A-Fa-f0-9]{6})$/)]],
    moneda: ['BOB', [Validators.required]],
    zonaHoraria: ['America/La_Paz', [Validators.required]],
    idioma: ['es', [Validators.required]],
  });

  ngOnInit(): void {
    if (this.isSuperAdmin()) {
      this.tenantService.getTenants().subscribe({
        next: (tenants) => {
          this.tenantsList.set(tenants);
          if (tenants.length > 0) {
            const primerTenantId = tenants[0].id;
            this.selectedTenantId.set(primerTenantId);
            this.cargarConfiguracion(primerTenantId);
          } else {
            this.cargarConfiguracion();
          }
        },
        error: (err) => {
          console.error('Error al listar empresas para SuperAdmin:', err);
          this.cargarConfiguracion();
        }
      });
    } else {
      this.cargarConfiguracion();
    }

    // Sincronizar EXCLUSIVAMENTE con la vista previa local cuando los inputs de color cambien
    this.configForm.get('colorPrimario')?.valueChanges.subscribe((val) => {
      if (/^#([A-Fa-f0-9]{6})$/.test(val)) {
        this.previewColorPrimario.set(val);
      }
    });

    this.configForm.get('colorSecundario')?.valueChanges.subscribe((val) => {
      if (/^#([A-Fa-f0-9]{6})$/.test(val)) {
        this.previewColorSecundario.set(val);
      }
    });

    // Sincronizar EXCLUSIVAMENTE con la vista previa local cuando la moneda cambie
    this.configForm.get('moneda')?.valueChanges.subscribe((monedaVal) => {
      if (monedaVal) {
        this.previewMoneda.set(monedaVal);
      }
    });
  }

  cargarConfiguracion(tenantId?: string | null): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    const targetId = tenantId || (this.isSuperAdmin() ? this.selectedTenantId() : null);
    this.tenantConfigService.getConfiguracion(targetId).subscribe({
      next: (config) => {
        this.configActual.set(config);
        this.configuracionOriginal = config;
        this.previewLogo.set(config.logoUrl || null);
        this.previewColorPrimario.set(config.colorPrimario || '#2563eb');
        this.previewColorSecundario.set(config.colorSecundario || '#0f172a');
        this.previewMoneda.set(config.moneda || 'BOB');

        this.configForm.patchValue({
          nombreComercial: config.nombreComercial || '',
          subdominio: config.subdominio || '',
          logoUrl: config.logoUrl || '',
          colorPrimario: config.colorPrimario || '#2563eb',
          colorSecundario: config.colorSecundario || '#0f172a',
          moneda: config.moneda || 'BOB',
          zonaHoraria: config.zonaHoraria || 'America/La_Paz',
          idioma: config.idioma || 'es',
        });
        this.configForm.markAsPristine();

        this.isLoading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar configuración del tenant:', err);
        this.errorMessage.set(
          err.error?.mensaje || 'Error al cargar la configuración de la empresa.'
        );
        this.isLoading.set(false);
      }
    });
  }

  onCambiarTenantSeleccionado(event: Event): void {
    const val = (event.target as HTMLSelectElement).value;
    if (val) {
      this.selectedTenantId.set(val);
      this.cargarConfiguracion(val);
    }
  }

  // ─── Manejo de Archivo de Logotipo (FileReader & Drag-Drop) ────

  onLogoFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) return;
    this.procesarArchivoLogo(input.files[0]);
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(true);
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(false);
  }

  onLogoDropped(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(false);
    if (event.dataTransfer?.files && event.dataTransfer.files.length > 0) {
      this.procesarArchivoLogo(event.dataTransfer.files[0]);
    }
  }

  private procesarArchivoLogo(file: File): void {
    this.logoErrorMsg.set(null);

    if (!file.type.startsWith('image/')) {
      this.logoErrorMsg.set('El archivo seleccionado debe ser una imagen (PNG, JPG, SVG o WebP).');
      return;
    }

    const MAX_MB = 3;
    if (file.size > MAX_MB * 1024 * 1024) {
      this.logoErrorMsg.set(`El logotipo supera el tamaño máximo de ${MAX_MB}MB.`);
      return;
    }

    const reader = new FileReader();
    reader.onload = () => {
      const base64 = reader.result as string;
      this.previewLogo.set(base64);
      this.configForm.patchValue({ logoUrl: base64 });
      this.configForm.markAsDirty();
    };
    reader.onerror = (err) => {
      console.error('Error al leer logotipo:', err);
      this.logoErrorMsg.set('No se pudo leer el archivo del logotipo.');
    };
    reader.readAsDataURL(file);
  }

  removerLogo(): void {
    this.previewLogo.set(null);
    this.configForm.patchValue({ logoUrl: null });
    this.configForm.markAsDirty();
  }

  /** Aplica un preset de color al formulario y a la vista previa interactiva (sin alterar el tema global) */
  aplicarPreset(preset: ColorPreset): void {
    this.configForm.patchValue({
      colorPrimario: preset.primario,
      colorSecundario: preset.secundario,
    });
    this.previewColorPrimario.set(preset.primario);
    this.previewColorSecundario.set(preset.secundario);
    this.configForm.markAsDirty();
  }

  /**
   * Guarda la configuración corporativa en el servidor y aplica los cambios globalmente
   * al sistema solo si la operación resulta exitosa.
   */
  guardarConfiguracion(): void {
    if (this.configForm.invalid) {
      this.configForm.markAllAsTouched();
      return;
    }

    this.isSaving.set(true);
    this.mensajeExito.set(null);
    this.errorMessage.set(null);

    const formValues = this.configForm.getRawValue();
    const updatePayload: TenantConfigUpdate = {
      nombreComercial: formValues.nombreComercial.trim(),
      logoUrl: formValues.logoUrl ? formValues.logoUrl.trim() : null,
      colorPrimario: formValues.colorPrimario.trim(),
      colorSecundario: formValues.colorSecundario.trim(),
      moneda: formValues.moneda,
      zonaHoraria: formValues.zonaHoraria,
      idioma: formValues.idioma,
    };

    const targetId = this.isSuperAdmin() ? this.selectedTenantId() : null;
    this.tenantConfigService.updateConfiguracion(updatePayload, targetId).pipe(
      finalize(() => this.isSaving.set(false))
    ).subscribe({
      next: (resp) => {
        // AHORA SÍ aplicar globalmente al sistema:
        this.tenantThemeService.aplicarTema(resp.colorPrimario, resp.colorSecundario);
        if (resp.moneda) {
          this.tenantBrandingService.setMoneda(resp.moneda);
        }
        this.tenantConfigService.configuracion.set(resp);

        // Actualizar datos y preview
        this.configActual.set(resp);
        this.configuracionOriginal = resp;
        this.previewLogo.set(resp.logoUrl || null);
        this.previewColorPrimario.set(resp.colorPrimario || '#2563eb');
        this.previewColorSecundario.set(resp.colorSecundario || '#0f172a');
        this.previewMoneda.set(resp.moneda || 'BOB');

        // Marcar el formulario como pristine
        this.configForm.markAsPristine();

        // Mostrar feedback de éxito
        this.mensajeExito.set('¡Configuración corporativa guardada con éxito!');

        // Auto-ocultar el mensaje tras 4 segundos
        setTimeout(() => {
          this.mensajeExito.set(null);
        }, 4000);
      },
      error: (err) => {
        console.error('Error al actualizar configuración:', err);
        this.errorMessage.set(
          err.error?.mensaje || 'Ocurrió un error al guardar la configuración corporativa.'
        );
      }
    });
  }

  onSubmit(): void {
    this.guardarConfiguracion();
  }

  /** Restaura los colores y configuración original del backend */
  descartarCambios(): void {
    const config = this.configuracionOriginal || this.configActual();
    if (config) {
      this.configForm.patchValue({
        nombreComercial: config.nombreComercial || '',
        subdominio: config.subdominio || '',
        logoUrl: config.logoUrl || '',
        colorPrimario: config.colorPrimario || '#2563eb',
        colorSecundario: config.colorSecundario || '#0f172a',
        moneda: config.moneda || 'BOB',
        zonaHoraria: config.zonaHoraria || 'America/La_Paz',
        idioma: config.idioma || 'es',
      });

      // Revertir las señales de vista previa a los valores originales
      this.previewLogo.set(config.logoUrl || null);
      this.previewColorPrimario.set(config.colorPrimario || '#2563eb');
      this.previewColorSecundario.set(config.colorSecundario || '#0f172a');
      this.previewMoneda.set(config.moneda || 'BOB');

      // Garantizar que el sistema conserve el tema global original guardado
      this.tenantThemeService.aplicarTema(config.colorPrimario, config.colorSecundario);
      if (config.moneda) {
        this.tenantBrandingService.setMoneda(config.moneda);
      }
      this.configForm.markAsPristine();
    }
  }

  /** Alias para retrocompatibilidad con la plantilla */
  deshacerCambios(): void {
    this.descartarCambios();
  }

  /** Abre la tienda pública del tenant en una nueva pestaña */
  verMiTienda(): void {
    const config = this.configActual();
    const slug = config?.subdominio || 'acmecorp';
    window.open(`/tienda/${slug}`, '_blank');
  }
}
