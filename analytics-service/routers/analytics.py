import uuid
from datetime import date
from typing import Optional
from fastapi import APIRouter, Depends, Query, status
from sqlalchemy.orm import Session

from database import get_db
from security.tenant import get_tenant_id
from services.analytics_service import AnalyticsService
from schemas.analytics import (
    KpisResumenResponse,
    VentasRendimientoResponse,
    CrmFunnelResponse,
    ClvResponse
)

router = APIRouter(
    prefix="/api/v1/analytics",
    tags=["Analítica Comercial Multi-Tenant"]
)

@router.get(
    "/kpis-resumen",
    response_model=KpisResumenResponse,
    summary="KPIs Ejecutivos y Comerciales del Mes",
    description="Retorna el total facturado del mes, pedidos totales, leads activos y tasa de conversión global del tenant autenticado."
)
def obtener_kpis_resumen(
    tenant_id: uuid.UUID = Depends(get_tenant_id),
    db: Session = Depends(get_db)
):
    return AnalyticsService.get_kpis_resumen(db=db, tenant_id=tenant_id)


@router.get(
    "/ventas-rendimiento",
    response_model=VentasRendimientoResponse,
    summary="Rendimiento de Ventas, Sucursales y Top Productos",
    description="Retorna ventas agrupadas por fecha cronológica, ventas por sucursal y el ranking de productos más vendidos en el intervalo dado."
)
def obtener_ventas_rendimiento(
    fechaInicio: Optional[date] = Query(None, description="Fecha inicial del periodo de análisis (YYYY-MM-DD)"),
    fechaFin: Optional[date] = Query(None, description="Fecha final del periodo de análisis (YYYY-MM-DD)"),
    tenant_id: uuid.UUID = Depends(get_tenant_id),
    db: Session = Depends(get_db)
):
    return AnalyticsService.get_ventas_rendimiento(
        db=db,
        tenant_id=tenant_id,
        fecha_inicio=fechaInicio,
        fecha_fin=fechaFin
    )


@router.get(
    "/crm-funnel",
    response_model=CrmFunnelResponse,
    summary="Embudo de Conversión CRM (Pipeline Funnel)",
    description="Retorna el conteo y porcentaje relativo de prospectos clasificados por estado (NUEVO, CONTACTADO, CALIFICADO, CONVERTIDO, DESCALIFICADO)."
)
def obtener_crm_funnel(
    tenant_id: uuid.UUID = Depends(get_tenant_id),
    db: Session = Depends(get_db)
):
    return AnalyticsService.get_crm_funnel(db=db, tenant_id=tenant_id)


@router.get(
    "/clv",
    response_model=ClvResponse,
    summary="Customer Lifetime Value (CLV) & Órdenes Acumuladas",
    description="Retorna el ranking de clientes con mayor valor acumulado histórico (CLV), total de órdenes completadas y ticket promedio."
)
def obtener_clv(
    limit: int = Query(default=10, ge=1, le=100, description="Límite máximo de clientes en el ranking"),
    tenant_id: uuid.UUID = Depends(get_tenant_id),
    db: Session = Depends(get_db)
):
    return AnalyticsService.get_clv(db=db, tenant_id=tenant_id, limit=limit)
