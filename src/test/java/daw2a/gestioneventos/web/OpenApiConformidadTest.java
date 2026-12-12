package daw2a.gestioneventos.web;

import daw2a.gestioneventos.dominio.Organizador;
import daw2a.gestioneventos.repo.OrganizadorRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contraste entre el contrato OpenAPI versionado
 * (src/main/resources/static/api-docs/gestioneventos-v1.yaml) y el comportamiento real:
 * flujo correcto (login ORGANIZADOR -> crear evento, me) y errores (403/401) con el
 * esquema ApiError documentado. Usa los usuarios de prueba de V3 (classpath de tests).
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiConformidadTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrganizadorRepo organizadorRepo;

    @Test
    void contratoDocumentaAuthSliceSeguridadYErrores() throws Exception {
        String yaml = new ClassPathResource("static/api-docs/gestioneventos-v1.yaml")
                .getContentAsString(StandardCharsets.UTF_8);

        // Endpoints de autenticación y del slice
        assertThat(yaml).contains("/auth/register:", "/auth/login:", "/auth/me:", "/auth/logout:");
        assertThat(yaml).contains("/api/v1/eventos:", "/api/v1/eventos/{id}:");
        // Seguridad JWT y esquema de error, tal como están en el contrato
        assertThat(yaml).contains("bearerAuth:", "bearerFormat: JWT");
        assertThat(yaml).contains("ApiError:", "UsuarioResponse:", "EventoRequest:", "EventoResponse:");
        assertThat(yaml).contains("Error401", "Error403");
    }

    @Test
    void flujoCorrectoRespetaElContrato() throws Exception {
        String tokenOrganizador = login("organizador_demo", "Organizador123");

        // POST /api/v1/eventos -> 201 EventoResponse {id, nombre, organizadorId}
        Long organizadorId = organizadorRepo.findByNombreContainingIgnoreCase("ContratoTest")
                .stream().findFirst()
                .orElseGet(() -> organizadorRepo.save(
                        Organizador.builder().nombre("ContratoTest Org").build()))
                .getId();
        String nombreEvento = "Evento contrato " + UUID.randomUUID().toString().substring(0, 8);

        mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenOrganizador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"%s","descripcion":"Evento del test de conformidad","organizadorId":%d}
                                """.formatted(nombreEvento, organizadorId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value(nombreEvento))
                .andExpect(jsonPath("$.organizadorId").value(organizadorId));

        // GET /auth/me -> 200 UsuarioResponse sin password
        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + tokenOrganizador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("organizador_demo"))
                .andExpect(jsonPath("$.rol").value("ORGANIZADOR"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void erroresRespetanElContrato() throws Exception {
        String tokenParticipante = login("participante_demo", "Participante123");

        // 403 documentado: PARTICIPANTE no puede crear eventos; cuerpo = ApiError
        mockMvc.perform(post("/api/v1/eventos")
                        .header("Authorization", "Bearer " + tokenParticipante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Prohibido\",\"descripcion\":\"x\",\"organizadorId\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.path").value("/api/v1/eventos"));

        // 401 documentado: sin token el cuerpo también es ApiError
        mockMvc.perform(get("/api/v1/eventos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/v1/eventos"));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"")
                .matcher(result.getResponse().getContentAsString());
        assertThat(m.find()).as("la respuesta de login debe traer token").isTrue();
        return m.group(1);
    }
}
