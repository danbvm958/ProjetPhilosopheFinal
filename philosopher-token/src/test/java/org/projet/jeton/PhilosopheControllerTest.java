package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class PhilosopheControllerTest {

    private FausseMessagerie messagerie;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        messagerie = new FausseMessagerie();
        PhilosopheService service = new PhilosopheService(messagerie, 0, 5, 3, Runnable::run);
        mvc = MockMvcBuilders.standaloneSetup(new PhilosopheController(service)).build();
    }

    @Test
    void recoitUneDemandeEnJson() throws Exception {
        mvc.perform(post("/demande").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPhilo\":1,\"horodatage\":1,\"fourchette1\":0,\"fourchette2\":1}"))
                .andExpect(status().isOk());

        assertEquals(1, messagerie.envoisVers("/jeton").size());
    }

    @Test
    void recoitUnJeton() throws Exception {
        mvc.perform(post("/jeton").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fourchette\":3,\"expediteur\":3,\"derniereLibe\":-1,\"sequence\":1}"))
                .andExpect(status().isOk());

        mvc.perform(get("/etat"))
                .andExpect(jsonPath("$.jetons.length()").value(2));
    }

    @Test
    void afficheSonEtat() throws Exception {
        mvc.perform(get("/etat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(0))
                .andExpect(jsonPath("$.etat").value("PENSE"))
                .andExpect(jsonPath("$.jetons[0]").value(0));
    }
}
