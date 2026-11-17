package com.saas.crm.security.audit;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.auth.AuthResponse;
import com.saas.crm.dto.pedido.PedidoDetailResponse;
import com.saas.crm.service.AuditoriaService;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditoriaAspectTest {

    @Mock
    private AuditoriaService auditoriaService;

    @Mock
    private JoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @InjectMocks
    private AuditoriaAspect auditoriaAspect;

    private UUID tenantId;
    private UUID usuarioId;
    private Usuario usuarioAuth;
    private Tenant tenant;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        usuarioId = UUID.randomUUID();

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Empresa Auditoria Test");

        usuarioAuth = new Usuario();
        usuarioAuth.setId(usuarioId);
        usuarioAuth.setEmail("operador@empresa.com");
        usuarioAuth.setTenant(tenant);

        // Configurar SecurityContextHolder con el usuario autenticado
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(usuarioAuth, null, List.of());
        SecurityContextHolder.getContext().setAuthentication(authToken);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Intercepta método auditable con usuario autenticado en SecurityContextHolder y RequestContext con IPv6 normalizada")
    void interceptarAuditoria_usuarioAutenticado_normalizaIp() {
        // Configurar HttpServletRequest con IPv6 localhost
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("0:0:0:0:0:0:0:1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        Auditable auditable = mock(Auditable.class);
        when(auditable.modulo()).thenReturn("PEDIDOS");
        when(auditable.accion()).thenReturn("VENTA_MOSTRADOR");
        when(auditable.descripcion()).thenReturn("Venta mostrador en sucursal central");

        PedidoDetailResponse resultado = new PedidoDetailResponse(
                UUID.randomUUID(),
                "PED-2026-9999",
                UUID.randomUUID(),
                "Cliente Mostrador",
                "cliente@mostrador.com",
                "1234567",
                "77777777",
                1,
                "Sucursal Central",
                usuarioId,
                "Operador Test",
                "EFECTIVO",
                new BigDecimal("250.00"),
                "COMPLETADO",
                LocalDateTime.now(),
                List.of(),
                "Cliente Mostrador",
                "cliente@mostrador.com",
                "77777777",
                "1234567"
        );

        when(joinPoint.getArgs()).thenReturn(new Object[]{tenantId, usuarioAuth, null});

        auditoriaAspect.interceptarAuditoria(joinPoint, auditable, resultado);

        ArgumentCaptor<String> detalleCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);

        verify(auditoriaService).registrarEvento(
                eq(tenantId),
                eq(usuarioId),
                eq("VENTA_MOSTRADOR"),
                eq("PEDIDOS"),
                detalleCaptor.capture(),
                ipCaptor.capture()
        );

        assertThat(ipCaptor.getValue()).isEqualTo("127.0.0.1");
        assertThat(detalleCaptor.getValue())
                .contains("Venta mostrador en sucursal central")
                .contains("numeroPedido=PED-2026-9999");
    }

    @Test
    @DisplayName("Intercepta login público sin usuario en SecurityContext y extrae tenantId del resultado AuthResponse")
    void interceptarAuditoria_loginPublico_extraeTenantIdDeResultado() {
        // Desautenticar el contexto para simular endpoint público de login
        SecurityContextHolder.clearContext();

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "203.0.113.195, 198.51.100.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        Auditable auditable = mock(Auditable.class);
        when(auditable.modulo()).thenReturn("AUTH");
        when(auditable.accion()).thenReturn("INICIO_SESION");
        when(auditable.descripcion()).thenReturn("Inicio de sesión de usuario");

        UUID tenantLoginId = UUID.randomUUID();
        AuthResponse authResponse = new AuthResponse(
                "mock-jwt-token",
                "admin@tenant.com",
                "ROLE_ADMIN_EMPRESA",
                tenantLoginId,
                "Empresa Nueva",
                "Admin Tenant",
                null,
                List.of("dashboard.view")
        );

        when(joinPoint.getArgs()).thenReturn(new Object[]{null});

        auditoriaAspect.interceptarAuditoria(joinPoint, auditable, authResponse);

        verify(auditoriaService).registrarEvento(
                eq(tenantLoginId),
                isNull(),
                eq("INICIO_SESION"),
                eq("AUTH"),
                contains("admin@tenant.com"),
                eq("203.0.113.195")
        );
    }

    @Test
    @DisplayName("Fallo no bloqueante: excepción en AuditoriaService nunca aborta la ejecución principal")
    void interceptarAuditoria_falloEnAuditoriaService_noPropagaExcepcion() {
        doThrow(new RuntimeException("Error simulado de base de datos o timeout"))
                .when(auditoriaService)
                .registrarEvento(any(), any(), any(), any(), any(), any());

        Auditable auditable = mock(Auditable.class);
        when(auditable.modulo()).thenReturn("CATALOGO");
        when(auditable.accion()).thenReturn("CREAR_PRODUCTO");
        when(auditable.descripcion()).thenReturn("Creación de producto");

        when(joinPoint.getArgs()).thenReturn(new Object[]{});

        assertThatCode(() -> auditoriaAspect.interceptarAuditoria(joinPoint, auditable, null))
                .doesNotThrowAnyException();
    }

    // ─── Prueba de integración AOP con AspectJProxyFactory ────────────────────

    static class ServicioPrueba {
        @Auditable(modulo = "CRM", accion = "CREAR_LEAD", descripcion = "Creación de lead de prueba")
        public String registrarLead(UUID tenantId, String nombreLead) {
            return "Lead registrado: " + nombreLead;
        }
    }

    @Test
    @DisplayName("Verificación con AspectJProxyFactory: método @Auditable es interceptado automáticamente por el aspecto")
    void aspectJProxyFactory_interceptaMetodoAnotado() {
        ServicioPrueba target = new ServicioPrueba();
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(auditoriaAspect);

        ServicioPrueba proxy = factory.getProxy();
        proxy.registrarLead(tenantId, "Prospecto Importante");

        verify(auditoriaService).registrarEvento(
                eq(tenantId),
                eq(usuarioId),
                eq("CREAR_LEAD"),
                eq("CRM"),
                contains("Creación de lead de prueba"),
                any()
        );
    }
}
