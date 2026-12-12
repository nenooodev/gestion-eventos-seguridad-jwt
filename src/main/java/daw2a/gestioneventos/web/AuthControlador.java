package daw2a.gestioneventos.web;

import daw2a.gestioneventos.dto.AuthRespuestaDTO;
import daw2a.gestioneventos.dto.LoginRequestDTO;
import daw2a.gestioneventos.dto.RegistroRequestDTO;
import daw2a.gestioneventos.dto.UsuarioRespuestaDTO;
import daw2a.gestioneventos.seguridad.JwtServicio;
import daw2a.gestioneventos.seguridad.TokenBlacklist;
import daw2a.gestioneventos.servicio.AuthServicio;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthControlador {

    private final AuthServicio authServicio;
    private final JwtServicio jwtServicio;
    private final TokenBlacklist blacklist;

    public AuthControlador(AuthServicio authServicio, JwtServicio jwtServicio, TokenBlacklist blacklist) {
        this.authServicio = authServicio;
        this.jwtServicio = jwtServicio;
        this.blacklist = blacklist;
    }

    @PostMapping("/register")
    public ResponseEntity<UsuarioRespuestaDTO> register(@Valid @RequestBody RegistroRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authServicio.registrar(dto));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthRespuestaDTO> login(@Valid @RequestBody LoginRequestDTO dto) {
        return ResponseEntity.ok(authServicio.login(dto));
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioRespuestaDTO> me(Authentication authentication) {
        return ResponseEntity.ok(authServicio.usuarioActual(authentication.getName()));
    }

    /** Invalida el JWT actual (jti) hasta que expire: rehusar el token devuelve 401. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String cabecera = request.getHeader("Authorization");
        if (cabecera != null && cabecera.startsWith("Bearer ")) {
            try {
                Claims claims = jwtServicio.validar(cabecera.substring("Bearer ".length()).trim());
                blacklist.revocar(jwtServicio.jtiDe(claims), jwtServicio.expiracionDe(claims));
            } catch (Exception ignored) {
                // Sin token válido nada que revocar; el filtro ya habría rechazado la petición.
            }
        }
        return ResponseEntity.noContent().build();
    }
}
