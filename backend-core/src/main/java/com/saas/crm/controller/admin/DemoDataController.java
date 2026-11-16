package com.saas.crm.controller.admin;

import com.saas.crm.dto.demo.DemoDataResponse;
import com.saas.crm.service.demo.DemoDataGeneratorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controlador administrativo para la generación y limpieza en lote de datos demo.
 */
@RestController
@RequestMapping("/api/v1/admin/demo-data")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
public class DemoDataController {

    private final DemoDataGeneratorService demoDataGeneratorService;

    /**
     * Genera en lote datos de demostración masivos (~5,000 pedidos, clientes, leads).
     *
     * POST /api/v1/admin/demo-data/generar?pedidos=5000
     */
    @PostMapping("/generar")
    public ResponseEntity<DemoDataResponse> generarDatosDemo(
            @RequestParam(defaultValue = "5000") int pedidos) {

        log.info("Solicitud recibida para generar {} pedidos demo", pedidos);
        DemoDataResponse response = demoDataGeneratorService.generarDatosDemo(pedidos);
        return ResponseEntity.ok(response);
    }

    /**
     * Limpia y elimina todos los datos generados por el modo demo para el tenant.
     *
     * DELETE /api/v1/admin/demo-data/limpiar
     */
    @DeleteMapping("/limpiar")
    public ResponseEntity<Map<String, Object>> limpiarDatosDemo() {
        log.info("Solicitud recibida para limpiar datos demo del tenant");
        Map<String, Object> response = demoDataGeneratorService.limpiarDatosDemo();
        return ResponseEntity.ok(response);
    }
}

