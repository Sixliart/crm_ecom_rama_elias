package com.saas.crm.service.onboarding;

import com.saas.crm.domain.entity.PagoSuscripcionSaaS;
import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.onboarding.OnboardingRequest;
import com.saas.crm.dto.onboarding.OnboardingResponse;
import com.saas.crm.dto.payment.PaymentRequest;
import com.saas.crm.dto.payment.PaymentResult;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ConflictException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.PagoSuscripcionSaaSRepository;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.RolRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.audit.Auditable;
import com.saas.crm.service.payment.PaymentGatewayService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.crm.domain.entity.SesionPagoQR;
import com.saas.crm.dto.onboarding.EstadoPagoQRResponse;
import com.saas.crm.dto.onboarding.IniciarPagoQRRequest;
import com.saas.crm.dto.onboarding.IniciarPagoQRResponse;
import com.saas.crm.repository.SesionPagoQRRepository;
import com.saas.crm.service.email.EmailVerificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Servicio de negocio que orquesta el registro self-service de una nueva
 * empresa inquilina (tenant) en la plataforma SaaS.
 * La transaccion es atomica: cualquier fallo revierte todo el proceso.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OnboardingService {

    private static final String ROL_ADMIN_EMPRESA = "ROLE_ADMIN_EMPRESA";

    private final TenantRepository              tenantRepository;
    private final UsuarioRepository             usuarioRepository;
    private final PlanSaaSRepository            planSaaSRepository;
    private final RolRepository                 rolRepository;
    private final PagoSuscripcionSaaSRepository pagoRepository;
    private final PaymentGatewayService         paymentGatewayService;
    private final PasswordEncoder               passwordEncoder;
    private final SesionPagoQRRepository        sesionPagoQRRepository;
    private final ObjectMapper                  objectMapper;
    private final EmailVerificationService      emailVerificationService;

    /**
     * Registra una nueva empresa, su administrador inicial y persiste el cobro
     * de la suscripcion en una unica transaccion atomica.
     */
    @Auditable(modulo = "AUTH", accion = "REGISTRO_TENANT", descripcion = "Registro de empresa SaaS y administrador inicial")
    @Transactional
    public OnboardingResponse registrarEmpresaYAdmin(OnboardingRequest request) {
        log.info("[Onboarding] Inicio registro | subdominio={} email={}", request.subdominio(), request.adminEmail());

        // 1. Unicidad del subdominio
        String subdominioNormalizado = request.subdominio().toLowerCase().trim();
        if (tenantRepository.existsBySubdominio(subdominioNormalizado)) {
            throw new ConflictException("El subdominio ya se encuentra en uso: " + subdominioNormalizado);
        }

        // 2. Unicidad global del email
        String emailNormalizado = request.adminEmail().toLowerCase().trim();
        if (usuarioRepository.existsByEmail(emailNormalizado)) {
            throw new ConflictException("El correo electronico ya esta registrado: " + emailNormalizado);
        }

        // 3. Cargar plan SaaS activo
        PlanSaaS plan = planSaaSRepository.findById(request.planSaaSId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Plan SaaS no encontrado con ID: " + request.planSaaSId()));
        if (!Boolean.TRUE.equals(plan.getActivo())) {
            throw new BadRequestException("El plan seleccionado no esta disponible actualmente.");
        }

        // 4. Procesar pago (Strategy Pattern)
        PaymentRequest paymentRequest = new PaymentRequest(
                request.metodoPago(),
                plan.getPrecioMensual(),
                request.numeroTarjeta(),
                request.titular(),
                request.expiracion(),
                request.cvv(),
                null
        );
        PaymentResult paymentResult = paymentGatewayService.procesarPagoSuscripcion(paymentRequest);
        if (!paymentResult.exitoso()) {
            throw new BadRequestException("El pago no pudo ser procesado: " + paymentResult.mensaje());
        }

        // 5. Crear y persistir Tenant
        LocalDateTime ahora = LocalDateTime.now();
        Tenant tenant = new Tenant();
        tenant.setNombreComercial(request.nombreComercial());
        tenant.setSubdominio(subdominioNormalizado);
        tenant.setPlanSaaS(plan);
        tenant.setEstadoSuscripcion("ACTIVO");
        tenant.setActivo(true);
        tenant.setFechaVencimientoPlan(ahora.plusDays(30));
        tenant.setCreatedAt(ahora);
        tenant = tenantRepository.save(tenant);
        log.info("[Onboarding] Tenant creado | id={}", tenant.getId());

        // 6. Resolver rol ROLE_ADMIN_EMPRESA
        Rol rolAdmin = rolRepository.findByNombre(ROL_ADMIN_EMPRESA)
                .orElseThrow(() -> new ResourceNotFoundException("Rol no encontrado: " + ROL_ADMIN_EMPRESA));

        // 7. Crear y persistir Usuario administrador (ya verificado previamente antes del pago)
        Usuario admin = new Usuario();
        admin.setTenant(tenant);
        admin.setRol(rolAdmin);
        admin.setNombreCompleto(request.adminNombreCompleto());
        admin.setEmail(emailNormalizado);
        admin.setPasswordHash(passwordEncoder.encode(request.adminPassword()));
        admin.setTipoUsuario("OPERADOR_INTERNO");
        admin.setActivo(true);
        admin.setEmailVerificado(true);
        admin.setCreatedAt(ahora);
        admin = usuarioRepository.save(admin);
        log.info("[Onboarding] Usuario admin creado y verificado | email={}", emailNormalizado);

        // 8. Registrar auditoria de pago
        PagoSuscripcionSaaS pago = new PagoSuscripcionSaaS();
        pago.setTenant(tenant);
        pago.setPlanSaaS(plan);
        pago.setMonto(plan.getPrecioMensual());
        pago.setMetodoPago(request.metodoPago().toUpperCase());
        pago.setTransaccionId(paymentResult.transaccionId());
        pago.setEstado("APROBADO");
        pagoRepository.save(pago);
        log.info("[Onboarding] Pago registrado | transaccionId={}", paymentResult.transaccionId());

        // 9. Respuesta de exito
        return new OnboardingResponse(
                tenant.getId(),
                tenant.getNombreComercial(),
                tenant.getSubdominio(),
                emailNormalizado,
                plan.getNombre(),
                tenant.getEstadoSuscripcion(),
                paymentResult.transaccionId(),
                tenant.getFechaVencimientoPlan(),
                "¡Empresa y suscripción creadas con éxito! Tu correo fue verificado y tu acceso está listo."
        );
    }

    /**
     * Inicia una sesión asíncrona de pago con código QR para el Onboarding público.
     * Genera la sesión con expiración de 10 minutos y contraseña cifrada con BCrypt.
     */
    @Transactional
    public IniciarPagoQRResponse iniciarSesionPagoQR(IniciarPagoQRRequest request) {
        log.info("[OnboardingQR] Iniciando sesión QR | subdominio={} email={}", request.subdominio(), request.adminEmail());

        // 1. Valida unicidad de subdominio y correo (409 Conflict si ya existen)
        String subdominioNormalizado = request.subdominio().toLowerCase().trim();
        if (tenantRepository.existsBySubdominio(subdominioNormalizado)) {
            throw new ConflictException("El subdominio ya se encuentra en uso: " + subdominioNormalizado);
        }

        String emailNormalizado = request.adminEmail().toLowerCase().trim();
        if (usuarioRepository.existsByEmail(emailNormalizado)) {
            throw new ConflictException("El correo electronico ya esta registrado: " + emailNormalizado);
        }

        // 2. Valida plan SaaS activo (404 si no existe, 400 si está inactivo)
        PlanSaaS plan = planSaaSRepository.findById(request.planSaaSId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Plan SaaS no encontrado con ID: " + request.planSaaSId()));
        if (!Boolean.TRUE.equals(plan.getActivo())) {
            throw new BadRequestException("El plan seleccionado no esta disponible actualmente.");
        }

        // 3. Guarda la entidad SesionPagoQR en estado "PENDIENTE" con fechaExpiracion = now().plusMinutes(10)
        LocalDateTime ahora = LocalDateTime.now();
        SesionPagoQR sesion = new SesionPagoQR();
        sesion.setSubdominio(subdominioNormalizado);
        sesion.setNombreComercial(request.nombreComercial().trim());
        sesion.setPlanSaaSId(plan.getId());
        sesion.setAdminNombreCompleto(request.adminNombreCompleto().trim());
        sesion.setAdminEmail(emailNormalizado);
        sesion.setAdminPasswordHash(passwordEncoder.encode(request.adminPassword()));
        sesion.setMonto(plan.getPrecioMensual());
        sesion.setEstado("PENDIENTE");
        sesion.setFechaExpiracion(ahora.plusMinutes(10));
        sesion.setCreatedAt(ahora);

        sesion = sesionPagoQRRepository.save(sesion);
        log.info("[OnboardingQR] Sesión QR persistida | txId={} expira={}", sesion.getId(), sesion.getFechaExpiracion());

        // 4. Genera qrPayload: String con formato JSON hacia la vista o endpoint de confirmación móvil
        String qrPayload;
        try {
            Map<String, Object> payloadMap = Map.of(
                    "transaccionId", sesion.getId().toString(),
                    "monto", sesion.getMonto(),
                    "plan", plan.getNombre(),
                    "subdominio", subdominioNormalizado,
                    "confirmUrl", "/api/v1/public/onboarding/qr-confirmar-movil/" + sesion.getId(),
                    "expira", sesion.getFechaExpiracion().toString()
            );
            qrPayload = objectMapper.writeValueAsString(payloadMap);
        } catch (Exception ex) {
            qrPayload = String.format(
                    "{\"transaccionId\":\"%s\",\"monto\":%s,\"plan\":\"%s\",\"subdominio\":\"%s\",\"confirmUrl\":\"/api/v1/public/onboarding/qr-confirmar-movil/%s\"}",
                    sesion.getId(), sesion.getMonto(), plan.getNombre(), subdominioNormalizado, sesion.getId()
            );
        }

        // 5. Retorna IniciarPagoQRResponse
        return new IniciarPagoQRResponse(
                sesion.getId(),
                sesion.getMonto(),
                plan.getNombre(),
                sesion.getFechaExpiracion(),
                qrPayload
        );
    }

    /**
     * Consulta el estado actual de la sesión de pago QR (soporte para polling continuo de la computadora).
     */
    @Transactional(readOnly = true)
    public EstadoPagoQRResponse verificarEstadoPagoQR(UUID transaccionId) {
        log.debug("[OnboardingQR] Verificando estado sesión QR | txId={}", transaccionId);

        // 1. Busca la sesión (404 si no existe)
        SesionPagoQR sesion = sesionPagoQRRepository.findById(transaccionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sesión de pago QR no encontrada con ID: " + transaccionId));

        // 2. Si está "APROBADO", retorna los datos completos del tenant recién creado
        if ("APROBADO".equals(sesion.getEstado())) {
            OnboardingResponse onboardingResponse = null;
            if (sesion.getTenantCreadoId() != null) {
                Tenant tenant = tenantRepository.findById(sesion.getTenantCreadoId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Tenant asociado a la sesión QR no encontrado: " + sesion.getTenantCreadoId()));
                onboardingResponse = new OnboardingResponse(
                        tenant.getId(),
                        tenant.getNombreComercial(),
                        tenant.getSubdominio(),
                        sesion.getAdminEmail(),
                        tenant.getPlanSaaS() != null ? tenant.getPlanSaaS().getNombre() : "Plan SaaS",
                        tenant.getEstadoSuscripcion(),
                        transaccionId.toString(),
                        tenant.getFechaVencimientoPlan(),
                        "Pago QR verificado y aprobado exitosamente."
                );
            }
            return new EstadoPagoQRResponse(
                    transaccionId,
                    "APROBADO",
                    true,
                    false,
                    "Pago aprobado exitosamente",
                    onboardingResponse
            );
        }

        // 3. Si el estado es "PENDIENTE" y expiró, o si ya figura como "EXPIRADO"
        if ("EXPIRADO".equals(sesion.getEstado()) || LocalDateTime.now().isAfter(sesion.getFechaExpiracion())) {
            return new EstadoPagoQRResponse(
                    transaccionId,
                    "EXPIRADO",
                    false,
                    true,
                    "El código QR ha expirado. Por favor genere un nuevo código de pago.",
                    null
            );
        }

        // 4. Si continúa "PENDIENTE" dentro del período de validez
        return new EstadoPagoQRResponse(
                transaccionId,
                "PENDIENTE",
                false,
                false,
                "Esperando confirmación de pago desde el dispositivo móvil.",
                null
        );
    }

    /**
     * Confirma el pago QR desde el celular del usuario de forma remota y atómica.
     */
    @Auditable(modulo = "AUTH", accion = "REGISTRO_TENANT", descripcion = "Confirmación de registro de empresa vía pago QR")
    @Transactional
    public OnboardingResponse confirmarPagoQRMovil(UUID transaccionId) {
        log.info("[OnboardingQR] Confirmando pago QR remoto móvil | txId={}", transaccionId);

        // 1. Busca la sesión (404 si no existe)
        SesionPagoQR sesion = sesionPagoQRRepository.findById(transaccionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sesión de pago QR no encontrada con ID: " + transaccionId));

        // 2. Si ya está "APROBADO", retornar los datos existentes (idempotencia)
        if ("APROBADO".equals(sesion.getEstado())) {
            log.info("[OnboardingQR] Sesión ya aprobada previamente (idempotente) | txId={}", transaccionId);
            Tenant tenant = tenantRepository.findById(sesion.getTenantCreadoId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Tenant asociado a la sesión QR no encontrado: " + sesion.getTenantCreadoId()));
            return new OnboardingResponse(
                    tenant.getId(),
                    tenant.getNombreComercial(),
                    tenant.getSubdominio(),
                    sesion.getAdminEmail(),
                    tenant.getPlanSaaS() != null ? tenant.getPlanSaaS().getNombre() : "Plan SaaS",
                    tenant.getEstadoSuscripcion(),
                    transaccionId.toString(),
                    tenant.getFechaVencimientoPlan(),
                    "Pago QR ya confirmado previamente."
            );
        }

        // 3. Si LocalDateTime.now().isAfter(fechaExpiracion), marcar como "EXPIRADO" y lanzar BadRequestException
        if (LocalDateTime.now().isAfter(sesion.getFechaExpiracion()) || "EXPIRADO".equals(sesion.getEstado())) {
            sesion.setEstado("EXPIRADO");
            sesionPagoQRRepository.save(sesion);
            throw new BadRequestException("El código QR ha expirado");
        }

        // 4. Ejecutar la creación definitiva de Tenant, Usuario ROLE_ADMIN_EMPRESA y PagoSuscripcionSaaS
        String subdominio = sesion.getSubdominio();
        if (tenantRepository.existsBySubdominio(subdominio)) {
            throw new ConflictException("El subdominio ya se encuentra en uso: " + subdominio);
        }

        String email = sesion.getAdminEmail();
        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflictException("El correo electronico ya esta registrado: " + email);
        }

        PlanSaaS plan = planSaaSRepository.findById(sesion.getPlanSaaSId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Plan SaaS no encontrado con ID: " + sesion.getPlanSaaSId()));

        LocalDateTime ahora = LocalDateTime.now();

        // 4.1 Crear y persistir Tenant
        Tenant tenant = new Tenant();
        tenant.setNombreComercial(sesion.getNombreComercial());
        tenant.setSubdominio(subdominio);
        tenant.setPlanSaaS(plan);
        tenant.setEstadoSuscripcion("ACTIVO");
        tenant.setActivo(true);
        tenant.setFechaVencimientoPlan(ahora.plusDays(30));
        tenant.setCreatedAt(ahora);
        tenant = tenantRepository.save(tenant);
        log.info("[OnboardingQR] Tenant creado | id={}", tenant.getId());

        // 4.2 Resolver rol ROLE_ADMIN_EMPRESA
        Rol rolAdmin = rolRepository.findByNombre(ROL_ADMIN_EMPRESA)
                .orElseThrow(() -> new ResourceNotFoundException("Rol no encontrado: " + ROL_ADMIN_EMPRESA));

        // 4.3 Crear y persistir Usuario administrador con la contraseña ya cifrada (ya verificado previamente)
        Usuario admin = new Usuario();
        admin.setTenant(tenant);
        admin.setRol(rolAdmin);
        admin.setNombreCompleto(sesion.getAdminNombreCompleto());
        admin.setEmail(email);
        admin.setPasswordHash(sesion.getAdminPasswordHash());
        admin.setTipoUsuario("OPERADOR_INTERNO");
        admin.setActivo(true);
        admin.setEmailVerificado(true);
        admin.setCreatedAt(ahora);
        admin = usuarioRepository.save(admin);
        log.info("[OnboardingQR] Usuario admin creado y verificado | email={}", email);

        // 4.4 Registrar auditoria de pago
        PagoSuscripcionSaaS pago = new PagoSuscripcionSaaS();
        pago.setTenant(tenant);
        pago.setPlanSaaS(plan);
        pago.setMonto(sesion.getMonto());
        pago.setMetodoPago("QR");
        pago.setTransaccionId(transaccionId.toString());
        pago.setEstado("APROBADO");
        pagoRepository.save(pago);
        log.info("[OnboardingQR] Pago registrado | transaccionId={}", transaccionId);

        // 5. Actualizar la sesión: estado = "APROBADO", tenantCreadoId = tenant.getId()
        sesion.setEstado("APROBADO");
        sesion.setTenantCreadoId(tenant.getId());
        sesionPagoQRRepository.save(sesion);

        // 6. Retornar OnboardingResponse
        return new OnboardingResponse(
                tenant.getId(),
                tenant.getNombreComercial(),
                tenant.getSubdominio(),
                email,
                plan.getNombre(),
                tenant.getEstadoSuscripcion(),
                transaccionId.toString(),
                tenant.getFechaVencimientoPlan(),
                "Empresa registrada exitosamente mediante pago QR. Hemos enviado un correo de verificación a " + email + " vía Mailtrap para activar tu acceso."
        );
    }
}