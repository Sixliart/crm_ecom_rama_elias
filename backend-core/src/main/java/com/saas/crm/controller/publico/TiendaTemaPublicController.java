package com.saas.crm.controller.publico;

import com.saas.crm.dto.tema.TiendaTemaResponse;
import com.saas.crm.service.TiendaTemaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/tiendas")
@RequiredArgsConstructor
@Slf4j
public class TiendaTemaPublicController {

    private final TiendaTemaService tiendaTemaService;

    /**
     * GET /api/public/tiendas/{slug}/tema
     * Consulta pública del tema visual de una tienda según su slug.
     */
    @GetMapping("/{slug}/tema")
    public ResponseEntity<TiendaTemaResponse> obtenerTemaPorSlug(@PathVariable String slug) {
        log.info("Consulta pública de tema para tienda: {}", slug);
        return ResponseEntity.ok(tiendaTemaService.obtenerTemaPorSlug(slug));
    }
}

