package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.soporte.*;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SoporteServiceTest {

    @Mock
    private TicketSoporteRepository ticketSoporteRepository;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private EnvioRepository envioRepository;

    @InjectMocks
    private SoporteService soporteService;

    private Tenant tenant;
    private Cliente cliente;
    private Pedido pedido;
    private Usuario agente;

    @BeforeEach
    void setUp() {
        tenant = new Tenant();
        tenant.setId(UUID.randomUUID());
        tenant.setSubdominio("acmecorp");
        tenant.setNombreComercial("Acme Corporation");
        tenant.setActivo(true);

        cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setTenant(tenant);
        cliente.setRazonSocialONombre("Carlos Morales");
        cliente.setEmail("carlos.morales@example.com");

        pedido = new Pedido();
        pedido.setId(UUID.randomUUID());
        pedido.setTenant(tenant);
        pedido.setCliente(cliente);
        pedido.setNumeroPedido("PED-2026-001");
        pedido.setEstado("COMPLETADO");
        pedido.setTotal(new BigDecimal("150.00"));
        pedido.setNombreComprador("Carlos Morales");
        pedido.setEmailComprador("carlos.morales@example.com");
        pedido.setTelefonoComprador("+591 70012345");

        agente = new Usuario();
        agente.setId(UUID.randomUUID());
        agente.setTenant(tenant);
        agente.setNombreCompleto("Agente Soporte");
        agente.setEmail("soporte@acmecorp.com");
    }

    @Test
    @DisplayName("crearTicketPublico crea el reclamo exitosamente con correlativo TCK-... y prioridad adecuada")
    void crearTicketPublico_exitoso() {
        TicketPublicoCreateRequest request = new TicketPublicoCreateRequest(
                "PED-2026-001",
                "Carlos Morales",
                "carlos.morales@example.com",
                "+591 70012345",
                "Producto dañado",
                "El paquete llegó con la caja rota y el producto no enciende."
        );

        when(tenantRepository.findBySubdominioIgnoreCase("acmecorp")).thenReturn(Optional.of(tenant));
        when(pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(eq(tenant.getId()), eq("PED-2026-001")))
                .thenReturn(Optional.of(pedido));
        when(ticketSoporteRepository.countByTenantId(tenant.getId())).thenReturn(0L);
        when(ticketSoporteRepository.existsByTenantIdAndNumeroTicket(eq(tenant.getId()), anyString())).thenReturn(false);
        when(envioRepository.findByPedidoId(pedido.getId())).thenReturn(Optional.empty());

        when(ticketSoporteRepository.save(any(TicketSoporte.class))).thenAnswer(invocation -> {
            TicketSoporte t = invocation.getArgument(0);
            t.setId(UUID.randomUUID());
            t.setCreatedAt(LocalDateTime.now());
            return t;
        });

        TicketSoporteResponse response = soporteService.crearTicketPublico("acmecorp", request);

        assertThat(response).isNotNull();
        assertThat(response.numeroTicket()).startsWith("TCK-" + LocalDate.now().getYear() + "-");
        assertThat(response.asunto()).isEqualTo("Producto dañado");
        assertThat(response.estado()).isEqualTo("ABIERTO");
        assertThat(response.canalOrigen()).isEqualTo("TIENDA_PUBLICA");
        assertThat(response.pedidoId()).isEqualTo(pedido.getId());
        assertThat(response.clienteId()).isEqualTo(cliente.getId());
        verify(ticketSoporteRepository).save(any(TicketSoporte.class));
    }

    @Test
    @DisplayName("crearTicketPublico lanza 404 si el pedido no existe en la tienda")
    void crearTicketPublico_pedidoNoExiste_lanza404() {
        TicketPublicoCreateRequest request = new TicketPublicoCreateRequest(
                "PED-INEXISTENTE",
                "Juan Perez",
                "juan@example.com",
                null,
                "Consulta",
                "No sé cuándo llega mi pedido."
        );

        when(tenantRepository.findBySubdominioIgnoreCase("acmecorp")).thenReturn(Optional.of(tenant));
        when(pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(eq(tenant.getId()), eq("PED-INEXISTENTE")))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> soporteService.crearTicketPublico("acmecorp", request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No encontramos ninguna orden");

        verify(ticketSoporteRepository, never()).save(any());
    }

    @Test
    @DisplayName("crearTicketAdmin registra ticket interno con canal ADMIN_PEDIDO")
    void crearTicketAdmin_exitoso() {
        TicketAdminCreateRequest request = new TicketAdminCreateRequest(
                pedido.getId(),
                cliente.getId(),
                "Carlos Morales",
                "carlos.morales@example.com",
                "+591 70012345",
                "Error en facturación",
                "Cliente solicita corrección de NIT en su factura.",
                "ALTA",
                "ADMIN_PEDIDO"
        );

        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), tenant.getId())).thenReturn(Optional.of(pedido));
        when(clienteRepository.findByIdAndTenantId(cliente.getId(), tenant.getId())).thenReturn(Optional.of(cliente));
        when(ticketSoporteRepository.countByTenantId(tenant.getId())).thenReturn(5L);
        when(ticketSoporteRepository.existsByTenantIdAndNumeroTicket(eq(tenant.getId()), anyString())).thenReturn(false);

        when(ticketSoporteRepository.save(any(TicketSoporte.class))).thenAnswer(invocation -> {
            TicketSoporte t = invocation.getArgument(0);
            t.setId(UUID.randomUUID());
            t.setCreatedAt(LocalDateTime.now());
            return t;
        });

        TicketSoporteResponse response = soporteService.crearTicketAdmin(tenant.getId(), agente, request);

        assertThat(response).isNotNull();
        assertThat(response.asunto()).isEqualTo("Error en facturación");
        assertThat(response.prioridad()).isEqualTo("ALTA");
        assertThat(response.canalOrigen()).isEqualTo("ADMIN_PEDIDO");
        assertThat(response.numeroTicket()).isEqualTo(String.format("TCK-%d-006", LocalDate.now().getYear()));
    }

    @Test
    @DisplayName("actualizarTicket valida aislamiento de tenant para el usuario asignado")
    void actualizarTicket_usuarioDeOtroTenant_lanzaBadRequest() {
        UUID ticketId = UUID.randomUUID();
        UUID otroTenantId = UUID.randomUUID();

        Tenant otroTenant = new Tenant();
        otroTenant.setId(otroTenantId);

        Usuario usuarioInvasor = new Usuario();
        usuarioInvasor.setId(UUID.randomUUID());
        usuarioInvasor.setTenant(otroTenant);

        TicketSoporte ticket = new TicketSoporte();
        ticket.setId(ticketId);
        ticket.setTenant(tenant);
        ticket.setEstado("ABIERTO");
        ticket.setPrioridad("MEDIA");

        when(ticketSoporteRepository.findByIdAndTenantId(ticketId, tenant.getId())).thenReturn(Optional.of(ticket));
        when(usuarioRepository.findById(usuarioInvasor.getId())).thenReturn(Optional.of(usuarioInvasor));

        TicketUpdateRequest request = new TicketUpdateRequest(
                "EN_PROCESO",
                "ALTA",
                usuarioInvasor.getId(),
                "Tomando caso"
        );

        assertThatThrownBy(() -> soporteService.actualizarTicket(tenant.getId(), ticketId, request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("no pertenece a la empresa");
    }

    @Test
    @DisplayName("actualizarTicket establece fechaCierre al pasar a RESUELTO")
    void actualizarTicket_resuelto_estableceFechaCierre() {
        UUID ticketId = UUID.randomUUID();

        TicketSoporte ticket = new TicketSoporte();
        ticket.setId(ticketId);
        ticket.setTenant(tenant);
        ticket.setEstado("ABIERTO");
        ticket.setPrioridad("MEDIA");
        ticket.setFechaCierre(null);

        when(ticketSoporteRepository.findByIdAndTenantId(ticketId, tenant.getId())).thenReturn(Optional.of(ticket));
        when(usuarioRepository.findById(agente.getId())).thenReturn(Optional.of(agente));
        when(ticketSoporteRepository.save(any(TicketSoporte.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TicketUpdateRequest request = new TicketUpdateRequest(
                "RESUELTO",
                "MEDIA",
                agente.getId(),
                "Se reenvió el producto de reemplazo y cliente confirmó recepción."
        );

        TicketSoporteResponse response = soporteService.actualizarTicket(tenant.getId(), ticketId, request);

        assertThat(response.estado()).isEqualTo("RESUELTO");
        assertThat(response.fechaCierre()).isNotNull();
        assertThat(response.respuestaResolucion()).contains("Se reenvió el producto");
    }
}

