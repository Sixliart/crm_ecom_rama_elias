package com.saas.crm.dto.auth;

import java.util.List;
import java.util.UUID;

/**
 * DTO de respuesta para el endpoint POST /api/v1/auth/login.
 * Encapsula el token JWT y los datos esenciales del usuario autenticado.
 */
public record AuthResponse(

        /** Token JWT firmado listo para usar en el header Authorization: Bearer &lt;token&gt;. */
        String token,

        String email,

        /** Nombre del rol (ej: ROLE_SUPER_ADMIN). */
        String rol,

        /** UUID del tenant, null para usuarios de plataforma (superadmin). */
        UUID tenantId,

        /** Nombre comercial del tenant, null para usuarios de plataforma. */
        String nombreTenant,

        /** Nombre completo del usuario autenticado. */
        String nombreCompleto,

        /** URL del avatar del usuario autenticado. */
        String avatarUrl,

        /** Lista de códigos de permisos del usuario (ej: ["dashboard.view", "crm_leads.create"]). */
        List<String> permisos
) {
    public AuthResponse(String token, String email, String rol, UUID tenantId, String nombreTenant) {
        this(token, email, rol, tenantId, nombreTenant, null, null, List.of());
    }
}
