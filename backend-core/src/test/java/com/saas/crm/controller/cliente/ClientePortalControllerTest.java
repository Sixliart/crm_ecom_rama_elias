package com.saas.crm.controller.cliente;

import com.saas.crm.dto.cliente.*;
import com.saas.crm.security.TenantContext;
import com.saas.crm.service.ClientePortalService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClientePortalControllerTest {

    @Mock
    private ClientePortalService clientePortalService;

    @InjectMocks
    private ClientePortalController clientePortalController;

    private UUID tenantId;
    private UUID clienteId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        clienteId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);
        TenantContext.setUserId(clienteId);
        TenantContext.setUserRole("ROLE_CLIENTE");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("GET /api/cliente/me obtiene el perfil del cliente en sesión")
    void obtenerMiPerfil_exito() {
        ClientePerfilResponse resp = new ClientePerfilResponse(clienteId, "Pedro Perez", "pedro@test.com", "70011223", "Calle 1", "CI-1234");
        when(clientePortalService.obtenerPerfil(tenantId, clienteId)).thenReturn(resp);

        ResponseEntity<ClientePerfilResponse> entity = clientePortalController.obtenerMiPerfil();

        assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entity.getBody()).isNotNull();
        assertThat(entity.getBody().email()).isEqualTo("pedro@test.com");
    }

    @Test
    @DisplayName("GET /api/cliente/me falla con 401 si TenantContext no tiene tenant o usuario")
    void obtenerMiPerfil_sinSesion_lanza401() {
        TenantContext.clear();

        assertThatThrownBy(() -> clientePortalController.obtenerMiPerfil())
                .isInstanceOf(ResponseStatusException.class)
                .matches(e -> ((ResponseStatusException) e).getStatusCode().value() == 401);
    }

    @Test
    @DisplayName("PUT /api/cliente/me actualiza el perfil del cliente en sesión")
    void actualizarMiPerfil_exito() {
        ClienteActualizarPerfilRequest req = new ClienteActualizarPerfilRequest("Pedro P.", "70011223", "Calle 2", "CI-1234");
        ClientePerfilResponse resp = new ClientePerfilResponse(clienteId, "Pedro P.", "pedro@test.com", "70011223", "Calle 2", "CI-1234");

        when(clientePortalService.actualizarPerfil(tenantId, clienteId, req)).thenReturn(resp);

        ResponseEntity<ClientePerfilResponse> entity = clientePortalController.actualizarMiPerfil(req);

        assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entity.getBody().nombre()).isEqualTo("Pedro P.");
    }

    @Test
    @DisplayName("GET /api/cliente/pedidos lista los pedidos del cliente")
    void listarMisPedidos_exito() {
        PageResponse<ClientePedidoResumenResponse> page = new PageResponse<>(
                List.of(new ClientePedidoResumenResponse(UUID.randomUUID(), "WEB-001", LocalDateTime.now(), new BigDecimal("100"), "PAGADO", "QR", "RETIRO_SUCURSAL", 2)),
                0, 10, 1, 1, true
        );

        when(clientePortalService.listarPedidosCliente(eq(tenantId), eq(clienteId), any(), any(Pageable.class)))
                .thenReturn(page);

        ResponseEntity<PageResponse<ClientePedidoResumenResponse>> entity = clientePortalController.listarMisPedidos(null, 0, 10);

        assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entity.getBody().content()).hasSize(1);
    }

    @Test
    @DisplayName("GET /api/cliente/pedidos/{id} obtiene el detalle del pedido")
    void obtenerDetallePedido_exito() {
        UUID pedidoId = UUID.randomUUID();
        ClientePedidoDetalleResponse detalle = new ClientePedidoDetalleResponse(
                pedidoId, "WEB-001", LocalDateTime.now(), new BigDecimal("150"), "EN_PREPARACION", "QR",
                "DELIVERY_DOMICILIO", "Av. 10 #20", "Sucursal 1", "TRK-001", "Envios SRL",
                Collections.emptyList(), Collections.emptyList()
        );

        when(clientePortalService.obtenerDetallePedido(tenantId, clienteId, pedidoId)).thenReturn(detalle);

        ResponseEntity<ClientePedidoDetalleResponse> entity = clientePortalController.obtenerDetallePedido(pedidoId);

        assertThat(entity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(entity.getBody().numeroPedido()).isEqualTo("WEB-001");
    }
}

