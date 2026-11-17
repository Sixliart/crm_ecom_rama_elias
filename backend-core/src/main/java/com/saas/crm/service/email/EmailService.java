package com.saas.crm.service.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * Servicio encargado del envío de correos transaccionales a través de SMTP (Gmail) o modo consola.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:no-reply@crm-ecommerce-saas.com}")
    private String remitente;

    @Value("${app.frontend.url:http://localhost:4200}")
    private String frontendUrl;

    @Value("${app.email.modo:smtp}")
    private String emailModo;

    /**
     * Envía el correo de verificación de cuenta y suscripción para el administrador del nuevo Tenant.
     *
     * @param destinatario   email del administrador
     * @param nombreAdmin    nombre completo del administrador
     * @param nombreEmpresa  nombre comercial del tenant
     * @param subdominio     subdominio asignado
     * @param token          token seguro de verificación
     */
    @Async
    public void enviarCorreoVerificacionTenant(
            String destinatario,
            String nombreAdmin,
            String nombreEmpresa,
            String subdominio,
            String token) {

        String urlVerificacion = String.format("%s/verificar-correo?token=%s", frontendUrl, token);
        log.info("[EmailService] Preparando correo de verificación para: {} con URL: {}", destinatario, urlVerificacion);

        if ("consola".equalsIgnoreCase(emailModo)) {
            log.info("================================================================================");
            log.info("[EmailService - MODO CONSOLA] Verificación de Tenant para: {}", destinatario);
            log.info("[EmailService - MODO CONSOLA] Empresa: {} (Subdominio: {})", nombreEmpresa, subdominio);
            log.info("[EmailService - MODO CONSOLA] Link de Verificación: {}", urlVerificacion);
            log.info("================================================================================");
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );

            String nombreVisible = (nombreEmpresa != null && !nombreEmpresa.isBlank()) ? nombreEmpresa : "CRM SaaS";
            helper.setFrom(remitente, nombreVisible);
            helper.setTo(destinatario);
            helper.setSubject("Verificación de Correo Electrónico - Activación de Tenant CRM SaaS");

            String cuerpoHtml = construirPlantillaVerificacion(nombreAdmin, nombreEmpresa, subdominio, urlVerificacion);
            helper.setText(cuerpoHtml, true);

            mailSender.send(message);
            log.info("[EmailService] Correo de verificación enviado exitosamente a: {}", destinatario);

        } catch (MessagingException e) {
            log.error("[EmailService] Error al componer o enviar correo de verificación a {}: {}", destinatario, e.getMessage(), e);
        } catch (Exception e) {
            log.error("[EmailService] Error general enviando email SMTP: {}", e.getMessage(), e);
        }
    }

    /**
     * Envía el código OTP de verificación de correo para el paso previo a la selección de planes y pago.
     *
     * @param destinatario email del usuario
     * @param nombreAdmin  nombre del contacto
     * @param subdominio   subdominio elegido
     * @param codigo       código de 6 dígitos
     */
    @Async
    public void enviarCodigoVerificacionPreOnboarding(
            String destinatario,
            String nombreAdmin,
            String subdominio,
            String codigo) {

        log.info("[EmailService] Enviando código OTP [{}] a: {} (Tenant: {})", codigo, destinatario, subdominio);

        if ("consola".equalsIgnoreCase(emailModo)) {
            log.info("================================================================================");
            log.info("[EmailService - MODO CONSOLA] Código OTP Pre-Onboarding para: {} (Tenant: {})", destinatario, subdominio);
            log.info("[EmailService - MODO CONSOLA] CÓDIGO OTP: {}", codigo);
            log.info("================================================================================");
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );

            helper.setFrom(remitente, "CRM SaaS");
            helper.setTo(destinatario);
            helper.setSubject("Código de Verificación: " + codigo + " - Registro CRM SaaS");

            String cuerpoHtml = construirPlantillaCodigoOtp(nombreAdmin, subdominio, codigo);
            helper.setText(cuerpoHtml, true);

            mailSender.send(message);
            log.info("[EmailService] Código OTP enviado con éxito para: {}", destinatario);

        } catch (Exception e) {
            log.error("[EmailService] Error enviando código OTP a {}: {}", destinatario, e.getMessage(), e);
        }
    }

    private String construirPlantillaCodigoOtp(String nombreAdmin, String subdominio, String codigo) {
        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>Tu Código de Verificación</title>
              <style>
                body {
                  margin: 0;
                  padding: 0;
                  background-color: #0b132b;
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
                  color: #e2e8f0;
                }
                .card {
                  max-width: 550px;
                  margin: 40px auto;
                  background: #1c2541;
                  border-radius: 16px;
                  border: 1px solid #3a506b;
                  overflow: hidden;
                  box-shadow: 0 15px 35px rgba(0,0,0,0.5);
                }
                .header {
                  background: linear-gradient(135deg, #3a86ff, #4361ee);
                  padding: 30px 20px;
                  text-align: center;
                }
                .header h1 {
                  margin: 0;
                  color: #ffffff;
                  font-size: 22px;
                  letter-spacing: -0.5px;
                }
                .body {
                  padding: 30px;
                  line-height: 1.6;
                }
                .otp-box {
                  background-color: #0b132b;
                  border: 2px dashed #4361ee;
                  border-radius: 12px;
                  padding: 20px;
                  text-align: center;
                  margin: 30px 0;
                }
                .otp-code {
                  font-size: 36px;
                  font-weight: 800;
                  letter-spacing: 10px;
                  color: #60a5fa;
                  font-family: 'Courier New', monospace;
                }
                .info-badge {
                  background-color: rgba(59, 130, 246, 0.1);
                  border-left: 4px solid #3a86ff;
                  padding: 10px 15px;
                  border-radius: 4px;
                  font-size: 13px;
                  color: #cbd5e1;
                  margin-top: 20px;
                }
                .footer {
                  background-color: #0b132b;
                  padding: 15px;
                  text-align: center;
                  font-size: 12px;
                  color: #64748b;
                  border-top: 1px solid #1c2541;
                }
              </style>
            </head>
            <body>
              <div class="card">
                <div class="header">
                  <h1>Plataforma SaaS CRM & eCommerce</h1>
                </div>
                <div class="body">
                  <h2 style="margin-top:0; color:#f8fafc; font-size:19px;">¡Hola, %s!</h2>
                  <p>Estás a un paso de crear tu tienda y tenant <strong>%s</strong>. Para proteger tu seguridad y validar que eres el propietario de esta cuenta, ingresa el siguiente código en el formulario de registro:</p>
                  
                  <div class="otp-box">
                    <span style="display:block; font-size:12px; text-transform:uppercase; color:#94a3b8; margin-bottom:5px; letter-spacing:1px;">Código de Verificación</span>
                    <div class="otp-code">%s</div>
                  </div>

                  <div class="info-badge">
                    ⏱️ Este código expira en <strong>15 minutos</strong>. Una vez verificado tu correo, podrás seleccionar tu plan y completar la suscripción.
                  </div>

                  <p style="font-size: 13px; color: #94a3b8; margin-top: 25px;">
                    Si tú no iniciaste este proceso de registro, puedes ignorar este correo de forma segura.
                  </p>
                </div>
                <div class="footer">
                  &copy; 2026 CRM SaaS Multi-Tenant. Todos los derechos reservados.
                </div>
              </div>
            </body>
            </html>
            """.formatted(
                nombreAdmin != null ? nombreAdmin : "Usuario",
                subdominio != null ? subdominio : "",
                codigo
            );
    }

    private String construirPlantillaVerificacion(
            String nombreAdmin,
            String nombreEmpresa,
            String subdominio,
            String urlVerificacion) {

        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>Verifica tu correo electrónico</title>
              <style>
                body {
                  margin: 0;
                  padding: 0;
                  background-color: #0f172a;
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
                  color: #e2e8f0;
                }
                .container {
                  max-width: 600px;
                  margin: 30px auto;
                  background: #1e293b;
                  border-radius: 12px;
                  overflow: hidden;
                  border: 1px solid #334155;
                  box-shadow: 0 10px 25px rgba(0,0,0,0.5);
                }
                .header {
                  background: linear-gradient(135deg, #2563eb, #1d4ed8);
                  padding: 30px 20px;
                  text-align: center;
                }
                .header h1 {
                  margin: 0;
                  color: #ffffff;
                  font-size: 24px;
                  font-weight: 700;
                  letter-spacing: -0.5px;
                }
                .content {
                  padding: 30px 25px;
                  line-height: 1.6;
                }
                .content h2 {
                  margin-top: 0;
                  font-size: 20px;
                  color: #f8fafc;
                }
                .highlight-box {
                  background-color: #0f172a;
                  border-left: 4px solid #3b82f6;
                  padding: 15px;
                  border-radius: 6px;
                  margin: 20px 0;
                }
                .highlight-box p {
                  margin: 5px 0;
                  font-size: 14px;
                }
                .btn-container {
                  text-align: center;
                  margin: 35px 0;
                }
                .btn {
                  background: #2563eb;
                  color: #ffffff !important;
                  text-decoration: none;
                  padding: 14px 32px;
                  font-size: 15px;
                  font-weight: 600;
                  border-radius: 8px;
                  display: inline-block;
                  box-shadow: 0 4px 14px rgba(37, 99, 235, 0.4);
                }
                .footer {
                  background-color: #0f172a;
                  padding: 20px;
                  text-align: center;
                  font-size: 12px;
                  color: #64748b;
                  border-top: 1px solid #334155;
                }
                .alt-link {
                  word-break: break-all;
                  font-size: 12px;
                  color: #94a3b8;
                }
              </style>
            </head>
            <body>
              <div class="container">
                <div class="header">
                  <h1>Plataforma SaaS CRM & eCommerce</h1>
                </div>
                <div class="content">
                  <h2>¡Bienvenido, %s!</h2>
                  <p>Gracias por suscribirte a nuestra plataforma. Tu solicitud de alta de tenant y suscripción ha sido procesada correctamente.</p>
                  
                  <div class="highlight-box">
                    <p><strong>Empresa / Tenant:</strong> %s</p>
                    <p><strong>Subdominio asignado:</strong> <span style="color: #60a5fa;">%s</span></p>
                  </div>

                  <p>Para completar el registro y poder ingresar a tu panel de administración, debes verificar que eres el propietario de esta dirección de correo electrónico.</p>
                  
                  <div class="btn-container">
                    <a href="%s" class="btn" target="_blank">Verificar mi Correo Electrónico</a>
                  </div>

                  <p style="font-size: 13px; color: #94a3b8;">
                    Este enlace expirará en <strong>24 horas</strong>. Si no solicitaste esta cuenta, puedes desestimar este mensaje de manera segura.
                  </p>

                  <div style="margin-top: 25px; padding-top: 15px; border-top: 1px dashed #334155;">
                    <p style="font-size: 12px; color: #94a3b8; margin-bottom: 5px;">¿El botón no funciona? Copia y pega el siguiente enlace en tu navegador:</p>
                    <a href="%s" class="alt-link">%s</a>
                  </div>
                </div>
                <div class="footer">
                  <p>&copy; 2026 CRM SaaS Multi-Tenant. Todos los derechos reservados.</p>
                </div>
              </div>
            </body>
            </html>
            """.formatted(
                nombreAdmin != null ? nombreAdmin : "Administrador",
                nombreEmpresa != null ? nombreEmpresa : "Tu Empresa",
                subdominio != null ? subdominio : "",
                urlVerificacion,
                urlVerificacion,
                urlVerificacion
            );
    }

    /**
     * Envía el correo de verificación para una cuenta de cliente en una tienda pública.
     */
    @Async
    public void enviarCorreoVerificacionCliente(
            String destinatario,
            String nombreCliente,
            String nombreTienda,
            String slug,
            String token) {

        String urlVerificacion = String.format("%s/verificar-correo?token=%s", frontendUrl, token);
        log.info("[EmailService] Preparando correo de verificación de cliente para: {} en tienda: {} con URL: {}", destinatario, slug, urlVerificacion);

        if ("consola".equalsIgnoreCase(emailModo)) {
            log.info("================================================================================");
            log.info("[EmailService - MODO CONSOLA] Verificación de Cliente de Tienda");
            log.info("Destinatario: {} en tienda: {}", destinatario, slug);
            log.info("Nombre Tienda: {}", nombreTienda);
            log.info("Link de Verificación: {}", urlVerificacion);
            log.info("================================================================================");
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );

            String nombreVisible = (nombreTienda != null && !nombreTienda.isBlank()) ? nombreTienda : "Tienda Online";
            helper.setFrom(remitente, nombreVisible);
            helper.setTo(destinatario);
            helper.setSubject("Verifica tu correo electrónico - " + nombreVisible);

            String cuerpoHtml = construirPlantillaVerificacionCliente(nombreCliente, nombreTienda, slug, urlVerificacion);
            helper.setText(cuerpoHtml, true);

            mailSender.send(message);
            log.info("[EmailService] Correo de verificación de cliente enviado exitosamente a: {}", destinatario);

        } catch (Exception e) {
            log.error("[EmailService] Error enviando email de verificación a cliente {}: {}", destinatario, e.getMessage(), e);
        }
    }

    private String construirPlantillaVerificacionCliente(
            String nombreCliente,
            String nombreTienda,
            String slug,
            String urlVerificacion) {

        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8">
              <title>Verifica tu Correo Electrónico</title>
              <style>
                body {
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
                  background-color: #0f172a;
                  color: #e2e8f0;
                  margin: 0;
                  padding: 20px 0;
                }
                .container {
                  max-width: 580px;
                  margin: 0 auto;
                  background-color: #1e293b;
                  border-radius: 16px;
                  overflow: hidden;
                  border: 1px solid #334155;
                  box-shadow: 0 10px 25px rgba(0,0,0,0.5);
                }
                .header {
                  background: linear-gradient(135deg, #4f46e5, #7c3aed);
                  padding: 30px 20px;
                  text-align: center;
                }
                .header h1 {
                  margin: 0;
                  color: #ffffff;
                  font-size: 24px;
                  font-weight: 700;
                  letter-spacing: -0.5px;
                }
                .content {
                  padding: 30px 25px;
                  line-height: 1.6;
                }
                .content h2 {
                  margin-top: 0;
                  font-size: 20px;
                  color: #f8fafc;
                }
                .highlight-box {
                  background-color: #0f172a;
                  border-left: 4px solid #8b5cf6;
                  padding: 15px;
                  border-radius: 6px;
                  margin: 20px 0;
                }
                .highlight-box p {
                  margin: 5px 0;
                  font-size: 14px;
                }
                .btn-container {
                  text-align: center;
                  margin: 35px 0;
                }
                .btn {
                  background: #7c3aed;
                  color: #ffffff !important;
                  text-decoration: none;
                  padding: 14px 32px;
                  font-size: 15px;
                  font-weight: 600;
                  border-radius: 8px;
                  display: inline-block;
                  box-shadow: 0 4px 14px rgba(124, 58, 237, 0.4);
                }
                .footer {
                  background-color: #0f172a;
                  padding: 20px;
                  text-align: center;
                  font-size: 12px;
                  color: #64748b;
                  border-top: 1px solid #334155;
                }
                .alt-link {
                  word-break: break-all;
                  font-size: 12px;
                  color: #94a3b8;
                }
              </style>
            </head>
            <body>
              <div class="container">
                <div class="header">
                  <h1>%s</h1>
                </div>
                <div class="content">
                  <h2>¡Hola, %s!</h2>
                  <p>Gracias por crear tu cuenta en <strong>%s</strong>. Para activar tu cuenta, realizar tus pedidos y acceder a <strong>Mi cuenta</strong>, por favor verifica tu correo electrónico.</p>
                  
                  <div class="highlight-box">
                    <p><strong>Tienda:</strong> %s</p>
                    <p><strong>Acceso a Mi cuenta:</strong> <span style="color: #a78bfa;">Activo tras verificar</span></p>
                  </div>

                  <div class="btn-container">
                    <a href="%s" class="btn" target="_blank">Verificar mi Correo Electrónico</a>
                  </div>

                  <p style="font-size: 13px; color: #94a3b8;">
                    Este enlace expirará en <strong>24 horas</strong>. Si no reconoces esta solicitud, puedes ignorar este mensaje.
                  </p>

                  <div style="margin-top: 25px; padding-top: 15px; border-top: 1px dashed #334155;">
                    <p style="font-size: 12px; color: #94a3b8; margin-bottom: 5px;">¿El botón no funciona? Copia y pega el siguiente enlace en tu navegador:</p>
                    <a href="%s" class="alt-link">%s</a>
                  </div>
                </div>
                <div class="footer">
                  <p>&copy; 2026 %s. Todos los derechos reservados.</p>
                </div>
              </div>
            </body>
            </html>
            """.formatted(
                nombreTienda != null ? nombreTienda : "Mi Cuenta",
                nombreCliente != null ? nombreCliente : "Cliente",
                nombreTienda != null ? nombreTienda : "nuestra tienda",
                nombreTienda != null ? nombreTienda : "Tienda Online",
                urlVerificacion,
                urlVerificacion,
                urlVerificacion,
                nombreTienda != null ? nombreTienda : "Tienda Online"
            );
    }
}

