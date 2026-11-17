package com.saas.crm.service.email;

import com.saas.crm.domain.entity.Cliente;
import com.saas.crm.domain.entity.PreOnboardingVerificacionEmail;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.TokenVerificacionEmail;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.email.VerificacionEmailResponse;
import com.saas.crm.dto.onboarding.EnviarCodigoVerificacionRequest;
import com.saas.crm.dto.onboarding.ValidarCodigoVerificacionRequest;
import com.saas.crm.dto.onboarding.ValidarCodigoVerificacionResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ConflictException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.ClienteRepository;
import com.saas.crm.repository.PreOnboardingVerificacionEmailRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.TokenVerificacionEmailRepository;
import com.saas.crm.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final TokenVerificacionEmailRepository tokenRepository;
    private final PreOnboardingVerificacionEmailRepository preOnboardingRepository;
    private final TenantRepository tenantRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Genera un token criptográfico único y envía el correo de verificación vía Mailtrap.
     */
    @Transactional
    public TokenVerificacionEmail generarTokenYEnviarCorreo(Usuario usuario, String nombreEmpresa, String subdominio) {
        log.info("[EmailVerification] Generando token para usuario: {} (Tenant: {})", usuario.getEmail(), subdominio);

        // Invalidar tokens previos pendientes
        List<TokenVerificacionEmail> tokensPrevios = tokenRepository.findByUsuarioAndUsadoFalse(usuario);
        for (TokenVerificacionEmail t : tokensPrevios) {
            t.setUsado(true);
        }
        if (!tokensPrevios.isEmpty()) {
            tokenRepository.saveAll(tokensPrevios);
        }

        // Crear nuevo token con 24 horas de vigencia
        String tokenString = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        TokenVerificacionEmail token = new TokenVerificacionEmail();
        token.setToken(tokenString);
        token.setUsuario(usuario);
        token.setFechaExpiracion(LocalDateTime.now().plusHours(24));
        token.setUsado(false);
        token = tokenRepository.save(token);

        // Envío de correo
        emailService.enviarCorreoVerificacionTenant(
                usuario.getEmail(),
                usuario.getNombreCompleto(),
                nombreEmpresa,
                subdominio,
                tokenString
        );

        return token;
    }

    /**
     * Genera un token criptográfico único y envía el correo de verificación para un cliente de tienda.
     */
    @Transactional
    public TokenVerificacionEmail generarTokenYEnviarCorreoCliente(Cliente cliente, String nombreTienda, String slug) {
        log.info("[EmailVerification] Generando token para cliente: {} (Tienda: {})", cliente.getEmail(), slug);

        // Invalidar tokens previos pendientes
        List<TokenVerificacionEmail> tokensPrevios = tokenRepository.findByClienteAndUsadoFalse(cliente);
        for (TokenVerificacionEmail t : tokensPrevios) {
            t.setUsado(true);
        }
        if (!tokensPrevios.isEmpty()) {
            tokenRepository.saveAll(tokensPrevios);
        }

        // Crear nuevo token con 24 horas de vigencia
        String tokenString = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        TokenVerificacionEmail token = new TokenVerificacionEmail();
        token.setToken(tokenString);
        token.setCliente(cliente);
        token.setFechaExpiracion(LocalDateTime.now().plusHours(24));
        token.setUsado(false);
        token = tokenRepository.save(token);

        // Envío de correo
        emailService.enviarCorreoVerificacionCliente(
                cliente.getEmail(),
                cliente.getRazonSocialONombre(),
                nombreTienda,
                slug,
                tokenString
        );

        return token;
    }

    /**
     * Valida el token recibido y marca la cuenta del usuario o cliente como verificada y activa.
     */
    @Transactional
    public VerificacionEmailResponse verificarToken(String tokenStr) {
        if (tokenStr == null || tokenStr.trim().isEmpty()) {
            throw new BadRequestException("El token de verificación es obligatorio.");
        }

        TokenVerificacionEmail token = tokenRepository.findByToken(tokenStr.trim())
                .orElseThrow(() -> new BadRequestException("El token de verificación proporcionado no existe o no es válido."));

        if (Boolean.TRUE.equals(token.getUsado())) {
            throw new BadRequestException("Este enlace de verificación ya ha sido utilizado previamente.");
        }

        if (token.estaExpirado()) {
            throw new BadRequestException("El enlace de verificación ha expirado. Por favor solicita un nuevo reenvío.");
        }

        token.setUsado(true);
        tokenRepository.save(token);

        if (token.getUsuario() != null) {
            Usuario usuario = token.getUsuario();
            usuario.setEmailVerificado(true);
            usuario.setActivo(true);
            usuarioRepository.save(usuario);

            Tenant tenant = usuario.getTenant();
            String subdominio = tenant != null ? tenant.getSubdominio() : null;
            String nombreEmpresa = tenant != null ? tenant.getNombreComercial() : null;

            log.info("[EmailVerification] Correo verificado con éxito para: {} | subdominio: {}", usuario.getEmail(), subdominio);

            return new VerificacionEmailResponse(
                    true,
                    "¡Correo electrónico verificado exitosamente! Tu cuenta ha sido activada y ya puedes iniciar sesión.",
                    usuario.getEmail(),
                    usuario.getNombreCompleto(),
                    subdominio,
                    nombreEmpresa,
                    "TENANT"
            );
        } else if (token.getCliente() != null) {
            Cliente cliente = token.getCliente();
            cliente.setEmailVerificado(true);
            cliente.setActivo(true);
            clienteRepository.save(cliente);

            Tenant tenant = cliente.getTenant();
            String subdominio = tenant != null ? tenant.getSubdominio() : null;
            String nombreTienda = tenant != null ? tenant.getNombreComercial() : "Tienda";

            log.info("[EmailVerification] Correo verificado con éxito para cliente: {} | tienda: {}", cliente.getEmail(), subdominio);

            return new VerificacionEmailResponse(
                    true,
                    "¡Correo electrónico verificado exitosamente! Tu cuenta en " + nombreTienda + " ha sido activada. Ya puedes ingresar a Mi cuenta y completar tus compras.",
                    cliente.getEmail(),
                    cliente.getRazonSocialONombre(),
                    subdominio,
                    nombreTienda,
                    "CLIENTE"
            );
        } else {
            throw new BadRequestException("Token no asociado a ninguna cuenta válida.");
        }
    }

    /**
     * Reenvía un nuevo correo de verificación si el usuario aún no ha verificado su cuenta.
     */
    @Transactional
    public VerificacionEmailResponse reenviarVerificacion(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new BadRequestException("El correo electrónico es requerido.");
        }

        String emailNormalizado = email.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByEmail(emailNormalizado).orElse(null);

        if (usuario == null) {
            // Mensaje genérico por seguridad
            return new VerificacionEmailResponse(
                    true,
                    "Si el correo está registrado en la plataforma, recibirás un nuevo enlace de activación.",
                    emailNormalizado,
                    null,
                    null,
                    null
            );
        }

        if (Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            return new VerificacionEmailResponse(
                    true,
                    "Tu cuenta ya se encuentra verificada. Puedes iniciar sesión directamente.",
                    emailNormalizado,
                    usuario.getNombreCompleto(),
                    usuario.getTenant() != null ? usuario.getTenant().getSubdominio() : null,
                    usuario.getTenant() != null ? usuario.getTenant().getNombreComercial() : null
            );
        }

        Tenant tenant = usuario.getTenant();
        String subdominio = tenant != null ? tenant.getSubdominio() : "";
        String nombreEmpresa = tenant != null ? tenant.getNombreComercial() : "";

        generarTokenYEnviarCorreo(usuario, nombreEmpresa, subdominio);

        return new VerificacionEmailResponse(
                true,
                "Se ha enviado un nuevo correo de verificación a " + emailNormalizado + ". Por favor revisa tu bandeja en Mailtrap.",
                emailNormalizado,
                usuario.getNombreCompleto(),
                subdominio,
                nombreEmpresa,
                "TENANT"
        );
    }

    /**
     * Reenvía un nuevo correo de verificación si el cliente de tienda aún no ha verificado su cuenta.
     */
    @Transactional
    public VerificacionEmailResponse reenviarVerificacionCliente(String slug, String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new BadRequestException("El correo electrónico es requerido.");
        }

        String emailNormalizado = email.trim().toLowerCase();
        Tenant tenant = tenantRepository.findBySubdominio(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tienda no encontrada con slug: " + slug));

        Cliente cliente = clienteRepository.findByTenantIdAndEmailIgnoreCase(tenant.getId(), emailNormalizado).orElse(null);

        if (cliente == null) {
            return new VerificacionEmailResponse(
                    true,
                    "Si el correo está registrado en esta tienda, recibirás un nuevo enlace de activación.",
                    emailNormalizado,
                    null,
                    slug,
                    tenant.getNombreComercial(),
                    "CLIENTE"
            );
        }

        if (Boolean.TRUE.equals(cliente.getEmailVerificado())) {
            return new VerificacionEmailResponse(
                    true,
                    "Tu cuenta ya se encuentra verificada. Puedes iniciar sesión directamente en Mi cuenta.",
                    emailNormalizado,
                    cliente.getRazonSocialONombre(),
                    slug,
                    tenant.getNombreComercial(),
                    "CLIENTE"
            );
        }

        generarTokenYEnviarCorreoCliente(cliente, tenant.getNombreComercial(), slug);

        return new VerificacionEmailResponse(
                true,
                "Se ha enviado un nuevo enlace de verificación a tu bandeja de entrada en Mailtrap.",
                emailNormalizado,
                cliente.getRazonSocialONombre(),
                slug,
                tenant.getNombreComercial(),
                "CLIENTE"
        );
    }

    /**
     * Envía un código OTP de 6 dígitos al correo del usuario antes de que seleccione plan y pague.
     */
    @Transactional
    public ValidarCodigoVerificacionResponse enviarCodigoPreOnboarding(EnviarCodigoVerificacionRequest request) {
        String email = request.email().trim().toLowerCase();
        String subdominio = request.subdominio().trim().toLowerCase();

        // 1. Validar que subdominio y correo no estén ocupados
        if (tenantRepository.existsBySubdominio(subdominio)) {
            throw new ConflictException("El subdominio ya se encuentra en uso: " + subdominio);
        }
        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflictException("El correo electrónico ya está registrado: " + email);
        }

        // 2. Generar código OTP numérico de 6 dígitos
        String codigo = String.format("%06d", secureRandom.nextInt(1_000_000));
        String token = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");

        // 3. Eliminar o invalidar códigos anteriores del mismo correo
        List<PreOnboardingVerificacionEmail> previos = preOnboardingRepository.findByEmail(email);
        if (!previos.isEmpty()) {
            preOnboardingRepository.deleteAll(previos);
        }

        // 4. Guardar el nuevo código con 15 minutos de vigencia
        PreOnboardingVerificacionEmail preOnboarding = new PreOnboardingVerificacionEmail();
        preOnboarding.setEmail(email);
        preOnboarding.setCodigo(codigo);
        preOnboarding.setToken(token);
        preOnboarding.setSubdominio(subdominio);
        preOnboarding.setNombreCompleto(request.nombreCompleto().trim());
        preOnboarding.setVerificado(false);
        preOnboarding.setFechaExpiracion(LocalDateTime.now().plusMinutes(15));
        preOnboardingRepository.save(preOnboarding);

        // 5. Enviar el correo a través de Mailtrap
        emailService.enviarCodigoVerificacionPreOnboarding(
                email,
                request.nombreCompleto().trim(),
                subdominio,
                codigo
        );

        log.info("[PreOnboarding] Código [{}] generado y enviado a {}", codigo, email);

        return new ValidarCodigoVerificacionResponse(
                true,
                "Hemos enviado un código de 6 dígitos a " + email + ". Revisa tu bandeja de Mailtrap.",
                email,
                null
        );
    }

    /**
     * Valida el código OTP de 6 dígitos ingresado por el usuario en el paso 2 del Wizard.
     */
    @Transactional
    public ValidarCodigoVerificacionResponse validarCodigoPreOnboarding(ValidarCodigoVerificacionRequest request) {
        String email = request.email().trim().toLowerCase();
        String codigo = request.codigo().trim();

        PreOnboardingVerificacionEmail preOnboarding = preOnboardingRepository
                .findTopByEmailOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new BadRequestException("No hay ninguna solicitud de verificación activa para este correo."));

        if (preOnboarding.estaExpirado()) {
            throw new BadRequestException("El código ha expirado (validez de 15 minutos). Por favor solicita uno nuevo.");
        }

        if (!preOnboarding.getCodigo().equals(codigo)) {
            throw new BadRequestException("El código de verificación es incorrecto. Por favor verifícalo en tu Mailtrap.");
        }

        preOnboarding.setVerificado(true);
        preOnboardingRepository.save(preOnboarding);

        log.info("[PreOnboarding] Correo {} verificado con éxito vía código OTP", email);

        return new ValidarCodigoVerificacionResponse(
                true,
                "¡Correo verificado con éxito! Ahora puedes elegir tu plan y completar tu suscripción.",
                email,
                preOnboarding.getToken()
        );
    }

    /**
     * Consulta si un email ya fue verificado en el pre-onboarding.
     */
    @Transactional(readOnly = true)
    public boolean estaPreVerificado(String email) {
        return preOnboardingRepository
                .findTopByEmailOrderByCreatedAtDesc(email.trim().toLowerCase())
                .map(PreOnboardingVerificacionEmail::getVerificado)
                .orElse(false);
    }
}

