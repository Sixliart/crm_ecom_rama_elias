import {
  Component, inject, signal, computed, OnInit, OnDestroy
} from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  ReactiveFormsModule, FormsModule, FormBuilder, Validators, AbstractControl, ValidatorFn
} from '@angular/forms';
import { RouterLink, Router, ActivatedRoute } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { PlanSaaS } from '../../../core/models/tenant.models';
import { OnboardingResponse, IniciarPagoQRRequest } from '../../../core/models/onboarding.models';

/** Validador: solo minúsculas, números y guiones */
const subdominioValidator: ValidatorFn = (ctrl: AbstractControl) => {
  const val: string = ctrl.value ?? '';
  return /^[a-z0-9-]*$/.test(val) ? null : { subdominioInvalido: true };
};

@Component({
  selector: 'app-onboarding-wizard',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FormsModule, RouterLink],
  templateUrl: './onboarding-wizard.component.html',
  styleUrls: ['./onboarding-wizard.component.css'],
})
export class OnboardingWizardComponent implements OnInit, OnDestroy {

  // ──────────────────────────────────────────────
  // Dependencias
  // ──────────────────────────────────────────────
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly onboardingService = inject(OnboardingService);

  // ──────────────────────────────────────────────
  // Estado del wizard
  // ──────────────────────────────────────────────
  readonly pasoActual = signal<number>(1);
  readonly isSubmitting = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly planes = signal<PlanSaaS[]>([]);
  readonly planesLoading = signal<boolean>(false);
  readonly planSeleccionado = signal<PlanSaaS | null>(null);
  readonly metodoPago = signal<'TARJETA' | 'QR'>('TARJETA');
  readonly respuestaExito = signal<OnboardingResponse | null>(null);

  // ── Estado Verificación de Correo (Paso 2) ──
  readonly codigoOtp = signal<string>('');
  readonly enviandoCodigo = signal<boolean>(false);
  readonly verificandoCodigo = signal<boolean>(false);
  readonly reenviandoCodigo = signal<boolean>(false);
  readonly mensajeCodigo = signal<string | null>(null);
  readonly errorCodigo = signal<string | null>(null);
  readonly emailVerificadoExito = signal<boolean>(false);
  readonly verificationToken = signal<string | null>(null);

  // ── Estado QR Asíncrono ──
  readonly qrTxId = signal<string | null>(null);
  readonly qrUrlMovil = signal<string>('');
  readonly qrExpirado = signal<boolean>(false);
  readonly tiempoRestanteSegundos = signal<number>(600);
  readonly tiempoRestanteFormateado = computed<string>(() => {
    const min = Math.floor(this.tiempoRestanteSegundos() / 60);
    const seg = this.tiempoRestanteSegundos() % 60;
    return `${min}:${seg < 10 ? '0' : ''}${seg}`;
  });
  readonly cargandoQR = signal<boolean>(false);
  readonly encodeURIComponent = encodeURIComponent;

  private timerInterval: ReturnType<typeof setInterval> | null = null;
  private pollingInterval: ReturnType<typeof setInterval> | null = null;

  /** Vista previa dinámica del subdominio */
  readonly subdominioPreview = computed<string>(() => {
    const val = this.paso1Form.controls['subdominio'].value as string ?? '';
    return `${val || 'mitienda'}.tudominio.com`;
  });

