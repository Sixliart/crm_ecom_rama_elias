from pydantic import BaseModel, Field, ConfigDict
from typing import List, Optional

# ─────────────────────────────────────────────────────────────────────────────
# 1. KPIs Resumen
# ─────────────────────────────────────────────────────────────────────────────
class KpisResumenResponse(BaseModel):
    total_facturado_mes: float = Field(..., description="Monto total facturado en el mes en curso")
    pedidos_totales: int = Field(..., description="Cantidad total de pedidos completados registrados")
    leads_activos: int = Field(..., description="Leads activos en pipeline (NUEVO, CONTACTADO, CALIFICADO)")
    tasa_conversion_global: float = Field(..., description="Tasa de conversión global en porcentaje (%)")
    clientes_totales: int = Field(0, description="Total de clientes registrados para el tenant")
    ticket_promedio: float = Field(0.0, description="Ticket promedio por pedido en el periodo")

    model_config = ConfigDict(
        json_schema_extra={
            "example": {
                "total_facturado_mes": 15850.00,
                "pedidos_totales": 8,
                "leads_activos": 6,
                "tasa_conversion_global": 22.22,
                "clientes_totales": 4,
                "ticket_promedio": 1981.25
            }
        }
    )

# ─────────────────────────────────────────────────────────────────────────────
# 2. Ventas & Rendimiento
# ─────────────────────────────────────────────────────────────────────────────
class VentasPorFecha(BaseModel):
    fecha: str = Field(..., description="Fecha en formato YYYY-MM-DD")
    total_ventas: float = Field(..., description="Monto total vendido en la fecha")
    cantidad_pedidos: int = Field(..., description="Cantidad de pedidos registrados en la fecha")

class VentasPorSucursal(BaseModel):
    sucursal_id: Optional[int] = Field(None, description="Identificador único de la sucursal")
    sucursal_nombre: str = Field(..., description="Nombre comercial de la sucursal")
    total_ventas: float = Field(..., description="Total vendido en esta sucursal")
    cantidad_pedidos: int = Field(..., description="Cantidad de pedidos despachados en la sucursal")

class TopProducto(BaseModel):
    producto_id: str = Field(..., description="UUID del producto")
    nombre: str = Field(..., description="Nombre comercial del producto")
    cantidad_vendida: int = Field(..., description="Unidades totales vendidas")
    total_recaudado: float = Field(..., description="Monto total generado por el producto")

class VentasRendimientoResponse(BaseModel):
    ventas_por_fecha: List[VentasPorFecha] = Field(default_factory=list)
    ventas_por_sucursal: List[VentasPorSucursal] = Field(default_factory=list)
    top_productos: List[TopProducto] = Field(default_factory=list)
    total_ventas_periodo: float = Field(0.0, description="Suma total de ventas del periodo consultado")
    total_pedidos_periodo: int = Field(0, description="Suma total de pedidos del periodo consultado")

# ─────────────────────────────────────────────────────────────────────────────
# 3. CRM Funnel
# ─────────────────────────────────────────────────────────────────────────────
class CrmFunnelEtapa(BaseModel):
    estado: str = Field(..., description="Estado del prospecto (NUEVO, CONTACTADO, CALIFICADO, CONVERTIDO, DESCALIFICADO)")
    conteo: int = Field(..., description="Cantidad de prospectos en este estado")
    porcentaje: float = Field(..., description="Porcentaje relativo respecto al total de prospectos (0-100%)")

class CrmFunnelResponse(BaseModel):
    funnel: List[CrmFunnelEtapa] = Field(default_factory=list)
    total_leads: int = Field(..., description="Cantidad total de leads registrados para el tenant")
    leads_convertidos: int = Field(..., description="Leads que alcanzaron el estado CONVERTIDO")
    tasa_conversion: float = Field(..., description="Porcentaje de conversión del embudo")

# ─────────────────────────────────────────────────────────────────────────────
# 4. CLV (Customer Lifetime Value)
# ─────────────────────────────────────────────────────────────────────────────
class ClienteClv(BaseModel):
    cliente_id: str = Field(..., description="UUID del cliente")
    razon_social: str = Field(..., description="Razón social o nombre comercial del cliente")
    ci_nit: Optional[str] = Field(None, description="Documento o NIT fiscal del cliente")
    email: Optional[str] = Field(None, description="Correo electrónico del cliente")
    clv_acumulado: float = Field(..., description="Valor de vida acumulado histórico del cliente")
    total_ordenes: int = Field(..., description="Cantidad total de órdenes completadas por el cliente")
    ticket_promedio: float = Field(0.0, description="Gasto promedio por orden del cliente")

class ClvResponse(BaseModel):
    clientes: List[ClienteClv] = Field(default_factory=list)
    total_clientes: int = Field(..., description="Cantidad de clientes en el ranking")
    clv_total: float = Field(..., description="Suma de CLV acumulado de los clientes listados")
    clv_promedio: float = Field(..., description="Promedio de CLV de los clientes listados")
