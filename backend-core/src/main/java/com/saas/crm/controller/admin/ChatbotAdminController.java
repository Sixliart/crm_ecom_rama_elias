package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.chatbot.ConfiguracionChatbotCreateRequest;
import com.saas.crm.dto.chatbot.ConfiguracionChatbotResponse;
import com.saas.crm.dto.chatbot.FaqTenantCreateRequest;
import com.saas.crm.dto.chatbot.FaqTenantResponse;
import com.saas.crm.service.chatbot.ChatbotAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controlador admin para configuración del chatbot.
 * Solo accesible por ADMIN_EMPRESA.
 */
@RestController
@RequestMapping("/api/v1/admin/chatbot")
@PreAuthorize("hasRole('ADMIN_EMPRESA')")
@RequiredArgsConstructor
public class ChatbotAdminController {

    private final ChatbotAdminService chatbotAdminService;

    /**
     * GET /api/v1/admin/chatbot/config
     * Obtiene la configuración del chatbot del tenant.
     */
    @GetMapping("/config")
    public ResponseEntity<ConfiguracionChatbotResponse> obtenerConfiguracion(
            @AuthenticationPrincipal Usuario usuarioAuth) {
        ConfiguracionChatbotResponse config = chatbotAdminService.obtenerConfiguracion(
                usuarioAuth.getTenant().getId());
        return ResponseEntity.ok(config);
    }

    /**
     * PUT /api/v1/admin/chatbot/config
     * Crea o actualiza la configuración del chatbot.
     */
    @PutMapping("/config")
    public ResponseEntity<ConfiguracionChatbotResponse> guardarConfiguracion(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @Valid @RequestBody ConfiguracionChatbotCreateRequest request) {
        ConfiguracionChatbotResponse config = chatbotAdminService.guardarConfiguracion(
                usuarioAuth.getTenant().getId(), request);
        return ResponseEntity.ok(config);
    }

    /**
     * GET /api/v1/admin/chatbot/faqs
     * Lista las FAQs del tenant.
     */
    @GetMapping("/faqs")
    public ResponseEntity<List<FaqTenantResponse>> listarFaqs(
            @AuthenticationPrincipal Usuario usuarioAuth) {
        List<FaqTenantResponse> faqs = chatbotAdminService.listarFaqs(usuarioAuth.getTenant().getId());
        return ResponseEntity.ok(faqs);
    }

    /**
     * POST /api/v1/admin/chatbot/faqs
     * Crea una nueva FAQ.
     */
    @PostMapping("/faqs")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<FaqTenantResponse> crearFaq(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @Valid @RequestBody FaqTenantCreateRequest request) {
        FaqTenantResponse faq = chatbotAdminService.crearFaq(usuarioAuth.getTenant().getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(faq);
    }

    /**
     * PUT /api/v1/admin/chatbot/faqs/{id}
     * Actualiza una FAQ existente.
     */
    @PutMapping("/faqs/{id}")
    public ResponseEntity<FaqTenantResponse> actualizarFaq(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @Valid @RequestBody FaqTenantCreateRequest request) {
        FaqTenantResponse faq = chatbotAdminService.actualizarFaq(usuarioAuth.getTenant().getId(), id, request);
        return ResponseEntity.ok(faq);
    }

    /**
     * DELETE /api/v1/admin/chatbot/faqs/{id}
     * Elimina una FAQ.
     */
    @DeleteMapping("/faqs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarFaq(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id) {
        chatbotAdminService.eliminarFaq(usuarioAuth.getTenant().getId(), id);
    }
}
