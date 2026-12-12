package daw2a.gestioneventos.web;

import daw2a.gestioneventos.dominio.Organizador;
import daw2a.gestioneventos.repo.EventoRepo;
import daw2a.gestioneventos.repo.OrganizadorRepo;
import daw2a.gestioneventos.repo.UsuarioRepo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de integración de autenticación/autorización (contexto Spring completo,
 * cadena de seguridad y filtro JWT reales). Los usuarios de login salen de la
 * semilla V3 de tests; los registrados en cada test se limpian al final.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthControladorTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepo usuarioRepo;

    @Autowired
    private OrganizadorRepo organizadorRepo;

    @Autowired
    private EventoRepo eventoRepo;

    private final List<String> usuariosCreados = new ArrayList<>();
    private final List<String> eventosCreados = new ArrayList<>();

    @AfterEach
    void limpiar() {
        usuariosCreados.forEach(u -> usuarioRepo.findByUsername(u).ifPresent(usuarioRepo::delete));
        eventosCreados.forEach(n -> {
            var evento = eventoRepo.findByNombre(n);
            if (evento != null) {
                eventoRepo.delete(evento);
            }
        });
    }

    // ---------- registro ----------

    @Test
    void registerCreaParticipantePorDefectoYSinPassword() throws Exception {
        String username = unico("regpart");
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro(username, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerAdmiteOrganizador() throws Exception {
        String username = unico("regorg");
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro(username, "ORGANIZADOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("ORGANIZADOR"));
    }

    @Test
    void registerDuplicadoDevuelve409() throws Exception {
        String username = unico("regdup");
        String body = jsonRegistro(username, null);
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void registerPasswordCortaDevuelve400() throws Exception {
        String username = unico("regcorta");
        usuariosCreados.add(username);
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"email\":\"" + username
                                + "@test.local\",\"password\":\"corta\"}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- login y claims ----------

    @Test
    void loginDevuelveJwtConSubRolesExpJti() throws Exception {
        String token = login("organizador_demo", "Organizador123");
        String payload = new String(
                Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);

        assertThat(payload).contains("\"sub\":\"organizador_demo\"");
        assertThat(payload).contains("ROLE_ORGANIZADOR");
        assertThat(payload).matches(".*\"jti\":\"[0-9a-f-]{36}\".*");
        Matcher exp = Pattern.compile("\"exp\":(\\d+)").matcher(payload);
        Matcher iat = Pattern.compile("\"iat\":(\\d+)").matcher(payload);
        assertThat(exp.find()).isTrue();
        assertThat(iat.find()).isTrue();
        assertThat(Long.parseLong(exp.group(1))).isGreaterThan(Long.parseLong(iat.group(1)));
    }

    @Test
    void loginConPasswordIncorrectaDevuelve401() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"organizador_demo\",\"password\":\"Incorrecta123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    // ---------- me / logout ----------

    @Test
    void meSinTokenYConTokenBasuraDevuelven401() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meConTokenDevuelveUsuarioSinPassword() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRegistro(unico("medemo"), null)))
                .andExpect(status().isCreated());
        String username = usuariosCreados.get(usuariosCreados.size() - 1);
        String token = login(username, "Secreta123");

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.email").value(username + "@test.local"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void logoutRevocaElToken() throws Exception {
        String token = login("participante_demo", "Participante123");

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // El mismo JWT ya no sirve: su jti está en la blacklist.
        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    // ---------- autorización por roles ----------

    @Test
    void participanteConsultaPeroNoEscribe() throws Exception {
        String token = login("participante_demo", "Participante123");
        String bodyEvento = "{\"nombre\":\"" + unico("evpart") + "\",\"descripcion\":\"x\",\"organizadorId\":1}";

        mockMvc.perform(get("/api/v1/eventos").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(bodyEvento))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/eventos/1")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(bodyEvento))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/eventos/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void organizadorPuedeCrearEditarYBorrarEventos() throws Exception {
        String token = login("organizador_demo", "Organizador123");
        Long organizadorId = organizadorRepo.findByNombreContainingIgnoreCase("AuthTest")
                .stream().findFirst()
                .orElseGet(() -> organizadorRepo.save(
                        Organizador.builder().nombre("AuthTest Org").build()))
                .getId();
        String nombre = "Evento auth " + UUID.randomUUID().toString().substring(0, 8);
        eventosCreados.add(nombre);

        MvcResult creado = mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + nombre + "\",\"descripcion\":\"audit\",\"organizadorId\":"
                                + organizadorId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value(nombre))
                .andReturn();
        long idEvento = Long.parseLong(extract(result(creado), "\"id\":(\\d+)"));

        mockMvc.perform(put("/api/v1/eventos/" + idEvento)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + nombre + "\",\"descripcion\":\"editado\",\"organizadorId\":"
                                + organizadorId + "}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/eventos/" + idEvento)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/eventos/id/" + idEvento)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ---------- CORS ----------

    @Test
    void preflightCorsSinAutenticacion() throws Exception {
        mockMvc.perform(options("/api/v1/eventos")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"));
    }

    // ---------- helpers ----------

    private String unico(String prefijo) {
        String username = prefijo + UUID.randomUUID().toString().substring(0, 8);
        usuariosCreados.add(username);
        return username;
    }

    private String jsonRegistro(String username, String rol) {
        return "{\"username\":\"" + username + "\",\"email\":\"" + username + "@test.local\","
                + "\"password\":\"Secreta123\""
                + (rol != null ? ",\"rol\":\"" + rol + "\"" : "") + "}";
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return extract(result(result), "\"token\":\"([^\"]+)\"");
    }

    private String result(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }

    private String extract(String texto, String regex) {
        Matcher m = Pattern.compile(regex).matcher(texto);
        assertThat(m.find()).as("patrón %s en %s", regex, texto).isTrue();
        return m.group(1);
    }
}
