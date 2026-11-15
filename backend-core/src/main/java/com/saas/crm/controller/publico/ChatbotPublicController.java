package com.saas.crm.controller.publico;

import com.saas.crm.dto.chatbot.ChatRequest;
import com.saas.crm.dto.chatbot.ChatResponse;
import com.saas.crm.service.chatbot.ChatbotService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador público para el chatbot.
 * No requiere autenticación. Identifica el tenant por subdominio del header Host.
 */
@RestController
@RequestMapping("/api/v1/public/chatbot")
@RequiredArgsConstructor
public class ChatbotPublicController {

    private final ChatbotService chatbotService;

    /**
     * POST /api/v1/public/chatbot/chat
     * Procesa un mensaje del cliente y genera una respuesta.
     *
     * @param request solicitud con mensaje y conversation_id opcional
     * @param httpRequest request HTTP para obtener header Host
     * @return respuesta del chatbot con conversation_id
     */
    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(
            @Valid @RequestBody ChatRequest request,
            HttpServletRequest httpRequest) {

        // Extraer subdominio del header Host
        String host = httpRequest.getHeader("Host");
        String subdominio = extraerSubdominio(host);

        // Procesar mensaje
        ChatResponse response = chatbotService.procesarMensaje(subdominio, request, httpRequest);

        return ResponseEntity.ok(response);
    }

    /**
     * Extrae el subdominio del header Host.
     */
    private String extraerSubdominio(String host) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Header Host es requerido");
        }

        // Eliminar puerto si existe
        String hostSinPuerto = host.split(":")[0];

        // Extraer primera parte antes del primer punto
        String[] partes = hostSinPuerto.split("\\.");
        if (partes.length >= 2) {
            return partes[0];
        }

        throw new IllegalArgumentException("No se pudo extraer subdominio del host: " + host);
    }
}
