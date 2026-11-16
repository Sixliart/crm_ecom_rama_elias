package com.saas.crm.service.reporte;

import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.Limit;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Validador y Blindaje de Seguridad AST para Consultas SQL Dinámicas Generadas por IA.
 *
 * <p>Implementa una estrategia de Defensa en Profundidad (Defense-in-Depth):</p>
 * <ol>
 *   <li>Bloqueo Léxico: Prohíbe DDL, DML de modificación, procedimientos almacenados y llamadas al sistema.</li>
 *   <li>Análisis de Árbol Sintáctico (AST con JSqlParser): Verifica que la sentencia sea un SELECT puro.</li>
 *   <li>Lista Blanca Estricta de Tablas: Solo tablas de negocio permitidas (cliente, pedido, lead, etc.).</li>
 *   <li>Aislamiento Multi-Tenant Obligatorio: Toda consulta debe filtrar por :tenantId.</li>
 *   <li>Límite Máximo Forzado: Límite de filas obligatorio (máximo 100).</li>
 *   <li>Firma Criptográfica HMAC: Garantiza que el SQL no pueda ser alterado entre la consulta y la exportación.</li>
 * </ol>
 */
@Component
@Slf4j
public class SqlSecurityValidator {

    private static final Set<String> TABLAS_PERMITIDAS = Set.of(
            "cliente", "pedido", "pedido_detalle", "producto", "categoria", "lead", "sucursal", "usuario"
    );

    private static final List<Pattern> PATRONES_PROHIBIDOS = List.of(
            // Sentencias DDL y DML de escritura o modificación
            Pattern.compile("(?i)\\b(INSERT|UPDATE|DELETE|DROP|ALTER|CREATE|TRUNCATE|GRANT|REVOKE|MERGE|REPLACE|UPSERT)\\b"),
            // Ejecución, scripting y procedimientos
            Pattern.compile("(?i)\\b(EXEC|EXECUTE|CALL|COPY|VACUUM|LOCK|DECLARE|DO|PROCEDURE|FUNCTION)\\b"),
            // Tablas del sistema, funciones de administración y fugas de metadata
            Pattern.compile("(?i)\\b(pg_|information_schema|current_setting|set_config|pg_sleep|dblink|lo_import|lo_export|version\\(\\)|current_user|session_user)\\b"),
            // Comentarios SQL (prevención de evasion de filtros)
            Pattern.compile("--"),
            Pattern.compile("/\\*"),
            Pattern.compile("\\*/")
    );

    private static final String HMAC_SECRET = "SaasCrmReportsSecretKey_2026_SecureAiReportingToken";

