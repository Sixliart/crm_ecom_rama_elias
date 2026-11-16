import { Rol } from './rol.models';

export type NivelPermisoCampo = 'OCULTO' | 'LECTURA' | 'EDICION';

export interface CampoProtegido {
  clave: string;
  recurso: string;
  etiqueta: string;
  sensible: boolean;
}

export interface PermisoCampoItem {
  rolId: number;
  claveCampo: string;
  nivel: NivelPermisoCampo;
}

export interface MatrizPermisosCampoResponse {
  campos: CampoProtegido[];
  roles: Rol[];
  permisos: PermisoCampoItem[];
}

