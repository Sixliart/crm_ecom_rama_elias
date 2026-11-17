export interface DashboardWidgetResponse<T = any> {
  widget: string;
  codigo: string;
  titulo: string;
  descripcion: string;
  tipoVisual: string;
  datos: T;
  metadata: {
    widget: string;
    fechaInicio?: string;
    fechaFin?: string;
    esVendedor: boolean;
    rol: string;
    [key: string]: any;
  };
}

export interface DashboardConfigItem {
  widget: string;
  titulo: string;
  descripcion: string;
  tipoVisual: string;
  orden: number;
  activo: boolean;
  permitido: boolean;
  configuracionJson?: string;
}

export interface BalanceDelMesData {
  totalVentas: number;
  cantidadPedidos: number;
  totalCostos: number;
  totalReembolsos: number;
  cantidadReembolsos: number;
  gananciaBruta: number;
  margenPorcentaje: number;
  ventasPeriodoAnterior: number;
  variacionPorcentaje: number;
  escala?: string;
  etiquetaPeriodo?: string;
  etiquetaComparacion?: string;
  diasRango?: number;
  fechaInicioActual?: string;
  fechaFinActual?: string;
  fechaInicioAnterior?: string;
  fechaFinAnterior?: string;
  rangoActualTexto?: string;
  rangoAnteriorTexto?: string;
}

export interface VentasHoyVsAyerData {
  ventasActual: number;
  pedidosActual: number;
  ventasAnterior: number;
  pedidosAnterior: number;
  variacionVentasPorcentaje: number;
  variacionPedidosPorcentaje: number;
  etiquetaActual: string;
  etiquetaAnterior: string;
  escala: string;
  diasRango?: number;
  fechaInicioActual?: string;
  fechaFinActual?: string;
  fechaInicioAnterior?: string;
  fechaFinAnterior?: string;
  rangoActualTexto?: string;
  rangoAnteriorTexto?: string;
  labels: string[];
  seriesActual: number[];
  seriesAnterior: number[];
  // Campos legacy para compatibilidad
  ventasHoy?: number;
  pedidosHoy?: number;
  ventasAyer?: number;
  pedidosAyer?: number;
  seriesHoy?: number[];
  seriesAyer?: number[];
}

export interface TicketPromedioData {
  ticketPromedio: number;
  totalVentas: number;
  cantidadPedidos: number;
  pedidoMinimo: number;
  pedidoMaximo: number;
  labels: string[];
  valores: number[];
}

export interface MargenPorProductoItem {
  producto: string;
  ingresos: number;
  costos: number;
  ganancia: number;
  margenPorcentaje: number;
}

export interface MargenPorProductoData {
  labels: string[];
  ingresos: number[];
  costos: number[];
  ganancias: number[];
  margenesPorcentaje: number[];
  items: MargenPorProductoItem[];
}

export interface TopProductoItem {
  producto: string;
  unidades: number;
  total: number;
}

export interface TopProductosData {
  labels: string[];
  unidades: number[];
  totales: number[];
  items: TopProductoItem[];
}

export interface ProductoReembolsoItem {
  productoId: string;
  producto: string;
  pedidosAfectados: number;
  unidadesDevueltas: number;
  montoReembolsado: number;
}

export interface ProductosMasReembolsadosData {
  totalProductosAfectados: number;
  items: ProductoReembolsoItem[];
}

export interface StockBajoItem {
  producto: string;
  variante: string;
  sku: string;
  sucursal: string;
  stockFisico: number;
  stockReservado: number;
  stockDisponible: number;
  stockMinimo: number;
  nivelAlerta: 'AGOTADO' | 'CRITICO' | 'BAJO' | string;
}

export interface StockBajoData {
  alertasTotales: number;
  items: StockBajoItem[];
}

export interface ProductoSinVentasItem {
  productoId: string;
  producto: string;
  fechaCreacion: string;
  stockInmovilizado: number;
  precioReferencia: number;
}

export interface ProductosSinVentas30DiasData {
  totalProductosInactivos: number;
  items: ProductoSinVentasItem[];
}

export interface VendedorVentaItem {
  vendedorId: string;
  nombre: string;
  email: string;
  totalVentas: number;
  cantidadPedidos: number;
  ticketPromedio: number;
}

export interface VentasPorVendedorData {
  labels: string[];
  ventas: number[];
  pedidos: number[];
  items: VendedorVentaItem[];
}

export interface PedidoEstadoItem {
  estado: string;
  cantidad: number;
  totalMonto: number;
  porcentaje: number;
}

export interface PedidosPorEstadoData {
  totalPedidos: number;
  labels: string[];
  cantidades: number[];
  montos: number[];
  items: PedidoEstadoItem[];
}

