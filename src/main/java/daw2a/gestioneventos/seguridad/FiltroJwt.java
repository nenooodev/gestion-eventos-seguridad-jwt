package daw2a.gestioneventos.seguridad;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Valida el JWT de la cabecera {@code Authorization: Bearer <token>} en cada petición:
 * firma, expiración y que el {@code jti} no esté en la blacklist de logout.
 * Si es válido, construye el {@code Authentication} desde el {@link UserDetailsService}.
 * Si no hay token o no es válido, deja el contexto vacío y el
 * {@code AuthenticationEntryPoint} de la cadena responderá 401 en rutas protegidas.
 */
public class FiltroJwt extends OncePerRequestFilter {

    private final JwtServicio jwtServicio;
    private final UserDetailsService userDetailsService;
    private final TokenBlacklist blacklist;

    public FiltroJwt(JwtServicio jwtServicio, UserDetailsService userDetailsService, TokenBlacklist blacklist) {
        this.jwtServicio = jwtServicio;
        this.userDetailsService = userDetailsService;
        this.blacklist = blacklist;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String cabecera = request.getHeader("Authorization");
        if (cabecera != null && cabecera.startsWith("Bearer ")) {
            String token = cabecera.substring("Bearer ".length()).trim();
            try {
                Claims claims = jwtServicio.validar(token);
                if (!blacklist.estaRevocado(jwtServicio.jtiDe(claims))) {
                    UserDetails userDetails = userDetailsService.loadUserByUsername(jwtServicio.usernameDe(claims));
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (Exception ex) {
                // Token inválido/expirado o usuario inexistente: sin autenticación.
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
