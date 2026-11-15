package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.inventario.MovimientoInventarioResponse;
import com.saas.crm.dto.inventario.TransferenciaItemRequest;
import com.saas.crm.dto.inventario.TransferenciaLoteRequest;
import com.saas.crm.dto.inventario.TransferenciaStockRequest;
import com.saas.crm.dto.inventario.TransferenciaStockResponse;
import com.saas.crm.service.KardexService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventarioControllerTest {

    @Mock
    private KardexService kardexService;

    @InjectMocks
    private InventarioController inventarioController;

    private Usuario usuarioAuth;
    private Tenant tenant;
    private UUID tenantId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Comercio Demo");

        usuarioAuth = new Usuario();
        usuarioAuth.setId(UUID.randomUUID());
        usuarioAuth.setEmail("admin@comercio.com");
        usuarioAuth.setTenant(tenant);
    }

    @Test
    @DisplayName("GET /api/v1/admin/inventario/kardex: retorna lista paginada filtrable")
    void listarKardex_exitoso() {
        Pageable pageable = PageRequest.of(0, 15);
        MovimientoInventarioResponse item = new MovimientoInventarioResponse(
                UUID.randomUUID(),
                1,
                "Sucursal Principal",
                "Teclado Gamer",
                "RGB Mecánico",
                "TEC-RGB-01",
                "VENTA",
                1,
                10,
                9,
                "PED-2026-0001",
                "Venta de mostrador",
                "Vendedor Uno",
                LocalDateTime.now()
        );

        when(kardexService.listarMovimientos(eq(tenantId), eq(1), any(), eq("VENTA"), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(item), pageable, 1));

        ResponseEntity<Page<MovimientoInventarioResponse>> respuesta = inventarioController.listarKardex(
                usuarioAuth, 1, null, "VENTA", null, pageable
        );

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(respuesta.getBody()).isNotNull();
        assertThat(respuesta.getBody().getTotalElements()).isEqualTo(1);
        assertThat(respuesta.getBody().getContent().getFirst().sku()).isEqualTo("TEC-RGB-01");
    }

    @Test
    @DisplayName("POST /api/v1/admin/inventario/transferencias: procesa transferencia exitosa")
    void transferirStock_exitoso() {
        UUID varianteId = UUID.randomUUID();
        TransferenciaStockRequest request = new TransferenciaStockRequest(
                1, 2, varianteId, 3, "Traspaso de stock"
        );

        MovimientoInventarioResponse salida = new MovimientoInventarioResponse(
                UUID.randomUUID(), 1, "Sucursal 1", "P", "V", "SKU", "TRANSFERENCIA_SALIDA", 3, 10, 7, "TRASP-001", "M", "Admin", LocalDateTime.now()
        );
        MovimientoInventarioResponse entrada = new MovimientoInventarioResponse(
                UUID.randomUUID(), 2, "Sucursal 2", "P", "V", "SKU", "TRANSFERENCIA_ENTRADA", 3, 2, 5, "TRASP-001", "M", "Admin", LocalDateTime.now()
        );

        TransferenciaStockResponse responseMock = new TransferenciaStockResponse(
                "TRASP-001", "Traspaso completado exitosamente", salida, entrada
        );

        when(kardexService.transferirStock(eq(tenantId), eq(usuarioAuth), eq(request)))
                .thenReturn(responseMock);

        ResponseEntity<TransferenciaStockResponse> respuesta = inventarioController.transferirStock(
                usuarioAuth, null, request
        );

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(respuesta.getBody()).isNotNull();
        assertThat(respuesta.getBody().referenciaDocumento()).isEqualTo("TRASP-001");
        assertThat(respuesta.getBody().salida().cantidad()).isEqualTo(3);
    }

    @Test
    @DisplayName("POST /api/v1/admin/inventario/transferencias/lote: procesa transferencia en lote exitosa")
    void transferirStockLote_exitoso() {
        UUID varianteId1 = UUID.randomUUID();
        UUID varianteId2 = UUID.randomUUID();
        TransferenciaLoteRequest request = new TransferenciaLoteRequest(
                1, 2, "Traspaso múltiple", List.of(
                        new TransferenciaItemRequest(varianteId1, 5),
                        new TransferenciaItemRequest(varianteId2, 3)
                )
        );

        MovimientoInventarioResponse salida1 = new MovimientoInventarioResponse(
                UUID.randomUUID(), 1, "Sucursal 1", "P1", "V1", "SKU1", "TRANSFERENCIA_SALIDA", 5, 10, 5, "TRASP-002", "M", "Admin", LocalDateTime.now()
        );
        MovimientoInventarioResponse entrada1 = new MovimientoInventarioResponse(
                UUID.randomUUID(), 2, "Sucursal 2", "P1", "V1", "SKU1", "TRANSFERENCIA_ENTRADA", 5, 2, 7, "TRASP-002", "M", "Admin", LocalDateTime.now()
        );

        TransferenciaStockResponse responseMock = new TransferenciaStockResponse(
                "TRASP-002", "Traspaso completado exitosamente", salida1, entrada1, List.of(salida1, entrada1)
        );

        when(kardexService.transferirStock(eq(tenantId), eq(usuarioAuth), eq(request)))
                .thenReturn(responseMock);

        ResponseEntity<TransferenciaStockResponse> respuesta = inventarioController.transferirStockLote(
                usuarioAuth, null, request
        );

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(respuesta.getBody()).isNotNull();
        assertThat(respuesta.getBody().referenciaDocumento()).isEqualTo("TRASP-002");
        assertThat(respuesta.getBody().movimientos()).hasSize(2);
    }
}

