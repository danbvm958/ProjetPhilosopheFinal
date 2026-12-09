package org.projet.jeton;

import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

@Component
@Primary            
@Profile("kafka")  
public class MessagerieKafka extends Messagerie {

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;

    public MessagerieKafka(@Value("${philo.port-base}") int portBase,
                           KafkaTemplate<String, String> kafka,
                           ObjectMapper json) {
        super(portBase);
        this.kafka = kafka;
        this.json = json;
    }

    @Override
    public boolean envoyer(int destinataire, String chemin, Object message) {
        return publier(destinataire, chemin, message) == ResultatEnvoi.LIVRE;
    }

    @Override
    public ResultatEnvoi envoyerJeton(int destinataire, MessageJeton message) {
        return publier(destinataire, "/jeton", message);
    }

    private ResultatEnvoi publier(int destinataire, String type, Object message) {
        try {
            String texte = json.writeValueAsString(message);
            kafka.send("philo-" + destinataire, type, texte).get(5, TimeUnit.SECONDS);
            return ResultatEnvoi.LIVRE;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResultatEnvoi.INCERTAIN;
        } catch (Exception e) {
            // Pas de confirmation : le message est peut-être stocké quand même, donc on ne reprend pas le jeton
            return ResultatEnvoi.INCERTAIN;
        }
    }
}