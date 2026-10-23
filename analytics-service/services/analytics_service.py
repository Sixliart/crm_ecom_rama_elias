import uuid
from datetime import date, datetime, time
from typing import Optional, List
import pandas as pd
from sqlalchemy import text
from sqlalchemy.orm import Session

from schemas.analytics import (
    KpisResumenResponse,
    VentasPorFecha,
    VentasPorSucursal,
    TopProducto,
    VentasRendimientoResponse,
    CrmFunnelEtapa,
    CrmFunnelResponse,
    ClienteClv,
    ClvResponse
)

class AnalyticsService:

    @staticmethod
    def get_kpis_resumen(db: Session, tenant_id: uuid.UUID) -> KpisResumenResponse:
        """
        Calcula los KPIs ejecutivos del mes para el tenant:
        - Total facturado del mes en curso
        - Pedidos totales completados
        - Leads activos en el pipeline
        - Tasa de conversión global (%)
        - Clientes totales
        - Ticket promedio
        """
        # 1. Total facturado del mes en curso
        query_facturado = text("""
            SELECT COALESCE(SUM(total), 0) AS total_mes,
                   COUNT(id) AS pedidos_mes
            FROM pedido
            WHERE tenant_id = :tenant_id
              AND estado != 'CANCELADO'
              AND created_at >= date_trunc('month', CURRENT_DATE);
        """)
        res_facturado = db.execute(query_facturado, {"tenant_id": str(tenant_id)}).mappings().first()
        total_facturado_mes = float(res_facturado["total_mes"]) if res_facturado else 0.0

        # 2. Pedidos totales históricos completados
        query_pedidos_totales = text("""
            SELECT COUNT(id) AS total_pedidos,
                   COALESCE(SUM(total), 0) AS suma_total
            FROM pedido
            WHERE tenant_id = :tenant_id
              AND estado != 'CANCELADO';
        """)
        res_pedidos = db.execute(query_pedidos_totales, {"tenant_id": str(tenant_id)}).mappings().first()
        pedidos_totales = int(res_pedidos["total_pedidos"]) if res_pedidos else 0
        suma_total = float(res_pedidos["suma_total"]) if res_pedidos else 0.0

        # 3. Leads activos y tasa de conversión
        query_leads = text("""
            SELECT 
                COUNT(id) AS total_leads,
                COUNT(id) FILTER (WHERE estado IN ('NUEVO', 'CONTACTADO', 'CALIFICADO')) AS leads_activos,
                COUNT(id) FILTER (WHERE estado = 'CONVERTIDO') AS leads_convertidos
            FROM lead
            WHERE tenant_id = :tenant_id;
        """)
        res_leads = db.execute(query_leads, {"tenant_id": str(tenant_id)}).mappings().first()
        leads_activos = int(res_leads["leads_activos"]) if res_leads else 0
        total_leads = int(res_leads["total_leads"]) if res_leads else 0
        leads_convertidos = int(res_leads["leads_convertidos"]) if res_leads else 0

        tasa_conversion = round((leads_convertidos / total_leads * 100.0), 2) if total_leads > 0 else 0.0

        # 4. Clientes totales
        query_clientes = text("SELECT COUNT(id) FROM cliente WHERE tenant_id = :tenant_id AND activo = TRUE;")
        clientes_totales = db.execute(query_clientes, {"tenant_id": str(tenant_id)}).scalar() or 0

        # 5. Ticket promedio
        ticket_promedio = round(suma_total / pedidos_totales, 2) if pedidos_totales > 0 else 0.0

        return KpisResumenResponse(
            total_facturado_mes=total_facturado_mes,
            pedidos_totales=pedidos_totales,
            leads_activos=leads_activos,
            tasa_conversion_global=tasa_conversion,
            clientes_totales=clientes_totales,
            ticket_promedio=ticket_promedio
        )

    @staticmethod
    def get_ventas_rendimiento(
        db: Session,
        tenant_id: uuid.UUID,
        fecha_inicio: Optional[date] = None,
        fecha_fin: Optional[date] = None
    ) -> VentasRendimientoResponse:
        """
        Retorna análisis de ventas agrupadas por fecha, por sucursal y el top de productos más vendidos.
        Aplica procesamiento analítico optimizado mediante Pandas DataFrames.
        """
        params = {"tenant_id": str(tenant_id)}
        date_filter_pedidos = ""
        date_filter_detalles = ""

        if fecha_inicio:
            params["fecha_inicio"] = datetime.combine(fecha_inicio, time.min)
            date_filter_pedidos += " AND p.created_at >= :fecha_inicio"
            date_filter_detalles += " AND p.created_at >= :fecha_inicio"

        if fecha_fin:
            params["fecha_fin"] = datetime.combine(fecha_fin, time.max)
            date_filter_pedidos += " AND p.created_at <= :fecha_fin"
            date_filter_detalles += " AND p.created_at <= :fecha_fin"

        # 1. Extracción de Pedidos con Pandas
        sql_pedidos = text(f"""
            SELECT 
                p.id,
                p.total,
                p.created_at,
                p.sucursal_id,
                COALESCE(s.nombre, 'Venta Online / Central') AS sucursal_nombre
            FROM pedido p
            LEFT JOIN sucursal s ON p.sucursal_id = s.id
            WHERE p.tenant_id = :tenant_id
              AND p.estado != 'CANCELADO'
              {date_filter_pedidos}
            ORDER BY p.created_at ASC;
        """)

        result_pedidos = db.execute(sql_pedidos, params).mappings().all()
        df_pedidos = pd.DataFrame([dict(r) for r in result_pedidos])

        ventas_por_fecha: List[VentasPorFecha] = []
        ventas_por_sucursal: List[VentasPorSucursal] = []
        total_ventas_periodo = 0.0
        total_pedidos_periodo = 0

        if not df_pedidos.empty:
            df_pedidos["total"] = pd.to_numeric(df_pedidos["total"], errors="coerce").fillna(0.0)
            df_pedidos["fecha"] = pd.to_datetime(df_pedidos["created_at"]).dt.strftime("%Y-%m-%d")

            total_ventas_periodo = round(float(df_pedidos["total"].sum()), 2)
            total_pedidos_periodo = int(len(df_pedidos))

            # Agrupación por fecha
            df_fecha = (
                df_pedidos.groupby("fecha")
                .agg(total_ventas=("total", "sum"), cantidad_pedidos=("id", "count"))
                .reset_index()
                .sort_values("fecha")
            )
            for _, row in df_fecha.iterrows():
                ventas_por_fecha.append(VentasPorFecha(
                    fecha=str(row["fecha"]),
                    total_ventas=round(float(row["total_ventas"]), 2),
                    cantidad_pedidos=int(row["cantidad_pedidos"])
                ))

            # Agrupación por sucursal
            df_suc = (
                df_pedidos.groupby(["sucursal_id", "sucursal_nombre"], dropna=False)
                .agg(total_ventas=("total", "sum"), cantidad_pedidos=("id", "count"))
                .reset_index()
                .sort_values("total_ventas", ascending=False)
            )
            for _, row in df_suc.iterrows():
                suc_id = int(row["sucursal_id"]) if pd.notna(row["sucursal_id"]) else None
                ventas_por_sucursal.append(VentasPorSucursal(
                    sucursal_id=suc_id,
                    sucursal_nombre=str(row["sucursal_nombre"]),
                    total_ventas=round(float(row["total_ventas"]), 2),
                    cantidad_pedidos=int(row["cantidad_pedidos"])
                ))

        # 2. Top productos más vendidos
        sql_productos = text(f"""
            SELECT 
                pr.id::text AS producto_id,
                pr.nombre AS nombre,
                SUM(pd.cantidad) AS cantidad_vendida,
                SUM(pd.subtotal) AS total_recaudado
            FROM pedido_detalle pd
            JOIN pedido p ON pd.pedido_id = p.id
            JOIN producto pr ON pd.producto_id = pr.id
            WHERE p.tenant_id = :tenant_id
              AND p.estado != 'CANCELADO'
              {date_filter_detalles}
            GROUP BY pr.id, pr.nombre
            ORDER BY total_recaudado DESC
            LIMIT 10;
        """)

        result_productos = db.execute(sql_productos, params).mappings().all()
        top_productos: List[TopProducto] = []
        for r in result_productos:
            top_productos.append(TopProducto(
                producto_id=str(r["producto_id"]),
                nombre=str(r["nombre"]),
                cantidad_vendida=int(r["cantidad_vendida"]),
                total_recaudado=round(float(r["total_recaudado"]), 2)
            ))

        return VentasRendimientoResponse(
            ventas_por_fecha=ventas_por_fecha,
            ventas_por_sucursal=ventas_por_sucursal,
            top_productos=top_productos,
            total_ventas_periodo=total_ventas_periodo,
            total_pedidos_periodo=total_pedidos_periodo
        )

    @staticmethod
    def get_crm_funnel(db: Session, tenant_id: uuid.UUID) -> CrmFunnelResponse:
        """
        Calcula el embudo comercial (CRM Funnel):
        Conteo y porcentaje de prospectos por estado:
        [NUEVO, CONTACTADO, CALIFICADO, CONVERTIDO, DESCALIFICADO]
        """
        estados_estandar = ["NUEVO", "CONTACTADO", "CALIFICADO", "CONVERTIDO", "DESCALIFICADO"]

        sql = text("""
            SELECT estado, COUNT(id) AS conteo
            FROM lead
            WHERE tenant_id = :tenant_id
            GROUP BY estado;
        """)
        rows = db.execute(sql, {"tenant_id": str(tenant_id)}).mappings().all()
        conteos_map = {r["estado"]: int(r["conteo"]) for r in rows}

        total_leads = sum(conteos_map.values())
        leads_convertidos = conteos_map.get("CONVERTIDO", 0)
        tasa_conversion = round((leads_convertidos / total_leads * 100.0), 2) if total_leads > 0 else 0.0

        funnel: List[CrmFunnelEtapa] = []
        for estado in estados_estandar:
            conteo = conteos_map.get(estado, 0)
            pct = round((conteo / total_leads * 100.0), 2) if total_leads > 0 else 0.0
            funnel.append(CrmFunnelEtapa(
                estado=estado,
                conteo=conteo,
                porcentaje=pct
            ))

        return CrmFunnelResponse(
            funnel=funnel,
            total_leads=total_leads,
            leads_convertidos=leads_convertidos,
            tasa_conversion=tasa_conversion
        )

    @staticmethod
    def get_clv(db: Session, tenant_id: uuid.UUID, limit: int = 10) -> ClvResponse:
        """
        Retorna el ranking de clientes por Customer Lifetime Value (CLV)
        y su cantidad acumulada de órdenes completadas.
        """
        sql = text("""
            SELECT 
                c.id::text AS cliente_id,
                c.razon_social_o_nombre AS razon_social,
                c.ci_nit,
                c.email,
                CASE 
                    WHEN COUNT(p.id) > 0 THEN COALESCE(SUM(p.total), 0)
                    ELSE COALESCE(c.clv_acumulado, 0)
                END AS clv_acumulado,
                COUNT(p.id) AS total_ordenes,
                COALESCE(SUM(p.total), 0) AS total_pedidos
            FROM cliente c
            LEFT JOIN pedido p ON c.id = p.cliente_id AND p.estado != 'CANCELADO'
            WHERE c.tenant_id = :tenant_id
              AND c.activo = TRUE
            GROUP BY c.id, c.razon_social_o_nombre, c.ci_nit, c.email, c.clv_acumulado
            ORDER BY clv_acumulado DESC, total_pedidos DESC
            LIMIT :limit;
        """)

        rows = db.execute(sql, {"tenant_id": str(tenant_id), "limit": limit}).mappings().all()
        clientes: List[ClienteClv] = []

        total_clv = 0.0
        for r in rows:
            clv_val = float(r["clv_acumulado"])
            ordenes = int(r["total_ordenes"])
            tot_pedidos = float(r["total_pedidos"])
            total_clv += clv_val

            ticket_prom = round(tot_pedidos / ordenes, 2) if ordenes > 0 else (round(clv_val / 1, 2) if clv_val > 0 else 0.0)

            clientes.append(ClienteClv(
                cliente_id=str(r["cliente_id"]),
                razon_social=str(r["razon_social"]),
                ci_nit=r["ci_nit"],
                email=r["email"],
                clv_acumulado=round(clv_val, 2),
                total_ordenes=ordenes,
                ticket_promedio=ticket_prom
            ))

        promedio_clv = round(total_clv / len(clientes), 2) if clientes else 0.0

        return ClvResponse(
            clientes=clientes,
            total_clientes=len(clientes),
            clv_total=round(total_clv, 2),
            clv_promedio=promedio_clv
        )
