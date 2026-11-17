import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { switchMap, catchError, of, map } from 'rxjs';
import { RolService } from '../../../../core/services/rol.service';
import { Rol, Permiso, RolCreateRequest, ModuloPermisos } from '../../../../core/models/rol.models';
import { PermisoCampoService } from '../../../../core/services/permiso-campo.service';
import { CampoProtegido, NivelPermisoCampo, PermisoCampoItem } from '../../../../core/models/permiso-campo.models';

const CATALOGO_CAMPOS_DEFAULT: CampoProtegido[] = [
    { clave: 'producto.precioCosto', recurso: 'producto', etiqueta: 'Costo Unitario de Variantes', sensible: true },
    { clave: 'producto.precio', recurso: 'producto', etiqueta: 'Precio de Venta al Público', sensible: false },
    { clave: 'producto.sku', recurso: 'producto', etiqueta: 'Código SKU / Referencia', sensible: false },
    { clave: 'venta.utilidad', recurso: 'venta', etiqueta: 'Margen / Utilidad de Pedidos', sensible: true },
    { clave: 'venta.total', recurso: 'venta', etiqueta: 'Monto Total de Venta', sensible: false },
    { clave: 'venta.metodoPago', recurso: 'venta', etiqueta: 'Método de Pago', sensible: false },
    { clave: 'cliente.telefono', recurso: 'cliente', etiqueta: 'Teléfono / WhatsApp de Clientes', sensible: false },
    { clave: 'cliente.email', recurso: 'cliente', etiqueta: 'Correo Electrónico de Clientes', sensible: false },
    { clave: 'cliente.ciNit', recurso: 'cliente', etiqueta: 'Cédula de Identidad / NIT', sensible: true },
    { clave: 'cliente.fechaNacimiento', recurso: 'cliente', etiqueta: 'Fecha de Nacimiento de Clientes', sensible: true },
    { clave: 'empleado.salario', recurso: 'empleado', etiqueta: 'Salario de Empleados', sensible: true },
    { clave: 'empleado.telefono', recurso: 'empleado', etiqueta: 'Teléfono del Empleado', sensible: false }
];

@Component({
    selector: 'app-rol-list',
    standalone: true,
    imports: [CommonModule, ReactiveFormsModule],
    templateUrl: './rol-list.component.html',
})
export class RolListComponent implements OnInit {
    private readonly rolService = inject(RolService);
    readonly permisoCampoService = inject(PermisoCampoService);
    private readonly fb = inject(FormBuilder);

    tabActiva = signal<'roles' | 'campos'>('roles');

    // Estado para la matriz de permisos de campos
    matrizCampos = signal<CampoProtegido[]>(CATALOGO_CAMPOS_DEFAULT);
    matrizRoles = signal<Rol[]>([]);
    matrizAsignaciones = signal<Map<string, NivelPermisoCampo>>(new Map());
    cambiosMatriz = signal<Map<string, NivelPermisoCampo>>(new Map());
    isGuardandoMatriz = signal<boolean>(false);
    mensajeExitoMatriz = signal<string | null>(null);
    recursoFiltro = signal<string>('todos');

    // Estado para permisos de campos dentro del modal de rol (Crear/Editar o Modal individual de campos)
    permisosCampoModal = signal<Map<string, NivelPermisoCampo>>(new Map());
    isModalCamposRolOpen = signal<boolean>(false);
    rolCamposSeleccionado = signal<Rol | null>(null);

    recursosDisponibles = computed(() => {
        const set = new Set(this.matrizCampos().map(c => c.recurso));
        return Array.from(set);
    });

    camposFiltrados = computed(() => {
        const r = this.recursoFiltro();
        if (r === 'todos') return this.matrizCampos();
        return this.matrizCampos().filter(c => c.recurso === r);
    });

    tieneCambiosMatriz = computed(() => this.cambiosMatriz().size > 0);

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

        this.cargarMatrizCampos();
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

        // Inicializar campos con default según sensibilidad
        const mapa = new Map<string, NivelPermisoCampo>();
        this.matrizCampos().forEach(c => {
            mapa.set(c.clave, c.sensible ? 'OCULTO' : 'EDICION');
        });
        this.permisosCampoModal.set(mapa);

