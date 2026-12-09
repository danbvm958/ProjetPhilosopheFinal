package org.projet.jeton;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
@Component
@Profile("kafka")
public class EcouteurKafka {

    private final PhilosopheService service;
    private final ObjectMapper json;

    public EcouteurKafka(PhilosopheService service, ObjectMapper json) {
        this.service = service;
        this.json = json;
    }
    @KafkaListener(topics = "philo-${philo.id}", groupId = "philo-${philo.id}")
    public void recevoir(ConsumerRecord<String, String> message) throws Exception {
        switch (message.key()) {
            case "/demande" -> service.recevoirDemande(json.readValue(message.value(), Demande.class));
            case "/liberation" -> service.recevoirLiberation(json.readValue(message.value(), Liberation.class));
            case "/jeton" -> service.recevoirJeton(json.readValue(message.value(), MessageJeton.class));
            default -> throw new IllegalArgumentException("type de message inconnu : " + message.key());
        }
    }
}