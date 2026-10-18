/**
 * Modelos para Perfil de Usuario y Configuración de Tenant.
 */

export interface UsuarioPerfil {
  id: string;
  nombreCompleto: string;
  email: string;
  cargo: string | null;
  telefono: string | null;
  avatarUrl: string | null;
  rolNombre?: string;
  rol?: string;
  tenantId?: string | null;
  tenantNombre: string | null;
}

export interface UsuarioPerfilUpdate {
  nombreCompleto: string;
  cargo: string | null;
  telefono: string | null;
  avatarUrl: string | null;
}

export interface CambiarPassword {
  passwordActual: string;
  passwordNueva: string;
}

export interface TenantConfig {
  id: string;
  nombreComercial: string;
  subdominio: string;
  logoUrl: string | null;
  colorPrimario: string;
  colorSecundario: string;
  moneda: string;
  zonaHoraria: string;
  idioma: string;
}

export interface TenantConfigUpdate {
  nombreComercial: string;
  logoUrl?: string | null;
  colorPrimario: string;
  colorSecundario: string;
  moneda: string;
  zonaHoraria: string;
  idioma: string;
}
