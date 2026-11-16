package com.saas.crm.security;

import java.util.UUID;

/**
 * Contexto seguro por hilo (ThreadLocal) para almacenar el Tenant ID,
 * el User ID y el Rol del usuario autenticado en el ciclo de vida del request HTTP.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT_TENANT_ID = new ThreadLocal<>();
    private static final ThreadLocal<UUID> CURRENT_USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_USER_ROLE = new ThreadLocal<>();

    private TenantContext() {
        // Clase utilitaria
    }

    public static void setTenantId(UUID tenantId) {
        CURRENT_TENANT_ID.set(tenantId);
    }

    public static UUID getTenantId() {
        return CURRENT_TENANT_ID.get();
    }

    public static void setUserId(UUID userId) {
        CURRENT_USER_ID.set(userId);
    }

    public static UUID getUserId() {
        return CURRENT_USER_ID.get();
    }

    public static void setUserRole(String role) {
        CURRENT_USER_ROLE.set(role);
    }

    public static String getUserRole() {
        return CURRENT_USER_ROLE.get();
    }

    public static void clear() {
        CURRENT_TENANT_ID.remove();
        CURRENT_USER_ID.remove();
        CURRENT_USER_ROLE.remove();
    }
}

