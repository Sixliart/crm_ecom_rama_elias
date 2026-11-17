package com.saas.crm.controller.admin;

import com.saas.crm.dto.tema.ImagenUploadResponse;
import com.saas.crm.dto.tema.TiendaTemaResponse;
import com.saas.crm.dto.tema.TiendaTemaUpdateRequest;
import com.saas.crm.service.TiendaTemaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/tema")
@RequiredArgsConstructor
@Slf4j
public class TiendaTemaAdminController {

    private final TiendaTemaService tiendaTemaService;

    /**
     * GET /api/admin/tema
     * Obtiene la configuración del tema para el tenant autenticado.
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN_EMPRESA')")
    public ResponseEntity<TiendaTemaResponse> obtenerTema() {
        return ResponseEntity.ok(tiendaTemaService.obtenerTemaAdmin());
    }

    /**
     * PUT /api/admin/tema
     * Actualiza la configuración del tema del tenant autenticado.
     */
    @PutMapping
    @PreAuthorize("hasRole('ADMIN_EMPRESA')")
    public ResponseEntity<TiendaTemaResponse> actualizarTema(@Valid @RequestBody TiendaTemaUpdateRequest request) {
        return ResponseEntity.ok(tiendaTemaService.actualizarTemaAdmin(request));
    }

    /**
     * POST /api/admin/tema/logo
     * Sube el logo de la tienda para el tenant autenticado.
     */
    @PostMapping("/logo")
    @PreAuthorize("hasRole('ADMIN_EMPRESA')")
    public ResponseEntity<ImagenUploadResponse> subirLogo(@RequestParam("archivo") MultipartFile archivo) {
        return ResponseEntity.ok(tiendaTemaService.subirLogo(archivo));
    }

    /**
     * POST /api/admin/tema/banner
     * Sube el banner del hero para el tenant autenticado.
     */
    @PostMapping("/banner")
    @PreAuthorize("hasRole('ADMIN_EMPRESA')")
    public ResponseEntity<ImagenUploadResponse> subirBanner(@RequestParam("archivo") MultipartFile archivo) {
        return ResponseEntity.ok(tiendaTemaService.subirBanner(archivo));
    }
}

