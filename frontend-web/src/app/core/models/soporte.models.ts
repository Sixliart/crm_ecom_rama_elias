export interface TicketSoporte {
  id: string;
  numeroTicket: string;
  pedidoId?: string | null;
  numeroPedido?: string | null;
  clienteId?: string | null;
  clienteNombre?: string | null;
  nombreContacto: string;
  emailContacto?: string | null;
  telefonoContacto?: string | null;
  asunto: string;
  descripcion: string;
  respuestaResolucion?: string | null;
  prioridad: 'BAJA' | 'MEDIA' | 'ALTA' | 'URGENTE';
  estado: 'ABIERTO' | 'EN_PROCESO' | 'RESUELTO' | 'CERRADO';
  canalOrigen: 'TIENDA_PUBLICA' | 'ADMIN_PEDIDO' | 'DIRECTO';
  usuarioAsignadoId?: string | null;
  usuarioAsignadoNombre?: string | null;
  createdAt: string;
  fechaCierre?: string | null;
}

export interface TicketPublicoCreateRequest {
  numeroPedido: string;
  nombreContacto: string;
  emailContacto?: string;
  telefonoContacto?: string;
  asunto: string;
  descripcion: string;
}

export interface TicketAdminCreateRequest {
  pedidoId?: string | null;
  clienteId?: string | null;
  nombreContacto: string;
  emailContacto?: string | null;
  telefonoContacto?: string | null;
  asunto: string;
  descripcion: string;
  prioridad?: string;
  canalOrigen?: string;
}

export interface TicketUpdateRequest {
  estado: string;
  prioridad: string;
  usuarioAsignadoId?: string | null;
  respuestaResolucion?: string | null;
}

export interface TicketMetricas {
  total: number;
  abiertos: number;
  enProceso: number;
  resueltos: number;
}

