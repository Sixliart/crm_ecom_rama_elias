# CRM & eCommerce B2B Multi-Tenant SaaS

Plataforma empresarial de comercio unificado y gestión de relaciones con clientes, diseñada bajo una arquitectura multitenancy con aislamiento lógico de datos por inquilino (`tenant_id`), motor centralizado de suscripciones SaaS, consola administrativa para operaciones comerciales y microservicio especializado para analítica avanzada.

---

## 🛠️ Stack Tecnológico

- **Backend Core (Transaccional):** Java 21 LTS, Spring Boot 3.3.3, Spring Security 6 (Autenticación JWT Stateless y RBAC dinámico), Spring Data JPA / Hibernate 6, Flyway Migrations.
- **Microservicio de Analítica (BI & Reportes):** Python 3.12, FastAPI, Uvicorn, Pandas, SQLAlchemy (conexión optimizada en modo lectura multi-tenant).
- **Frontend Web (Portal Comercial & Backoffice):** Angular 18 (Arquitectura Standalone, Signals para gestión reactiva de estado, Reactive Forms, Guards e Interceptores HTTP funcionales), Tailwind CSS. Incorpora la nueva Landing Page comercial pública (`/`) con carga dinámica de planes de suscripción desde PostgreSQL e integración fluida con el wizard de onboarding (`?planId=`).
- **Base de Datos:** PostgreSQL 16 con soporte nativo para aislamiento multitenant y claves primarias UUID (`gen_random_uuid()`).
- **Cliente Móvil (En Roadmap):** Flutter (para clientes finales de eCommerce).
- **Arquitectura:** Monorepo modular desacoplado.

---

## 📋 Requisitos del Entorno

Asegúrate de tener instaladas las siguientes herramientas en tu máquina local antes de inicializar los servicios:

- **Java Development Kit (JDK):** Versión 21 LTS.
- **Apache Maven:** 3.9+.
- **Python:** Versión 3.12 con soporte para entornos virtuales (`venv`).
- **Node.js:** Versión 20.x o superior.
- **npm:** Versión 10.x o superior.
- **PostgreSQL:** Versión 16 en ejecución en el puerto estándar `5432`.

---

## 🚀 Puesta en Marcha Local

El sistema opera bajo una arquitectura distribuida de tres capas coordinadas. Los servicios deben levantarse en terminales independientes siguiendo este orden:

```text
FastAPI (:8000) ◄──(X-Tenant-ID)── Spring Boot (:8080) ◄──(JWT)── Angular (:4200)
```

### 1. Base de Datos (PostgreSQL)

Accede a PostgreSQL y asegúrate de que la base de datos central esté creada:

```sql
CREATE DATABASE crm_ecommerce_saas;
```

> **Credenciales de desarrollo:** Se configuran en `backend-core/src/main/resources/application.properties` (`user: postgres` / `pass: admin123`). Las tablas, relaciones foráneas, índices analíticos y datos iniciales son gestionados y versionados automáticamente por Flyway desde la versión V1 hasta la V15.

### 2. Microservicio de Analítica (FastAPI — Puerto 8000)

Abre la Terminal 1 en la raíz del proyecto para preparar el entorno virtual y levantar el microservicio analítico:

```bash
cd analytics-service
# Crear entorno virtual si es la primera vez
python -m venv venv
# Activar entorno e instalar dependencias
.\venv\Scripts\pip.exe install -r requirements.txt
# Iniciar servidor Uvicorn
.\venv\Scripts\uvicorn.exe main:app --host 127.0.0.1 --port 8000 --reload
```

- **Diagnóstico OpenAPI / Swagger:** `http://127.0.0.1:8000/docs`
- **Health Check:** `http://127.0.0.1:8000/health`

### 3. Backend Core (Spring Boot — Puerto 8080)

#### Configuración de Variables de Entorno de Correo (Gmail SMTP)

El backend utiliza **Gmail SMTP** con contraseñas de aplicación para el envío de enlaces y códigos de verificación transaccionales. Cada desarrollador debe configurar las siguientes variables de entorno en su terminal o IDE:

