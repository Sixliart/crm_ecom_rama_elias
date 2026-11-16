package com.saas.crm.service;

import com.saas.crm.domain.entity.Cliente;
import com.saas.crm.domain.entity.Pedido;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.admin.cliente.ClienteAdminCreateRequest;
import com.saas.crm.dto.admin.cliente.ClienteAdminDetailResponse;
import com.saas.crm.dto.admin.cliente.ClienteAdminEstadisticasResponse;
import com.saas.crm.dto.admin.cliente.ClienteAdminListResponse;
import com.saas.crm.repository.ClienteRepository;
import com.saas.crm.repository.PedidoRepository;
import com.saas.crm.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClienteAdminServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private TenantRepository tenantRepository;

    @InjectMocks
    private ClienteAdminService clienteAdminService;

    private UUID tenantId;
    private Tenant tenant;
    private Cliente cliente;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Acme Corp");

        cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setTenant(tenant);
        cliente.setRazonSocialONombre("Carlos Morales");
        cliente.setEmail("carlos@example.com");
        cliente.setTelefono("+591 70000001");
        cliente.setCiNit("1234567");
        cliente.setClvAcumulado(new BigDecimal("350.00"));
        cliente.setActivo(true);
    }

    @Test
    @DisplayName("listarClientes retorna clientes y calcula pedidos y CLV")
    void listarClientes_deberiaRetornarListaConMetricas() {
        when(clienteRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)).thenReturn(List.of(cliente));
        when(pedidoRepository.findUnlinkedPedidosByTenantId(tenantId)).thenReturn(Collections.emptyList());

        Pedido p = new Pedido();
        p.setId(UUID.randomUUID());
        p.setNumeroPedido("WEB-2026-0001");
        p.setTotal(new BigDecimal("350.00"));
        p.setEstado("COMPLETADO");
        p.setCreatedAt(LocalDateTime.now());
        when(pedidoRepository.findByTenantIdAndClienteIdOrderByCreatedAtDesc(tenantId, cliente.getId())).thenReturn(List.of(p));

        List<ClienteAdminListResponse> result = clienteAdminService.listarClientes(tenantId, null, "TODOS");

        assertThat(result).hasSize(1);
        ClienteAdminListResponse item = result.get(0);
        assertThat(item.razonSocialONombre()).isEqualTo("Carlos Morales");
        assertThat(item.email()).isEqualTo("carlos@example.com");
        assertThat(item.totalPedidos()).isEqualTo(1L);
        assertThat(item.clvAcumulado()).isEqualByComparingTo(new BigDecimal("350.00"));
    }

    @Test
    @DisplayName("obtenerClientePorId retorna detalle con pedidos")
    void obtenerClientePorId_deberiaRetornarDetalle() {
        when(clienteRepository.findByIdAndTenantId(cliente.getId(), tenantId)).thenReturn(Optional.of(cliente));
        when(pedidoRepository.findByTenantIdAndClienteIdOrderByCreatedAtDesc(tenantId, cliente.getId())).thenReturn(Collections.emptyList());

        ClienteAdminDetailResponse detalle = clienteAdminService.obtenerClientePorId(tenantId, cliente.getId());

        assertThat(detalle.id()).isEqualTo(cliente.getId());
        assertThat(detalle.razonSocialONombre()).isEqualTo("Carlos Morales");
        assertThat(detalle.pedidos()).isEmpty();
    }

    @Test
    @DisplayName("obtenerEstadisticas calcula KPIs del tenant")
    void obtenerEstadisticas_deberiaCalcularKpisCorrectamente() {
        when(clienteRepository.findByTenantId(tenantId)).thenReturn(List.of(cliente));
        when(pedidoRepository.countByTenantIdAndClienteId(tenantId, cliente.getId())).thenReturn(1L);

        ClienteAdminEstadisticasResponse kpis = clienteAdminService.obtenerEstadisticas(tenantId);

        assertThat(kpis.totalClientes()).isEqualTo(1L);
        assertThat(kpis.clientesActivos()).isEqualTo(1L);
        assertThat(kpis.clientesConCompras()).isEqualTo(1L);
        assertThat(kpis.totalFacturadoClientes()).isEqualByComparingTo(new BigDecimal("350.00"));
        assertThat(kpis.ticketPromedioGeneral()).isEqualByComparingTo(new BigDecimal("350.00"));
    }

    @Test
    @DisplayName("crearCliente persiste y retorna nuevo cliente")
    void crearCliente_deberiaGuardarNuevoCliente() {
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(clienteRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, "maria@test.com")).thenReturn(false);
        when(clienteRepository.existsByTenantIdAndCiNit(tenantId, "7654321")).thenReturn(false);
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(invocation -> {
            Cliente c = invocation.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });

        ClienteAdminCreateRequest req = new ClienteAdminCreateRequest(
                "Maria Lopez",
                "7654321",
                "maria@test.com",
                "+591 71234567",
                "Av. Principal 456"
        );

        ClienteAdminListResponse resp = clienteAdminService.crearCliente(tenantId, req);

        assertThat(resp.razonSocialONombre()).isEqualTo("Maria Lopez");
        assertThat(resp.email()).isEqualTo("maria@test.com");
        assertThat(resp.ciNit()).isEqualTo("7654321");
        assertThat(resp.activo()).isTrue();
    }
}
