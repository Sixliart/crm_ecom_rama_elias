import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { OnboardingService } from '../../../core/services/onboarding.service';
import { EstadoPagoQRResponse, OnboardingResponse } from '../../../core/models/onboarding.models';

export type EstadoVistaMovil = 'CARGANDO' | 'PENDIENTE' | 'PROCESANDO' | 'EXITO' | 'EXPIRADO' | 'ERROR';

@Component({
  selector: 'app-pago-movil-demo',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './pago-movil-demo.component.html',
  styleUrls: ['./pago-movil-demo.component.css']
})
export class PagoMovilDemoComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly onboardingService = inject(OnboardingService);

  readonly txId = signal<string>('');
  readonly monto = signal<string>('S/ 89.00');
  readonly planNombre = signal<string>('Suscripción Plan Business');
  readonly destinatario = 'CRM360 SaaS Platform';

  readonly estado = signal<EstadoVistaMovil>('CARGANDO');
  readonly mensajeError = signal<string | null>(null);
  readonly resultadoOnboarding = signal<OnboardingResponse | null>(null);
  readonly fechaOperacion = new Date();

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('txId');
    if (!id) {
      this.mensajeError.set('No se proporcionó un ID de transacción válido.');
      this.estado.set('ERROR');
      return;
    }

    this.txId.set(id);

    // Leer parámetros opcionales de query para reflejar el monto y plan exactos
    const montoParam = this.route.snapshot.queryParamMap.get('monto');
    const planParam = this.route.snapshot.queryParamMap.get('plan');
    if (montoParam) {
      const num = parseFloat(montoParam);
      this.monto.set(isNaN(num) ? `S/ ${montoParam}` : `S/ ${num.toFixed(2)}`);
    }
    if (planParam) {
      this.planNombre.set(`Suscripción Plan ${planParam}`);
    }

    this.verificarEstadoSesion();
  }

  verificarEstadoSesion(): void {
    this.estado.set('CARGANDO');
    this.mensajeError.set(null);

    this.onboardingService.verificarEstadoPagoQR(this.txId()).subscribe({
      next: (res: EstadoPagoQRResponse) => {
        if (res.aprobado) {
          if (res.onboardingResponse) {
            this.resultadoOnboarding.set(res.onboardingResponse);
          }
          this.estado.set('EXITO');
        } else if (res.expirado) {
          this.estado.set('EXPIRADO');
        } else {
          this.estado.set('PENDIENTE');
        }
      },
      error: (err: unknown) => {
        if (err instanceof HttpErrorResponse && err.status === 404) {
          this.mensajeError.set('La sesión de pago QR no existe o no fue encontrada.');
        } else {
          this.mensajeError.set('No se pudo conectar con el servidor bancario. Intenta nuevamente.');
        }
        this.estado.set('ERROR');
      }
    });
  }

  confirmarTransferencia(): void {
    if (this.estado() !== 'PENDIENTE') return;

    this.estado.set('PROCESANDO');
    this.mensajeError.set(null);

    // Simulamos 1 segundo de procesamiento visual bancario para una experiencia realista
    setTimeout(() => {
      this.onboardingService.confirmarPagoQRMovil(this.txId()).subscribe({
        next: (resp: OnboardingResponse) => {
          this.resultadoOnboarding.set(resp);
          this.estado.set('EXITO');
        },
        error: (err: unknown) => {
          if (err instanceof HttpErrorResponse) {
            if (err.status === 400 && err.error?.detail?.includes('expirado')) {
              this.estado.set('EXPIRADO');
              return;
            }
            const msg = err.error?.detail || err.error?.message || 'Error al procesar la transferencia.';
            this.mensajeError.set(msg);
          } else {
            this.mensajeError.set('Error de conexión al procesar la transferencia.');
          }
          this.estado.set('PENDIENTE');
        }
      });
    }, 1000);
  }
}
