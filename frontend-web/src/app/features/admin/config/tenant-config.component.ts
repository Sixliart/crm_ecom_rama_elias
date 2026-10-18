import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { TenantConfigService } from '../../../core/services/tenant-config.service';
import { TenantBrandingService, TenantCurrencyPipe } from '../../../core/services/tenant-branding.service';
import { TenantConfig, TenantConfigUpdate } from '../../../core/models/perfil-config.models';

interface ColorPreset {
  nombre: string;
  primario: string;
  secundario: string;
}

@Component({
  selector: 'app-tenant-config',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, TenantCurrencyPipe],
  templateUrl: './tenant-config.component.html'
})
export class TenantConfigComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  protected readonly tenantConfigService = inject(TenantConfigService);
  protected readonly tenantThemeService = inject(TenantConfigService);
  protected readonly tenantBrandingService = inject(TenantBrandingService);

  // ─── Estado reactivo ───────────────────────────────────────
  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);
  readonly successMessage = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);

  // Datos originales
  readonly configActual = signal<TenantConfig | null>(null);
  configuracionOriginal: TenantConfig | null = null;

  // Logo reactivo para vista previa interactiva en vivo
  readonly previewLogo = signal<string | null>(null);
  readonly logoErrorMsg = signal<string | null>(null);
  readonly isDragging = signal<boolean>(false);

  // Colores reactivos para la vista previa en vivo
  readonly previewColorPrimario = signal<string>('#2563eb');
  readonly previewColorSecundario = signal<string>('#0f172a');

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
    this.cargarConfiguracion();

    // Sincronizar vista previa reactiva en vivo cuando los inputs de color cambien
    this.configForm.get('colorPrimario')?.valueChanges.subscribe((val) => {
      if (/^#([A-Fa-f0-9]{6})$/.test(val)) {
        this.previewColorPrimario.set(val);
        this.tenantThemeService.aplicarTema(val, this.configForm.get('colorSecundario')?.value);
      }
    });

    this.configForm.get('colorSecundario')?.valueChanges.subscribe((val) => {
      if (/^#([A-Fa-f0-9]{6})$/.test(val)) {
        this.previewColorSecundario.set(val);
        this.tenantThemeService.aplicarTema(this.configForm.get('colorPrimario')?.value, val);
      }
    });

    // Sincronizar reactivamente el cambio de moneda con el servicio transversal
    this.configForm.get('moneda')?.valueChanges.subscribe((monedaVal) => {
      if (monedaVal) {
        this.tenantBrandingService.setMoneda(monedaVal);
      }
    });
  }

  cargarConfiguracion(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    this.tenantConfigService.getConfiguracion().subscribe({
      next: (config) => {
        this.configActual.set(config);
        this.configuracionOriginal = config;
        this.previewLogo.set(config.logoUrl || null);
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

        if (config.colorPrimario) {
          this.previewColorPrimario.set(config.colorPrimario);
        }
        if (config.colorSecundario) {
          this.previewColorSecundario.set(config.colorSecundario);
        }
        if (config.moneda) {
          this.tenantBrandingService.setMoneda(config.moneda);
        }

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

  /** Aplica un preset de color al formulario */
  aplicarPreset(preset: ColorPreset): void {
    this.configForm.patchValue({
      colorPrimario: preset.primario,
      colorSecundario: preset.secundario,
    });
    this.previewColorPrimario.set(preset.primario);
    this.previewColorSecundario.set(preset.secundario);
    this.tenantThemeService.aplicarTema(preset.primario, preset.secundario);
    this.configForm.markAsDirty();
  }

  onSubmit(): void {
    if (this.configForm.invalid) {
      this.configForm.markAllAsTouched();
      return;
    }

    this.isSaving.set(true);
    this.successMessage.set(null);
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

    this.tenantConfigService.updateConfiguracion(updatePayload).subscribe({
      next: (res) => {
        this.configActual.set(res);
        this.configuracionOriginal = res;
        this.previewLogo.set(res.logoUrl || null);
        this.isSaving.set(false);
        this.successMessage.set('¡Configuración corporativa y tema visual guardados exitosamente!');

        // Aplicar de inmediato el cambio en las variables CSS y servicio de moneda
        this.tenantThemeService.aplicarTema(res.colorPrimario, res.colorSecundario);
        if (res.moneda) {
          this.tenantBrandingService.setMoneda(res.moneda);
        }

        // Auto-dismiss mensaje de éxito tras 4 segundos
        setTimeout(() => {
          this.successMessage.set(null);
        }, 4000);
      },
      error: (err) => {
        console.error('Error al actualizar configuración:', err);
        this.errorMessage.set(
          err.error?.mensaje || 'Ocurrió un error al guardar la configuración corporativa.'
        );
        this.isSaving.set(false);
      }
    });
  }

  /** Restaura los colores y configuración original del backend */
  descartarCambios(): void {
    const config = this.configuracionOriginal || this.configActual();
    if (config) {
      this.previewLogo.set(config.logoUrl || null);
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
      this.previewColorPrimario.set(config.colorPrimario || '#2563eb');
      this.previewColorSecundario.set(config.colorSecundario || '#0f172a');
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
}
