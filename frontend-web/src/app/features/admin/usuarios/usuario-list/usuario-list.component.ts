import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { UsuarioEmpresaService } from '../../../../core/services/usuario-empresa.service';
import { AuthService } from '../../../../core/services/auth.service';
import { UsuarioColaborador } from '../../../../core/models/usuario.models';
import { RolService } from '../../../../core/services/rol.service';
import { SucursalService } from '../../../../core/services/sucursal.service';
import { Rol } from '../../../../core/models/rol.models';
import { Sucursal } from '../../../../core/models/sucursal.models';

@Component({
    selector: 'app-usuario-list',
    standalone: true,
    imports: [CommonModule, ReactiveFormsModule],
    templateUrl: './usuario-list.component.html',
})
export class UsuarioListComponent implements OnInit {
    private readonly usuarioEmpresaService = inject(UsuarioEmpresaService);
    public readonly authService = inject(AuthService);
    private readonly rolService = inject(RolService);
    private readonly sucursalService = inject(SucursalService);
    private readonly fb = inject(FormBuilder);

    usuarios = signal<UsuarioColaborador[]>([]);
    roles = signal<Rol[]>([]);
    sucursales = signal<Sucursal[]>([]);
    isLoading = signal<boolean>(false);
    isSubmitting = signal<boolean>(false);
    errorMsg = signal<string | null>(null);
    isModalOpen = signal<boolean>(false);
    isEditMode = signal<boolean>(false);
    usuarioEditId = signal<string | null>(null);

    usuarioForm: FormGroup = this.fb.group({
        nombreCompleto: ['', [Validators.required]],
        email: ['', [Validators.required, Validators.email]],
        password: ['', [Validators.minLength(6)]], // Opcional en edición
        rolId: [null, [Validators.required]],
        sucursalId: [null] // Opcional
    });

    ngOnInit(): void {
        this.cargarUsuarios();
        this.cargarRoles();
        this.cargarSucursales();
    }

    cargarUsuarios(): void {
        this.isLoading.set(true);
        this.usuarioEmpresaService.getUsuarios().subscribe({
            next: (data) => {
                this.usuarios.set(data);
                this.isLoading.set(false);
            },
            error: (err) => {
                this.errorMsg.set('Error al cargar la lista de colaboradores.');
                this.isLoading.set(false);
            }
        });
    }

    cargarRoles(): void {
        this.rolService.getRoles().subscribe({
            next: (data) => {
                this.roles.set(data);
            },
            error: (err) => {
                console.error('Error al cargar roles:', err);
            }
        });
    }

    cargarSucursales(): void {
        this.sucursalService.getSucursales().subscribe({
            next: (data) => {
                this.sucursales.set(data);
            },
            error: (err) => {
                console.error('Error al cargar sucursales:', err);
            }
        });
    }

    abrirModal(): void {
        this.isEditMode.set(false);
        this.usuarioEditId.set(null);
        this.errorMsg.set(null);
        this.usuarioForm.reset();
        this.usuarioForm.get('password')?.setValidators([Validators.required, Validators.minLength(6)]);
        this.usuarioForm.get('password')?.updateValueAndValidity();
        this.isModalOpen.set(true);
    }

    abrirModalEditar(usuario: UsuarioColaborador): void {
        if (usuario.email === this.authService.currentUser()?.email) {
            alert('No puedes modificar tu propia cuenta.');
            return;
        }

        this.isEditMode.set(true);
        this.usuarioEditId.set(usuario.id);
        this.errorMsg.set(null);
        
        this.usuarioForm.patchValue({
            nombreCompleto: usuario.nombreCompleto,
            email: usuario.email,
            rolId: usuario.rolId,
            sucursalId: usuario.sucursalId
        });
        
        // Contraseña opcional en edición
        this.usuarioForm.get('password')?.clearValidators();
        this.usuarioForm.get('password')?.updateValueAndValidity();
        
        this.isModalOpen.set(true);
    }

    cerrarModal(): void {
        this.isModalOpen.set(false);
        this.isEditMode.set(false);
        this.usuarioEditId.set(null);
    }

    onSubmit(): void {
        if (this.usuarioForm.invalid) {
            this.usuarioForm.markAllAsTouched();
            return;
        }

        this.isSubmitting.set(true);
        this.errorMsg.set(null);

        const req = { ...this.usuarioForm.value };

        if (this.isEditMode()) {
            // Edición
            this.usuarioEmpresaService.actualizarUsuario(this.usuarioEditId()!, req).subscribe({
                next: (actualizado) => {
                    this.usuarios.update(list => list.map(u => u.id === actualizado.id ? actualizado : u));
                    this.isSubmitting.set(false);
                    this.cerrarModal();
                },
                error: (err) => {
                    this.isSubmitting.set(false);
                    this.errorMsg.set(err.error?.message || 'Error al actualizar el usuario.');
                }
            });
        } else {
            // Creación
            this.usuarioEmpresaService.crearVendedor(req).subscribe({
                next: (nuevo) => {
                    this.usuarios.update(list => [nuevo, ...list]);
                    this.isSubmitting.set(false);
                    this.cerrarModal();
                },
                error: (err) => {
                    this.isSubmitting.set(false);
                    if (err.error && err.error.message) {
                        this.errorMsg.set(err.error.message);
                    } else if (err.error && typeof err.error === 'string') {
                        this.errorMsg.set(err.error);
                    } else {
                        this.errorMsg.set('Ocurrió un error al crear el vendedor. Valida el límite de tu plan SaaS.');
                    }
                }
            });
        }
    }

    eliminarUsuario(usuario: UsuarioColaborador): void {
        if (usuario.email === this.authService.currentUser()?.email) {
            alert('No puedes eliminar tu propia cuenta.');
            return;
        }

        const confirmar = confirm(`¿Estás seguro de que deseas eliminar a ${usuario.nombreCompleto}? Esta acción no se puede deshacer.`);
        if (!confirmar) return;

        this.usuarioEmpresaService.eliminarUsuario(usuario.id).subscribe({
            next: () => {
                this.usuarios.update(list => list.filter(u => u.id !== usuario.id));
            },
            error: (err) => {
                alert(err.error?.message || 'Error al eliminar el usuario.');
            }
        });
    }

    toggleEstado(usuario: UsuarioColaborador): void {
        const confirmar = confirm(`¿Estás seguro de que deseas ${usuario.activo ? 'desactivar' : 'activar'} a ${usuario.nombreCompleto}?`);
        if (!confirmar) return;

        this.usuarioEmpresaService.toggleEstado(usuario.id).subscribe({
            next: (actualizado) => {
                this.usuarios.update(list => list.map(u => u.id === actualizado.id ? actualizado : u));
            },
            error: (err) => {
                alert(err.error?.message || 'Error al cambiar el estado del usuario.');
            }
        });
    }

    formatRol(rol: string): string {
        if (!rol) return '';
        let r = rol.replace('ROLE_', '');
        if (r === 'ADMIN_EMPRESA') return 'Administrador';
        if (r === 'VENDEDOR') return 'Vendedor';
        return r.charAt(0).toUpperCase() + r.slice(1).toLowerCase();
    }
}
