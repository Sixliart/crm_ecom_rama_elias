package com.saas.crm.service.onboarding;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.SesionPagoQR;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.onboarding.EstadoPagoQRResponse;
import com.saas.crm.dto.onboarding.IniciarPagoQRRequest;
import com.saas.crm.dto.onboarding.IniciarPagoQRResponse;
import com.saas.crm.dto.onboarding.OnboardingResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ConflictException;
import com.saas.crm.repository.PagoSuscripcionSaaSRepository;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.RolRepository;
import com.saas.crm.repository.SesionPagoQRRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.service.payment.PaymentGatewayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingServiceQRTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PlanSaaSRepository planSaaSRepository;
    @Mock
    private RolRepository rolRepository;
    @Mock
    private PagoSuscripcionSaaSRepository pagoRepository;
    @Mock
    private PaymentGatewayService paymentGatewayService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private SesionPagoQRRepository sesionPagoQRRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private OnboardingService onboardingService;

    private PlanSaaS planMock;

    @BeforeEach
    void setUp() {
        planMock = new PlanSaaS();
        planMock.setId(1);
        planMock.setNombre("Emprendedor");
        planMock.setPrecioMensual(new BigDecimal("49.00"));
        planMock.setActivo(true);
    }

    @Test
    @DisplayName("iniciarSesionPagoQR: Debe iniciar sesión correctamente y retornar 10 minutos de expiración")
    void testIniciarSesionPagoQR_Exito() {
        IniciarPagoQRRequest req = new IniciarPagoQRRequest(
                "Mi Tienda",
                "mitienda",
                1,
                "Juan Perez",
                "admin@mitienda.com",
                "secret123"
        );

        when(tenantRepository.existsBySubdominio("mitienda")).thenReturn(false);
        when(usuarioRepository.existsByEmail("admin@mitienda.com")).thenReturn(false);
        when(planSaaSRepository.findById(1)).thenReturn(Optional.of(planMock));
        when(passwordEncoder.encode("secret123")).thenReturn("$2a$10$encodedPasswordHash");
        when(sesionPagoQRRepository.save(any(SesionPagoQR.class))).thenAnswer(invocation -> {
            SesionPagoQR s = invocation.getArgument(0);
            s.setId(UUID.randomUUID());
            return s;
        });

        IniciarPagoQRResponse resp = onboardingService.iniciarSesionPagoQR(req);

        assertNotNull(resp);
        assertNotNull(resp.transaccionId());
        assertEquals(new BigDecimal("49.00"), resp.monto());
        assertEquals("Emprendedor", resp.planNombre());
        assertTrue(resp.fechaExpiracion().isAfter(LocalDateTime.now().plusMinutes(9)));
        assertNotNull(resp.qrPayload());
        assertTrue(resp.qrPayload().contains("mitienda"));
    }

    @Test
    @DisplayName("iniciarSesionPagoQR: Debe lanzar ConflictException si el subdominio ya existe")
    void testIniciarSesionPagoQR_SubdominioDuplicado() {
        IniciarPagoQRRequest req = new IniciarPagoQRRequest(
                "Mi Tienda",
                "mitienda",
                1,
                "Juan Perez",
                "admin@mitienda.com",
                "secret123"
        );

        when(tenantRepository.existsBySubdominio("mitienda")).thenReturn(true);

        assertThrows(ConflictException.class, () -> onboardingService.iniciarSesionPagoQR(req));
        verify(sesionPagoQRRepository, never()).save(any());
    }

    @Test
    @DisplayName("verificarEstadoPagoQR: Debe retornar EXPIRADO si ya transcurrieron 10 minutos")
    void testVerificarEstadoPagoQR_Expirado() {
        UUID txId = UUID.randomUUID();
        SesionPagoQR sesion = new SesionPagoQR();
        sesion.setId(txId);
        sesion.setEstado("PENDIENTE");
        sesion.setFechaExpiracion(LocalDateTime.now().minusMinutes(1)); // Expirada

        when(sesionPagoQRRepository.findById(txId)).thenReturn(Optional.of(sesion));

        EstadoPagoQRResponse resp = onboardingService.verificarEstadoPagoQR(txId);

        assertEquals("EXPIRADO", resp.estado());
        assertFalse(resp.aprobado());
        assertTrue(resp.expirado());
        assertNull(resp.onboardingResponse());
    }

    @Test
    @DisplayName("confirmarPagoQRMovil: Debe aprobar y crear Tenant, Usuario y Pago de forma atómica")
    void testConfirmarPagoQRMovil_Exito() {
        UUID txId = UUID.randomUUID();
        SesionPagoQR sesion = new SesionPagoQR();
        sesion.setId(txId);
        sesion.setSubdominio("mitienda");
        sesion.setNombreComercial("Mi Tienda");
        sesion.setPlanSaaSId(1);
        sesion.setAdminNombreCompleto("Juan Perez");
        sesion.setAdminEmail("admin@mitienda.com");
        sesion.setAdminPasswordHash("$2a$10$encodedPasswordHash");
        sesion.setMonto(new BigDecimal("49.00"));
        sesion.setEstado("PENDIENTE");
        sesion.setFechaExpiracion(LocalDateTime.now().plusMinutes(8));

        Rol rolAdmin = new Rol();
        rolAdmin.setId(1);
        rolAdmin.setNombre("ROLE_ADMIN_EMPRESA");

        when(sesionPagoQRRepository.findById(txId)).thenReturn(Optional.of(sesion));
        when(tenantRepository.existsBySubdominio("mitienda")).thenReturn(false);
        when(usuarioRepository.existsByEmail("admin@mitienda.com")).thenReturn(false);
        when(planSaaSRepository.findById(1)).thenReturn(Optional.of(planMock));
        when(rolRepository.findByNombre("ROLE_ADMIN_EMPRESA")).thenReturn(Optional.of(rolAdmin));
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(invocation -> {
            Tenant t = invocation.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        OnboardingResponse resp = onboardingService.confirmarPagoQRMovil(txId);

        assertNotNull(resp);
        assertEquals("mitienda", resp.subdominio());
        assertEquals("admin@mitienda.com", resp.adminEmail());
        assertEquals("APROBADO", sesion.getEstado());
        assertNotNull(sesion.getTenantCreadoId());

        verify(usuarioRepository, times(1)).save(any());
        verify(pagoRepository, times(1)).save(any());
        verify(sesionPagoQRRepository, times(1)).save(sesion);
    }

    @Test
    @DisplayName("confirmarPagoQRMovil: Debe ser idempotente si ya fue APROBADO")
    void testConfirmarPagoQRMovil_Idempotente() {
        UUID txId = UUID.randomUUID();
        UUID tenantId = UUID.randomUUID();

        SesionPagoQR sesion = new SesionPagoQR();
        sesion.setId(txId);
        sesion.setSubdominio("mitienda");
        sesion.setNombreComercial("Mi Tienda");
        sesion.setAdminEmail("admin@mitienda.com");
        sesion.setEstado("APROBADO");
        sesion.setTenantCreadoId(tenantId);

        Tenant tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Mi Tienda");
        tenant.setSubdominio("mitienda");
        tenant.setPlanSaaS(planMock);
        tenant.setEstadoSuscripcion("ACTIVO");

        when(sesionPagoQRRepository.findById(txId)).thenReturn(Optional.of(sesion));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        OnboardingResponse resp = onboardingService.confirmarPagoQRMovil(txId);

        assertNotNull(resp);
        assertEquals("mitienda", resp.subdominio());
        verify(usuarioRepository, never()).save(any());
        verify(pagoRepository, never()).save(any());
    }

    @Test
    @DisplayName("confirmarPagoQRMovil: Debe lanzar BadRequestException si el QR expiró")
    void testConfirmarPagoQRMovil_Expirado() {
        UUID txId = UUID.randomUUID();
        SesionPagoQR sesion = new SesionPagoQR();
        sesion.setId(txId);
        sesion.setEstado("PENDIENTE");
        sesion.setFechaExpiracion(LocalDateTime.now().minusMinutes(2));

        when(sesionPagoQRRepository.findById(txId)).thenReturn(Optional.of(sesion));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> onboardingService.confirmarPagoQRMovil(txId));
        assertEquals("El código QR ha expirado", ex.getMessage());
        assertEquals("EXPIRADO", sesion.getEstado());
        verify(sesionPagoQRRepository, times(1)).save(sesion);
    }
}
