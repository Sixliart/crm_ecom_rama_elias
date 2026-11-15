package com.saas.crm.controller.admin;

import com.saas.crm.service.AuditoriaService;

/**
 * Controlador de Bitácora del sistema (alias de compatibilidad con {@link AuditoriaController}).
 * Estrictamente inmutable y de solo lectura: únicamente expone endpoints GET
 * y carece deliberadamente de métodos PUT, PATCH o DELETE.
 */
public class BitacoraController extends AuditoriaController {

    public BitacoraController(AuditoriaService auditoriaService) {
        super(auditoriaService);
    }
}

