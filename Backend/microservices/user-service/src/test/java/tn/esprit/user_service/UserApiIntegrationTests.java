package tn.esprit.user_service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class UserApiIntegrationTests {

    @Autowired
    MockMvc mvc;

    @Test
    void profilCreeConsulteModifiePuisDesactive() throws Exception {
        String email = email();
        long id = createUser(email, "CLIENT");

        mvc.perform(get("/users/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.defaultAddress").isEmpty());

        mvc.perform(json(put("/users/" + id), """
                {"firstName":"Sami","lastName":"Trabelsi","email":"%s","phone":"22111333"}""".formatted(email)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.firstName").value("Sami"));

        mvc.perform(delete("/users/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/users/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));
    }

    @Test
    void emailDejaUtiliseRenvoie409() throws Exception {
        String email = email();
        createUser(email, "CLIENT");
        mvc.perform(json(post("/users"), body(email, "CLIENT"))).andExpect(status().isConflict());
    }

    @Test
    void requeteInvalideRenvoie400EtInconnu404() throws Exception {
        mvc.perform(json(post("/users"), "{\"firstName\":\"A\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/users/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/users").param("role", "INCONNU")).andExpect(status().isBadRequest());
    }

    @Test
    void filtreParRole() throws Exception {
        long driver = createUser(email(), "DRIVER");
        long client = createUser(email(), "CLIENT");
        mvc.perform(get("/users").param("role", "DRIVER")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + driver + ")]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.id==" + client + ")]").isEmpty());
    }

    @Test
    void uneSeuleAdresseParDefaut() throws Exception {
        long id = createUser(email(), "CLIENT");
        long home = addAddress(id, "{\"street\":\"1 rue A\",\"city\":\"Tunis\"}");
        long work = addAddress(id, "{\"street\":\"2 rue B\",\"city\":\"Ariana\",\"isDefault\":true}");

        mvc.perform(get("/users/" + id + "/addresses")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.isDefault==true)].id").value((int) work));
        mvc.perform(get("/users/" + id)).andExpect(jsonPath("$.defaultAddress.street").value("2 rue B"));

        mvc.perform(json(put("/users/" + id + "/addresses/" + home),
                "{\"street\":\"1 bis rue A\",\"city\":\"Tunis\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.street").value("1 bis rue A"));

        // Supprimer l'adresse par défaut en désigne une autre
        mvc.perform(delete("/users/" + id + "/addresses/" + work)).andExpect(status().isNoContent());
        mvc.perform(get("/users/" + id)).andExpect(jsonPath("$.defaultAddress.id").value((int) home));
        mvc.perform(delete("/users/" + id + "/addresses/" + work)).andExpect(status().isNotFound());
    }

    @Test
    void preferencesParDefautPuisEnregistrees() throws Exception {
        long id = createUser(email(), "CLIENT");
        mvc.perform(get("/users/" + id + "/preferences")).andExpect(status().isOk())
                .andExpect(jsonPath("$.dietType").value("NONE"));
        mvc.perform(json(put("/users/" + id + "/preferences"),
                "{\"dietType\":\"VEGAN\",\"allergies\":\"noix\",\"notificationsEnabled\":false}"))
                .andExpect(status().isOk());
        mvc.perform(get("/users/" + id + "/preferences"))
                .andExpect(jsonPath("$.dietType").value("VEGAN"))
                .andExpect(jsonPath("$.notificationsEnabled").value(false));
    }

    // ---- outils ----

    private static String email() {
        return UUID.randomUUID() + "@test.tn";
    }

    private static String body(String email, String role) {
        return """
                {"accountId":"%s","firstName":"Ali","lastName":"Ben Salah","email":"%s","role":"%s"}"""
                .formatted(UUID.randomUUID(), email, role);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private long createUser(String email, String role) throws Exception {
        return id(json(post("/users"), body(email, role)));
    }

    private long addAddress(long userId, String body) throws Exception {
        return id(json(post("/users/" + userId + "/addresses"), body));
    }

    private long id(MockHttpServletRequestBuilder request) throws Exception {
        String response = mvc.perform(request).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(response.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }
}
