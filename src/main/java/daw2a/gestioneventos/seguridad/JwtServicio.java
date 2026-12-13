package daw2a.gestioneventos.seguridad;

import daw2a.gestioneventos.dominio.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Emite y valida los JWT de la API (jjwt).
 * Claims: {@code sub} (username), {@code roles}, {@code iat}, {@code exp} y {@code jti} único.
 * El secreto se lee de la configuración ({@code app.jwt.secret} / variable de entorno
 * {@code JWT_SECRET}) y debe tener al menos 32 caracteres para HS256.
 */
@Service
public class JwtServicio {

    private final SecretKey clave;
    private final Duration expiracion;

    public JwtServicio(@Value("${app.jwt.secret}") String secreto,
                       @Value("${app.jwt.expiration-minutes:120}") long minutosExpiracion) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalArgumentException(
                    "app.jwt.secret (JWT_SECRET) debe tener al menos 32 caracteres para HS256");
        }
        this.clave = keys(bytes);
        this.expiracion = Duration.ofMinutes(minutosExpiracion);
    }

    private SecretKey keys(byte[] bytes) {
        return io.jsonwebtoken.security.Keys.hmacShaKeyFor(bytes);
    }

    public String generarToken(Usuario usuario) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .subject(usuario.getUsername())
                .claim("roles", List.of("ROLE_" + usuario.getRol().name()))
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(expiracion)))
                .signWith(clave, Jwts.SIG.HS256)
                .compact();
    }

    /** Valida firma y expiración; lanza excepción si el token no es válido. */
    public Claims validar(String token) {
        return Jwts.parser()
                .verifyWith(clave)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String usernameDe(Claims claims) {
        return claims.getSubject();
    }

    public String jtiDe(Claims claims) {
        return claims.getId();
    }

    public Instant expiracionDe(Claims claims) {
        return claims.getExpiration().toInstant();
    }

    public Instant expiraEn() {
        return Instant.now().plus(expiracion);
    }
}
