export interface Permiso {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string;
}

export interface Rol {
  id: number;
  nombre: string;
  tenantId: string | null;
  permisos: Permiso[];
  esGlobal: boolean; // true si es un rol global sugerido (tenantId null)
}

export interface RolCreateRequest {
  nombre: string;
  permisos: string[]; // Lista de códigos de permisos, ej: ["view_dashboard", "view_caja"]
}
