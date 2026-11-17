package com.saas.crm.service.chatbot;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.chatbot.ConfiguracionChatbot;
import com.saas.crm.domain.entity.chatbot.FaqTenant;
import com.saas.crm.dto.chatbot.ConfiguracionChatbotCreateRequest;
import com.saas.crm.dto.chatbot.ConfiguracionChatbotResponse;
import com.saas.crm.dto.chatbot.FaqTenantCreateRequest;
import com.saas.crm.dto.chatbot.FaqTenantResponse;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.chatbot.ConfiguracionChatbotRepository;
import com.saas.crm.repository.chatbot.FaqTenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Servicio admin para configuración del chatbot por tenant.
 */
@Service
@RequiredArgsConstructor
public class ChatbotAdminService {

    private final ConfiguracionChatbotRepository configuracionChatbotRepository;
    private final FaqTenantRepository faqTenantRepository;
    private final TenantRepository tenantRepository;

    /**
     * Obtiene la configuración del chatbot del tenant.
     */
    public ConfiguracionChatbotResponse obtenerConfiguracion(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant no encontrado"));

        return configuracionChatbotRepository.findByTenant(tenant)
                .map(this::mapearConfiguracionResponse)
                .orElse(null);
    }

    /**
     * Crea o actualiza la configuración del chatbot.
     */
    @Transactional
    public ConfiguracionChatbotResponse guardarConfiguracion(UUID tenantId,
                                                              ConfiguracionChatbotCreateRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant no encontrado"));

        ConfiguracionChatbot config = configuracionChatbotRepository.findByTenant(tenant)
                .orElse(new ConfiguracionChatbot());

        config.setTenant(tenant);
        config.setMensajeBienvenida(request.mensajeBienvenida());
        config.setPoliticaEnvios(request.politicaEnvios());
        config.setPoliticaDevoluciones(request.politicaDevoluciones());
        config.setPoliticaPagos(request.politicaPagos());
        config.setHorarioAtencion(request.horarioAtencion());
        config.setActivo(request.activo());

        ConfiguracionChatbot guardada = configuracionChatbotRepository.save(config);
        return mapearConfiguracionResponse(guardada);
    }

    /**
     * Lista las FAQs del tenant.
     */
    public List<FaqTenantResponse> listarFaqs(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant no encontrado"));

        return faqTenantRepository.findByTenantAndActivoTrueOrderByOrdenAsc(tenant)
                .stream()
                .map(this::mapearFaqResponse)
                .toList();
    }

    /**
     * Crea una nueva FAQ.
     */
    @Transactional
    public FaqTenantResponse crearFaq(UUID tenantId, FaqTenantCreateRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant no encontrado"));

        FaqTenant faq = new FaqTenant();
        faq.setTenant(tenant);
        faq.setPregunta(request.pregunta());
        faq.setRespuesta(request.respuesta());
        faq.setOrden(request.orden());
        faq.setActivo(request.activo() != null ? request.activo() : true);

        FaqTenant guardada = faqTenantRepository.save(faq);
        return mapearFaqResponse(guardada);
    }

    /**
     * Actualiza una FAQ existente.
     */
    @Transactional
    public FaqTenantResponse actualizarFaq(UUID tenantId, UUID faqId, FaqTenantCreateRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant no encontrado"));

        FaqTenant faq = faqTenantRepository.findById(faqId)
                .orElseThrow(() -> new IllegalArgumentException("FAQ no encontrada"));

        // Validar que pertenezca al tenant
        if (!faq.getTenant().getId().equals(tenantId)) {
            throw new IllegalArgumentException("La FAQ no pertenece a este tenant");
        }

        faq.setPregunta(request.pregunta());
        faq.setRespuesta(request.respuesta());
        faq.setOrden(request.orden());
        if (request.activo() != null) {
            faq.setActivo(request.activo());
        }

        FaqTenant actualizada = faqTenantRepository.save(faq);
        return mapearFaqResponse(actualizada);
    }

    /**
     * Elimina una FAQ.
     */
    @Transactional
    public void eliminarFaq(UUID tenantId, UUID faqId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant no encontrado"));

        FaqTenant faq = faqTenantRepository.findById(faqId)
                .orElseThrow(() -> new IllegalArgumentException("FAQ no encontrada"));

        // Validar que pertenezca al tenant
        if (!faq.getTenant().getId().equals(tenantId)) {
            throw new IllegalArgumentException("La FAQ no pertenece a este tenant");
        }

        faqTenantRepository.delete(faq);
    }

    private ConfiguracionChatbotResponse mapearConfiguracionResponse(ConfiguracionChatbot config) {
        return new ConfiguracionChatbotResponse(
                config.getId(),
                config.getMensajeBienvenida(),
                config.getPoliticaEnvios(),
                config.getPoliticaDevoluciones(),
                config.getPoliticaPagos(),
                config.getHorarioAtencion(),
                config.getActivo()
        );
    }

    private FaqTenantResponse mapearFaqResponse(FaqTenant faq) {
        return new FaqTenantResponse(
                faq.getId(),
                faq.getPregunta(),
                faq.getRespuesta(),
                faq.getOrden(),
                faq.getActivo()
        );
    }
}
