package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.saas.UpgradePlanRequest;
import com.saas.crm.dto.saas.UpgradePlanResponse;
import com.saas.crm.service.TenantSubscriptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantSubscriptionControllerTest {

    @Mock
    private TenantSubscriptionService tenantSubscriptionService;

    @InjectMocks
    private TenantSubscriptionController tenantSubscriptionController;

    private Usuario usuarioAdmin;
    private Tenant tenant;
    private UUID tenantId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();

        PlanSaaS planPro = new PlanSaaS();
        planPro.setId(2);
        planPro.setNombre("Pro");
        planPro.setPrecioMensual(BigDecimal.valueOf(45.00));

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Acme Corp");
        tenant.setPlanSaaS(planPro);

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
    @DisplayName("POST /api/v1/admin/tenant/upgrade-plan procesa exitosamente la solicitud de cambio de plan")
    void upgradePlanExitoso() {
        UpgradePlanRequest request = new UpgradePlanRequest(
                3,
                "TARJETA",
                "4242424242424242",
                "Acme Admin",
                "12/28",
                "123"
        );

        UpgradePlanResponse expectedResponse = new UpgradePlanResponse(
                3,
                "Business",
                BigDecimal.valueOf(89.00),
                "ACTIVO",
                LocalDateTime.now().plusDays(30)
        );

        when(tenantSubscriptionService.upgradePlan(eq(usuarioAdmin), eq(request), any()))
                .thenReturn(expectedResponse);

        ResponseEntity<UpgradePlanResponse> response = tenantSubscriptionController.upgradePlan(usuarioAdmin, request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().planId()).isEqualTo(3);
        assertThat(response.getBody().nombrePlan()).isEqualTo("Business");
        assertThat(response.getBody().nuevoMonto()).isEqualByComparingTo(BigDecimal.valueOf(89.00));
        assertThat(response.getBody().estadoSuscripcion()).isEqualTo("ACTIVO");

        verify(tenantSubscriptionService).upgradePlan(eq(usuarioAdmin), eq(request), any());
    }
}
