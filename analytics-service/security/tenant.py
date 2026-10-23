import uuid
from typing import Optional
from fastapi import Header, HTTPException, Request, status
from starlette.middleware.base import BaseHTTPMiddleware
from starlette.responses import JSONResponse

def get_tenant_id(
    x_tenant_id: Optional[str] = Header(None, alias="X-Tenant-ID")
) -> uuid.UUID:
    """
    Dependency que extrae y valida obligatoriamente el header X-Tenant-ID.
    Si falta o no es un UUID v4 válido, rechaza la petición con HTTP 400 Bad Request.
    """
    if not x_tenant_id or not x_tenant_id.strip():
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Header 'X-Tenant-ID' es obligatorio para acceder a recursos analíticos multi-tenant."
        )
    
    try:
        tenant_uuid = uuid.UUID(x_tenant_id.strip())
        return tenant_uuid
    except (ValueError, AttributeError):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Header 'X-Tenant-ID' contiene un formato de UUID inválido."
        )

class TenantHeaderMiddleware(BaseHTTPMiddleware):
    """
    Middleware opcional que valida la presencia de X-Tenant-ID en todas las rutas analíticas.
    Rutas de salud como /health o /docs son omitidas.
    """
    async def dispatch(self, request: Request, call_next):
        path = request.url.path
        # Excluir rutas públicas y documentación
        if path in ["/health", "/docs", "/redoc", "/openapi.json", "/"]:
            return await call_next(request)
        
        if path.startswith("/api/v1/analytics"):
            tenant_header = request.headers.get("X-Tenant-ID")
            if not tenant_header or not tenant_header.strip():
                return JSONResponse(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    content={"detail": "Header 'X-Tenant-ID' es obligatorio para acceder a recursos analíticos multi-tenant."}
                )
            try:
                uuid.UUID(tenant_header.strip())
            except ValueError:
                return JSONResponse(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    content={"detail": "Header 'X-Tenant-ID' contiene un formato de UUID inválido."}
                )

        return await call_next(request)