        this.isModalOpen.set(true);
    }

    abrirModalEditar(rol: Rol): void {
        if (rol.esGlobal) {
            this.abrirModalCamposRol(rol);
            return;
        }

        this.isEditMode.set(true);
        this.rolEditId.set(rol.id);
        this.errorMsg.set(null);
        this.rolForm.patchValue({ nombre: rol.nombre });

        const permisosSet = new Set(rol.permisos.map(p => p.codigo));
        this.permisosSeleccionados.set(permisosSet);

        // Inicializar campos con los valores actuales del rol
        const mapa = new Map<string, NivelPermisoCampo>();
        this.matrizCampos().forEach(c => {
            const key = `${rol.id}:${c.clave}`;
            const nivel = this.cambiosMatriz().get(key) ||
                          this.matrizAsignaciones().get(key) ||
                          (c.sensible ? 'OCULTO' : 'EDICION');
            mapa.set(c.clave, nivel);
        });
        this.permisosCampoModal.set(mapa);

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

        operation.pipe(
            switchMap(rolGuardado => {
                const targetRolId = this.isEditMode() ? this.rolEditId()! : rolGuardado.id;

                // Guardar permisos a nivel de campo configurados en el modal para este rol
                const itemsCampo: PermisoCampoItem[] = Array.from(this.permisosCampoModal().entries()).map(
                    ([claveCampo, nivel]) => ({
                        rolId: targetRolId,
                        claveCampo,
                        nivel
                    })
                );

                if (itemsCampo.length > 0) {
                    return this.permisoCampoService.guardarPermisos(itemsCampo).pipe(
                        map(() => rolGuardado),
                        catchError((err) => {
                            console.error('Error al guardar permisos de campos para el rol:', err);
                            return of(rolGuardado);
                        })
                    );
                }
                return of(rolGuardado);
            })
        ).subscribe({
            next: (rolGuardado) => {
                if (this.isEditMode()) {
                    this.roles.update(list => list.map(r => r.id === rolGuardado.id ? rolGuardado : r));
                } else {
                    this.roles.update(list => [rolGuardado, ...list]);
                }
                this.isSubmitting.set(false);
                this.cerrarModal();
                this.cargarMatrizCampos();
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

    // ─── Métodos para Permisos de Campo dentro de Modales (Crear / Editar / Individual) ───

    getNivelModalCampo(claveCampo: string): NivelPermisoCampo {
        if (this.permisosCampoModal().has(claveCampo)) {
            return this.permisosCampoModal().get(claveCampo)!;
        }
        const c = this.matrizCampos().find(item => item.clave === claveCampo);
        return c?.sensible ? 'OCULTO' : 'EDICION';
    }

    setNivelModalCampo(claveCampo: string, nivel: NivelPermisoCampo): void {
        this.permisosCampoModal.update(mapa => {
            const nuevo = new Map(mapa);
            nuevo.set(claveCampo, nivel);
            return nuevo;
        });
    }

    abrirModalCamposRol(rol: Rol): void {
        this.rolCamposSeleccionado.set(rol);
        const mapa = new Map<string, NivelPermisoCampo>();
        this.matrizCampos().forEach(c => {
            const key = `${rol.id}:${c.clave}`;
            const nivel = this.cambiosMatriz().get(key) ||
                          this.matrizAsignaciones().get(key) ||
                          (c.sensible ? 'OCULTO' : 'EDICION');
            mapa.set(c.clave, nivel);
        });
        this.permisosCampoModal.set(mapa);
        this.isModalCamposRolOpen.set(true);
    }

    cerrarModalCamposRol(): void {
        this.isModalCamposRolOpen.set(false);
        this.rolCamposSeleccionado.set(null);
    }

    guardarModalCamposRol(): void {
        const rol = this.rolCamposSeleccionado();
        if (!rol) return;

        this.isSubmitting.set(true);
        const items: PermisoCampoItem[] = Array.from(this.permisosCampoModal().entries()).map(
            ([claveCampo, nivel]) => ({
                rolId: rol.id,
                claveCampo,
                nivel
            })
        );

        this.permisoCampoService.guardarPermisos(items).subscribe({
            next: (data) => {
                this.isSubmitting.set(false);
                this.cerrarModalCamposRol();
                if (data && data.permisos) {
                    const mapa = new Map<string, NivelPermisoCampo>();
                    data.permisos.forEach(p => {
                        mapa.set(`${p.rolId}:${p.claveCampo}`, p.nivel);
                    });
                    this.matrizAsignaciones.set(mapa);
                }
                this.cargarMatrizCampos();
            },
            error: (err) => {
                this.isSubmitting.set(false);
                console.error('Error al guardar permisos de campos del rol:', err);
                const detalle = err.error?.detail || err.error?.message || err.message || '';
                alert('No se pudieron guardar los permisos de campos del rol. ' + (detalle ? '(' + detalle + ')' : ''));
            }
        });
    }

    // ─── Métodos para Matriz de Permisos de Campos ────────────────────────────

    cargarMatrizCampos(): void {
        this.permisoCampoService.getMatriz().subscribe({
            next: (data) => {
                const campos = (data.campos && data.campos.length > 0) ? data.campos : CATALOGO_CAMPOS_DEFAULT;
                this.matrizCampos.set(campos);
                const rolesValidos = (data.roles || []).filter(
                    r => r.nombre !== 'ROLE_SUPER_ADMIN' && r.nombre !== 'ROLE_CLIENTE'
                );
                this.matrizRoles.set(rolesValidos);

                const mapa = new Map<string, NivelPermisoCampo>();
                (data.permisos || []).forEach(p => {
                    mapa.set(`${p.rolId}:${p.claveCampo}`, p.nivel);
                });
                this.matrizAsignaciones.set(mapa);
                this.cambiosMatriz.set(new Map());
            },
            error: (err) => {
                console.error('Error al cargar la matriz de campos desde backend:', err);
                this.matrizCampos.set(CATALOGO_CAMPOS_DEFAULT);
                const rolesValidos = (this.roles() || []).filter(
                    r => r.nombre !== 'ROLE_SUPER_ADMIN' && r.nombre !== 'ROLE_CLIENTE'
                );
                this.matrizRoles.set(rolesValidos);
            }
        });
    }

    getNivelMatriz(rolId: number, claveCampo: string): NivelPermisoCampo {
        const key = `${rolId}:${claveCampo}`;
        if (this.cambiosMatriz().has(key)) {
            return this.cambiosMatriz().get(key)!;
        }
        if (this.matrizAsignaciones().has(key)) {
            return this.matrizAsignaciones().get(key)!;
        }
        const campo = this.matrizCampos().find(c => c.clave === claveCampo);
        return campo?.sensible ? 'OCULTO' : 'EDICION';
    }

    cambiarNivelMatriz(rolId: number, claveCampo: string, nivel: NivelPermisoCampo): void {
        const key = `${rolId}:${claveCampo}`;
        this.cambiosMatriz.update(prev => {
            const next = new Map(prev);
            next.set(key, nivel);
            return next;
        });
    }

    guardarMatriz(): void {
        const items: PermisoCampoItem[] = [];
        this.matrizRoles().forEach(r => {
            this.matrizCampos().forEach(c => {
                const key = `${r.id}:${c.clave}`;
                const nivel = this.cambiosMatriz().get(key) ||
                    this.matrizAsignaciones().get(key) ||
                    (c.sensible ? 'OCULTO' : 'EDICION');
                items.push({ rolId: r.id, claveCampo: c.clave, nivel });
            });
        });

        this.isGuardandoMatriz.set(true);
        this.mensajeExitoMatriz.set(null);
        this.permisoCampoService.guardarPermisos(items).subscribe({
            next: (data) => {
                this.isGuardandoMatriz.set(false);
                this.mensajeExitoMatriz.set('Permisos a nivel de campo guardados y aplicados exitosamente.');
                const mapa = new Map<string, NivelPermisoCampo>();
                (data.permisos || []).forEach(p => {
                    mapa.set(`${p.rolId}:${p.claveCampo}`, p.nivel);
                });
                this.matrizAsignaciones.set(mapa);
                this.cambiosMatriz.set(new Map());
                setTimeout(() => this.mensajeExitoMatriz.set(null), 4000);
            },
            error: (err) => {
                this.isGuardandoMatriz.set(false);
                const detalle = err.error?.detail || err.error?.message || err.message || '';
                alert('Error al guardar los permisos de campos: ' + detalle);
            }
        });
    }

    descartarCambiosMatriz(): void {
        this.cambiosMatriz.set(new Map());
    }
}
