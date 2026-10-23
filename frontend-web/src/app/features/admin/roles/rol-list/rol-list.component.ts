import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RolService } from '../../../../core/services/rol.service';
import { Rol, Permiso, RolCreateRequest, ModuloPermisos } from '../../../../core/models/rol.models';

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
    modulosPermisos = signal<ModuloPermisos[]>([]);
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
    todosSeleccionados = signal<boolean>(false);

    // Nombres amigables de módulos
    private readonly nombresModulos: Record<string, string> = {
        'dashboard': 'Dashboard',
        'crm_leads': 'CRM & Prospectos',
        'pipeline': 'Pipeline de Ventas',
        'catalog': 'Catálogo & Stock',
        'stock': 'Inventario',
        'orders': 'Ventas & Pedidos',
        'users': 'Usuarios',
        'roles': 'Roles y Permisos',
        'audit': 'Bitácora',
        'config': 'Configuración',
        'cashier': 'Caja Registradora',
        'executive': 'Dashboard Directivo',
        'invoices': 'Facturación'
    };

    ngOnInit(): void {
        this.cargarDatos();
    }

    cargarDatos(): void {
        this.isLoading.set(true);
        this.rolService.getRoles().subscribe({
            next: (data) => {
                const rolesExcluidos = new Set(['ROLE_SUPER_ADMIN', 'ROLE_CLIENTE']);
                const rolesValidos = (data || []).filter(r => !rolesExcluidos.has(r.nombre));
                this.roles.set(rolesValidos);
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
                this.modulosPermisos.set(this.agruparPermisosPorModulo(data));
            },
            error: (err) => {
                console.error('Error al cargar permisos:', err);
            }
        });
    }

    agruparPermisosPorModulo(permisos: Permiso[]): ModuloPermisos[] {
        const grupos = new Map<string, Permiso[]>();
        
        permisos.forEach(p => {
            const modulo = p.modulo || 'general';
            // Ignorar permisos sin módulo válido
            if (!modulo || modulo === 'general') return;
            
            if (!grupos.has(modulo)) {
                grupos.set(modulo, []);
            }
            grupos.get(modulo)!.push(p);
        });

        return Array.from(grupos.entries()).map(([modulo, perms]) => ({
            modulo,
            nombreModulo: this.nombresModulos[modulo] || modulo,
            permisos: perms,
            expandido: false,  // Colapsado por defecto
            seleccionadoTodo: false,
            seleccionadoParcial: false  // Estado indeterminado
        }));
    }

    abrirModalCrear(): void {
        this.isEditMode.set(false);
        this.rolEditId.set(null);
        this.errorMsg.set(null);
        this.rolForm.reset();
        this.permisosSeleccionados.set(new Set());
        this.todosSeleccionados.set(false);
        // Resetear estado de expansión de módulos
        this.modulosPermisos.update(mods => mods.map(m => ({ ...m, expandido: false, seleccionadoTodo: false, seleccionadoParcial: false })));
        this.isModalOpen.set(true);
    }

    abrirModalEditar(rol: Rol): void {
        if (rol.esGlobal) {
            alert('Los roles globales del sistema son de solo lectura.');
            return;
        }

        this.isEditMode.set(true);
        this.rolEditId.set(rol.id);
        this.errorMsg.set(null);
        this.rolForm.patchValue({ nombre: rol.nombre });
        
        const permisosSet = new Set(rol.permisos.map(p => p.codigo));
        this.permisosSeleccionados.set(permisosSet);
        
        // Actualizar estado de selección y checkboxes de módulos
        this.actualizarEstadoModulos();
        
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
        
        // Actualizar estado de selección del módulo
        this.actualizarEstadoModulos();
    }

    toggleModulo(modulo: string): void {
        this.modulosPermisos.update(mods => mods.map(m => {
            if (m.modulo === modulo) {
                const nuevoEstado = !m.expandido;
                return { ...m, expandido: nuevoEstado };
            }
            return m;
        }));
    }

    seleccionarTodoModulo(modulo: string, event: Event): void {
        const checkbox = event.target as HTMLInputElement;
        const seleccionar = checkbox.checked;
        
        const nuevos = new Set(this.permisosSeleccionados());
        const moduloData = this.modulosPermisos().find(m => m.modulo === modulo);
        
        if (moduloData) {
            moduloData.permisos.forEach(p => {
                if (seleccionar) {
                    nuevos.add(p.codigo);
                } else {
                    nuevos.delete(p.codigo);
                }
            });
            this.permisosSeleccionados.set(nuevos);
            
            // Actualizar estado del módulo
            this.modulosPermisos.update(mods => mods.map(m => 
                m.modulo === modulo ? { ...m, seleccionadoTodo: seleccionar } : m
            ));
        }
    }

    actualizarEstadoModulos(): void {
        const seleccionados = this.permisosSeleccionados();
        this.modulosPermisos.update(mods => mods.map(m => {
            const permisosModulo = m.permisos.map(p => p.codigo);
            const todosSeleccionados = permisosModulo.length > 0 && permisosModulo.every(c => seleccionados.has(c));
            const parcialSeleccionado = !todosSeleccionados && permisosModulo.some(c => seleccionados.has(c));
            return { 
                ...m, 
                seleccionadoTodo: todosSeleccionados, 
                seleccionadoParcial: parcialSeleccionado,
                expandido: m.expandido || (this.isEditMode() && (todosSeleccionados || parcialSeleccionado))
            };
        }));

        // Actualizar estado de "seleccionar todos"
        const todosLosPermisos = this.permisos().map(p => p.codigo);
        this.todosSeleccionados.set(todosLosPermisos.length > 0 && todosLosPermisos.every(c => seleccionados.has(c)));
    }

    seleccionarTodos(event: Event): void {
        const checkbox = event.target as HTMLInputElement;
        const seleccionar = checkbox.checked;
        
        if (seleccionar) {
            const todosLosCodigos = this.permisos().map(p => p.codigo);
            this.permisosSeleccionados.set(new Set(todosLosCodigos));
        } else {
            this.permisosSeleccionados.set(new Set());
        }
        
        this.todosSeleccionados.set(seleccionar);
        this.actualizarEstadoModulos();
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
                const msg = err.error?.detail || err.error?.message || (typeof err.error === 'string' ? err.error : 'Ocurrió un error al guardar el rol.');
                this.errorMsg.set(msg);
            }
        });
    }

    eliminarRol(rol: Rol): void {
        if (rol.esGlobal) {
            alert('Los roles globales del sistema son de solo lectura.');
            return;
        }

        const confirmar = confirm(`¿Estás seguro de que deseas eliminar el rol "${rol.nombre}"?`);
        if (!confirmar) return;

        this.rolService.eliminarRol(rol.id).subscribe({
            next: () => {
                this.roles.update(list => list.filter(r => r.id !== rol.id));
            },
            error: (err) => {
                const msg = err.error?.detail || err.error?.message || (typeof err.error === 'string' ? err.error : 'Error al eliminar el rol.');
                alert(msg);
            }
        });
    }

    formatRolNombre(nombre: string): string {
        if (!nombre) return '';
        let r = nombre.replace('ROLE_', '');
        if (r === 'ADMIN_EMPRESA') return 'Administrador de Empresa';
        if (r === 'VENDEDOR') return 'Vendedor';
        if (r === 'CAJERO') return 'Cajero';
        return r.replace(/_/g, ' ');
    }

    getPermisosNombres(permisos: Permiso[]): string {
        if (!permisos || permisos.length === 0) return 'Sin permisos';
        return permisos.map(p => p.nombre).join(', ');
    }

    // Helper para determinar si un permiso está seleccionado
    isPermisoSeleccionado(codigo: string): boolean {
        return this.permisosSeleccionados().has(codigo);
    }
}
