export interface UsuarioColaborador {
    id: string;
    email: string;
    nombreCompleto: string;
    rolNombre: string;
    avatarUrl?: string | null;
    activo: boolean;
    createdAt: string;
    sucursalNombre?: string; // Nombre de la sucursal asignada (opcional)
}

export interface UsuarioCreateRequest {
    email: string;
    password?: string; // opcional si se envía por partes o requerido
    nombreCompleto: string;
    rolId: number; // ID del rol a asignar
    sucursalId?: number | null; // ID de la sucursal (opcional)
}
