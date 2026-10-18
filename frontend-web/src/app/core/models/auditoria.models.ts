/**
 * Modelos para la Bitácora y Auditoría del Sistema.
 */

export interface BitacoraAuditoria {
  id: number;
  tenantId?: string | null;
  tenantNombre?: string | null;
  usuarioId?: string | null;
  usuarioNombre: string | null;
  usuarioEmail: string | null;
  usuarioAvatarUrl?: string | null;
  accion: string;
  modulo: string;
  detalle: string | null;
  ipOrigen: string | null;
  fechaHora: string;
}

export interface PageResponse<T> {
  content: T[];
  totalPages: number;
  totalElements: number;
  size: number;
  number: number;
  first?: boolean;
  last?: boolean;
  empty?: boolean;
}
