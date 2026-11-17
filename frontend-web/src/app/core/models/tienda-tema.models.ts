export interface TiendaTema {
  id?: string;
  tenantId?: string;
  colorPrimario: string;
  colorSecundario: string;
  colorAcento: string;
  colorFondo: string;
  colorTexto: string;
  heroColorInicio: string;
  heroColorFin: string;
  heroImagenUrl?: string | null;
  fuenteTitulos: string;
  fuenteTexto: string;
  logoUrl?: string | null;
}

export interface ImagenUploadResponse {
  url: string;
  fileName: string;
  size: number;
  contentType: string;
}

export const TEMA_DEFAULT: TiendaTema = {
  colorPrimario: '#2563eb',
  colorSecundario: '#0f172a',
  colorAcento: '#38bdf8',
  colorFondo: '#f8fafc',
  colorTexto: '#0f172a',
  heroColorInicio: '#312e81',
  heroColorFin: '#020617',
  heroImagenUrl: null,
  fuenteTitulos: 'Inter',
  fuenteTexto: 'Inter',
  logoUrl: null
};

export const GOOGLE_FONTS_WHITELIST = [
  { nombre: 'Inter', categoria: 'Sans-Serif' },
  { nombre: 'Roboto', categoria: 'Sans-Serif' },
  { nombre: 'Open Sans', categoria: 'Sans-Serif' },
  { nombre: 'Poppins', categoria: 'Sans-Serif' },
  { nombre: 'Montserrat', categoria: 'Sans-Serif' },
  { nombre: 'Lato', categoria: 'Sans-Serif' },
  { nombre: 'Outfit', categoria: 'Sans-Serif' },
  { nombre: 'Plus Jakarta Sans', categoria: 'Sans-Serif' },
  { nombre: 'Playfair Display', categoria: 'Serif (Elegante)' },
  { nombre: 'Merriweather', categoria: 'Serif (Editorial)' },
  { nombre: 'Lora', categoria: 'Serif (Clásica)' },
  { nombre: 'Cinzel', categoria: 'Serif (Lujo/Moda)' },
  { nombre: 'Oswald', categoria: 'Display (Impacto)' },
  { nombre: 'Bebas Neue', categoria: 'Display (Negrita/Cartel)' },
  { nombre: 'Anton', categoria: 'Display (Fuerza)' },
  { nombre: 'Raleway', categoria: 'Sans-Serif (Moderna)' }
];

