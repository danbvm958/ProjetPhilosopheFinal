package fr.philosophes.moniteur;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class EcouteurKafka {

    private final MoniteurService moniteurService;
    private final ObjectMapper json;

    public EcouteurKafka(MoniteurService moniteurService, ObjectMapper json) {
        this.moniteurService = moniteurService;
        this.json = json;
    }

    @KafkaListener(topics = "evenements", groupId = "moniteur", autoStartup = "${moniteur.kafka:false}")
    public void recevoir(String message) throws Exception {
        moniteurService.ajouter(json.readValue(message, Evenement.class));
    }
}