package com.saas.crm.service;

import com.saas.crm.domain.enums.Widget;
import com.saas.crm.dto.dashboard.DashboardConfigItemDTO;
import com.saas.crm.repository.DashboardConfigRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.TenantContext;
import com.saas.crm.service.dashboard.DashboardService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private NamedParameterJdbcTemplate jdbcTemplate;

    @Mock
    private DashboardConfigRepository dashboardConfigRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TenantRepository tenantRepository;

    @InjectMocks
    private DashboardService dashboardService;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID usuarioId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(tenantId);
        TenantContext.setUserId(usuarioId);
        TenantContext.setUserRole("ROLE_ADMIN_EMPRESA");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Widget enum debe reconocer nombres con guiones y minúsculas")
    void testWidgetFromString() {
        assertThat(Widget.fromString("balance-del-mes")).contains(Widget.BALANCE_DEL_MES);
        assertThat(Widget.fromString("VENTAS_HOY_VS_AYER")).contains(Widget.VENTAS_HOY_VS_AYER);
        assertThat(Widget.fromString("stock_bajo")).contains(Widget.STOCK_BAJO);
        assertThat(Widget.fromString("invalido")).isEmpty();
    }

    @Test
    @DisplayName("El vendedor no debe tener permiso para acceder al widget de ventas por vendedor")
    void testPermisosVendedor() {
        TenantContext.setUserRole("ROLE_VENDEDOR");

        assertThat(Widget.VENTAS_POR_VENDEDOR.esPermitidoParaRol("ROLE_VENDEDOR")).isFalse();
        assertThat(Widget.MARGEN_POR_PRODUCTO.esPermitidoParaRol("ROLE_VENDEDOR")).isFalse();
        assertThat(Widget.BALANCE_DEL_MES.esPermitidoParaRol("ROLE_VENDEDOR")).isTrue();
        assertThat(Widget.VENTAS_HOY_VS_AYER.esPermitidoParaRol("ROLE_VENDEDOR")).isTrue();

        assertThatThrownBy(() -> dashboardService.obtenerDatosWidget("VENTAS_POR_VENDEDOR", LocalDate.now(), LocalDate.now()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Acceso denegado");
    }

    @Test
    @DisplayName("Admin Empresa debe tener permiso para acceder a todos los widgets clave")
    void testPermisosAdminEmpresa() {
        for (Widget w : Widget.values()) {
            assertThat(w.esPermitidoParaRol("ROLE_ADMIN_EMPRESA")).isTrue();
        }
    }

    @Test
    @DisplayName("Super Admin SaaS debe tener permiso para acceder a todos los widgets y configurar sin tenantId")
    void testSuperAdminAccesoGlobal() {
        TenantContext.setTenantId(null);
        TenantContext.setUserRole("ROLE_SUPER_ADMIN");

        for (Widget w : Widget.values()) {
            assertThat(w.esPermitidoParaRol("ROLE_SUPER_ADMIN")).isTrue();
        }

        List<DashboardConfigItemDTO> config = dashboardService.obtenerConfiguracionUsuario();
        assertThat(config).isNotEmpty();
        assertThat(config).allMatch(DashboardConfigItemDTO::getPermitido);
    }

    @Test
    @DisplayName("Listar catálogo de widgets debe marcar permitidos según el rol activo")
    void testListarCatalogoWidgets() {
        TenantContext.setUserRole("ROLE_VENDEDOR");
        List<DashboardConfigItemDTO> catalogo = dashboardService.listarCatalogoWidgets();

        assertThat(catalogo).hasSize(10);
        DashboardConfigItemDTO ventasPorVendedor = catalogo.stream()
                .filter(w -> w.getWidget().equals("VENTAS_POR_VENDEDOR"))
                .findFirst()
                .orElseThrow();

        assertThat(ventasPorVendedor.getPermitido()).isFalse();

        DashboardConfigItemDTO balance = catalogo.stream()
                .filter(w -> w.getWidget().equals("BALANCE_DEL_MES"))
                .findFirst()
                .orElseThrow();

        assertThat(balance.getPermitido()).isTrue();
    }

    @Test
    @DisplayName("Debe adaptar títulos dinámicos y escalas según el rango de fechas (Hoy, 7 días, Mes)")
    void testTitulosDinamicosSegunEscala() {
        org.mockito.Mockito.when(jdbcTemplate.queryForMap(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class)))
                .thenReturn(java.util.Map.of("total_ventas", java.math.BigDecimal.ZERO, "cantidad_pedidos", 0L, "total_reembolsos", java.math.BigDecimal.ZERO, "cantidad_reembolsos", 0L));
        org.mockito.Mockito.when(jdbcTemplate.queryForObject(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class), org.mockito.ArgumentMatchers.eq(java.math.BigDecimal.class)))
                .thenReturn(java.math.BigDecimal.ZERO);

        LocalDate hoy = LocalDate.now();

        // 1 día
        var resHoy = dashboardService.obtenerDatosWidget("BALANCE_DEL_MES", hoy, hoy);
        assertThat(resHoy.getTitulo()).isEqualTo("Balance (Hoy)");

        // 7 días
        var res7Dias = dashboardService.obtenerDatosWidget("BALANCE_DEL_MES", hoy.minusDays(6), hoy);
        assertThat(res7Dias.getTitulo()).isEqualTo("Balance (Últimos 7 días)");

        // 30 días
        var resMes = dashboardService.obtenerDatosWidget("BALANCE_DEL_MES", hoy.minusDays(29), hoy);
        assertThat(resMes.getTitulo()).isEqualTo("Balance (Este Mes)");
    }

    @Test
    @DisplayName("resolverRangoComparativo debe garantizar períodos de exactamente igual tamaño")
    void testPeriodosComparativosIgualTamano() {
        LocalDate hoy = LocalDate.of(2026, 11, 15);

        // 1. Escala HOY (1 día) -> Hoy vs Ayer
        var rangoHoy = dashboardService.resolverRangoComparativo(hoy, hoy);
        assertThat(rangoHoy.diasRango()).isEqualTo(1);
        assertThat(rangoHoy.escala()).isEqualTo("HOY");
        assertThat(rangoHoy.fInicioActual()).isEqualTo(hoy);
        assertThat(rangoHoy.fFinActual()).isEqualTo(hoy);
        assertThat(rangoHoy.fInicioAnterior()).isEqualTo(hoy.minusDays(1));
        assertThat(rangoHoy.fFinAnterior()).isEqualTo(hoy.minusDays(1));
        assertThat(java.time.temporal.ChronoUnit.DAYS.between(rangoHoy.fInicioAnterior(), rangoHoy.fFinAnterior()) + 1).isEqualTo(1);
        assertThat(rangoHoy.tituloVentas()).isEqualTo("Ventas: Hoy vs Ayer");

        // 2. Escala 7 DÍAS -> Últimos 7 días vs 7 días anteriores (14 días contando 7)
        LocalDate inicio7 = hoy.minusDays(6);
        var rango7 = dashboardService.resolverRangoComparativo(inicio7, hoy);
        assertThat(rango7.diasRango()).isEqualTo(7);
        assertThat(rango7.escala()).isEqualTo("7_DIAS");
        assertThat(rango7.fInicioActual()).isEqualTo(LocalDate.of(2026, 11, 9));
        assertThat(rango7.fFinActual()).isEqualTo(LocalDate.of(2026, 11, 15));
        assertThat(rango7.fInicioAnterior()).isEqualTo(LocalDate.of(2026, 11, 2));
        assertThat(rango7.fFinAnterior()).isEqualTo(LocalDate.of(2026, 11, 8));
        assertThat(java.time.temporal.ChronoUnit.DAYS.between(rango7.fInicioAnterior(), rango7.fFinAnterior()) + 1).isEqualTo(7);
        assertThat(rango7.tituloVentas()).isEqualTo("Ventas: Últimos 7 días vs 7 días anteriores");

        // 3. Escala MES en curso (1 al 15 de Noviembre) -> vs 1 al 15 de Octubre (mismo tamaño: 15 días)
        LocalDate inicioMes = LocalDate.of(2026, 11, 1);
        var rangoMes = dashboardService.resolverRangoComparativo(inicioMes, hoy);
        assertThat(rangoMes.diasRango()).isEqualTo(15);
        assertThat(rangoMes.escala()).isEqualTo("MES");
        assertThat(rangoMes.fInicioActual()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(rangoMes.fFinActual()).isEqualTo(LocalDate.of(2026, 11, 15));
        assertThat(rangoMes.fInicioAnterior()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(rangoMes.fFinAnterior()).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(java.time.temporal.ChronoUnit.DAYS.between(rangoMes.fInicioAnterior(), rangoMes.fFinAnterior()) + 1).isEqualTo(15);
        assertThat(rangoMes.tituloVentas()).isEqualTo("Ventas: Este mes vs Mes anterior");

        // 4. Escala CUSTOM (10 días) -> 10 días vs 10 días inmediatamente anteriores
        LocalDate inicio10 = hoy.minusDays(9);
        var rangoCustom = dashboardService.resolverRangoComparativo(inicio10, hoy);
        assertThat(rangoCustom.diasRango()).isEqualTo(10);
        assertThat(rangoCustom.escala()).isEqualTo("CUSTOM");
        assertThat(java.time.temporal.ChronoUnit.DAYS.between(rangoCustom.fInicioAnterior(), rangoCustom.fFinAnterior()) + 1).isEqualTo(10);
        assertThat(rangoCustom.tituloVentas()).isEqualTo("Ventas vs Período Anterior (10 días)");
    }

    @Test
    @DisplayName("Widget VENTAS_HOY_VS_AYER debe adaptar su título dinámico y datos comparativos")
    void testVentasComparativasWidget() {
        org.mockito.Mockito.when(jdbcTemplate.queryForMap(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class)))
                .thenReturn(java.util.Map.of("ventas_actual", java.math.BigDecimal.valueOf(1500), "pedidos_actual", 10L, "ventas_ant", java.math.BigDecimal.valueOf(1000), "pedidos_ant", 8L));

        LocalDate hoy = LocalDate.now();

        // 7 días
        var res7Dias = dashboardService.obtenerDatosWidget("VENTAS_HOY_VS_AYER", hoy.minusDays(6), hoy);
        assertThat(res7Dias.getTitulo()).isEqualTo("Ventas: Últimos 7 días vs 7 días anteriores");
        assertThat(res7Dias.getMetadata().get("escala")).isEqualTo("7_DIAS");
        assertThat(res7Dias.getMetadata().get("diasRango")).isEqualTo(7L);

        // Hoy
        var resHoy = dashboardService.obtenerDatosWidget("VENTAS_HOY_VS_AYER", hoy, hoy);
        assertThat(resHoy.getTitulo()).isEqualTo("Ventas: Hoy vs Ayer");
        assertThat(resHoy.getMetadata().get("escala")).isEqualTo("HOY");
    }
}

