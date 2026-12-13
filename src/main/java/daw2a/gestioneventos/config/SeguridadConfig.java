package daw2a.gestioneventos.config;

import tools.jackson.databind.ObjectMapper;
import daw2a.gestioneventos.dto.ApiError;
import daw2a.gestioneventos.seguridad.FiltroJwt;
import daw2a.gestioneventos.seguridad.JwtServicio;
import daw2a.gestioneventos.seguridad.TokenBlacklist;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

import java.time.LocalDateTime;

/**
 * Cadena de seguridad JWT (sin sesiones) de la API.
 * Públicas: {@code POST /auth/login} y {@code POST /auth/register} (y el preflight OPTIONS).
 * Consultas ({@code GET /api/v1/**}): cualquier usuario autenticado.
 * Escritura ({@code POST/PUT/DELETE /api/v1/**}): solo rol ORGANIZADOR (403 en caso contrario).
 */
@Configuration
public class SeguridadConfig {

    private final String origenCors;

    public SeguridadConfig(@Value("${app.cors.allowed-origin:http://localhost:4200}") String origenCors) {
        this.origenCors = origenCors;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public FiltroJwt filtroJwt(JwtServicio jwtServicio,
                               UserDetailsService userDetailsService,
                               TokenBlacklist blacklist) {
        return new FiltroJwt(jwtServicio, userDetailsService, blacklist);
    }

    /**
     * CORS para el cliente Angular: un único origen explícito (nada de {@code *}),
     * métodos y headers necesarios para consumir la API con JWT.
     * El preflight {@code OPTIONS} no requiere autenticación.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(origenCors));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           FiltroJwt filtroJwt,
                                           ObjectMapper objectMapper) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/register").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/h2-console/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/**").hasRole("ORGANIZADOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/**").hasRole("ORGANIZADOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/**").hasRole("ORGANIZADOR")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, ex2) ->
                                writeError(objectMapper, request, response, HttpStatus.UNAUTHORIZED,
                                        "No autenticado: se requiere un JWT válido"))
                        .accessDeniedHandler((request, response, ex2) ->
                                writeError(objectMapper, request, response, HttpStatus.FORBIDDEN,
                                        "Acceso denegado: rol insuficiente")))
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .addFilterBefore(filtroJwt, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(ObjectMapper objectMapper,
                                   HttpServletRequest request,
                                   HttpServletResponse response,
                                   HttpStatus status,
                                   String message) throws java.io.IOException {
        ApiError error = ApiError.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .path(request.getRequestURI())
                .build();
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}
