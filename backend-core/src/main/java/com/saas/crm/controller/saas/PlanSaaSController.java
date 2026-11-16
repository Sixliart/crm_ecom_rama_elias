package com.saas.crm.controller.saas;

import com.saas.crm.dto.saas.PlanSaaSDTO;
import com.saas.crm.dto.saas.PlanSaaSSaveRequest;
import com.saas.crm.service.PlanSaaSService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para el catálogo y CRUD administrativo de planes SaaS.
 * Base URL: {@code /api/v1/planes}
 */
@RestController
@RequestMapping("/api/v1/planes")
@RequiredArgsConstructor
public class PlanSaaSController {

    private final PlanSaaSService planSaaSService;

    /**
     * GET /api/v1/planes
     * <p>Retorna la lista de planes SaaS. Si se indica ?todos=true retorna todos; por defecto activos.</p>
     */
    @GetMapping
    public ResponseEntity<List<PlanSaaSDTO>> listarPlanes(@RequestParam(required = false, defaultValue = "false") boolean todos) {
        if (todos) {
            return ResponseEntity.ok(planSaaSService.listarPlanes());
        }
        return ResponseEntity.ok(planSaaSService.listarPlanesActivos());
    }

    /**
     * POST /api/v1/planes
     * <p>Crea un nuevo plan comercial SaaS. Requiere rol SUPER_ADMIN.</p>
     */
    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<PlanSaaSDTO> crearPlan(@Valid @RequestBody PlanSaaSSaveRequest request) {
        PlanSaaSDTO nuevo = planSaaSService.crearPlan(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(nuevo);
    }

    /**
     * PUT /api/v1/planes/{id}
     * <p>Actualiza un plan y sus límites. Requiere rol SUPER_ADMIN.</p>
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<PlanSaaSDTO> actualizarPlan(
            @PathVariable Integer id,
            @Valid @RequestBody PlanSaaSSaveRequest request) {
        return ResponseEntity.ok(planSaaSService.actualizarPlan(id, request));
    }

    /**
     * PATCH /api/v1/planes/{id}/toggle-activo
     * <p>Alterna el estado activo de un plan comercial. Requiere rol SUPER_ADMIN.</p>
     */
    @PatchMapping("/{id}/toggle-activo")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<PlanSaaSDTO> toggleActivo(@PathVariable Integer id) {
        return ResponseEntity.ok(planSaaSService.toggleActivo(id));
    }

    /**
     * DELETE /api/v1/planes/{id}
     * <p>Elimina o desactiva lógicamente un plan SaaS. Requiere rol SUPER_ADMIN.</p>
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> eliminarPlan(@PathVariable Integer id) {
        planSaaSService.eliminarPlan(id);
        return ResponseEntity.noContent().build();
    }
}
