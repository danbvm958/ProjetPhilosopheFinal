package org.projet.supervise.superviseur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("superviseur")
class SuperviseurControllerTest {

    @Autowired
    private TestRestTemplate client;

    @Autowired
    private SuperviseurService superviseur;

    private boolean demander(int id) {
        return client.postForObject("/repas/demander", Map.of("id", id), Boolean.class);
    }

    @Test
    void echangeCompletAvecLeSuperviseur() {
        assertTrue(demander(0));
        assertFalse(demander(1));

        client.postForObject("/repas/liberer", Map.of("id", 0), Void.class);
        assertTrue(demander(1));

        client.postForObject("/repas/fin", Map.of("id", 0), Void.class);
        assertEquals("FIN", superviseur.getEtat(0));
    }
}
