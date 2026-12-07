package org.projet.supervise.philosophe;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Service
@Profile("philosophe")
public class PhilosopheService {

    private static final int NB_REPAS = 3;

    private final RestTemplate restTemplate;
    private final int id;
    private final String superviseurUrl;

    public PhilosopheService(RestTemplate restTemplate,
                             @Value("${philosophe.id:0}") int id,
                             @Value("${superviseur.url:http://localhost:8080}") String superviseurUrl) {
        this.restTemplate = restTemplate;
        this.id = id;
        this.superviseurUrl = superviseurUrl;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void demarrer() {
        new Thread(this::run).start();
    }

    private void run() {
        for (int i = 0; i < NB_REPAS; i++) {
            afficher("REFLECHIR");
            pause(1000, 2000);

            afficher("ATTENDRE");
            demanderAutorisation();

            afficher("MANGER");
            pause(1000, 1500);

            libererAutorisation();
        }
        afficher("FIN");
        notifierFin();
    }

    // On redemande tant que le superviseur refuse
    void demanderAutorisation() {
        boolean accorde = false;
        while (!accorde) {
            try {
                Boolean reponse = restTemplate.postForObject(superviseurUrl + "/repas/demander", Map.of("id", id), Boolean.class);
                accorde = Boolean.TRUE.equals(reponse);
            } catch (RestClientException e) {
                afficher("superviseur injoignable");
            }
            if (!accorde) {
                pause(200, 400);
            }
        }
    }

    void libererAutorisation() {
        envoyer("/repas/liberer");
    }

    void notifierFin() {
        envoyer("/repas/fin");
    }

    private void envoyer(String chemin) {
        try {
            restTemplate.postForObject(superviseurUrl + chemin, Map.of("id", id), Void.class);
        } catch (RestClientException e) {
            afficher("superviseur injoignable");
        }
    }

    private void afficher(String etat) {
        System.out.printf("[Philosophe %d] - État : %s%n", id, etat);
    }

    private void pause(int min, int max) {
        try {
            Thread.sleep(min + (long) (Math.random() * (max - min)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
