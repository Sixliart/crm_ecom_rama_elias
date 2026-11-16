package com.saas.crm.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuración central de Spring Security 6 para el API stateless.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Deshabilitar CSRF (API stateless con JWT)
                .csrf(AbstractHttpConfigurer::disable)

                // Configurar CORS con las fuentes permitidas
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // Sin estado de sesión HTTP
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Reglas de autorización
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/v1/auth/**", "/api/v1/public/**", "/api/public/**", "/api/v1/tienda/**", "/uploads/**", "/error").permitAll()
                        .requestMatchers("/api/cliente/**", "/api/v1/cliente/**").hasRole("CLIENTE")
                        .requestMatchers("/api/admin/tema", "/api/admin/tema/**")
                                .hasRole("ADMIN_EMPRESA")
                        .requestMatchers("/api/v1/usuarios/me", "/api/v1/usuarios/me/**")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers("/api/permisos/campos/me", "/api/v1/permisos/campos/me")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/permisos/campos", "/api/v1/permisos/campos")
                                .hasAnyRole("ADMIN_EMPRESA", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/permisos/campos", "/api/v1/permisos/campos")
                                .hasAnyRole("ADMIN_EMPRESA", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/tenant/configuracion")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers("/api/reportes/**", "/api/v1/reportes/**")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers("/api/dashboard/**", "/api/v1/dashboard/**")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/admin/pedidos", "/api/v1/admin/pedidos/**")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/admin/inventario", "/api/v1/admin/inventario/**")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/admin/soporte", "/api/v1/admin/soporte/**")
                                .hasAnyRole("ADMIN_EMPRESA", "VENDEDOR", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/admin/importacion", "/api/v1/admin/importacion/**")
                                .hasRole("ADMIN_EMPRESA")
                        .requestMatchers("/api/admin/**", "/api/v1/admin/**").hasAnyRole("ADMIN_EMPRESA", "SUPER_ADMIN", "VENDEDOR")
                        .anyRequest().authenticated())

                // Registrar el filtro JWT antes del filtro de autenticación estándar
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS: permite peticiones desde el frontend Angular en localhost / 127.0.0.1.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of(
                "http://localhost:[*]",
                "http://127.0.0.1:[*]",
                "http://localhost:4200",
                "http://127.0.0.1:4200"
        ));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization", "X-Tenant-Id", "X-Session-Token", "X-Tenant-Subdomain", "Content-Disposition"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * Encoder de contraseñas BCrypt expuesto como bean reutilizable.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
