package com.saas.crm.service.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Servicio para interactuar con la API de Gemini (Google AI Studio).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class GeminiService {

    @Value("${gemini.api-key}")
    private String geminiApiKey;

    @Value("${gemini.model}")
    private String geminiModel;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Genera una respuesta usando Gemini con el contexto proporcionado.
     *
     * @param systemPrompt prompt del sistema con información del tenant
     * @param userMessage mensaje del usuario
     * @param historial lista de mensajes anteriores (rol, contenido)
     * @return respuesta generada por Gemini
     */
    public String generarRespuesta(String systemPrompt, String userMessage, List<Map<String, String>> historial) {
        String url = String.format(
                "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s",
                geminiModel,
                geminiApiKey
        );

        // Construir el payload para Gemini
        GeminiRequest request = construirRequest(systemPrompt, userMessage, historial);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<GeminiRequest> entity = new HttpEntity<>(request, headers);

        try {
            ResponseEntity<GeminiResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    GeminiResponse.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                return extraerTextoRespuesta(response.getBody());
            } else {
                log.error("Error en respuesta de Gemini: {}", response.getStatusCode());
                return "Lo siento, hubo un error al procesar tu mensaje. Por favor intenta nuevamente.";
            }
        } catch (Exception e) {
            log.error("Error llamando a Gemini API", e);
            return "Lo siento, hubo un error al procesar tu mensaje. Por favor intenta nuevamente.";
        }
    }

    /**
     * Construye el request para Gemini API.
     */
    private GeminiRequest construirRequest(String systemPrompt, String userMessage,
                                            List<Map<String, String>> historial) {
        GeminiRequest request = new GeminiRequest();

        // Configurar el system prompt como primera instrucción
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            Content systemInstruction = new Content();
            Part systemPart = new Part();
            systemPart.setText(systemPrompt);
            systemInstruction.setParts(List.of(systemPart));
            request.setSystemInstruction(systemInstruction);
        }

        // Construir el contenido con historial + mensaje actual
        List<Content> contents = new java.util.ArrayList<>();

        // Agregar historial
        if (historial != null) {
            for (Map<String, String> msg : historial) {
                Content content = new Content();
                Part part = new Part();
                part.setText(msg.get("contenido"));
                content.setParts(List.of(part));
                String rol = msg.get("rol");
                if ("assistant".equalsIgnoreCase(rol)) {
                    rol = "model";
                }
                content.setRole(rol); // "user" o "model"
                contents.add(content);
            }
        }

        // Agregar mensaje actual del usuario
        Content userContent = new Content();
        Part userPart = new Part();
        userPart.setText(userMessage);
        userContent.setParts(List.of(userPart));
        userContent.setRole("user");
        contents.add(userContent);

        request.setContents(contents);

        // Configuración de generación
        GenerationConfig config = new GenerationConfig();
        config.setTemperature(0.7);
        config.setMaxOutputTokens(1024);
        request.setGenerationConfig(config);

        return request;
    }

    /**
     * Extrae el texto de la respuesta de Gemini.
     */
    private String extraerTextoRespuesta(GeminiResponse response) {
        if (response.getCandidates() != null && !response.getCandidates().isEmpty()) {
            Candidate candidate = response.getCandidates().get(0);
            if (candidate.getContent() != null && candidate.getContent().getParts() != null && !candidate.getContent().getParts().isEmpty()) {
                return candidate.getContent().getParts().get(0).getText();
            }
        }
        return "No se pudo generar una respuesta.";
    }

    // Clases internas para mapear la respuesta de Gemini
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class GeminiRequest {
        private List<Content> contents;
        private Content systemInstruction;
        private GenerationConfig generationConfig;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Content {
        private List<Part> parts;
        private String role; // "user" o "model"
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Part {
        private String text;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class GenerationConfig {
        private Double temperature = 0.7;
        private Integer maxOutputTokens = 1024;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GeminiResponse {
        private List<Candidate> candidates;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Candidate {
        private Content content;
        private String finishReason;
    }
}
