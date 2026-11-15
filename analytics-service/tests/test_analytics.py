import pytest
from fastapi.testclient import TestClient
from main import app

client = TestClient(app)

TENANT_VALID = "12496b6a-a08d-4c8f-b172-5ce8b23b63d5"  # Acme Corp

def test_health_check():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "UP"

def test_kpis_sin_header_tenant_falla_400():
    response = client.get("/api/v1/analytics/kpis-resumen")
    assert response.status_code == 400
    assert "X-Tenant-ID" in response.json()["detail"]

def test_kpis_con_tenant_invalido_falla_400():
    response = client.get(
        "/api/v1/analytics/kpis-resumen",
        headers={"X-Tenant-ID": "no-es-un-uuid"}
    )
    assert response.status_code == 400
    assert "inválido" in response.json()["detail"] or "invalido" in response.json()["detail"]

def test_kpis_resumen_exitoso():
    response = client.get(
        "/api/v1/analytics/kpis-resumen",
        headers={"X-Tenant-ID": TENANT_VALID}
    )
    assert response.status_code == 200
    data = response.json()
    assert "total_facturado_mes" in data
    assert "pedidos_totales" in data
    assert "leads_activos" in data
    assert "tasa_conversion_global" in data
    assert data["pedidos_totales"] >= 0

def test_ventas_rendimiento_exitoso():
    response = client.get(
        "/api/v1/analytics/ventas-rendimiento",
        headers={"X-Tenant-ID": TENANT_VALID}
    )
    assert response.status_code == 200
    data = response.json()
    assert "ventas_por_fecha" in data
    assert "ventas_por_sucursal" in data
    assert "top_productos" in data

def test_crm_funnel_exitoso():
    response = client.get(
        "/api/v1/analytics/crm-funnel",
        headers={"X-Tenant-ID": TENANT_VALID}
    )
    assert response.status_code == 200
    data = response.json()
    assert "funnel" in data
    assert "total_leads" in data
    assert len(data["funnel"]) == 5  # 5 estados estandar

def test_clv_exitoso():
    response = client.get(
        "/api/v1/analytics/clv?limit=5",
        headers={"X-Tenant-ID": TENANT_VALID}
    )
    assert response.status_code == 200
    data = response.json()
    assert "clientes" in data
    assert "total_clientes" in data
