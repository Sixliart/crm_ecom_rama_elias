package com.saas.crm.security.audit;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.service.AuditoriaService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Aspecto AOP transversal para la captura y registro automático de eventos de auditoría
 * sobre métodos anotados con {@link Auditable}.
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditoriaAspect {

    private final AuditoriaService auditoriaService;

    private static final String[] PROPIEDADES_RELEVANTES = {
            "numeroPedido",
            "numeroTicket",
            "referenciaDocumento",
            "sku",
            "email",
            "adminEmail",
            "nombre",
            "nombreCompleto",
            "id"
    };

    /**
     * Intercepta la finalización exitosa de cualquier método anotado con {@link Auditable}.
     *
     * @param joinPoint contexto de ejecución del método
     * @param auditable metadatos de la anotación (módulo, acción, descripción)
     * @param resultado valor retornado por el método
     */
    @AfterReturning(pointcut = "@annotation(auditable)", returning = "resultado")
    public void interceptarAuditoria(JoinPoint joinPoint, Auditable auditable, Object resultado) {
        try {
            UUID tenantId = resolverTenantId(joinPoint, resultado);
            UUID usuarioId = resolverUsuarioId(joinPoint, resultado);
            String ipOrigen = resolverIpOrigen();
            String detalle = construirDetalle(joinPoint, auditable, resultado);

            auditoriaService.registrarEvento(
                    tenantId,
                    usuarioId,
                    auditable.accion(),
                    auditable.modulo(),
                    detalle,
                    ipOrigen
            );

            log.debug("AOP Auditoría registrada: [modulo={}] [accion={}] [tenantId={}] [usuarioId={}]",
                    auditable.modulo(), auditable.accion(), tenantId, usuarioId);

        } catch (Exception ex) {
            // Un fallo en el logging de auditoría jamás debe abortar la transacción principal
            log.error("Fallo no bloqueante al procesar auditoría transversal AOP [modulo={}] [accion={}]: {}",
                    auditable.modulo(), auditable.accion(), ex.getMessage(), ex);
        }
    }

    /**
     * Resuelve el ID del tenant desde el SecurityContextHolder o mediante inspección
     * reflexiva de argumentos y resultado (crucial para flujos públicos como login,
     * onboarding o tickets de soporte en catálogo público).
     */
    private UUID resolverTenantId(JoinPoint joinPoint, Object resultado) {
        // 1. Intentar desde SecurityContextHolder
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
                if (auth.getPrincipal() instanceof Usuario usuario && usuario.getTenant() != null) {
                    return usuario.getTenant().getId();
                }
            }
        } catch (Exception ignored) {
        }

        // 2. Extraer del objeto resultado
        UUID fromResult = extraerTenantIdDeObjeto(resultado);
        if (fromResult != null) {
            return fromResult;
        }

        // 3. Extraer de los argumentos del método
        Object[] args = joinPoint.getArgs();
        if (args != null) {
            MethodSignature ms = (joinPoint.getSignature() instanceof MethodSignature)
                    ? (MethodSignature) joinPoint.getSignature()
                    : null;
            String[] paramNames = (ms != null) ? ms.getParameterNames() : null;

            for (int i = 0; i < args.length; i++) {
                Object arg = args[i];
                if (arg == null) continue;

                if (arg instanceof UUID uuid) {
                    if (paramNames != null && i < paramNames.length
                            && paramNames[i].toLowerCase().contains("tenant")) {
                        return uuid;
                    }
                }

                if (arg instanceof Usuario u && u.getTenant() != null) {
                    return u.getTenant().getId();
                }

                UUID fromArg = extraerTenantIdDeObjeto(arg);
                if (fromArg != null) {
                    return fromArg;
                }
            }

            // Si hay un argumento UUID y no se pudo determinar por nombre, considerarlo como fallback
            for (Object arg : args) {
                if (arg instanceof UUID uuid) {
                    return uuid;
                }
            }
        }

        return null;
    }

    /**
     * Resuelve el ID del usuario ejecutor desde el contexto de seguridad o de los parámetros.
     */
    private UUID resolverUsuarioId(JoinPoint joinPoint, Object resultado) {
        // 1. Intentar desde SecurityContextHolder
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
                if (auth.getPrincipal() instanceof Usuario usuario) {
                    return usuario.getId();
                }
            }
        } catch (Exception ignored) {
        }

        // 2. Extraer de los argumentos
        Object[] args = joinPoint.getArgs();
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof Usuario u) {
                    return u.getId();
                }
            }
        }

        // 3. Extraer del resultado si es Usuario
        if (resultado instanceof Usuario u) {
            return u.getId();
        }

        return null;
    }

    /**
     * Resuelve la dirección IP origen normalizando el localhost IPv6.
     */
    private String resolverIpOrigen() {
        try {
            RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes servletAttributes) {
                HttpServletRequest request = servletAttributes.getRequest();
                String ip = request.getHeader("X-Forwarded-For");
                if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
                    ip = request.getHeader("Proxy-Client-IP");
                }
                if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
                    ip = request.getHeader("WL-Proxy-Client-IP");
                }
                if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
                    ip = request.getRemoteAddr();
                } else if (ip.contains(",")) {
                    ip = ip.split(",")[0].trim();
                }

                if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
                    ip = "127.0.0.1";
                }
                return ip;
            }
        } catch (Exception ex) {
            log.trace("No se pudo obtener HttpServletRequest del contexto: {}", ex.getMessage());
        }
        return "127.0.0.1";
    }

    /**
     * Construye la descripción detallada combinando la descripción base y los identificadores
     * relevantes del negocio extraídos del resultado.
     */
    private String construirDetalle(JoinPoint joinPoint, Auditable auditable, Object resultado) {
        String base = auditable.descripcion();
        if (base == null || base.isBlank()) {
            base = auditable.modulo() + " - " + auditable.accion();
        }

        Map<String, String> atributos = new LinkedHashMap<>();

        // Extraer atributos del resultado
        if (resultado != null) {
            for (String prop : PROPIEDADES_RELEVANTES) {
                Object val = extraerValorPropiedad(resultado, prop);
                if (val != null && !val.toString().isBlank()) {
                    atributos.put(prop, val.toString());
                }
            }
        }

        // Si faltan atributos y hay argumentos, intentar extraerlos
        Object[] args = joinPoint.getArgs();
        if (args != null) {
            for (Object arg : args) {
                if (arg == null || arg instanceof UUID || arg instanceof String || arg instanceof Number) {
                    continue;
                }
                for (String prop : PROPIEDADES_RELEVANTES) {
                    if (!atributos.containsKey(prop)) {
                        Object val = extraerValorPropiedad(arg, prop);
                        if (val != null && !val.toString().isBlank()) {
                            atributos.put(prop, val.toString());
                        }
                    }
                }
            }
        }

        if (atributos.isEmpty()) {
            return base;
        }

        StringBuilder sb = new StringBuilder(base).append(" | ");
        int count = 0;
        for (Map.Entry<String, String> entry : atributos.entrySet()) {
            if (count > 0) sb.append(", ");
            sb.append(entry.getKey()).append('=').append(entry.getValue());
            count++;
        }

        return sb.toString();
    }

    /**
     * Extrae un UUID de tenant de un objeto (compatible con getters tradicionales o records).
     */
    private UUID extraerTenantIdDeObjeto(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Tenant t) return t.getId();

        Object tenantIdObj = extraerValorPropiedad(obj, "tenantId");
        if (tenantIdObj instanceof UUID uuid) {
            return uuid;
        }
        if (tenantIdObj instanceof String str) {
            try {
                return UUID.fromString(str);
            } catch (Exception ignored) {
            }
        }

        Object tenantObj = extraerValorPropiedad(obj, "tenant");
        if (tenantObj instanceof Tenant t) {
            return t.getId();
        }
        if (tenantObj != null) {
            Object id = extraerValorPropiedad(tenantObj, "id");
            if (id instanceof UUID uuid) {
                return uuid;
            }
        }

        return null;
    }

    /**
     * Extrae reflexivamente una propiedad por nombre vía getter (getProp), record accessor (prop) o campo.
     */
    private Object extraerValorPropiedad(Object obj, String propName) {
        if (obj == null) return null;
        Class<?> clazz = obj.getClass();

        // 1. Getter estándar: getPropName()
        String getterName = "get" + Character.toUpperCase(propName.charAt(0)) + propName.substring(1);
        try {
            Method m = clazz.getMethod(getterName);
            return m.invoke(obj);
        } catch (Exception ignored) {
        }

        // 2. Accesor record: propName()
        try {
            Method m = clazz.getMethod(propName);
            return m.invoke(obj);
        } catch (Exception ignored) {
        }

        // 3. Campo directo
        try {
            Field f = buscarCampo(clazz, propName);
            if (f != null) {
                f.setAccessible(true);
                return f.get(obj);
            }
        } catch (Exception ignored) {
        }

        return null;
    }

    private Field buscarCampo(Class<?> clazz, String fieldName) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}

