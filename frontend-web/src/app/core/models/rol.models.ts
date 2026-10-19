export interface Permiso {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string;
  modulo: string;  // Ej: "crm_leads", "pipeline", "catalog"
  accion: string;  // Ej: "view", "create", "edit", "delete"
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
  permisos: string[]; // Lista de códigos de permisos, ej: ["crm_leads.view", "pipeline.create"]
}

// Agrupación de permisos por módulo para el frontend
export interface ModuloPermisos {
  modulo: string;
  nombreModulo: string;  // Nombre amigable del módulo
  permisos: Permiso[];
  expandido: boolean;    // Estado de expansión del módulo
  seleccionadoTodo: boolean; // Si todos los permisos del módulo están seleccionados
  seleccionadoParcial: boolean; // Si algunos permisos están seleccionados (estado indeterminado)
}
