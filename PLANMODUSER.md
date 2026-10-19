# Plan de Desarrollo: Módulo de Gestión de Usuarios y Roles (SaaS E-commerce)

## 1. Contexto del Sistema
El sistema es un E-commerce tipo SaaS enfocado en tiendas físicas. Los clientes (Administradores) pagarán una suscripción que les permitirá gestionar una o varias tiendas, así como múltiples sucursales, dependiendo de los límites de su plan. 

**Requisitos de la Suscripción:** 
* **Límite de Usuarios:** El plan contratado definirá la cantidad máxima de usuarios o cuentas que el Administrador puede crear para su tienda.
* **Espacio de Usuario:** Cada usuario pertenecerá a un entorno aislado (Tenant) correspondiente a la tienda/sucursal a la que fue asignado.

---

## 2. Tipos de Usuarios Base (Jerarquía del Sistema)
El sistema debe soportar una estructura jerárquica con tres niveles principales iniciales:

1. **Superadministrador (Devs / Dueños del SaaS):**
   * Tienen acceso global al sistema SaaS.
   * Gestionan suscripciones, planes, métricas generales y soporte técnico.
2. **Administrador (Dueño de la Tienda):**
   * Es el usuario que adquiere la suscripción y crea el e-commerce.
   * Tiene control total (acceso absoluto) sobre su tienda, sucursales y la facturación de su cuenta.
   * Es el único capaz de crear y asignar nuevos roles para su negocio.
3. **Roles Dinámicos (Ej. Cajero, Finanzas, Directivo):**
   * Son creados por el Administrador según la estructura organizacional de su empresa.
   * *Sugerencia del sistema:* Por defecto, el sistema debe ofrecer el rol predefinido de **"Cajero"**, pero este puede ser modificado por el Administrador.

---

## 3. Requerimientos Funcionales: Creador de Roles (Panel del Administrador)
El Administrador debe tener un módulo específico llamado **"Gestión de Roles y Permisos"**. La interacción debe ser la siguiente:

* **Componente "Crear Rol":** Debe existir un botón claro en la interfaz que diga `Crear Rol`.
* **Ventana Modal / Formulario de Creación:** Al hacer clic en el botón, se debe desplegar una ventana o formulario que contenga:
  1. **Nombre del Rol:** Un campo de texto libre (Ej. "Personal de Finanzas", "Gerente de Sucursal B", "Vendedor").
  2. **Matriz de Permisos (Checkboxes o Toggles):** Un listado visual de todos los módulos, vistas y funciones disponibles en el e-commerce para que el Administrador marque a qué tendrá acceso este nuevo rol.

---

## 4. Asignación de Privilegios y Permisos (Reglas de Acceso)
Tal como se especifica en los requerimientos, la seguridad y el acceso deben ser altamente granulares y dividirse en dos niveles de protección:

### A. Nivel de Vistas y Módulos (Formularios o Componentes)
* El sistema debe restringir el acceso a páginas completas o secciones de la interfaz. 
* *Ejemplo de aislamiento:* El rol de "Finanzas" no debe poder ver ni acceder a la pantalla de "Caja registradora". El rol de "Cajero" no debe tener visible el "Dashboard Directivo" ni las estadísticas de ingresos globales. Si un usuario no tiene acceso a un módulo, el componente ni siquiera debe renderizarse (no debe aparecer en el menú de navegación).

### B. Nivel de Funciones (CRUD)
* Dentro de una misma vista, el rol debe poder limitarse por acciones específicas (Crear, Leer, Editar, Eliminar).
* *Ejemplo:* Un rol "Auditor" puede tener permiso para *Leer* los datos de ventas en el componente de Facturación, pero no tiene la función de *Crear* o *Eliminar* una factura.

---

## 5. Notas Técnicas para el Desarrollador (Frontend y Backend)
* **RBAC Dinámico (Role-Based Access Control):** La base de datos debe almacenar los permisos en una estructura de relación `Muchos a Muchos` (Roles <-> Permisos). El frontend debe leer estos permisos al iniciar sesión para construir la interfaz (renderizado condicional de componentes).
* **Validación de Backend (Crucial):** No basta con ocultar los botones o vistas en el Frontend. El Backend debe verificar en cada petición (endpoint) si el ID del usuario actual tiene el privilegio exacto a nivel de función para ejecutar la acción solicitada.
* **Manejo de Sucursales:** Al asignar un usuario a un rol, el Administrador también debe poder seleccionar en qué "Sucursal" o "Tienda" opera este usuario (para que un Cajero de la Sucursal A no vea las ventas de la Sucursal B).