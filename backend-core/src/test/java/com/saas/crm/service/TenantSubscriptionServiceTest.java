package com.saas.crm.service;

import com.saas.crm.domain.entity.PagoSuscripcionSaaS;
import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.payment.PaymentRequest;
import com.saas.crm.dto.payment.PaymentResult;
import com.saas.crm.dto.saas.UpgradePlanRequest;
import com.saas.crm.dto.saas.UpgradePlanResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.PagoSuscripcionSaaSRepository;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.service.payment.PaymentGatewayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantSubscriptionServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private PlanSaaSRepository planSaaSRepository;

    @Mock
    private PaymentGatewayService paymentGatewayService;

    @Mock
    private PagoSuscripcionSaaSRepository pagoRepository;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private TenantSubscriptionService tenantSubscriptionService;

    private Usuario usuarioAdmin;
    private Tenant tenant;
    private PlanSaaS planActualPro;
    private PlanSaaS planNuevoBusiness;
    private UUID tenantId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();

        planActualPro = new PlanSaaS();
        planActualPro.setId(2);
        planActualPro.setNombre("Pro");
        planActualPro.setPrecioMensual(BigDecimal.valueOf(45.00));
        planActualPro.setActivo(true);
        planActualPro.setLimiteUsuarios(12);
        planActualPro.setLimiteProductos(2500);
        planActualPro.setLimiteSucursales(2);

        planNuevoBusiness = new PlanSaaS();
        planNuevoBusiness.setId(3);
        planNuevoBusiness.setNombre("Business");
        planNuevoBusiness.setPrecioMensual(BigDecimal.valueOf(89.00));
        planNuevoBusiness.setActivo(true);
        planNuevoBusiness.setLimiteUsuarios(25);
        planNuevoBusiness.setLimiteProductos(-1);
        planNuevoBusiness.setLimiteSucursales(-1);

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Acme Innovaciones");
        tenant.setPlanSaaS(planActualPro);
        tenant.setEstadoSuscripcion("ACTIVO");
        tenant.setFechaVencimientoPlan(LocalDateTime.now().plusDays(5));

        Rol rolAdmin = new Rol();
        rolAdmin.setId(2);
        rolAdmin.setNombre("ROLE_ADMIN_EMPRESA");

        usuarioAdmin = new Usuario();
        usuarioAdmin.setId(UUID.randomUUID());
        usuarioAdmin.setEmail("admin@acme.com");
        usuarioAdmin.setTenant(tenant);
        usuarioAdmin.setRol(rolAdmin);
    }

    @Test
    @DisplayName("upgradePlan exitoso: procesa cobro, actualiza plan SaaS y registra pago y auditoría")
    void upgradePlanExitoso() {
        UpgradePlanRequest request = new UpgradePlanRequest(
                3,
                "TARJETA",
                "4242424242424242",
                "Acme Admin",
                "12/28",
                "123"
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(planSaaSRepository.findById(3)).thenReturn(Optional.of(planNuevoBusiness));
        when(paymentGatewayService.procesarPagoSuscripcion(any(PaymentRequest.class)))
                .thenReturn(new PaymentResult(true, "TX-MOCK-999", "Aprobado", LocalDateTime.now()));
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(inv -> inv.getArgument(0));

        UpgradePlanResponse response = tenantSubscriptionService.upgradePlan(usuarioAdmin, request, "127.0.0.1");

        assertThat(response).isNotNull();
        assertThat(response.planId()).isEqualTo(3);
        assertThat(response.nombrePlan()).isEqualTo("Business");
        assertThat(response.nuevoMonto()).isEqualByComparingTo(BigDecimal.valueOf(89.00));
        assertThat(response.estadoSuscripcion()).isEqualTo("ACTIVO");

        // Verificar guardado del tenant con el nuevo plan
        ArgumentCaptor<Tenant> tenantCaptor = ArgumentCaptor.forClass(Tenant.class);
        verify(tenantRepository).save(tenantCaptor.capture());
        assertThat(tenantCaptor.getValue().getPlanSaaS().getId()).isEqualTo(3);

        // Verificar registro del pago
        ArgumentCaptor<PagoSuscripcionSaaS> pagoCaptor = ArgumentCaptor.forClass(PagoSuscripcionSaaS.class);
        verify(pagoRepository).save(pagoCaptor.capture());
        assertThat(pagoCaptor.getValue().getTransaccionId()).isEqualTo("TX-MOCK-999");
        assertThat(pagoCaptor.getValue().getEstado()).isEqualTo("APROBADO");
        assertThat(pagoCaptor.getValue().getMonto()).isEqualByComparingTo(BigDecimal.valueOf(89.00));

        // Verificar auditoría
        verify(auditoriaService).registrarEvento(eq(tenantId), eq(usuarioAdmin.getId()), eq("UPGRADE_PLAN"), eq("TENANT"), any(), eq("127.0.0.1"));
    }

    @Test
    @DisplayName("upgradePlan rechaza solicitud si el nuevo plan no es de jerarquía o precio superior")
    void upgradePlanRechazaDowngrade() {
        // Tratar de pasar de Pro (45.00) a Básico (15.00, id=1)
        PlanSaaS planBasico = new PlanSaaS();
        planBasico.setId(1);
        planBasico.setNombre("Básico");
        planBasico.setPrecioMensual(BigDecimal.valueOf(15.00));
        planBasico.setActivo(true);

        UpgradePlanRequest request = new UpgradePlanRequest(
                1,
                "TARJETA",
                "4242424242424242",
                "Acme Admin",
                "12/28",
                "123"
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(planSaaSRepository.findById(1)).thenReturn(Optional.of(planBasico));

        assertThatThrownBy(() -> tenantSubscriptionService.upgradePlan(usuarioAdmin, request, "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Solo se permite actualizar a un plan de categoría o precio superior");

        verifyNoInteractions(paymentGatewayService);
        verifyNoInteractions(pagoRepository);
    }

    @Test
    @DisplayName("upgradePlan rechaza si el pago es rechazado por la pasarela")
    void upgradePlanRechazaPagoFallido() {
        UpgradePlanRequest request = new UpgradePlanRequest(
                3,
                "TARJETA",
                "1111222233334444",
                "Acme Admin",
                "12/28",
                "123"
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(planSaaSRepository.findById(3)).thenReturn(Optional.of(planNuevoBusiness));
        when(paymentGatewayService.procesarPagoSuscripcion(any(PaymentRequest.class)))
                .thenReturn(new PaymentResult(false, null, "Tarjeta rechazada", LocalDateTime.now()));

        assertThatThrownBy(() -> tenantSubscriptionService.upgradePlan(usuarioAdmin, request, "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("El pago de la suscripción fue rechazado");

        verifyNoInteractions(pagoRepository);
    }
}