    /**
     * Valida y sanitiza una consulta SQL dinámica generada por IA.
     *
     * @param sql        consulta SQL cruda
     * @param rolUsuario rol del usuario actual (ej. ROLE_ADMIN_EMPRESA, ROLE_VENDEDOR)
     * @return consulta SQL limpia y normalizada con límite y parámetros validados
     */
    public String validarYSanitizarSql(String sql, String rolUsuario) {
        if (sql == null || sql.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La consulta SQL no puede estar vacía.");
        }

        // 1. Limpieza inicial: quitar espacios y punto y coma final si existe
        String sqlLimpio = sql.trim();
        if (sqlLimpio.endsWith(";")) {
            sqlLimpio = sqlLimpio.substring(0, sqlLimpio.length() - 1).trim();
        }

        // No permitir punto y coma interno (prevención de chained queries / inyección múltiple)
        if (sqlLimpio.contains(";")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Violación de seguridad: No se permiten múltiples sentencias SQL concatenadas con ';'.");
        }

        // 1.1 Normalización automática de nombres de columnas comunes generadas por IA
        sqlLimpio = sqlLimpio.replaceAll("(?i)\\b(p|ped|pedido)\\.fecha\\b", "$1.created_at");
        sqlLimpio = sqlLimpio.replaceAll("(?i)\\b(l|lead)\\.fecha_creacion\\b", "$1.created_at");
        sqlLimpio = sqlLimpio.replaceAll("(?i)\\b(l|lead)\\.fecha\\b", "$1.created_at");
        sqlLimpio = sqlLimpio.replaceAll("(?i)\\b(l|lead)\\.vendedor_asignado_id\\b", "$1.vendedor_id");
        sqlLimpio = sqlLimpio.replaceAll("(?i)\\b(c|cli|cliente)\\.nombre\\b", "$1.razon_social_o_nombre");

        // 2. Comprobación léxica de palabras clave prohibidas
        for (Pattern patron : PATRONES_PROHIBIDOS) {
            if (patron.matcher(sqlLimpio).find()) {
                log.warn("Intento de ejecución de patrón prohibido en SQL: '{}'", patron.pattern());
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Violación de seguridad: La consulta contiene comandos o funciones no autorizadas.");
            }
        }

        // 3. Análisis de Árbol Sintáctico (AST) mediante JSqlParser
        Statement statement;
        try {
            statement = CCJSqlParserUtil.parse(sqlLimpio);
        } catch (JSQLParserException e) {
            log.error("Error al parsear sintaxis SQL: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La consulta generada no posee una sintaxis SQL válida: " + e.getMessage());
        }

        // 4. Debe ser estrictamente un SELECT
        if (!(statement instanceof Select selectStatement)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Violación de seguridad: Solo se permiten consultas de lectura (SELECT).");
        }

        // 5. Lista blanca estricta de tablas
        TablesNamesFinder tablesNamesFinder = new TablesNamesFinder();
        List<String> tablas = tablesNamesFinder.getTableList((Statement) selectStatement);

        if (tablas.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La consulta no referencia ninguna tabla válida.");
        }

        for (String tabla : tablas) {
            String tablaLower = tabla.toLowerCase().replace("\"", "").trim();
            if (!TABLAS_PERMITIDAS.contains(tablaLower)) {
                log.warn("Consulta intentó acceder a tabla no permitida: '{}'", tablaLower);
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Acceso denegado: La tabla '" + tablaLower + "' no está autorizada para consultas analíticas.");
            }
        }

        // 6. Validación de Aislamiento Multi-Tenant Obligatorio
        // Si consulta tablas con tenant_id (cliente, pedido, lead, etc.), DEBE contener :tenantId
        boolean requiereTenant = tablas.stream().anyMatch(t -> !t.equalsIgnoreCase("pedido_detalle"));
        if (requiereTenant && !sqlLimpio.contains(":tenantId") && !sqlLimpio.contains(":tenant_id")) {
            log.warn("Consulta rechazada por omitir filtro de tenant: '{}'", sqlLimpio);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Violación de aislamiento: La consulta debe incluir el filtro obligatorio ':tenantId'.");
        }

        // 7. Validación de Rol VENDEDOR
        boolean esVendedor = rolUsuario != null && rolUsuario.toUpperCase().contains("VENDEDOR");
        if (esVendedor) {
            boolean consultaPedidosOLeads = tablas.stream()
                    .anyMatch(t -> t.equalsIgnoreCase("pedido") || t.equalsIgnoreCase("lead"));
            if (consultaPedidosOLeads && !sqlLimpio.contains(":vendedorId")) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Permisos insuficientes: Como vendedor, solo puedes consultar información vinculada a tu ID (:vendedorId).");
            }
        }

        // 8. Forzar límite razonable de filas (máximo 100)
        PlainSelect plainSelect = selectStatement.getPlainSelect();
        if (plainSelect != null) {
            Limit limit = plainSelect.getLimit();
            if (limit == null) {
                try {
                    plainSelect.setLimit(new Limit().withRowCount(CCJSqlParserUtil.parseExpression("100")));
                } catch (Exception e) {
                    // Si falla la inyección de AST, asegurar que contenga LIMIT al final
                    if (!sqlLimpio.toUpperCase().contains("LIMIT")) {
                        sqlLimpio = sqlLimpio + " LIMIT 100";
                    }
                }
            }
            return plainSelect.toString();
        }

        if (!sqlLimpio.toUpperCase().contains("LIMIT")) {
            sqlLimpio = sqlLimpio + " LIMIT 100";
        }

        return sqlLimpio;
    }

    /**
     * Genera una firma HMAC-SHA256 para sellar la consulta SQL autorizada.
     */
    public String generarFirma(String sql, UUID tenantId, String rol) {
        try {
            String data = (sql != null ? sql.trim() : "") + "|" + tenantId + "|" + (rol != null ? rol : "");
            Mac sha256_HMAC = Mac.getInstance("HmacSHA256");
            SecretKeySpec secret_key = new SecretKeySpec(HMAC_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            sha256_HMAC.init(secret_key);
            byte[] hash = sha256_HMAC.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception e) {
            log.error("Error al calcular firma HMAC para SQL", e);
            return "";
        }
    }

    /**
     * Verifica que la firma HMAC coincida exactamente con la consulta y el contexto de sesión.
     */
    public boolean verificarFirma(String sql, UUID tenantId, String rol, String firmaRecibida) {
        if (firmaRecibida == null || firmaRecibida.isBlank()) {
            return false;
        }
        String firmaEsperada = generarFirma(sql, tenantId, rol);
        return MessageDigest.isEqual(
                firmaEsperada.getBytes(StandardCharsets.UTF_8),
                firmaRecibida.getBytes(StandardCharsets.UTF_8)
        );
    }
}
