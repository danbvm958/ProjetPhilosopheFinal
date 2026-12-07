package org.projet.jeton;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

// Partie 4.1, traitement des erreurs côté HTTP.
// Le service est mocké : si le message est mal formé, il ne doit même pas être appelé.
class PhilosopheControllerErreursTest {

    private PhilosopheService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(PhilosopheService.class);
        mvc = MockMvcBuilders.standaloneSetup(new PhilosopheController(service)).build();
    }

    @Test
    void jsonCasseRenvoie400() throws Exception {
        mvc.perform(post("/demande").contentType(MediaType.APPLICATION_JSON).content("{pas du json"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void horodatageQuiNEstPasUnNombreRenvoie400() throws Exception {
        mvc.perform(post("/demande").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPhilo\":1,\"horodatage\":\"hier\",\"fourchette1\":0,\"fourchette2\":1}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void jetonSansCorpsRenvoie400() throws Exception {
        mvc.perform(post("/jeton").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void uneLiberationCorrecteArriveJusquAuService() throws Exception {
        mvc.perform(post("/liberation").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPhilo\":2,\"horodatage\":5}"))
                .andExpect(status().isOk());
        verify(service).recevoirLiberation(new Liberation(2, 5));
    }
}
