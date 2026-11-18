package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.cliente.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import com.saas.crm.security.JwtService;
import com.saas.crm.service.email.EmailVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClientePortalServiceTest {

    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private EnvioRepository envioRepository;
    @Mock
    private PedidoHistorialEstadoRepository pedidoHistorialEstadoRepository;
    @Mock
    private TiendaPublicaService tiendaPublicaService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private EmailVerificationService emailVerificationService;
    @Mock
    private TicketSoporteRepository ticketSoporteRepository;
    @Mock
    private SoporteService soporteService;

    @InjectMocks
    private ClientePortalService clientePortalService;

    private Tenant tenantA;
    private Tenant tenantB;
    private UUID tenantAId;
    private UUID tenantBId;

    @BeforeEach
    void setUp() {
        tenantAId = UUID.randomUUID();
        tenantBId = UUID.randomUUID();

        tenantA = new Tenant();
        tenantA.setId(tenantAId);
        tenantA.setSubdominio("tienda-a");
        tenantA.setNombreComercial("Tienda A");

        tenantB = new Tenant();
        tenantB.setId(tenantBId);
        tenantB.setSubdominio("tienda-b");
        tenantB.setNombreComercial("Tienda B");
    }

    @Test
    @DisplayName("Registro exitoso de un nuevo cliente")
    void registrarCliente_exito() {
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-a")).thenReturn(tenantA);
        when(clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantAId, "juan@test.com"))
                .thenReturn(Optional.empty());
        when(passwordEncoder.encode("Password123")).thenReturn("hashed-pwd");

        when(clienteRepository.save(any(Cliente.class))).thenAnswer(invocation -> {
            Cliente c = invocation.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });

        RegistroClienteRequest req = new RegistroClienteRequest("Juan Perez", "juan@test.com", "70011223", "Password123");
        ClienteAuthResponse resp = clientePortalService.registrarCliente("tienda-a", req);

        assertThat(resp).isNotNull();
        assertThat(resp.token()).isNull();
        assertThat(resp.emailVerificado()).isFalse();
        assertThat(resp.email()).isEqualTo("juan@test.com");
        assertThat(resp.nombre()).isEqualTo("Juan Perez");
        verify(clienteRepository).save(any(Cliente.class));
        verify(emailVerificationService).generarTokenYEnviarCorreoCliente(any(Cliente.class), eq("Tienda A"), eq("tienda-a"));
    }

    @Test
    @DisplayName("Registro falla si la contraseña es débil (menos de 6 chars o sin dígitos)")
    void registrarCliente_passwordDebil_lanzaBadRequest() {
        RegistroClienteRequest reqCorta = new RegistroClienteRequest("Juan", "juan@test.com", "70011223", "abc");
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-a")).thenReturn(tenantA);

        assertThatThrownBy(() -> clientePortalService.registrarCliente("tienda-a", reqCorta))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("al menos 6 caracteres");

        RegistroClienteRequest reqSinNumeros = new RegistroClienteRequest("Juan", "juan@test.com", "70011223", "abcdef");
        assertThatThrownBy(() -> clientePortalService.registrarCliente("tienda-a", reqSinNumeros))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("letra y un número");
    }

    @Test
    @DisplayName("Registro falla si el email ya tiene una cuenta con contraseña en la misma tienda")
    void registrarCliente_emailDuplicadoMismoTenant_lanzaBadRequest() {
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-a")).thenReturn(tenantA);

        Cliente existente = new Cliente();
        existente.setId(UUID.randomUUID());
        existente.setTenant(tenantA);
        existente.setEmail("juan@test.com");
        existente.setPasswordHash("already-hashed");

        when(clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantAId, "juan@test.com"))
                .thenReturn(Optional.of(existente));

        RegistroClienteRequest req = new RegistroClienteRequest("Juan Perez", "juan@test.com", "70011223", "Password123");

        assertThatThrownBy(() -> clientePortalService.registrarCliente("tienda-a", req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Ya existe una cuenta");
    }

    @Test
    @DisplayName("Multitenant: El mismo email puede registrarse independientemente en tiendas distintas")
    void registrarCliente_mismoEmailEnTiendasDistintas_permiteRegistro() {
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-a")).thenReturn(tenantA);
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-b")).thenReturn(tenantB);

        when(clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantAId, "comun@test.com"))
                .thenReturn(Optional.empty());
        when(clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantBId, "comun@test.com"))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode(anyString())).thenReturn("hashed-pwd");
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });

        RegistroClienteRequest req = new RegistroClienteRequest("Carlos", "comun@test.com", "71112233", "SecurePass1");

        ClienteAuthResponse respA = clientePortalService.registrarCliente("tienda-a", req);
        ClienteAuthResponse respB = clientePortalService.registrarCliente("tienda-b", req);

        assertThat(respA.tenantId()).isEqualTo(tenantAId);
        assertThat(respB.tenantId()).isEqualTo(tenantBId);
        assertThat(respA.emailVerificado()).isFalse();
        assertThat(respB.emailVerificado()).isFalse();
        assertThat(respA.token()).isNull();
        assertThat(respB.token()).isNull();
        verify(emailVerificationService, times(2)).generarTokenYEnviarCorreoCliente(any(Cliente.class), anyString(), anyString());
    }

    @Test
    @DisplayName("Login exitoso con credenciales correctas reinicia intentos")
    void loginCliente_exito() {
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-a")).thenReturn(tenantA);

        Cliente cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setTenant(tenantA);
        cliente.setEmail("carlos@test.com");
        cliente.setRazonSocialONombre("Carlos Gomez");
        cliente.setPasswordHash("hashed-val");
        cliente.setActivo(true);
        cliente.setIntentosFallidos(2);

        when(clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantAId, "carlos@test.com"))
                .thenReturn(Optional.of(cliente));
        when(passwordEncoder.matches("Password123", "hashed-val")).thenReturn(true);
        when(jwtService.generateClienteToken(cliente, tenantAId, "tienda-a")).thenReturn("token-login-ok");
        when(clienteRepository.save(cliente)).thenReturn(cliente);

        LoginClienteRequest req = new LoginClienteRequest("carlos@test.com", "Password123");
        ClienteAuthResponse resp = clientePortalService.loginCliente("tienda-a", req);

        assertThat(resp.token()).isEqualTo("token-login-ok");
        assertThat(cliente.getIntentosFallidos()).isEqualTo(0);
        assertThat(cliente.getBloqueadoHasta()).isNull();
    }

    @Test
    @DisplayName("Login falla por contraseña incorrecta e incrementa intentos; bloquea a los 5 fallos")
    void loginCliente_limiteIntentos_bloqueoTemporal() {
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-a")).thenReturn(tenantA);

        Cliente cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setTenant(tenantA);
        cliente.setEmail("carlos@test.com");
        cliente.setPasswordHash("hashed-val");
        cliente.setActivo(true);
        cliente.setIntentosFallidos(4);

        when(clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantAId, "carlos@test.com"))
                .thenReturn(Optional.of(cliente));
        when(passwordEncoder.matches("WrongPass1", "hashed-val")).thenReturn(false);

        LoginClienteRequest req = new LoginClienteRequest("carlos@test.com", "WrongPass1");

        assertThatThrownBy(() -> clientePortalService.loginCliente("tienda-a", req))
                .isInstanceOf(ResponseStatusException.class)
                .matches(e -> ((ResponseStatusException) e).getStatusCode().value() == 429);

        assertThat(cliente.getIntentosFallidos()).isEqualTo(5);
        assertThat(cliente.getBloqueadoHasta()).isNotNull();
        assertThat(cliente.getBloqueadoHasta()).isAfter(LocalDateTime.now().plusMinutes(14));
    }

    @Test
    @DisplayName("Login falla con 403 si el email no ha sido verificado")
    void loginCliente_emailNoVerificado_lanzaForbidden() {
        when(tiendaPublicaService.resolverTenantPorSubdominio("tienda-a")).thenReturn(tenantA);

        Cliente cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setTenant(tenantA);
        cliente.setEmail("carlos@test.com");
        cliente.setPasswordHash("hashed-val");
        cliente.setActivo(true);
        cliente.setEmailVerificado(false);

        when(clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantAId, "carlos@test.com"))
                .thenReturn(Optional.of(cliente));
        when(passwordEncoder.matches("Password123", "hashed-val")).thenReturn(true);

        LoginClienteRequest req = new LoginClienteRequest("carlos@test.com", "Password123");

        assertThatThrownBy(() -> clientePortalService.loginCliente("tienda-a", req))
                .isInstanceOf(ResponseStatusException.class)
                .matches(e -> ((ResponseStatusException) e).getStatusCode().value() == 403)
                .hasMessageContaining("requiere verificación");
    }

    @Test
    @DisplayName("Seguridad: Un cliente no puede ver el pedido de otro cliente cambiando el id")
    void obtenerDetallePedido_pedidoDeOtroCliente_lanzaNotFound() {
        UUID clienteAutenticadoId = UUID.randomUUID();
        UUID pedidoIdDeOtro = UUID.randomUUID();

        Cliente cli = new Cliente();
        cli.setId(clienteAutenticadoId);
        cli.setEmail("cliente@test.com");
        when(clienteRepository.findByIdAndTenantId(clienteAutenticadoId, tenantAId))
                .thenReturn(Optional.of(cli));

        when(pedidoRepository.findByIdAndTenantIdAndClienteIdOrEmailWithRelations(pedidoIdDeOtro, tenantAId, clienteAutenticadoId, "cliente@test.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> clientePortalService.obtenerDetallePedido(tenantAId, clienteAutenticadoId, pedidoIdDeOtro))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No se encontró el pedido solicitado");
    }

    @Test
    @DisplayName("Consulta de detalle de pedido propio con línea de tiempo estructurada")
    void obtenerDetallePedido_pedidoPropio_retornaDetalleYTimeline() {
        UUID clienteId = UUID.randomUUID();
        UUID pedidoId = UUID.randomUUID();

        Cliente cli = new Cliente();
        cli.setId(clienteId);
        cli.setEmail("juan@test.com");
        when(clienteRepository.findByIdAndTenantId(clienteId, tenantAId))
                .thenReturn(Optional.of(cli));

        Pedido p = new Pedido();
        p.setId(pedidoId);
        p.setTenant(tenantA);
        p.setCliente(cli);
        p.setNumeroPedido("WEB-2026-0001");
        p.setCreatedAt(LocalDateTime.now().minusHours(2));
        p.setTotal(new BigDecimal("350.00"));
        p.setEstado("COMPLETADO");
        p.setMetodoPago("QR");

        Envio env = new Envio();
        env.setPedido(p);
        env.setModalidad("DELIVERY_DOMICILIO");
        env.setEstadoEnvio("PREPARACION");
        env.setGuiaTracking("TRK-12345");

        when(pedidoRepository.findByIdAndTenantIdAndClienteIdOrEmailWithRelations(pedidoId, tenantAId, clienteId, "juan@test.com"))
                .thenReturn(Optional.of(p));
        when(envioRepository.findByTenantIdAndPedidoId(tenantAId, pedidoId))
                .thenReturn(Optional.of(env));

        PedidoHistorialEstado h1 = new PedidoHistorialEstado(tenantA, p, "PENDIENTE", "Pedido creado");
        h1.setFecha(p.getCreatedAt());
        PedidoHistorialEstado h2 = new PedidoHistorialEstado(tenantA, p, "PAGADO", "Pago QR confirmado");
        h2.setFecha(p.getCreatedAt().plusMinutes(5));

        when(pedidoHistorialEstadoRepository.findByTenantIdAndPedidoIdOrderByFechaAsc(tenantAId, pedidoId))
                .thenReturn(List.of(h1, h2));

        ClientePedidoDetalleResponse resp = clientePortalService.obtenerDetallePedido(tenantAId, clienteId, pedidoId);

        assertThat(resp).isNotNull();
        assertThat(resp.numeroPedido()).isEqualTo("WEB-2026-0001");
        assertThat(resp.estado()).isEqualTo("EN_PREPARACION");
        assertThat(resp.lineaDeTiempo()).isNotEmpty();
        // Verificar que hay 4 etapas
        assertThat(resp.lineaDeTiempo()).hasSize(4);
        // Etapa 0: PENDIENTE completado
        assertThat(resp.lineaDeTiempo().get(0).estado()).isEqualTo("PENDIENTE");
        assertThat(resp.lineaDeTiempo().get(0).completado()).isTrue();
        // Etapa 1: PAGADO completado
        assertThat(resp.lineaDeTiempo().get(1).estado()).isEqualTo("PAGADO");
        assertThat(resp.lineaDeTiempo().get(1).completado()).isTrue();
        // Etapa 2: EN_PREPARACION es el actual
        assertThat(resp.lineaDeTiempo().get(2).estado()).isEqualTo("EN_PREPARACION");
        assertThat(resp.lineaDeTiempo().get(2).actual()).isTrue();
        // Etapa 3: ENTREGADO no completado
        assertThat(resp.lineaDeTiempo().get(3).estado()).isEqualTo("ENTREGADO");
        assertThat(resp.lineaDeTiempo().get(3).completado()).isFalse();
    }

    @Test
    @DisplayName("Editar datos y dirección del cliente")
    void actualizarPerfil_exito() {
        UUID clienteId = UUID.randomUUID();
        Cliente c = new Cliente();
        c.setId(clienteId);
        c.setTenant(tenantA);
        c.setRazonSocialONombre("Nombre Anterior");
        c.setEmail("cliente@test.com");
        c.setTelefono("70000000");

        when(clienteRepository.findByIdAndTenantId(clienteId, tenantAId)).thenReturn(Optional.of(c));
        when(clienteRepository.save(c)).thenReturn(c);

        ClienteActualizarPerfilRequest req = new ClienteActualizarPerfilRequest("Nombre Nuevo", "71111111", "Av. Principal 123", "9876543");
        ClientePerfilResponse resp = clientePortalService.actualizarPerfil(tenantAId, clienteId, req);

        assertThat(resp.nombre()).isEqualTo("Nombre Nuevo");
        assertThat(resp.telefono()).isEqualTo("71111111");
        assertThat(resp.direccion()).isEqualTo("Av. Principal 123");
        assertThat(resp.ciNit()).isEqualTo("9876543");
    }

    @Test
    @DisplayName("Listar pedidos del cliente retorna pedidos por clienteId o email")
    void listarPedidosCliente_exito() {
        UUID clienteId = UUID.randomUUID();
        Cliente c = new Cliente();
        c.setId(clienteId);
        c.setEmail("cliente@test.com");

        when(clienteRepository.findByIdAndTenantId(clienteId, tenantAId)).thenReturn(Optional.of(c));

        Pedido p = new Pedido();
        p.setId(UUID.randomUUID());
        p.setTenant(tenantA);
        p.setNumeroPedido("WEB-2026-9999");
        p.setCreatedAt(LocalDateTime.now());
        p.setTotal(new BigDecimal("120.00"));
        p.setEstado("COMPLETADO");

        when(pedidoRepository.findByTenantIdAndClienteIdOrEmail(tenantAId, clienteId, "cliente@test.com"))
                .thenReturn(List.of(p));
        when(envioRepository.findByTenantId(tenantAId)).thenReturn(Collections.emptyList());

        PageResponse<ClientePedidoResumenResponse> resp = clientePortalService.listarPedidosCliente(
                tenantAId, clienteId, null, org.springframework.data.domain.PageRequest.of(0, 10));

        assertThat(resp.content()).hasSize(1);
        assertThat(resp.content().get(0).numeroPedido()).isEqualTo("WEB-2026-9999");
    }
}

