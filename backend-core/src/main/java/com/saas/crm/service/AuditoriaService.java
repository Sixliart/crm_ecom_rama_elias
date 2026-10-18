package com.saas.crm.service;

import com.saas.crm.domain.entity.BitacoraAuditoria;
import com.saas.crm.dto.auditoria.BitacoraAuditoriaResponse;
import com.saas.crm.repository.BitacoraAuditoriaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Servicio encargado de la gestión y registro de eventos en la bitácora de auditoría del sistema.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final BitacoraAuditoriaRepository bitacoraAuditoriaRepository;

    /**
     * Registra un evento de auditoría de forma asíncrona e independiente de la transacción principal.
     * En caso de fallo en el registro, captura la excepción y la registra en logs para no interrumpir el flujo del negocio.
     *
     * @param tenantId  identificador del tenant (nullable para eventos de SuperAdmin)
     * @param usuarioId identificador del usuario que ejecutó la acción (nullable para eventos anónimos o del sistema)
     * @param accion    código descriptivo de la acción (ej. "INICIO_SESION", "CREAR_VENTA", "MODIFICAR_PRODUCTO")
     * @param modulo    módulo del sistema afectado (ej. "AUTH", "CRM", "CATALOGO", "USUARIOS")
     * @param detalle   información contextual o payload del evento
     * @param ipOrigen  dirección IP de origen de la solicitud
     */
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarEvento(UUID tenantId, UUID usuarioId, String accion, String modulo, String detalle, String ipOrigen) {
        try {
            BitacoraAuditoria bitacora = BitacoraAuditoria.builder()
                    .tenantId(tenantId)
                    .usuarioId(usuarioId)
                    .accion(accion)
                    .modulo(modulo)
                    .detalle(detalle)
                    .ipOrigen(ipOrigen)
                    .fechaHora(LocalDateTime.now())
                    .build();

            bitacoraAuditoriaRepository.save(bitacora);
            log.debug("Evento de auditoria registrado: [modulo={}] [accion={}] [tenantId={}]", modulo, accion, tenantId);
        } catch (Exception ex) {
            log.error("Fallo al registrar evento de auditoria [modulo={}] [accion={}]: {}", modulo, accion, ex.getMessage(), ex);
        }
    }

    /**
     * Extrae la dirección IP real del cliente considerando cabeceras de proxies inversos (ej. X-Forwarded-For).
     *
     * @param request petición HTTP del cliente
     * @return dirección IP origen resuelta
     */
    public static String extraerIpCliente(jakarta.servlet.http.HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        } else if (ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * Registra un evento de auditoría extrayendo automáticamente la dirección IP del HttpServletRequest.
     *
     * @param tenantId  identificador del tenant
     * @param usuarioId identificador del usuario
     * @param accion    código descriptivo de la acción
     * @param modulo    módulo del sistema afectado
     * @param detalle   información contextual o payload del evento
     * @param request   petición HTTP del cliente
     */
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarEventoConRequest(UUID tenantId, UUID usuarioId, String accion, String modulo, String detalle, jakarta.servlet.http.HttpServletRequest request) {
        registrarEvento(tenantId, usuarioId, accion, modulo, detalle, extraerIpCliente(request));
    }

    /**
     * Registra un evento de auditoría sin especificar dirección IP de origen.
     *
     * @param tenantId  identificador del tenant
     * @param usuarioId identificador del usuario
     * @param accion    código descriptivo de la acción
     * @param modulo    módulo del sistema afectado
     * @param detalle   información contextual o payload del evento
     */
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarEvento(UUID tenantId, UUID usuarioId, String accion, String modulo, String detalle) {
        registrarEvento(tenantId, usuarioId, accion, modulo, detalle, (String) null);
    }

    /**
     * Consulta paginada de eventos de auditoría para un tenant específico, ordenados cronológicamente descendente.
     * Si {@code tenantId} es nulo, devuelve el registro global (para eventos SuperAdmin).
     *
     * @param tenantId UUID del tenant a consultar
     * @param pageable configuración de paginación y ordenamiento
     * @return página con los DTOs de auditoría {@link BitacoraAuditoriaResponse}
     */
    @Transactional(readOnly = true)
    public Page<BitacoraAuditoriaResponse> listarPorTenant(UUID tenantId, Pageable pageable) {
        Page<BitacoraAuditoria> pagina;
        if (tenantId == null) {
            pagina = bitacoraAuditoriaRepository.findAllByOrderByFechaHoraDesc(pageable);
        } else {
            pagina = bitacoraAuditoriaRepository.findByTenantIdOrderByFechaHoraDesc(tenantId, pageable);
        }
        return pagina.map(BitacoraAuditoriaResponse::fromEntity);
    }
}
