package com.saas.crm.service.ai;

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
        Content systemInstruction = new Content();
        Part systemPart = new Part();
        systemPart.text = systemPrompt;
        systemInstruction.parts = List.of(systemPart);
        request.systemInstruction = systemInstruction;

        // Construir el contenido con historial + mensaje actual
        List<Content> contents = new java.util.ArrayList<>();

        // Agregar historial
        for (Map<String, String> msg : historial) {
            Content content = new Content();
            Part part = new Part();
            part.text = msg.get("contenido");
            content.parts = List.of(part);
            content.role = msg.get("rol"); // "user" o "model"
            contents.add(content);
        }

        // Agregar mensaje actual del usuario
        Content userContent = new Content();
        Part userPart = new Part();
        userPart.text = userMessage;
        userContent.parts = List.of(userPart);
        userContent.role = "user";
        contents.add(userContent);

        request.contents = contents;

        // Configuración de generación
        GenerationConfig config = new GenerationConfig();
        config.temperature = 0.7;
        config.maxOutputTokens = 1024;
        request.generationConfig = config;

        return request;
    }

    /**
     * Extrae el texto de la respuesta de Gemini.
     */
    private String extraerTextoRespuesta(GeminiResponse response) {
        if (response.candidates != null && !response.candidates.isEmpty()) {
            Candidate candidate = response.candidates.get(0);
            if (candidate.content != null && candidate.content.parts != null && !candidate.content.parts.isEmpty()) {
                return candidate.content.parts.get(0).text;
            }
        }
        return "No se pudo generar una respuesta.";
    }

    // Clases internas para mapear la respuesta de Gemini
    private static class GeminiRequest {
        List<Content> contents;
        Content systemInstruction;
        GenerationConfig generationConfig;
    }

    private static class Content {
        List<Part> parts;
        String role; // "user" o "model"
    }

    private static class Part {
        String text;
    }

    private static class GenerationConfig {
        Double temperature = 0.7;
        Integer maxOutputTokens = 1024;
    }

    private static class GeminiResponse {
        List<Candidate> candidates;
    }

    private static class Candidate {
        Content content;
        String finishReason;
    }
}
