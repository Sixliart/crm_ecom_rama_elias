import {
  Component,
  EventEmitter,
  Input,
  OnInit,
  Output,
  computed,
  inject,
  signal,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { TenantService } from '../../../../core/services/tenant.service';
import {
  PlanSaaS,
  UpgradePlanRequest,
  UpgradePlanResponse,
} from '../../../../core/models/tenant.models';
import { TenantConsumo } from '../../../../core/models/consumo.models';

@Component({
  selector: 'app-upgrade-modal',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './upgrade-modal.component.html',
})
export class UpgradeModalComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly tenantService = inject(TenantService);

  /** Información de consumo actual para identificar el plan contratado */
  @Input() consumoActual: TenantConsumo | null = null;

  /** Evento emitido al cerrar el modal sin cambios */
  @Output() cerrar = new EventEmitter<void>();

  /** Evento emitido tras confirmar el upgrade exitoso */
  @Output() upgradeExitoso = new EventEmitter<UpgradePlanResponse>();

  // ─── Estado reactivo ────────────────────────────────────────────────────────
  readonly planes = signal<PlanSaaS[]>([]);
  readonly planSeleccionado = signal<PlanSaaS | null>(null);
  readonly metodoPago = signal<'TARJETA' | 'QR'>('TARJETA');
  readonly isLoadingPlanes = signal<boolean>(false);
  readonly isProcesando = signal<boolean>(false);
  readonly errorMensaje = signal<string | null>(null);
  readonly confirmacionUpgrade = signal<UpgradePlanResponse | null>(null);

  // ─── Formulario de tarjeta ──────────────────────────────────────────────────
  readonly tarjetaForm: FormGroup = this.fb.group({
    numeroTarjeta: [
      '',
      [Validators.required, Validators.pattern(/^[0-9\s]{16,19}$/)],
    ],
    titular: ['', [Validators.required, Validators.minLength(3)]],
    expiracion: [
      '',
      [Validators.required, Validators.pattern(/^(0[1-9]|1[0-2])\/?([0-9]{2})$/)],
    ],
    cvv: ['', [Validators.required, Validators.pattern(/^[0-9]{3,4}$/)],],
  });

  // ─── Computed: Plan actual normalizado ──────────────────────────────────────
  readonly planActualId = computed(() => {
    const nombre = this.consumoActual?.planNombre?.toLowerCase() ?? '';
    if (nombre.includes('business')) return 3;
    if (nombre.includes('pro')) return 2;
    if (nombre.includes('básico') || nombre.includes('basico')) return 1;
    return 1;
  });

  ngOnInit(): void {
    this.cargarPlanes();
  }

  /** Carga la lista de planes SaaS disponibles */
  cargarPlanes(): void {
    this.isLoadingPlanes.set(true);
    this.errorMensaje.set(null);

    this.tenantService.getPlanes().subscribe({
      next: (lista) => {
        this.planes.set(lista);
        // Preselecciona por defecto el Plan Business si estamos en Pro o Básico
        const business = lista.find((p) => p.nombre.toLowerCase().includes('business'));
        const pro = lista.find((p) => p.nombre.toLowerCase().includes('pro'));
        const actual = this.planActualId();

        if (actual < 3 && business) {
          this.planSeleccionado.set(business);
        } else if (actual < 2 && pro) {
          this.planSeleccionado.set(pro);
        }
        this.isLoadingPlanes.set(false);
      },
      error: (err) => {
        console.error('Error al cargar planes:', err);
        this.errorMensaje.set('No se pudieron cargar los planes disponibles.');
        this.isLoadingPlanes.set(false);
      },
    });
  }

  /** Determina si un plan es superior al plan actual */
  esPlanSuperior(plan: PlanSaaS): boolean {
    return plan.id > this.planActualId();
  }

  /** Determina si un plan es el que la empresa tiene actualmente activo */
  esPlanActual(plan: PlanSaaS): boolean {
    return plan.id === this.planActualId();
  }

  /** Selecciona un plan para contratar */
  seleccionarPlan(plan: PlanSaaS): void {
    if (!this.esPlanSuperior(plan)) return;
    this.planSeleccionado.set(plan);
    this.errorMensaje.set(null);
  }

  /** Cambia el método de pago entre Tarjeta y QR */
  cambiarMetodo(metodo: 'TARJETA' | 'QR'): void {
    this.metodoPago.set(metodo);
    this.errorMensaje.set(null);
  }

  /** Rellena automáticamente los datos de una tarjeta de prueba válida */
  usarTarjetaPrueba(): void {
    this.tarjetaForm.patchValue({
      numeroTarjeta: '4242 4242 4242 4242',
      titular: 'EMPRESA DEMO S.A.',
      expiracion: '12/28',
      cvv: '123',
    });
    this.tarjetaForm.markAllAsTouched();
  }

  /** Formatea visualmente el número de tarjeta con espacios cada 4 dígitos */
  formatearNumeroTarjeta(event: Event): void {
    const input = event.target as HTMLInputElement;
    let valor = input.value.replace(/\D/g, '').substring(0, 16);
    const partes = valor.match(/.{1,4}/g);
    input.value = partes ? partes.join(' ') : valor;
    this.tarjetaForm.get('numeroTarjeta')?.setValue(input.value);
  }

  /** Formatea visualmente la fecha de expiración MM/AA */
  formatearExpiracion(event: Event): void {
    const input = event.target as HTMLInputElement;
    let valor = input.value.replace(/\D/g, '').substring(0, 4);
    if (valor.length >= 2) {
      input.value = valor.substring(0, 2) + '/' + valor.substring(2);
    } else {
      input.value = valor;
    }
    this.tarjetaForm.get('expiracion')?.setValue(input.value);
  }

  /** Ejecuta la solicitud de upgrade al backend */
  confirmarUpgrade(): void {
    const plan = this.planSeleccionado();
    if (!plan || !this.esPlanSuperior(plan)) {
      this.errorMensaje.set('Debes seleccionar un plan superior al actual.');
      return;
    }

    const metodo = this.metodoPago();

    if (metodo === 'TARJETA') {
      if (this.tarjetaForm.invalid) {
        this.tarjetaForm.markAllAsTouched();
        return;
      }
    }

    this.isProcesando.set(true);
    this.errorMensaje.set(null);

    const fv = this.tarjetaForm.value;
    const payload: UpgradePlanRequest = {
      nuevoPlanId: plan.id,
      metodoPago: metodo,
      numeroTarjeta: metodo === 'TARJETA' ? fv.numeroTarjeta?.replace(/\s+/g, '') : undefined,
      titular: metodo === 'TARJETA' ? fv.titular : undefined,
      expiracion: metodo === 'TARJETA' ? fv.expiracion : undefined,
      cvv: metodo === 'TARJETA' ? fv.cvv : undefined,
      referenciaQR: metodo === 'QR' ? 'UPG-QR-' + Date.now().toString(36).toUpperCase() : undefined,
    };

    this.tenantService.upgradePlan(payload).subscribe({
      next: (resp) => {
        this.isProcesando.set(false);
        this.confirmacionUpgrade.set(resp);
        this.upgradeExitoso.emit(resp);
      },
      error: (err) => {
        this.isProcesando.set(false);
        const msg =
          err?.error?.detail ||
          err?.error?.message ||
          'Ocurrió un error al procesar el pago del plan.';
        this.errorMensaje.set(msg);
      },
    });
  }

  /** Cierra el modal */
  onCerrar(): void {
    this.cerrar.emit();
  }

  /** Helper para validar errores de un campo del formulario */
  hasError(campo: string, error: string): boolean {
    const control = this.tarjetaForm.get(campo);
    return !!(control && control.touched && control.hasError(error));
  }
}
