import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RolService } from '../../../../core/services/rol.service';
import { Rol, Permiso, RolCreateRequest } from '../../../../core/models/rol.models';

@Component({
    selector: 'app-rol-list',
    standalone: true,
    imports: [CommonModule, ReactiveFormsModule],
    templateUrl: './rol-list.component.html',
})
export class RolListComponent implements OnInit {
    private readonly rolService = inject(RolService);
    private readonly fb = inject(FormBuilder);

    roles = signal<Rol[]>([]);
    permisos = signal<Permiso[]>([]);
    isLoading = signal<boolean>(false);
    isSubmitting = signal<boolean>(false);
    errorMsg = signal<string | null>(null);
    isModalOpen = signal<boolean>(false);
    isEditMode = signal<boolean>(false);
    rolEditId = signal<number | null>(null);

    rolForm: FormGroup = this.fb.group({
        nombre: ['', [Validators.required, Validators.maxLength(50)]]
    });

    permisosSeleccionados = signal<Set<string>>(new Set());

    ngOnInit(): void {
        this.cargarDatos();
    }

    cargarDatos(): void {
        this.isLoading.set(true);
        this.rolService.getRoles().subscribe({
            next: (data) => {
                this.roles.set(data);
                this.isLoading.set(false);
            },
            error: (err) => {
                this.errorMsg.set('Error al cargar los roles.');
                this.isLoading.set(false);
            }
        });

        this.rolService.getPermisos().subscribe({
            next: (data) => {
                this.permisos.set(data);
            },
            error: (err) => {
                console.error('Error al cargar permisos:', err);
            }
        });
    }

    abrirModalCrear(): void {
        this.isEditMode.set(false);
        this.rolEditId.set(null);
        this.errorMsg.set(null);
        this.rolForm.reset();
        this.permisosSeleccionados.set(new Set());
        this.isModalOpen.set(true);
    }

    abrirModalEditar(rol: Rol): void {
        if (rol.esGlobal) {
            alert('No se pueden editar roles globales del sistema.');
            return;
        }

        this.isEditMode.set(true);
        this.rolEditId.set(rol.id);
        this.errorMsg.set(null);
        this.rolForm.patchValue({ nombre: rol.nombre });
        
        const permisosSet = new Set(rol.permisos.map(p => p.codigo));
        this.permisosSeleccionados.set(permisosSet);
        this.isModalOpen.set(true);
    }

    cerrarModal(): void {
        this.isModalOpen.set(false);
    }

    togglePermiso(codigo: string): void {
        const nuevos = new Set(this.permisosSeleccionados());
        if (nuevos.has(codigo)) {
            nuevos.delete(codigo);
        } else {
            nuevos.add(codigo);
        }
        this.permisosSeleccionados.set(nuevos);
    }

    onSubmit(): void {
        if (this.rolForm.invalid) {
            this.rolForm.markAllAsTouched();
            return;
        }

        this.isSubmitting.set(true);
        this.errorMsg.set(null);

        const request: RolCreateRequest = {
            nombre: this.rolForm.value.nombre,
            permisos: Array.from(this.permisosSeleccionados())
        };

        const operation = this.isEditMode()
            ? this.rolService.actualizarRol(this.rolEditId()!, request)
            : this.rolService.crearRol(request);

        operation.subscribe({
            next: (rolGuardado) => {
                if (this.isEditMode()) {
                    this.roles.update(list => list.map(r => r.id === rolGuardado.id ? rolGuardado : r));
                } else {
                    this.roles.update(list => [rolGuardado, ...list]);
                }
                this.isSubmitting.set(false);
                this.cerrarModal();
            },
            error: (err) => {
                this.isSubmitting.set(false);
                if (err.error && err.error.message) {
                    this.errorMsg.set(err.error.message);
                } else {
                    this.errorMsg.set('Ocurrió un error al guardar el rol.');
                }
            }
        });
    }

    eliminarRol(rol: Rol): void {
        if (rol.esGlobal) {
            alert('No se pueden eliminar roles globales del sistema.');
            return;
        }

        const confirmar = confirm(`¿Estás seguro de que deseas eliminar el rol "${rol.nombre}"?`);
        if (!confirmar) return;

        this.rolService.eliminarRol(rol.id).subscribe({
            next: () => {
                this.roles.update(list => list.filter(r => r.id !== rol.id));
            },
            error: (err) => {
                alert(err.error?.message || 'Error al eliminar el rol.');
            }
        });
    }

    formatRolNombre(nombre: string): string {
        if (!nombre) return '';
        return nombre.replace('ROLE_', '').replace(/_/g, ' ');
    }

    getPermisosNombres(permisos: Permiso[]): string {
        if (!permisos || permisos.length === 0) return 'Sin permisos';
        return permisos.map(p => p.nombre).join(', ');
    }
}
