package daw2a.gestioneventos.dto;

import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Vista pública del usuario autenticado: nunca incluye la contraseña. */
@Getter
@AllArgsConstructor
public class UsuarioRespuestaDTO {

    private final Long id;
    private final String username;
    private final String email;
    private final Rol rol;

    public static UsuarioRespuestaDTO from(Usuario usuario) {
        return new UsuarioRespuestaDTO(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getEmail(),
                usuario.getRol());
    }
}
