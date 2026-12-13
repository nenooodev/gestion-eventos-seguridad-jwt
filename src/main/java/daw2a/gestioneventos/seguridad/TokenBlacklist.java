package daw2a.gestioneventos.seguridad;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lista en memoria de tokens invalidados (logout) por su {@code jti}.
 * Cada entrada se conserva solo hasta que el token habría expirado;
 * las entradas caducadas se purgan al consultar la lista.
 */
@Component
public class TokenBlacklist {

    private final Map<String, Instant> revocados = new ConcurrentHashMap<>();

    public void revocar(String jti, Instant expiraEn) {
        if (jti != null && expiraEn != null) {
            revocados.put(jti, expiraEn);
        }
    }

    public boolean estaRevocado(String jti) {
        if (jti == null) {
            return false;
        }
        Instant expiraEn = revocados.get(jti);
        if (expiraEn == null) {
            return false;
        }
        if (Instant.now().isAfter(expiraEn)) {
            revocados.remove(jti, expiraEn);
            return false;
        }
        return true;
    }
}
