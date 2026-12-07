package org.projet.supervise.philosophe;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class PhilosopheServiceTest {

    private static final String URL = "http://superviseur";

    private MockRestServiceServer superviseur;
    private PhilosopheService philosophe;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        superviseur = MockRestServiceServer.bindTo(restTemplate).build();
        philosophe = new PhilosopheService(restTemplate, 2, URL);
    }

    @Test
    void redemandeTantQueLeSuperviseurRefuse() {
        superviseur.expect(requestTo(URL + "/repas/demander"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"id\":2}"))
                .andRespond(withSuccess("false", MediaType.APPLICATION_JSON));
        superviseur.expect(requestTo(URL + "/repas/demander"))
                .andRespond(withSuccess("true", MediaType.APPLICATION_JSON));

        philosophe.demanderAutorisation();

        superviseur.verify();
    }

    @Test
    void reessaieSiLeSuperviseurEstEnPanne() {
        superviseur.expect(requestTo(URL + "/repas/demander")).andRespond(withServerError());
        superviseur.expect(requestTo(URL + "/repas/demander"))
                .andRespond(withSuccess("true", MediaType.APPLICATION_JSON));

        philosophe.demanderAutorisation();

        superviseur.verify();
    }

    @Test
    void libereEtPrevientDeLaFin() {
        superviseur.expect(requestTo(URL + "/repas/liberer"))
                .andExpect(content().json("{\"id\":2}"))
                .andRespond(withSuccess());
        superviseur.expect(requestTo(URL + "/repas/fin"))
                .andExpect(content().json("{\"id\":2}"))
                .andRespond(withSuccess());

        philosophe.libererAutorisation();
        philosophe.notifierFin();

        superviseur.verify();
    }
}