| Variable | Descripción | Valor por defecto / Ejemplo |
| :--- | :--- | :--- |
| `MAIL_USER` | Correo electrónico de Gmail autenticado (requerido para modo `smtp`) | `tu_correo@gmail.com` |
| `MAIL_APP_PASSWORD` | Contraseña de aplicación de 16 caracteres de Google | `xxxx xxxx xxxx xxxx` |
| `MAIL_HOST` | Host SMTP | `smtp.gmail.com` |
| `MAIL_PORT` | Puerto SMTP con TLS | `587` |
| `APP_EMAIL_MODO` | Modo de envío de correos (`smtp` o `consola`) | `smtp` |

> 🔑 **Cómo obtener la Contraseña de Aplicación de Gmail:**
> 1. Accede a tu [Cuenta de Google](https://myaccount.google.com/) -> **Seguridad**.
> 2. Asegúrate de tener activada la **Verificación en dos pasos**.
> 3. En el buscador o al final de seguridad, accede a **Contraseñas de aplicaciones**.
> 4. Genera una contraseña para "Correo" (ej. nombre: `CRM SaaS`) y copia los 16 caracteres.
>
> 💡 **Modo Consola (Desarrollo / Demo / Offline):**
> Si no deseas configurar credenciales de Gmail o necesitas probar sin conexión a internet, define `APP_EMAIL_MODO=consola` (o en `application.properties`: `app.email.modo=consola`). En este modo, ningún correo es enviado y los enlaces de activación y códigos OTP se imprimirán directamente en los logs de la consola del backend.

Abre la Terminal 2 en la carpeta del backend transaccional:

```bash
cd backend-core
mvn clean compile
mvn spring-boot:run
```

El servidor compilará las entidades, ejecutará las migraciones Flyway pendientes y quedará a la escucha en `http://localhost:8080`.

### 4. Frontend Web (Angular 18 — Puerto 4200)

Abre la Terminal 3 en la carpeta del cliente web:

```bash
cd frontend-web
npm install
npm start
```

La aplicación compilará en modo observador (*hot reload*) y estará disponible en `http://localhost:4200`.

---

## 🌐 Acceso a las Aplicaciones

1. **Landing Page Comercial y Precios:** [`http://localhost:4200/`](http://localhost:4200/)  
   Punto de entrada principal de la plataforma. Presentación corporativa, propuesta de valor, módulos B2B y catálogo de planes de suscripción consumidos dinámicamente desde PostgreSQL. Cada plan cuenta con botón de acción directa hacia el onboarding con el plan preseleccionado.
2. **Registro / Suscripción Autoservicio:** [`http://localhost:4200/registro`](http://localhost:4200/registro)  
   Wizard interactivo para la incorporación inmediata de nuevos inquilinos (`tenant`). Permite registrar la empresa, crear el usuario administrador, preseleccionar el plan automáticamente mediante parámetro URL (`?planId=`) y simular el pago (código QR o tarjeta) con activación instantánea.
3. **Acceso Corporativo / Login:** [`http://localhost:4200/login`](http://localhost:4200/login)  
   Formulario de autenticación con estética Dark Slate y validación reactiva de credenciales. Punto de acceso tanto para el Administrador Global (`ROLE_SUPER_ADMIN`) como para el personal interno de cada inquilino registrado (`ROLE_ADMIN_EMPRESA`, `ROLE_VENDEDOR`).
4. **Tienda Pública eCommerce:** [`http://localhost:4200/tienda/{slug_empresa}`](http://localhost:4200/tienda/nutrielite)  
   Catálogo digital y pasarela de compra pública multi-tenant sin requerir inicio de sesión administrativo. Aplica identidad visual personalizada por empresa (ejemplos: `nutrielite`, `acmecorp`) con reserva concurrente de stock por 15 minutos y checkout multimodal.

---

## 🔑 Credenciales Iniciales de Acceso

### A. Administrador Global de la Plataforma (`ROLE_SUPER_ADMIN`)
- **URL de Acceso:** [`http://localhost:4200/login`](http://localhost:4200/login)
- **Correo:** `superadmin@saas.com`
- **Contraseña:** `admin123`
- **Alcance:** Gestión global de planes de membresía SaaS, aprovisionamiento y auditoría de inquilinos (`tenants`), y bitácora de trazabilidad.

### B. Inquilino de Prueba / Operativo (`ROLE_ADMIN_EMPRESA`)
- **Empresa / Tenant:** NutriElite (`nutrielite`)
- **URL de Acceso:** [`http://localhost:4200/login`](http://localhost:4200/login)
- **Correo:** `roger@gmail.com`
- **Contraseña:** `password123` (o las credenciales configuradas en su registro)
- **Alcance:** Catálogo multi-sucursal, CRM comercial (leads y oportunidades Kanban), control de stock, gestión transaccional de ventas y panel analítico de KPIs.

---

## 🏛️ Estructura del Monorepo

```text
crm_ecommerce_saas/
├── analytics-service/            # Microservicio analítico en FastAPI (BI y Reportes)
│   ├── routers/                  # Endpoints analíticos (KPIs, Ventas, CRM Funnel, CLV)
│   ├── schemas/                  # Modelos Pydantic para validación y serialización
│   ├── security/                 # Validación de aislamiento de datos (X-Tenant-ID)
│   ├── services/                 # Cálculos estadísticos y agregaciones vectorizadas con Pandas
│   ├── tests/                    # Pruebas automatizadas del servicio con Pytest
│   ├── database.py               # Conexión optimizada a PostgreSQL en modo solo lectura
│   └── main.py                   # Punto de entrada de la aplicación FastAPI
├── backend-core/                 # Núcleo transaccional y reglas de negocio en Spring Boot 3
│   ├── src/main/java/com/saas/crm/
│   │   ├── config/               # Configuración de RestClient para FastAPI y CORS
│   │   ├── controller/           # Endpoints REST (Auth, Tenants, CRM, Catálogo, Pedidos, Reportes)
│   │   ├── domain/entity/        # Entidades JPA (Usuario, Rol, Tenant, Lead, Producto, Pedido, etc.)
│   │   ├── dto/                  # Records inmutables para peticiones y respuestas
│   │   ├── repository/           # Repositorios JPA de Spring Data con consultas especializadas
│   │   ├── security/             # Filtros JWT, interceptores y SecurityConfig con RBAC dinámico
│   │   └── service/              # Lógica transaccional de negocio y aislamiento por tenant
│   └── src/main/resources/
│       ├── db/migration/         # Migraciones SQL versionadas de Flyway (V1 a V15)
│       └── application.properties# Configuración de conexión local y URL de microservicios
├── frontend-web/                 # Portal SPA corporativo desarrollado en Angular 18
│   ├── src/app/
│   │   ├── core/                 # Servicios globales (Auth, CRM, Pedidos, Onboarding), Guards e Interceptores
│   │   ├── features/
│   │   │   ├── admin/            # Vistas administrativas (Usuarios, Roles, Pedidos, Reportes, Config)
│   │   │   ├── auth/             # Módulo de autenticación (Login Dark Slate)
│   │   │   ├── crm/              # Gestión comercial de prospectos y pipeline Kanban
│   │   │   ├── dashboard/        # Layout base administrativo y tarjetas de consumo de plan
│   │   │   ├── inventario/       # Catálogo de productos, control de stock y sucursales
│   │   │   ├── landing/          # Landing Page comercial pública con catálogo dinámico de planes
│   │   │   ├── onboarding/       # Wizard guiado de suscripción autoservicio y simulación de pago QR
│   │   │   ├── tenants/          # Gestión de empresas, subdominios y planes SaaS
│   │   │   └── tienda/           # Catálogo público eCommerce y checkout multimodal
│   │   └── shared/               # Componentes transversales, modales y tokens de estilo
│   └── tailwind.config.js        # Tokens de diseño y paleta corporativa
└── README.md                     # Documentación técnica centralizada y guía de despliegue
```
