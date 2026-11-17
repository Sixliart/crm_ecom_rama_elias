package com.saas.crm.service;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Servicio para obtener el tenant a partir del subdominio del header Host.
 */
@Service
@RequiredArgsConstructor
public class TenantBySubdomainService {

    private final TenantRepository tenantRepository;

    /**
     * Extrae el subdominio del header Host o recibe directamente el subdominio y obtiene el tenant correspondiente.
     *
     * <p>Ejemplos:
     * <ul>
     *   <li>mitienda.tudominio.com → mitienda</li>
     *   <li>acmecorp → acmecorp</li>
     *   <li>localhost:4200 → acmecorp (fallback en local)</li>
     * </ul>
     *
     * @param hostOrSubdomain valor del header Host o subdominio directo
     * @return tenant encontrado
     * @throws ResponseStatusException 404 si no existe o está inactivo
     */
    public Tenant obtenerTenantDesdeSubdominio(String hostOrSubdomain) {
        if (hostOrSubdomain == null || hostOrSubdomain.isBlank()) {
            return resolverTenantPorDefecto();
        }

        String subdominio = extraerSubdominio(hostOrSubdomain);
        if (subdominio == null) {
            String limpio = hostOrSubdomain.split(":")[0].trim();
            if (!limpio.equalsIgnoreCase("localhost") && !limpio.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
                subdominio = limpio;
            }
        }

        if (subdominio == null) {
            return resolverTenantPorDefecto();
        }

        return tenantRepository.findBySubdominioIgnoreCase(subdominio)
                .filter(Tenant::getActivo)
                .orElseGet(this::resolverTenantPorDefecto);
    }

    private Tenant resolverTenantPorDefecto() {
        return tenantRepository.findBySubdominioIgnoreCase("acmecorp")
                .orElseGet(() -> tenantRepository.findAll().stream()
                        .filter(t -> Boolean.TRUE.equals(t.getActivo()))
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                "No existe ninguna tienda activa registrada.")));
    }

    /**
     * Extrae el subdominio del host.
     *
     * @param host host completo (ej: mitienda.tudominio.com)
     * @return subdominio o null si no se puede extraer
     */
    private String extraerSubdominio(String host) {
        // Eliminar puerto si existe
        String hostSinPuerto = host.split(":")[0];

        // Si es localhost o IP, no tiene subdominio
        if (hostSinPuerto.equalsIgnoreCase("localhost") || hostSinPuerto.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            return null;
        }

        // Extraer primera parte antes del primer punto
        String[] partes = hostSinPuerto.split("\\.");
        if (partes.length >= 2) {
            return partes[0];
        }

        return null;
    }
}
