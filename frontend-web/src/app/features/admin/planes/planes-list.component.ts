import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators, FormGroup } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { SaasService } from '../../../core/services/saas.service';
import { PlanSaaSAdmin, PlanSaaSSaveRequest } from '../../../core/models/saas.models';
import { finalize } from 'rxjs';

@Component({
  selector: 'app-planes-list',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './planes-list.component.html',
})
export class PlanesListComponent implements OnInit {
  private readonly saasService = inject(SaasService);
  private readonly fb = inject(FormBuilder);

  readonly planes = signal<PlanSaaSAdmin[]>([]);
  readonly isLoading = signal<boolean>(true);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  // Modal Crear / Editar
  readonly isModalOpen = signal<boolean>(false);
  readonly isSubmitting = signal<boolean>(false);
  readonly planEnEdicion = signal<PlanSaaSAdmin | null>(null);

  readonly planForm: FormGroup = this.fb.group({
    nombre: ['', [Validators.required, Validators.minLength(2)]],
    precioMensual: [0, [Validators.required, Validators.min(0)]],
    limiteUsuarios: [5, [Validators.required, Validators.min(1)]],
    limiteProductos: [100, [Validators.required]],
    limiteSucursales: [1, [Validators.required, Validators.min(1)]],
    limiteConsultasIa: [500, [Validators.required, Validators.min(0)]],
    activo: [true],
  });

  ngOnInit(): void {
    this.cargarPlanes();
  }

  cargarPlanes(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);
    this.saasService.getPlanes(true)
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: (data) => this.planes.set(data),
        error: () => this.errorMessage.set('No se pudieron cargar los planes comerciales SaaS.'),
      });
  }

  abrirModalCrear(): void {
    this.planEnEdicion.set(null);
    this.planForm.reset({
      nombre: '',
      precioMensual: 29.00,
      limiteUsuarios: 5,
      limiteProductos: 500,
      limiteSucursales: 1,
      limiteConsultasIa: 500,
      activo: true,
    });
    this.isModalOpen.set(true);
  }

  abrirModalEditar(plan: PlanSaaSAdmin): void {
    this.planEnEdicion.set(plan);
    this.planForm.patchValue({
      nombre: plan.nombre,
      precioMensual: plan.precioMensual,
      limiteUsuarios: plan.limiteUsuarios,
      limiteProductos: plan.limiteProductos,
      limiteSucursales: plan.limiteSucursales || 1,
      limiteConsultasIa: plan.limiteConsultasIa || 500,
      activo: plan.activo,
    });
    this.isModalOpen.set(true);
  }

  cerrarModal(): void {
    if (this.isSubmitting()) return;
    this.isModalOpen.set(false);
    this.planEnEdicion.set(null);
  }

  toggleActivo(plan: PlanSaaSAdmin, event: Event): void {
    event.stopPropagation();
    this.saasService.toggleActivoPlan(plan.id).subscribe({
      next: (updated) => {
        this.planes.update(list => list.map(p => p.id === plan.id ? updated : p));
        const estado = updated.activo ? 'activado' : 'desactivado';
        this.successMessage.set(`Plan "${plan.nombre}" ${estado} exitosamente.`);
        setTimeout(() => this.successMessage.set(null), 4000);
      },
      error: () => this.errorMessage.set('Error al cambiar estado del plan.'),
    });
  }

  eliminarPlan(plan: PlanSaaSAdmin, event: Event): void {
    event.stopPropagation();
    if (!confirm(`¿Deseas eliminar o dar de baja el plan "${plan.nombre}"?`)) return;

    this.saasService.eliminarPlan(plan.id).subscribe({
      next: () => {
        this.cargarPlanes();
        this.successMessage.set(`Plan "${plan.nombre}" procesado correctamente.`);
        setTimeout(() => this.successMessage.set(null), 4000);
      },
      error: () => this.errorMessage.set('No se pudo eliminar el plan.'),
    });
  }

  onSubmit(): void {
    if (this.planForm.invalid) {
      this.planForm.markAllAsTouched();
      return;
    }

    const payload: PlanSaaSSaveRequest = this.planForm.value;
    this.isSubmitting.set(true);
    const plan = this.planEnEdicion();

    const request$ = plan
      ? this.saasService.actualizarPlan(plan.id, payload)
      : this.saasService.crearPlan(payload);

    request$
      .pipe(finalize(() => this.isSubmitting.set(false)))
      .subscribe({
        next: (saved) => {
          this.cerrarModal();
          this.cargarPlanes();
          this.successMessage.set(`Plan "${saved.nombre}" guardado exitosamente.`);
          setTimeout(() => this.successMessage.set(null), 4000);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message ?? 'Error al guardar el plan SaaS.');
        },
      });
  }
}

