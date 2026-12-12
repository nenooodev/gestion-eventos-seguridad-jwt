package daw2a.gestioneventos.config;

import daw2a.gestioneventos.dominio.Evento;
import daw2a.gestioneventos.dominio.Organizador;
import daw2a.gestioneventos.dominio.Participante;
import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.repo.EventoRepo;
import daw2a.gestioneventos.repo.OrganizadorRepo;
import daw2a.gestioneventos.repo.ParticipanteRepo;
import daw2a.gestioneventos.repo.UsuarioRepo;
import net.datafaker.Faker;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Random;

@Configuration
@Profile("dev")
public class DataInitializer {

    @Bean
    ApplicationRunner loadData(OrganizadorRepo organizadorRepo,
                               EventoRepo eventoRepo,
                               ParticipanteRepo participanteRepo,
                               UsuarioRepo usuarioRepo,
                               @Value("${seed.organizadores:5}") int seedOrganizadores,
                               @Value("${seed.eventos:10}") int seedEventos,
                               @Value("${seed.participantes:20}") int seedParticipantes) {
        return args -> {
            Faker faker = new Faker(new Locale("es"));
            Random rnd = new Random();
            BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

            if (organizadorRepo.count() == 0 && seedOrganizadores > 0) {
                for (int i = 0; i < seedOrganizadores; i++) {
                    Organizador org = new Organizador();
                    // nombre es UNIQUE: el Faker puede repetir nombres entre tiradas
                    String nombreOrg = faker.company().name();
                    int sufijoOrg = 0;
                    boolean existeOrg;
                    do {
                        existeOrg = false;
                        for (Organizador o : organizadorRepo.findByNombreContainingIgnoreCase(nombreOrg)) {
                            if (o.getNombre().equalsIgnoreCase(nombreOrg)) {
                                existeOrg = true;
                                break;
                            }
                        }
                        if (existeOrg) {
                            sufijoOrg++;
                            nombreOrg = faker.company().name() + " " + sufijoOrg;
                        }
                    } while (existeOrg);
                    org.setNombre(nombreOrg);
                    organizadorRepo.save(org);
                }
            }

            if (eventoRepo.count() == 0 && seedEventos > 0) {
                List<Organizador> organizadores = organizadorRepo.findAll();
                if (!organizadores.isEmpty()) {
                    for (int i = 0; i < seedEventos; i++) {
                        Evento ev = new Evento();
                        // nombre es UNIQUE: dos títulos de Faker iguales tumbaban el arranque en dev
                        String titulo = faker.book().title();
                        int sufijoTitulo = 0;
                        while (eventoRepo.existsByNombre(titulo)) {
                            sufijoTitulo++;
                            titulo = faker.book().title() + " (" + sufijoTitulo + ")";
                            if (sufijoTitulo > 10) {
                                titulo = titulo + " " + i;
                            }
                        }
                        ev.setNombre(titulo);
                        ev.setDescripcion(faker.lorem().sentence(12));
                        ev.setOrganizador(organizadores.get(rnd.nextInt(organizadores.size())));
                        // Tipo y fechas realistas
                        var tipos = daw2a.gestioneventos.dominio.TipoEvento.values();
                        ev.setTipo(tipos[rnd.nextInt(tipos.length)]);
                        LocalDateTime start = LocalDateTime.now().plusDays(rnd.nextInt(90) + 1).withHour(rnd.nextInt(10) + 8).withMinute(0);
                        LocalDateTime end = start.plusHours(rnd.nextInt(7) + 2);
                        ev.setFechaInicio(start);
                        ev.setFechaFin(end);
                        eventoRepo.save(ev);
                    }
                }
            }

            if (participanteRepo.count() == 0 && seedParticipantes > 0) {
                List<Evento> eventos = eventoRepo.findAll();
                if (!eventos.isEmpty()) {
                    for (int i = 0; i < seedParticipantes; i++) {
                        Participante p = new Participante();
                        p.setNombre(faker.name().fullName());
                        // La entidad exige usuario de 6 a 15 caracteres y único:
                        // el username de Faker puede quedarse fuera de rango o repetirse.
                        String base = faker.internet().username();
                        if (base.length() > 12) {
                            base = base.substring(0, 12);
                        }
                        String usuario = base + i;
                        while (usuario.length() < 6) {
                            usuario = usuario + "x";
                        }
                        if (usuario.length() > 15) {
                            usuario = usuario.substring(0, 15);
                        }
                        int sufijo = 0;
                        while (participanteRepo.existsByUsuario(usuario) && sufijo < 90) {
                            usuario = (usuario.length() > 13 ? usuario.substring(0, 13) : usuario) + "x" + sufijo;
                            sufijo++;
                        }
                        p.setUsuario(usuario);
                        String rawPwd = faker.internet().password(10, 18);
                        p.setContrasenia(encoder.encode(rawPwd));
                        p.setEvento(eventos.get(rnd.nextInt(eventos.size())));
                        participanteRepo.save(p);
                    }
                }
            }

            // Usuarios demo SOLO para desarrollo local (perfil dev), documentados en el README.
            if (!usuarioRepo.existsByUsername("organizador")) {
                usuarioRepo.save(Usuario.builder()
                        .username("organizador")
                        .email("organizador@demo.local")
                        .password(encoder.encode("Organizador123"))
                        .rol(Rol.ORGANIZADOR)
                        .build());
            }
            if (!usuarioRepo.existsByUsername("participante")) {
                usuarioRepo.save(Usuario.builder()
                        .username("participante")
                        .email("participante@demo.local")
                        .password(encoder.encode("Participante123"))
                        .rol(Rol.PARTICIPANTE)
                        .build());
            }
        };
    }
}
