export interface UsuarioColaborador {
    id: string;
    email: string;
    nombreCompleto: string;
    rolNombre: string;
    rolId: number; // ID del rol para edición
    avatarUrl?: string | null;
    activo: boolean;
    createdAt: string;
    sucursalNombre?: string; // Nombre de la sucursal asignada (opcional)
    sucursalId?: number | null; // ID de la sucursal para edición
    salario?: number | null; // Salario (campo protegido)
}

export interface UsuarioCreateRequest {
    email: string;
    password?: string; // opcional si se envía por partes o requerido
    nombreCompleto: string;
    rolId: number; // ID del rol a asignar
    sucursalId?: number | null; // ID de la sucursal (opcional)
    salario?: number | null; // Salario (campo protegido)
}
