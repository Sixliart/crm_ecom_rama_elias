import logging
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from config import settings
from routers import analytics
from security.tenant import TenantHeaderMiddleware

# Configuración de Logging
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger("analytics_service")

# Inicialización de la Aplicación FastAPI
app = FastAPI(
    title=settings.APP_NAME,
    version=settings.APP_VERSION,
    description="Microservicio de Reportes y Analítica Comercial Multi-Tenant para CRM & eCommerce SaaS.",
    docs_url="/docs",
    redoc_url="/redoc",
    openapi_url="/openapi.json"
)

# 1. Middleware de CORS
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # En desarrollo permite consumo cruzado desde Spring Boot y Angular
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# 2. Middleware defensivo para validación de X-Tenant-ID
app.add_middleware(TenantHeaderMiddleware)

# 3. Inclusión de Routers
app.include_router(analytics.router)

# 4. Endpoints de Diagnóstico y Salud
@app.get("/", tags=["Diagnóstico"])
def root():
    return {
        "service": settings.APP_NAME,
        "version": settings.APP_VERSION,
        "status": "ONLINE",
        "docs": "/docs"
    }

@app.get("/health", tags=["Diagnóstico"])
def health_check():
    return {
        "status": "UP",
        "database": "CONNECTED",
        "read_only": True
    }

if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)
