import { Component, inject, signal, OnInit, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators, FormGroup } from '@angular/forms';
import { SaasService } from '../../../core/services/saas.service';
import { TenantService } from '../../../core/services/tenant.service';
import { PagoSaaS, SimularPagoSaaSRequest } from '../../../core/models/saas.models';
import { Tenant } from '../../../core/models/tenant.models';
import { finalize } from 'rxjs';

@Component({
  selector: 'app-facturacion-saas',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './facturacion-saas.component.html',
})
export class FacturacionSaasComponent implements OnInit {
  private readonly saasService = inject(SaasService);
  private readonly tenantService = inject(TenantService);
  private readonly fb = inject(FormBuilder);

  readonly pagos = signal<PagoSaaS[]>([]);
  readonly tenants = signal<Tenant[]>([]);
  readonly isLoading = signal<boolean>(true);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  // Modal Simulación
  readonly isModalOpen = signal<boolean>(false);
  readonly isSubmitting = signal<boolean>(false);

  readonly cobroForm: FormGroup = this.fb.group({
    tenantId: ['', [Validators.required]],
    monto: [45.00, [Validators.required, Validators.min(1)]],
    metodoPago: ['QR_ESTATICO', [Validators.required]],
    estado: ['PAGADO', [Validators.required]],
    mesesExtender: [1, [Validators.required, Validators.min(1)]],
  });

  // Métricas calculadas
  readonly totalFacturado = computed<number>(() => {
    return this.pagos()
      .filter(p => p.estado === 'PAGADO')
      .reduce((acc, p) => acc + Number(p.monto), 0);
  });

  readonly facturadoMesActual = computed<number>(() => {
    const ahora = new Date();
    const mes = ahora.getMonth();
    const anio = ahora.getFullYear();
    return this.pagos()
      .filter(p => {
        if (p.estado !== 'PAGADO' || !p.createdAt) return false;
        const d = new Date(p.createdAt);
        return d.getMonth() === mes && d.getFullYear() === anio;
      })
      .reduce((acc, p) => acc + Number(p.monto), 0);
  });

  readonly cobrosExitosos = computed<number>(() => {
    return this.pagos().filter(p => p.estado === 'PAGADO').length;
  });

  readonly cobrosPendientes = computed<number>(() => {
    return this.pagos().filter(p => p.estado !== 'PAGADO').length;
  });

  ngOnInit(): void {
    this.cargarDatos();
  }

  cargarDatos(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    this.tenantService.getTenants().subscribe({
      next: (data) => this.tenants.set(data),
      error: () => {},
    });

    this.saasService.getFacturacion()
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: (data) => this.pagos.set(data),
        error: () => this.errorMessage.set('No se pudo cargar el historial de cobros SaaS.'),
      });
  }

  abrirModal(): void {
    const primerTenant = this.tenants().length > 0 ? this.tenants()[0].id : '';
    this.cobroForm.reset({
      tenantId: primerTenant,
      monto: 45.00,
      metodoPago: 'QR_ESTATICO',
      estado: 'PAGADO',
      mesesExtender: 1,
    });
    this.isModalOpen.set(true);
  }

  cerrarModal(): void {
    if (this.isSubmitting()) return;
    this.isModalOpen.set(false);
  }

  onSubmit(): void {
    if (this.cobroForm.invalid) {
      this.cobroForm.markAllAsTouched();
      return;
    }

    const payload: SimularPagoSaaSRequest = this.cobroForm.value;
    this.isSubmitting.set(true);

    this.saasService.simularPago(payload)
      .pipe(finalize(() => this.isSubmitting.set(false)))
      .subscribe({
        next: (pago) => {
          this.pagos.update(list => [pago, ...list]);
          this.cerrarModal();
          this.successMessage.set(`Cobro registrado exitosamente: Transacción ${pago.transaccionId} por $${pago.monto}.`);
          setTimeout(() => this.successMessage.set(null), 5000);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message ?? 'Error al registrar el cobro de suscripción.');
        },
      });
  }

  estadoBadgeClass(estado: string): string {
    switch (estado?.toUpperCase()) {
      case 'PAGADO':
        return 'bg-emerald-50 text-emerald-700 ring-emerald-200';
      case 'PENDIENTE':
        return 'bg-amber-50 text-amber-700 ring-amber-200';
      case 'VENCIDO':
        return 'bg-red-50 text-red-700 ring-red-200';
      default:
        return 'bg-slate-100 text-slate-600 ring-slate-200';
    }
  }

  metodoBadgeClass(metodo: string): string {
    switch (metodo?.toUpperCase()) {
      case 'QR_ESTATICO':
      case 'QR':
        return 'bg-blue-50 text-blue-700 ring-blue-200';
      case 'TARJETA_CREDITO':
      case 'TARJETA':
        return 'bg-violet-50 text-violet-700 ring-violet-200';
      case 'TRANSFERENCIA':
        return 'bg-indigo-50 text-indigo-700 ring-indigo-200';
      default:
        return 'bg-slate-100 text-slate-700 ring-slate-200';
    }
  }

  metodoLabel(metodo: string): string {
    switch (metodo?.toUpperCase()) {
      case 'QR_ESTATICO':
      case 'QR':
        return 'QR Simple';
      case 'TARJETA_CREDITO':
      case 'TARJETA':
        return 'Tarjeta';
      case 'TRANSFERENCIA':
        return 'Transferencia';
      default:
        return metodo;
    }
  }
}

