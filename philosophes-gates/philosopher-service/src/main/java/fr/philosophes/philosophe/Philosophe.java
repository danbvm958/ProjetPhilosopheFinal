package fr.philosophes.philosophe;

import java.util.Random;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class Philosophe implements CommandLineRunner {

    @Value("${philosophe.id}")
    private int id;

    @Value("${moniteur.url}")
    private String urlMoniteur;

    @Value("${duree.min}")
    private int dureeMin;

    @Value("${duree.max}")
    private int dureeMax;

    private int horloge = 0;
    private RestTemplate restTemplate = new RestTemplate();
    private Random hasard = new Random();

    // Lance la vie du philosophe (penser, avoir faim, manger) en boucle au démarrage.
    @Override
    public void run(String... args) throws InterruptedException {
        System.out.println("Philosophe " + id + " démarre");
        while (true) {
            Thread.sleep(dureeAleatoire());
            envoyer("HUNGRY");
            envoyer("EATING");
            Thread.sleep(dureeAleatoire());
            envoyer("DONE");
        }
    }

    // Incrémente l'horloge locale puis envoie l'événement au moniteur.
    private void envoyer(String type) {
        horloge++;
        Evenement evenement = new Evenement(id, type, horloge);
        System.out.println("P" + id + " -> " + type + " (horloge = " + horloge + ")");
        try {
            restTemplate.postForObject(urlMoniteur, evenement, String.class);
        } catch (Exception e) {
            System.out.println("Moniteur injoignable : " + e.getMessage());
        }
    }

    // Renvoie une durée aléatoire en millisecondes comprise entre dureeMin et dureeMax.
    private int dureeAleatoire() {
        return dureeMin + hasard.nextInt(dureeMax - dureeMin + 1);
    }
}
