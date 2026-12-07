package org.projet.sansverrou;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfigSuperviseur {

    @Bean
    PointDeCroisement pointDeCroisement() {
        return PointDeCroisement.NONE; // remplacé par une barrière dans les tests
    }

    @Bean
    TableFourchettesSansVerrou tableFourchettes(
            @Value("${superviseur.philosophes:5}") int nombrePhilosophes,
            PointDeCroisement croisement) {
        return new TableFourchettesSansVerrou(nombrePhilosophes, croisement);
    }
}
