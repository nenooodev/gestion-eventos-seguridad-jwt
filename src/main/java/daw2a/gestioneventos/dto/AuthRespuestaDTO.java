package daw2a.gestioneventos.dto;

import daw2a.gestioneventos.dominio.Rol;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class AuthRespuestaDTO {

    private final String token;
    private final String tipo;
    private final String username;
    private final Rol rol;
    private final Instant expiraEn;
}
