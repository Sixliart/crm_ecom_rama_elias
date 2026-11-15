package com.saas.crm.service.chatbot;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.VarianteProducto;
import com.saas.crm.domain.entity.chatbot.*;
import com.saas.crm.dto.chatbot.ChatRequest;
import com.saas.crm.dto.chatbot.ChatResponse;
import com.saas.crm.repository.ProductoRepository;
import com.saas.crm.repository.VarianteProductoRepository;
import com.saas.crm.repository.chatbot.*;
import com.saas.crm.service.TenantBySubdomainService;
import com.saas.crm.service.ai.GeminiService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Servicio principal del chatbot con RAG simple.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ChatbotService {

    private final TenantBySubdomainService tenantBySubdomainService;
    private final ConfiguracionChatbotRepository configuracionChatbotRepository;
    private final FaqTenantRepository faqTenantRepository;
    private final ConversacionChatbotRepository conversacionChatbotRepository;
    private final MensajeChatbotRepository mensajeChatbotRepository;
    private final ProductoRepository productoRepository;
    private final VarianteProductoRepository varianteProductoRepository;
    private final GeminiService geminiService;

    /**
     * Procesa un mensaje del cliente y genera una respuesta usando RAG.
     *
     * @param subdominio subdominio del tenant
     * @param request solicitud de chat
     * @param httpRequest request HTTP para obtener IP y User-Agent
     * @return respuesta del chatbot
     */
    @Transactional
    public ChatResponse procesarMensaje(String subdominio, ChatRequest request, HttpServletRequest httpRequest) {
        // 1. Obtener tenant desde subdominio
        Tenant tenant = tenantBySubdomainService.obtenerTenantDesdeSubdominio(subdominio);

        // 2. Obtener o crear conversación
        ConversacionChatbot conversacion = obtenerOCrearConversacion(tenant, request.conversationId(), httpRequest);

        // 3. Guardar mensaje del usuario
        guardarMensaje(conversacion, "user", request.message());

        // 4. Consultar información del tenant para RAG
        String contextoRag = construirContextoRag(tenant);

        // 5. Obtener historial de mensajes (últimos 5)
        List<Map<String, String>> historial = obtenerHistorialMensajes(conversacion, 5);

        // 6. Generar respuesta con Gemini
        String systemPrompt = construirSystemPrompt(tenant, contextoRag);
        String respuesta = geminiService.generarRespuesta(systemPrompt, request.message(), historial);

        // 7. Guardar respuesta del asistente
        guardarMensaje(conversacion, "assistant", respuesta);

        return new ChatResponse(respuesta, conversacion.getConversationId());
    }

    /**
     * Obtiene una conversación existente o crea una nueva.
     */
    private ConversacionChatbot obtenerOCrearConversacion(Tenant tenant, UUID conversationId,
                                                          HttpServletRequest httpRequest) {
        if (conversationId != null) {
            // Buscar conversación existente y validar que pertenezca al tenant
            return conversacionChatbotRepository.findByConversationId(conversationId)
                    .filter(c -> c.getTenant().getId().equals(tenant.getId()))
                    .orElseThrow(() -> new IllegalArgumentException("Conversación no encontrada o inválida"));
        } else {
            // Crear nueva conversación
            ConversacionChatbot nuevaConversacion = new ConversacionChatbot();
            nuevaConversacion.setTenant(tenant);
            nuevaConversacion.setConversationId(UUID.randomUUID());
            nuevaConversacion.setIpCliente(obtenerIpCliente(httpRequest));
            nuevaConversacion.setUserAgent(httpRequest.getHeader("User-Agent"));
            return conversacionChatbotRepository.save(nuevaConversacion);
        }
    }

    /**
     * Guarda un mensaje en la conversación.
     */
    private void guardarMensaje(ConversacionChatbot conversacion, String rol, String contenido) {
        MensajeChatbot mensaje = new MensajeChatbot();
        mensaje.setConversacion(conversacion);
        mensaje.setRol(rol);
        mensaje.setContenido(contenido);
        mensajeChatbotRepository.save(mensaje);
    }

    /**
     * Construye el contexto RAG con información del tenant.
     */
    private String construirContextoRag(Tenant tenant) {
        StringBuilder contexto = new StringBuilder();

        // Configuración del chatbot
        configuracionChatbotRepository.findByTenant(tenant).ifPresent(config -> {
            if (config.getPoliticaEnvios() != null) {
                contexto.append("\nPOLÍTICA DE ENVIOS:\n").append(config.getPoliticaEnvios()).append("\n");
            }
            if (config.getPoliticaDevoluciones() != null) {
                contexto.append("\nPOLÍTICA DE DEVOLUCIONES:\n").append(config.getPoliticaDevoluciones()).append("\n");
            }
            if (config.getPoliticaPagos() != null) {
                contexto.append("\nPOLÍTICA DE PAGOS:\n").append(config.getPoliticaPagos()).append("\n");
            }
            if (config.getHorarioAtencion() != null) {
                contexto.append("\nHORARIO DE ATENCIÓN:\n").append(config.getHorarioAtencion()).append("\n");
            }
        });

        // FAQs del tenant
        List<FaqTenant> faqs = faqTenantRepository.findByTenantAndActivoTrueOrderByOrdenAsc(tenant);
        if (!faqs.isEmpty()) {
            contexto.append("\nPREGUNTAS FRECUENTES:\n");
            for (FaqTenant faq : faqs) {
                contexto.append("P: ").append(faq.getPregunta()).append("\n");
                contexto.append("R: ").append(faq.getRespuesta()).append("\n\n");
            }
        }

        // Productos del tenant (limitados a 20 para no saturar el contexto)
        List<com.saas.crm.domain.entity.Producto> productos =
                productoRepository.findByTenantIdOrderByCreatedAtDesc(tenant.getId()).stream()
                        .limit(20)
                        .toList();

        if (!productos.isEmpty()) {
            contexto.append("\nPRODUCTOS DISPONIBLES:\n");
            for (com.saas.crm.domain.entity.Producto producto : productos) {
                contexto.append("- ").append(producto.getNombre());
                if (producto.getDescripcion() != null) {
                    contexto.append(": ").append(producto.getDescripcion());
                }

                // Agregar variantes con precios
                List<VarianteProducto> variantes = varianteProductoRepository.findByProductoIdAndTenantId(
                        producto.getId(), tenant.getId());
                if (!variantes.isEmpty()) {
                    contexto.append(" (Variantes: ");
                    for (int i = 0; i < variantes.size(); i++) {
                        VarianteProducto v = variantes.get(i);
                        contexto.append(v.getNombreVariante()).append(" - $").append(v.getPrecio());
                        if (i < variantes.size() - 1) {
                            contexto.append(", ");
                        }
                    }
                    contexto.append(")");
                }
                contexto.append("\n");
            }
        }

        return contexto.toString();
    }

    /**
     * Construye el system prompt para Gemini.
     */
    private String construirSystemPrompt(Tenant tenant, String contextoRag) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("Eres un asistente virtual de la tienda \"").append(tenant.getNombreComercial()).append("\".\n");
        prompt.append("Tu tono debe ser formal pero amistoso.\n");
        prompt.append("SOLO puedes responder usando la información proporcionada a continuación.\n");
        prompt.append("Si la respuesta no está en la información proporcionada, indica claramente que no tienes esa información.\n");
        prompt.append("No inventes información ni hables de productos o políticas que no estén listados.\n");
        prompt.append("No des consejos generales, mantén tus respuestas específicas a esta tienda.\n\n");
        prompt.append("INFORMACIÓN DE LA TIENDA:\n");
        prompt.append(contextoRag);

        return prompt.toString();
    }

    /**
     * Obtiene el historial de mensajes de una conversación.
     */
    private List<Map<String, String>> obtenerHistorialMensajes(ConversacionChatbot conversacion, int limite) {
        List<MensajeChatbot> mensajes = mensajeChatbotRepository
                .findByConversacionOrderByCreatedAtDesc(conversacion)
                .stream()
                .limit(limite)
                .toList();

        // Invertir para tener orden cronológico (más antiguo primero)
        List<Map<String, String>> historial = new ArrayList<>();
        for (int i = mensajes.size() - 1; i >= 0; i--) {
            MensajeChatbot msg = mensajes.get(i);
            Map<String, String> mapa = new HashMap<>();
            mapa.put("rol", msg.getRol());
            mapa.put("contenido", msg.getContenido());
            historial.add(mapa);
        }

        return historial;
    }

    /**
     * Obtiene la IP del cliente desde el request.
     */
    private String obtenerIpCliente(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty()) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty()) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
