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
import { PermisoCampoService } from '../../../../core/services/permiso-campo.service';
import { CampoProtegidoDirective } from '../../../../core/directives/campo-protegido.directive';
import { TenantCurrencyPipe } from '../../../../core/services/tenant-branding.service';

@Component({
    selector: 'app-usuario-list',
    standalone: true,
    imports: [CommonModule, ReactiveFormsModule, CampoProtegidoDirective, TenantCurrencyPipe],
    templateUrl: './usuario-list.component.html',
})
export class UsuarioListComponent implements OnInit {
    private readonly usuarioEmpresaService = inject(UsuarioEmpresaService);
    public readonly authService = inject(AuthService);
    public readonly permisoService = inject(PermisoCampoService);
    private readonly rolService = inject(RolService);
    private readonly sucursalService = inject(SucursalService);
    private readonly fb = inject(FormBuilder);

    usuarios = signal<UsuarioColaborador[]>([]);
    roles = signal<Rol[]>([]);
    sucursales = signal<Sucursal[]>([]);
    isLoading = signal<boolean>(false);
    isSubmitting = signal<boolean>(false);
    pageError = signal<string | null>(null);
    modalError = signal<string | null>(null);
    isModalOpen = signal<boolean>(false);
    isEditMode = signal<boolean>(false);
    usuarioEditId = signal<string | null>(null);

    usuarioForm: FormGroup = this.fb.group({
        nombreCompleto: ['', [Validators.required]],
        email: ['', [Validators.required, Validators.email]],
        password: ['', [Validators.minLength(6)]], // Opcional en edición
        rolId: [null, [Validators.required]],
        sucursalId: [null], // Opcional
        salario: [null, [Validators.min(0)]]
    });

    ngOnInit(): void {
        this.cargarUsuarios();
        this.cargarRoles();
        this.cargarSucursales();
    }

    cargarUsuarios(): void {
        this.isLoading.set(true);
        this.pageError.set(null);
        this.usuarioEmpresaService.getUsuarios().subscribe({
            next: (data) => {
                this.usuarios.set(data);
                this.isLoading.set(false);
            },
            error: (err) => {
                this.pageError.set(this.extractErrorMessage(err, 'Error al cargar la lista de colaboradores.'));
                this.isLoading.set(false);
            }
        });
    }

    cargarRoles(): void {
        this.rolService.getRoles().subscribe({
            next: (data) => {
                const rolesExcluidos = new Set(['ROLE_SUPER_ADMIN', 'ROLE_CLIENTE']);
                const rolesValidos = (data || []).filter(r => !rolesExcluidos.has(r.nombre));
                this.roles.set(rolesValidos);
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

    abrirModalNuevo(): void {
        this.isEditMode.set(false);
        this.usuarioEditId.set(null);
        this.modalError.set(null);
        this.usuarioForm.reset({
            nombreCompleto: '',
            email: '',
            password: '',
            rolId: null,
            sucursalId: null,
            salario: null
        });
        this.usuarioForm.get('password')?.setValidators([Validators.required, Validators.minLength(6)]);
        this.usuarioForm.get('password')?.updateValueAndValidity();
        this.isModalOpen.set(true);
    }

    abrirModal(): void {
        this.abrirModalNuevo();
    }

    abrirModalEditar(usuario: UsuarioColaborador): void {
        if (usuario.email === this.authService.currentUser()?.email) {
            alert('No puedes modificar tu propia cuenta.');
            return;
        }

        this.isEditMode.set(true);
        this.usuarioEditId.set(usuario.id);
        this.modalError.set(null);
        
        this.usuarioForm.patchValue({
            nombreCompleto: usuario.nombreCompleto,
            email: usuario.email,
            rolId: usuario.rolId,
            sucursalId: usuario.sucursalId,
            salario: usuario.salario ?? null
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
        this.modalError.set(null);
    }

    onSubmit(): void {
        if (this.usuarioForm.invalid) {
            this.usuarioForm.markAllAsTouched();
            return;
        }

        this.isSubmitting.set(true);
        this.modalError.set(null);

        const req = { ...this.usuarioForm.value };
        if (req.sucursalId === '' || req.sucursalId === 'null' || req.sucursalId === undefined || req.sucursalId === null) {
            req.sucursalId = null;
        } else {
            req.sucursalId = Number(req.sucursalId);
        }
        if (req.rolId) {
            req.rolId = Number(req.rolId);
        }
        if (req.salario !== undefined && req.salario !== null && req.salario !== '') {
            req.salario = Number(req.salario);
        } else {
            req.salario = null;
        }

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
                    this.modalError.set(this.extractErrorMessage(err, 'No se pudo guardar el usuario.'));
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
                    this.modalError.set(this.extractErrorMessage(err, 'No se pudo guardar el usuario.'));
                }
            });
        }
    }

    private extractErrorMessage(err: any, fallback: string): string {
        const msg = err.error?.detail || err.error?.message || (typeof err.error === 'string' ? err.error : fallback);
        return msg;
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
                alert(this.extractErrorMessage(err, 'Error al eliminar el usuario.'));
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
                alert(this.extractErrorMessage(err, 'Error al cambiar el estado del usuario.'));
            }
        });
    }

    formatRol(rol: string): string {
        if (!rol) return '';
        let r = rol.replace('ROLE_', '');
        if (r === 'ADMIN_EMPRESA') return 'Administrador';
        if (r === 'VENDEDOR') return 'Vendedor';
        if (r === 'CAJERO') return 'Cajero';
        return r.charAt(0).toUpperCase() + r.slice(1).toLowerCase().replace(/_/g, ' ');
    }
}
