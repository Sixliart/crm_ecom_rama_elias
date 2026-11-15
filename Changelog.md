# Registro de Cambios (Changelog)

Todos los cambios notables y módulos implementados en este proyecto se documentan en este archivo.

---

## [Módulo 5] - Comercio Electrónico, Catálogo Público y Transacciones

### Añadido

- **Tienda Pública Multi-Tenant:** Ruta pública `/tienda/:slug` accesible para clientes externos sin requerir inicio de sesión en el backoffice.
- **Personalización de Marca (White-Label):** Carga dinámica de identidad corporativa en la tienda (nombre comercial, logotipo, divisa oficial y color primario configurado en la empresa).
- **Cesta de Compras (Guest Shopping):** Almacenamiento temporal para usuarios invitados mediante `sessionToken` y usuarios registrados, con aislamiento estricto por `tenant_id`.
- **Motor de Reserva Concurrente de Stock:**
  - Bloqueo preventivo de existencias por 15 minutos en `StockSucursal` al iniciar el checkout.
  - Liberación desatendida de inventario y cancelación de orden mediante tarea programada (`@Scheduled`) si el pago no se completa antes del vencimiento.
- **Checkout Multimodal y Transacciones:**
  - Despacho configurable (Retiro en Sucursal o Envío a Domicilio con cálculo de costo integrado).
  - Cobro transaccional simulado por Código QR bancario con temporizador sincronizado y pago por tarjeta.
  - Generación de guía de seguimiento (_tracking_) y registro de comprobantes.

---

## [SaaS Core & Seguridad]

### Mejoras y Correcciones

- **Blindaje en Consola SuperAdmin:** Se retiró el formulario de asignación manual de usuarios y contraseñas de terceros en el drawer de empresas (`/admin/tenants`), operando exclusivamente en modo de solo lectura para auditoría y soporte.
- **Upgrade Autoservicio de Suscripción:** Flujo para que los administradores de empresa amplíen o cambien su plan (`PlanSaaS`) en tiempo real cuando sus cuotas de usuarios o almacenes alcancen el 100%.
