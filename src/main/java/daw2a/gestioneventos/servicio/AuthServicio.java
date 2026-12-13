package daw2a.gestioneventos.servicio;

import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.dto.AuthRespuestaDTO;
import daw2a.gestioneventos.dto.LoginRequestDTO;
import daw2a.gestioneventos.dto.RegistroRequestDTO;
import daw2a.gestioneventos.dto.UsuarioRespuestaDTO;
import daw2a.gestioneventos.exception.UsuarioDuplicadoException;
import daw2a.gestioneventos.repo.UsuarioRepo;
import daw2a.gestioneventos.seguridad.JwtServicio;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthServicio {

    private final UsuarioRepo usuarioRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtServicio jwtServicio;

    public AuthServicio(UsuarioRepo usuarioRepo,
                        PasswordEncoder passwordEncoder,
                        AuthenticationManager authenticationManager,
                        JwtServicio jwtServicio) {
        this.usuarioRepo = usuarioRepo;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtServicio = jwtServicio;
    }

    public UsuarioRespuestaDTO registrar(RegistroRequestDTO dto) {
        if (usuarioRepo.existsByUsername(dto.getUsername())) {
            throw new UsuarioDuplicadoException("Ya existe un usuario con ese username");
        }
        if (usuarioRepo.existsByEmail(dto.getEmail())) {
            throw new UsuarioDuplicadoException("Ya existe un usuario con ese email");
        }
        Usuario usuario = Usuario.builder()
                .username(dto.getUsername())
                .email(dto.getEmail())
                .password(passwordEncoder.encode(dto.getPassword()))
                .rol(dto.getRol() != null ? dto.getRol() : Rol.PARTICIPANTE)
                .build();
        return UsuarioRespuestaDTO.from(usuarioRepo.save(usuario));
    }

    public AuthRespuestaDTO login(LoginRequestDTO dto) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.getUsername(), dto.getPassword()));
        Usuario usuario = usuarioRepo.findByUsername(authentication.getName())
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));
        String token = jwtServicio.generarToken(usuario);
        return new AuthRespuestaDTO(
                token,
                "Bearer",
                usuario.getUsername(),
                usuario.getRol(),
                jwtServicio.expiraEn());
    }

    public UsuarioRespuestaDTO usuarioActual(String username) {
        Usuario usuario = usuarioRepo.findByUsername(username)
                .orElseThrow(() -> new BadCredentialsException("Usuario no encontrado"));
        return UsuarioRespuestaDTO.from(usuario);
    }
}
