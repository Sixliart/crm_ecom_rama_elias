export interface ErrorImportacion {
  fila: number;
  entidad: string;
  campo: string;
  motivo: string;
}

export interface AdvertenciaImportacion {
  fila: number;
  entidad: string;
  mensaje: string;
}

export interface ValidacionImportacionResponse {
  valido: boolean;
  totalFilas: number;
  filasPorEntidad: Record<string, number>;
  errores: ErrorImportacion[];
  advertencias: AdvertenciaImportacion[];
  tieneDatosExistentes: boolean;
  resumenDatosExistentes: Record<string, number>;
}

export interface ResultadoImportacionResponse {
  exito: boolean;
  mensaje: string;
  totalProcesado: number;
  resumenPorEntidad: Record<string, number>;
  tiempoMs: number;
  modo: string;
}

export interface HistorialImportacion {
  id: string;
  nombreArchivo: string;
  tamanoBytes: number;
  modo: 'AGREGAR' | 'REEMPLAZAR';
  resultado: 'EXITOSA' | 'FALLIDA';
  totalFilas: number;
  resumenDetalle: string;
  fechaHora: string;
}

