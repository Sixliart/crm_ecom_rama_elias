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
     * Extrae el subdominio del header Host y obtiene el tenant correspondiente.
     *
     * <p>Ejemplos:
     * <ul>
     *   <li>mitienda.tudominio.com → mitienda</li>
     *   <li>localhost:4200 → null (no aplica)</li>
     *   <li>127.0.0.1:4200 → null (no aplica)</li>
     * </ul>
     *
     * @param host valor del header Host
     * @return tenant encontrado
     * @throws ResponseStatusException 404 si no existe o está inactivo
     */
    public Tenant obtenerTenantDesdeSubdominio(String host) {
        if (host == null || host.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Header Host es requerido");
        }

        // Extraer subdominio (primera parte antes del primer punto)
        String subdominio = extraerSubdominio(host);

        if (subdominio == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No se pudo extraer subdominio del host: " + host);
        }

        // Buscar tenant por subdominio
        return tenantRepository.findBySubdominio(subdominio)
                .filter(Tenant::getActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Tenant no encontrado o inactivo para subdominio: " + subdominio));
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
        if (hostSinPuerto.equals("localhost") || hostSinPuerto.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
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
