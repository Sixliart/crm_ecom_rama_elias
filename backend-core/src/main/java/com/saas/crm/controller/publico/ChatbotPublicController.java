package com.saas.crm.controller.publico;

import com.saas.crm.dto.chatbot.ChatRequest;
import com.saas.crm.dto.chatbot.ChatResponse;
import com.saas.crm.service.chatbot.ChatbotService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador público para el chatbot.
 * No requiere autenticación. Identifica el tenant por subdominio del header Host,
 * header X-Tenant-Subdomain o parámetro subdominio.
 */
@RestController
@RequestMapping("/api/v1/public/chatbot")
@RequiredArgsConstructor
@Slf4j
public class ChatbotPublicController {

    private final ChatbotService chatbotService;

    /**
     * POST /api/v1/public/chatbot/chat
     * Procesa un mensaje del cliente y genera una respuesta.
     *
     * @param request solicitud con mensaje y conversation_id opcional
     * @param httpRequest request HTTP para obtener headers
     * @return respuesta del chatbot con conversation_id
     */
    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(
            @RequestHeader(value = "X-Tenant-Subdomain", required = false) String subdominioHeader,
            @RequestParam(value = "subdominio", required = false) String subdominioParam,
            @Valid @RequestBody ChatRequest request,
            HttpServletRequest httpRequest) {

        String subdominio = resolverSubdominio(subdominioHeader, subdominioParam, httpRequest);

        // Procesar mensaje
        ChatResponse response = chatbotService.procesarMensaje(subdominio, request, httpRequest);

        return ResponseEntity.ok(response);
    }

    /**
     * Resuelve el subdominio a partir del header personalizado, parámetro o Host.
     */
    private String resolverSubdominio(String subdominioHeader, String subdominioParam, HttpServletRequest request) {
        if (subdominioHeader != null && !subdominioHeader.isBlank()) {
            return subdominioHeader.trim();
        }
        if (subdominioParam != null && !subdominioParam.isBlank()) {
            return subdominioParam.trim();
        }

        String host = request.getHeader("Host");
        if (host != null && !host.isBlank()) {
            String hostSinPuerto = host.split(":")[0];
            String[] partes = hostSinPuerto.split("\\.");
            if (partes.length >= 2 && !hostSinPuerto.equalsIgnoreCase("localhost") && !hostSinPuerto.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
                return partes[0];
            }
        }

        return "acmecorp";
    }
}
