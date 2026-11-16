package com.saas.crm.service.reporte;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqlSecurityValidatorTest {

    private SqlSecurityValidator validator;

    @BeforeEach
    void setUp() {
        validator = new SqlSecurityValidator();
    }

    @Test
    @DisplayName("Debe permitir una consulta SELECT válida con filtro de tenantId")
    void testConsultaValida() {
        String sql = "SELECT c.razon_social_o_nombre, c.fecha_nacimiento FROM cliente c WHERE c.tenant_id = :tenantId AND c.razon_social_o_nombre ILIKE 'E%'";
        String resultado = validator.validarYSanitizarSql(sql, "ROLE_ADMIN_EMPRESA");

        assertThat(resultado).contains("SELECT");
        assertThat(resultado).contains("cliente");
        assertThat(resultado).contains(":tenantId");
        assertThat(resultado.toUpperCase()).contains("LIMIT");
    }

    @Test
    @DisplayName("Debe normalizar automáticamente p.fecha hacia p.created_at")
    void testNormalizarFecha() {
        String sql = "SELECT SUM(p.total) FROM pedido p WHERE p.tenant_id = :tenantId AND p.fecha >= CURRENT_DATE";
        String resultado = validator.validarYSanitizarSql(sql, "ROLE_ADMIN_EMPRESA");

        assertThat(resultado).contains("p.created_at");
        assertThat(resultado).doesNotContain("p.fecha");
    }

    @Test
    @DisplayName("Debe rechazar sentencias DROP TABLE")
    void testRechazarDropTable() {
        String sql = "DROP TABLE cliente";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(sql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Debe rechazar sentencias DELETE, UPDATE e INSERT")
    void testRechazarDmlModificacion() {
        String deleteSql = "DELETE FROM cliente WHERE tenant_id = :tenantId";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(deleteSql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);

        String updateSql = "UPDATE cliente SET activo = false WHERE tenant_id = :tenantId";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(updateSql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);

        String insertSql = "INSERT INTO cliente (id, tenant_id) VALUES ('00000000-0000-0000-0000-000000000000', :tenantId)";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(insertSql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Debe rechazar sentencias concatenadas con punto y coma (;)")
    void testRechazarMultiplesConsultas() {
        String sql = "SELECT * FROM cliente WHERE tenant_id = :tenantId; DROP TABLE pedido";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(sql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Debe rechazar llamadas a funciones de sistema peligrosas como pg_sleep o information_schema")
    void testRechazarFuncionesSistema() {
        String sql = "SELECT pg_sleep(10) FROM cliente WHERE tenant_id = :tenantId";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(sql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);

        String sqlInfo = "SELECT * FROM information_schema.tables WHERE tenant_id = :tenantId";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(sqlInfo, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Debe rechazar tablas que no estén en la lista blanca (ej. bitacora_auditoria)")
    void testRechazarTablasFueraDeListaBlanca() {
        String sql = "SELECT * FROM bitacora_auditoria WHERE tenant_id = :tenantId";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(sql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Debe rechazar consultas que omitan el parámetro obligatorio :tenantId")
    void testRechazarSinTenantId() {
        String sql = "SELECT * FROM cliente WHERE activo = true";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(sql, "ROLE_ADMIN_EMPRESA"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("Debe exigir :vendedorId si el usuario tiene rol VENDEDOR y consulta pedidos")
    void testExigirVendedorIdParaRolVendedor() {
        String sqlSinVendedor = "SELECT * FROM pedido p WHERE p.tenant_id = :tenantId";
        assertThatThrownBy(() -> validator.validarYSanitizarSql(sqlSinVendedor, "ROLE_VENDEDOR"))
                .isInstanceOf(ResponseStatusException.class);

        String sqlConVendedor = "SELECT * FROM pedido p WHERE p.tenant_id = :tenantId AND p.vendedor_id = :vendedorId";
        String resultado = validator.validarYSanitizarSql(sqlConVendedor, "ROLE_VENDEDOR");
        assertThat(resultado).contains(":vendedorId");
    }

    @Test
    @DisplayName("Debe generar y verificar correctamente firmas HMAC para prevenir alteraciones")
    void testHmacFirma() {
        UUID tenantId = UUID.randomUUID();
        String sql = "SELECT c.razon_social_o_nombre FROM cliente c WHERE c.tenant_id = :tenantId";
        String rol = "ROLE_ADMIN_EMPRESA";

        String firma = validator.generarFirma(sql, tenantId, rol);
        assertThat(firma).isNotBlank();

        boolean valida = validator.verificarFirma(sql, tenantId, rol, firma);
        assertThat(valida).isTrue();

        // Alterar el SQL debe invalidar la firma
        boolean alterada = validator.verificarFirma(sql + " ORDER BY 1", tenantId, rol, firma);
        assertThat(alterada).isFalse();
    }
}

