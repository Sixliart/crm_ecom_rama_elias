package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.ecommerce.RastreoPedidoPublicoResponse;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TiendaPublicaRastreoServiceTest {

        @Mock
        private TenantRepository tenantRepository;
        @Mock
        private SucursalRepository sucursalRepository;
        @Mock
        private ProductoRepository productoRepository;
        @Mock
        private StockSucursalRepository stockSucursalRepository;
        @Mock
        private PedidoRepository pedidoRepository;
        @Mock
        private EnvioRepository envioRepository;

        @InjectMocks
        private TiendaPublicaService tiendaPublicaService;

        private Tenant tenant;
        private Pedido pedido;
        private Envio envio;

        @BeforeEach
        void setUp() {
                tenant = new Tenant();
                tenant.setId(UUID.randomUUID());
                tenant.setSubdominio("acmecorp");
                tenant.setNombreComercial("Acme Corporation");
                tenant.setMoneda("BOB");

                pedido = new Pedido();
                pedido.setId(UUID.randomUUID());
                pedido.setTenant(tenant);
                pedido.setNumeroPedido("PED-2026-001");
                pedido.setEstado("COMPLETADO");
                pedido.setTotal(new BigDecimal("185.00"));
                pedido.setNombreComprador("Juan Perez");
                pedido.setEmailComprador("juan.perez@example.com");
                pedido.setCreatedAt(LocalDateTime.now().minusHours(2));
                pedido.setDetalles(new ArrayList<>());

                Producto prod = new Producto();
                prod.setNombre("Auriculares Bluetooth Pro");

                VarianteProducto var = new VarianteProducto();
                var.setNombreVariante("Negro Mate");

                PedidoDetalle det = new PedidoDetalle();
                det.setPedido(pedido);
                det.setProducto(prod);
                det.setVariante(var);
                det.setCantidad(1);
                det.setPrecioUnitario(new BigDecimal("185.00"));
                det.setSubtotal(new BigDecimal("185.00"));
                pedido.getDetalles().add(det);

                envio = new Envio();
                envio.setId(UUID.randomUUID());
                envio.setTenant(tenant);
                envio.setPedido(pedido);
                envio.setModalidad("DELIVERY_DOMICILIO");
                envio.setEstadoEnvio("EN_CAMINO");
                envio.setGuiaTracking("TRK-BO-2026-9901");
                envio.setTransportista("PedidosYa Courier");
        }

        @Test
        @DisplayName("rastrearPedido retorna datos públicos de orden y envío sin exponer datos sensibles")
        void rastrearPedido_exitoso() {
                when(tenantRepository.findBySubdominioIgnoreCase(eq("acmecorp"))).thenReturn(Optional.of(tenant));
                when(pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(eq(tenant.getId()), eq("PED-2026-001")))
                                .thenReturn(Optional.of(pedido));
                when(envioRepository.findByTenantIdAndPedidoId(eq(tenant.getId()), eq(pedido.getId())))
                                .thenReturn(Optional.of(envio));

                RastreoPedidoPublicoResponse res = tiendaPublicaService.rastrearPedido("acmecorp", "PED-2026-001",
                                null);

                assertThat(res).isNotNull();
                assertThat(res.numeroPedido()).isEqualTo("PED-2026-001");
                assertThat(res.estadoPedido()).isEqualTo("COMPLETADO");
                assertThat(res.estadoEnvio()).isEqualTo("EN_CAMINO");
                assertThat(res.numeroGuia()).isEqualTo("TRK-BO-2026-9901");
                assertThat(res.transportista()).isEqualTo("PedidosYa Courier");
                assertThat(res.modalidadEntrega()).isEqualTo("DELIVERY_DOMICILIO");
                assertThat(res.total()).isEqualByComparingTo("185.00");
                assertThat(res.moneda()).isEqualTo("BOB");
                assertThat(res.items()).hasSize(1);
                assertThat(res.items().get(0).productoNombre()).isEqualTo("Auriculares Bluetooth Pro");
                assertThat(res.items().get(0).varianteNombre()).isEqualTo("Negro Mate");
        }

        @Test
        @DisplayName("rastrearPedido arroja 404 si la orden no existe en el tenant")
        void rastrearPedido_ordenNoExiste_lanzaResourceNotFound() {
                when(tenantRepository.findBySubdominioIgnoreCase(eq("acmecorp"))).thenReturn(Optional.of(tenant));
                when(pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(eq(tenant.getId()),
                                eq("PED-INEXISTENTE")))
                                .thenReturn(Optional.empty());

                assertThatThrownBy(() -> tiendaPublicaService.rastrearPedido("acmecorp", "PED-INEXISTENTE", null))
                                .isInstanceOf(ResourceNotFoundException.class)
                                .hasMessage("No encontramos ninguna orden con ese código en esta tienda.");
        }

        @Test
        @DisplayName("rastrearPedido arroja 404 si el email proporcionado no coincide con el comprador")
        void rastrearPedido_emailMismatch_lanzaResourceNotFound() {
                when(tenantRepository.findBySubdominioIgnoreCase(eq("acmecorp"))).thenReturn(Optional.of(tenant));
                when(pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(eq(tenant.getId()), eq("PED-2026-001")))
                                .thenReturn(Optional.of(pedido));

                assertThatThrownBy(() -> tiendaPublicaService.rastrearPedido("acmecorp", "PED-2026-001",
                                "otro.email@falso.com"))
                                .isInstanceOf(ResourceNotFoundException.class)
                                .hasMessage("No encontramos ninguna orden con ese código en esta tienda.");
        }
}
