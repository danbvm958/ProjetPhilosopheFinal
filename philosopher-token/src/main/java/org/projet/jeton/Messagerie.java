package org.projet.jeton;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class Messagerie {

    private static final int NB_ESSAIS = 3;

    private final int portBase;
    private final RestTemplate rest;

    public Messagerie(@Value("${philo.port-base}") int portBase) {
        this.portBase = portBase;
        SimpleClientHttpRequestFactory usine = new SimpleClientHttpRequestFactory();
        usine.setConnectTimeout(1000);
        usine.setReadTimeout(2000);
        rest = new RestTemplate(usine);
    }

    // Renvoie false si le philosophe n'a pas répondu après plusieurs essais
    public boolean envoyer(int destinataire, String chemin, Object message) {
        String url = "http://localhost:" + (portBase + destinataire) + chemin;
        for (int essai = 1; essai <= NB_ESSAIS; essai++) {
            try {
                rest.postForEntity(url, message, Void.class);
                return true;
            } catch (Exception e) {
                try {
                    Thread.sleep(500L * essai);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }
}
