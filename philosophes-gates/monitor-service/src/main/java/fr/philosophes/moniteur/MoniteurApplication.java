package fr.philosophes.moniteur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MoniteurApplication {

    // Point d'entrée qui démarre l'application Spring du moniteur.
    public static void main(String[] args) {
        SpringApplication.run(MoniteurApplication.class, args);
    }
}
