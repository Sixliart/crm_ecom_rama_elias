package com.saas.crm.security;

import com.saas.crm.domain.entity.Cliente;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.repository.ClienteRepository;
import com.saas.crm.repository.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Filtro que intercepta cada request, extrae el JWT del header Authorization
 * y establece el contexto de seguridad si el token es válido.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final com.saas.crm.repository.TenantRepository tenantRepository;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        // Si no hay header o no empieza con "Bearer ", continuar sin autenticar
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);

        try {
            final String userEmail = jwtService.extractUsername(jwt);
            final String rol = jwtService.extractRol(jwt);

            // Solo procesar si hay email y no existe ya una autenticación
            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                if ("ROLE_CLIENTE".equals(rol) || "CLIENTE".equals(rol)) {
                    String clienteIdStr = jwtService.extractClienteId(jwt);
                    String tenantIdStr = jwtService.extractTenantId(jwt);

                    UUID clienteId = (clienteIdStr != null && !clienteIdStr.isBlank()) ? UUID.fromString(clienteIdStr) : null;
                    UUID tenantId = (tenantIdStr != null && !tenantIdStr.isBlank()) ? UUID.fromString(tenantIdStr) : null;

                    Cliente cliente = null;
                    if (clienteId != null && tenantId != null) {
                        cliente = clienteRepository.findByIdAndTenantId(clienteId, tenantId).orElse(null);
                    } else {
                        // Fallback defensivo si los claims clienteId o tenantId no vinieron completos
                        String tenantSlug = jwtService.extractTenant(jwt);
                        com.saas.crm.domain.entity.Tenant t = null;
                        if (tenantSlug != null && !tenantSlug.isBlank()) {
                            t = tenantRepository.findBySubdominioIgnoreCase(tenantSlug).orElse(null);
                        }
                        if (t != null) {
                            tenantId = t.getId();
                            cliente = clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantId, userEmail).orElse(null);
                        }
                    }

                    if (cliente != null && !Boolean.FALSE.equals(cliente.getActivo())) {
                        UUID effectiveTenantId = tenantId != null ? tenantId
                                : (cliente.getTenant() != null ? cliente.getTenant().getId() : null);

                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                cliente,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_CLIENTE")));
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);

                        if (effectiveTenantId != null) {
                            TenantContext.setTenantId(effectiveTenantId);
                        }
                        TenantContext.setUserId(cliente.getId());
                        TenantContext.setUserRole("ROLE_CLIENTE");
                    } else {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        return;
                    }
                } else {
                    Usuario usuario = usuarioRepository
                            .findByEmail(userEmail)
                            .orElse(null);

                    if (usuario != null && jwtService.isTokenValid(jwt, usuario)) {
                        if (!usuario.isEnabled() || !Boolean.TRUE.equals(usuario.getActivo())) {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            return;
                        }

                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                usuario,
                                null,
                                usuario.getAuthorities());
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);

                        if (usuario.getTenant() != null) {
                            TenantContext.setTenantId(usuario.getTenant().getId());
                        }
                        TenantContext.setUserId(usuario.getId());
                        TenantContext.setUserRole(usuario.getRol() != null ? usuario.getRol().getNombre() : null);
                    }
                }
            }

            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            // Token inválido o expirado: continuar sin autenticar (la cadena de filtros devolverá 401)
            logger.warn("JWT processing failed: " + ex.getMessage());
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