  // ──────────────────────────────────────────────
  // Formulario Paso 1 — Cuenta y Empresa
  // ──────────────────────────────────────────────
  readonly paso1Form = this.fb.group({
    nombreComercial: ['', [Validators.required, Validators.minLength(2)]],
    subdominio: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(30), subdominioValidator]],
    adminNombreCompleto: ['', [Validators.required, Validators.minLength(3)]],
    adminEmail: ['', [Validators.required, Validators.email]],
    adminPassword: ['', [Validators.required, Validators.minLength(8)]],
    planSaaSId: [null as number | null],
  });

  // ──────────────────────────────────────────────
  // Formulario Paso 3 — Checkout (Tarjeta)
  // ──────────────────────────────────────────────
  readonly checkoutForm = this.fb.group({
    numeroTarjeta: ['', [Validators.required, Validators.pattern(/^\d{16}$/)]],
    titular: ['', [Validators.required, Validators.minLength(3)]],
    expiracion: ['', [Validators.required, Validators.pattern(/^(0[1-9]|1[0-2])\/\d{2}$/)]],
    cvv: ['', [Validators.required, Validators.pattern(/^\d{3,4}$/)]],
  });

  ngOnInit(): void {
    this._cargarPlanes();
  }

  ngOnDestroy(): void {
    this._limpiarTimersQR();
  }

  // ──────────────────────────────────────────────
  // Helpers de acceso a controles
  // ──────────────────────────────────────────────
  get p1() { return this.paso1Form.controls; }
  get chk() { return this.checkoutForm.controls; }

  // ──────────────────────────────────────────────
  // Navegación entre pasos
  // ──────────────────────────────────────────────
  avanzarPaso1(): void {
    this.paso1Form.markAllAsTouched();
    this.errorMessage.set(null);

    if (this.paso1Form.invalid) {
      this.errorMessage.set('Por favor completa todos los campos requeridos correctamente antes de continuar.');
      return;
    }

    if (this.emailVerificadoExito()) {
      // Si ya fue verificado previamente, avanzar directo al catálogo de planes
      this.pasoActual.set(3);
      window.scrollTo({ top: 0, behavior: 'smooth' });
      return;
    }

    this.enviandoCodigo.set(true);
    this.errorCodigo.set(null);

    const p1 = this.paso1Form.getRawValue();
    this.onboardingService.enviarCodigoVerificacion(
      p1.adminEmail!,
      p1.adminNombreCompleto!,
      p1.subdominio!
    ).subscribe({
      next: (res) => {
        this.enviandoCodigo.set(false);
        this.mensajeCodigo.set(res.mensaje || 'Hemos enviado un código OTP a tu bandeja de Mailtrap.');
        this.pasoActual.set(2);
        window.scrollTo({ top: 0, behavior: 'smooth' });
      },
      error: (err: unknown) => {
        this.enviandoCodigo.set(false);
        if (err instanceof HttpErrorResponse) {
          const body = err.error;
          let msg = 'Error al enviar código de verificación a Mailtrap.';
          if (err.status === 0) {
            msg = 'No se pudo conectar con el servidor Backend (http://localhost:8080). Asegúrate de iniciar el backend.';
          } else if (body?.detail) {
            msg = body.detail;
          } else if (body?.message) {
            msg = body.message;
          } else if (typeof body === 'string') {
            msg = body;
          } else if (err.status === 409) {
            msg = 'El subdominio o el correo electrónico ya se encuentran registrados. Por favor elige otros.';
          }
          this.errorMessage.set(msg);
        } else {
          this.errorMessage.set('Error de conexión con el servidor.');
        }
      }
    });
  }

  verificarCodigoOtp(): void {
    const cod = (this.codigoOtp() || '').trim();
    if (!cod || cod.length < 6) {
      this.errorCodigo.set('Por favor ingresa los 6 dígitos del código de verificación.');
      return;
    }

    this.verificandoCodigo.set(true);
    this.errorCodigo.set(null);
    this.mensajeCodigo.set(null);

    const email = this.paso1Form.getRawValue().adminEmail!;
    this.onboardingService.validarCodigoVerificacion(email, cod).subscribe({
      next: (res) => {
        this.verificandoCodigo.set(false);
        this.emailVerificadoExito.set(true);
        if (res.verificationToken) {
          this.verificationToken.set(res.verificationToken);
        }
        // Correo verificado: avanzamos al Paso 3 (Planes)
        this.pasoActual.set(3);
        window.scrollTo({ top: 0, behavior: 'smooth' });
      },
      error: (err: unknown) => {
        this.verificandoCodigo.set(false);
        if (err instanceof HttpErrorResponse) {
          const body = err.error;
          this.errorCodigo.set(body?.detail || body?.message || 'Código de verificación inválido o expirado.');
        } else {
          this.errorCodigo.set('Error al validar el código.');
        }
      }
    });
  }

  reenviarCodigoOtp(): void {
    this.reenviandoCodigo.set(true);
    this.errorCodigo.set(null);
    this.mensajeCodigo.set(null);

    const p1 = this.paso1Form.getRawValue();
    this.onboardingService.enviarCodigoVerificacion(
      p1.adminEmail!,
      p1.adminNombreCompleto!,
      p1.subdominio!
    ).subscribe({
      next: (res) => {
        this.reenviandoCodigo.set(false);
        this.mensajeCodigo.set(res.mensaje || 'Se ha enviado un nuevo código a tu bandeja de Mailtrap.');
      },
      error: (err: unknown) => {
        this.reenviandoCodigo.set(false);
        if (err instanceof HttpErrorResponse) {
          const body = err.error;
          this.errorCodigo.set(body?.detail || body?.message || 'Error al reenviar el código.');
        } else {
          this.errorCodigo.set('Error de conexión.');
        }
      }
    });
  }

  cambiarPlan(): void {
    this.pasoActual.set(3);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  seleccionarPlan(plan: PlanSaaS): void {
    this.planSeleccionado.set(plan);
    this.paso1Form.patchValue({ planSaaSId: plan.id });
    this.pasoActual.set(4);
    window.scrollTo({ top: 0, behavior: 'smooth' });
    if (this.metodoPago() === 'QR') {
      this.generarSesionQR();
    }
  }

  retroceder(): void {
    this.pasoActual.update(p => p - 1);
    this.errorMessage.set(null);
    this.errorCodigo.set(null);
    if (this.pasoActual() < 4) {
      this._limpiarTimersQR();
      this.qrTxId.set(null);
      this.qrUrlMovil.set('');
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  cambiarMetodoPago(metodo: 'TARJETA' | 'QR'): void {
    this.metodoPago.set(metodo);
    this.errorMessage.set(null);
    if (metodo === 'QR' && (!this.qrTxId() || this.qrExpirado()) && !this.cargandoQR()) {
      this.generarSesionQR();
    }
  }

  // ──────────────────────────────────────────────
  // Gestión de Pago QR Asíncrono (Modo B Bancario)
  // ──────────────────────────────────────────────
  generarSesionQR(): void {
    if (this.paso1Form.invalid || !this.planSeleccionado()) {
      this.paso1Form.markAllAsTouched();
      this.errorMessage.set('Completa los datos de la empresa y selecciona un plan para generar el código QR.');
      return;
    }

    this._limpiarTimersQR();
    this.cargandoQR.set(true);
    this.qrExpirado.set(false);
    this.tiempoRestanteSegundos.set(600);
    this.errorMessage.set(null);

    const p1 = this.paso1Form.getRawValue();
    const plan = this.planSeleccionado()!;

    const req: IniciarPagoQRRequest = {
      nombreComercial: p1.nombreComercial!,
      subdominio: p1.subdominio!,
      planSaaSId: plan.id,
      adminNombreCompleto: p1.adminNombreCompleto!,
      adminEmail: p1.adminEmail!,
      adminPassword: p1.adminPassword!,
    };

    this.onboardingService.iniciarPagoQR(req).subscribe({
      next: (res) => {
        this.cargandoQR.set(false);
        this.qrTxId.set(res.transaccionId);

        const origin = window.location.origin;
        const urlMovil = `${origin}/pago-movil/${res.transaccionId}?monto=${res.monto}&plan=${encodeURIComponent(res.planNombre)}`;
        this.qrUrlMovil.set(urlMovil);

        // 1. Temporizador regresivo de 10 minutos (1 seg por tick)
        this.timerInterval = setInterval(() => {
          const actual = this.tiempoRestanteSegundos();
          if (actual <= 1) {
            this.tiempoRestanteSegundos.set(0);
            this.qrExpirado.set(true);
            this._limpiarTimersQR();
          } else {
            this.tiempoRestanteSegundos.set(actual - 1);
          }
        }, 1000);

        // 2. Polling continuo cada 2500ms al backend
        this.pollingInterval = setInterval(() => {
          if (!this.qrTxId() || this.qrExpirado()) {
            this._limpiarTimersQR();
            return;
          }

          this.onboardingService.verificarEstadoPagoQR(res.transaccionId).subscribe({
            next: (statusRes) => {
              if (statusRes.aprobado) {
                this._limpiarTimersQR();
                if (statusRes.onboardingResponse) {
                  this.respuestaExito.set(statusRes.onboardingResponse);
                }
                this.pasoActual.set(5);
                window.scrollTo({ top: 0, behavior: 'smooth' });
              } else if (statusRes.expirado) {
                this._limpiarTimersQR();
                this.qrExpirado.set(true);
              }
            },
            error: (err: unknown) => {
              console.warn('[Polling QR] Error temporal consultando estado:', err);
            }
          });
        }, 2500);
      },
      error: (err: unknown) => {
        this.cargandoQR.set(false);
        if (err instanceof HttpErrorResponse) {
          const body = err.error;
          if (body?.detail) {
            this.errorMessage.set(body.detail);
          } else if (body?.message) {
            this.errorMessage.set(body.message);
          } else if (err.status === 409) {
            this.errorMessage.set('El subdominio o el email ya están registrados. Por favor elige otros.');
          } else if (err.status === 400) {
            this.errorMessage.set('Datos inválidos para generar la sesión QR.');
          } else if (err.status === 0) {
            this.errorMessage.set('No se puede conectar al servidor para generar el QR.');
          } else {
            this.errorMessage.set(`Error al generar código QR (${err.status}).`);
          }
        } else {
          this.errorMessage.set('No se pudo generar la sesión de pago QR.');
        }
      }
    });
  }

  private _limpiarTimersQR(): void {
    if (this.timerInterval) {
      clearInterval(this.timerInterval);
      this.timerInterval = null;
    }
    if (this.pollingInterval) {
      clearInterval(this.pollingInterval);
      this.pollingInterval = null;
    }
  }

  // ──────────────────────────────────────────────
  // Confirmación y envío al backend (Tarjeta)
  // ──────────────────────────────────────────────
  confirmarYActivar(): void {
    this.errorMessage.set(null);

    if (this.metodoPago() === 'TARJETA') {
      this.checkoutForm.markAllAsTouched();
      if (this.checkoutForm.invalid) return;
    }

    this.isSubmitting.set(true);

    const p1 = this.paso1Form.getRawValue();
    const plan = this.planSeleccionado()!;
    const chk = this.checkoutForm.getRawValue();
    const metodo = this.metodoPago();

    const payload = {
      nombreComercial: p1.nombreComercial!,
      subdominio: p1.subdominio!,
      planSaaSId: plan.id,
      adminNombreCompleto: p1.adminNombreCompleto!,
      adminEmail: p1.adminEmail!,
      adminPassword: p1.adminPassword!,
      metodoPago: metodo,
      ...(metodo === 'TARJETA' ? {
        numeroTarjeta: chk.numeroTarjeta!,
        titular: chk.titular!,
        expiracion: chk.expiracion!,
        cvv: chk.cvv!,
      } : {}),
    };

    this.onboardingService.registrarEmpresa(payload).subscribe({
      next: (res) => {
        this.isSubmitting.set(false);
        this.respuestaExito.set(res);
        this.pasoActual.set(5);
        window.scrollTo({ top: 0, behavior: 'smooth' });
      },
      error: (err: unknown) => {
        this.isSubmitting.set(false);
        if (err instanceof HttpErrorResponse) {
          const body = err.error;
          // Manejo de RFC 9457 Problem Detail
          if (body?.detail) {
            this.errorMessage.set(body.detail);
          } else if (body?.message) {
            this.errorMessage.set(body.message);
          } else if (err.status === 409) {
            this.errorMessage.set('El subdominio o el email ya están registrados. Por favor elige otros.');
          } else if (err.status === 400) {
            this.errorMessage.set('Datos inválidos. Revisa los campos e inténtalo de nuevo.');
          } else if (err.status === 0) {
            this.errorMessage.set('No se puede conectar al servidor. Verifica tu conexión.');
          } else {
            this.errorMessage.set(`Error inesperado (${err.status}). Inténtalo más tarde.`);
          }
        } else {
          this.errorMessage.set('Ocurrió un error inesperado. Inténtalo más tarde.');
        }
      }
    });
  }

  irAlLogin(): void {
    this.router.navigate(['/login']);
  }

  // ──────────────────────────────────────────────
  // Helpers de plantilla
  // ──────────────────────────────────────────────
  formatearPrecio(precio: number): string {
    return new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' }).format(precio);
  }

  formatearLimite(limite: number): string {
    return limite === -1 ? 'Ilimitado' : limite.toString();
  }

  // ──────────────────────────────────────────────
  // Carga de planes
  // ──────────────────────────────────────────────
  private _cargarPlanes(): void {
    this.planesLoading.set(true);
    this.onboardingService.getPlanesPublicos().subscribe({
      next: (planes) => {
        this.planes.set(planes);
        this.planesLoading.set(false);
        this._verificarPlanDesdeRuta(planes);
      },
      error: () => {
        this.planesLoading.set(false);
      }
    });
  }

  private _verificarPlanDesdeRuta(planes: PlanSaaS[]): void {
    const planIdParam = this.route.snapshot.queryParamMap.get('planId');
    if (planIdParam) {
      const planId = Number(planIdParam);
      const planEncontrado = planes.find(p => p.id === planId);
      if (planEncontrado) {
        this.planSeleccionado.set(planEncontrado);
        this.paso1Form.patchValue({ planSaaSId: planEncontrado.id });
      }
    }
  }
}
