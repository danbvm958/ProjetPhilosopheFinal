package org.projet.jeton;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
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

    // Pour les demandes et les libérations : renvoie false si le philosophe n'a pas répondu après plusieurs essais
    public boolean envoyer(int destinataire, String chemin, Object message) {
        return envoyerAvecResultat(destinataire, chemin, message) == ResultatEnvoi.LIVRE;
    }

    // Pour les jetons : il faut savoir si le message a pu arriver malgré l'échec
    public ResultatEnvoi envoyerJeton(int destinataire, MessageJeton message) {
        return envoyerAvecResultat(destinataire, "/jeton", message);
    }

    private ResultatEnvoi envoyerAvecResultat(int destinataire, String chemin, Object message) {
        String url = "http://localhost:" + (portBase + destinataire) + chemin;
        boolean peutEtreArrive = false;
        for (int essai = 1; essai <= NB_ESSAIS; essai++) {
            try {
                rest.postForEntity(url, message, Void.class);
                return ResultatEnvoi.LIVRE;
            } catch (HttpClientErrorException e) {
                // 4xx : le contrôleur a refusé le message, le service n'a pas été appelé
            } catch (ResourceAccessException e) {
                if (!jamaisArrive(e)) {
                    peutEtreArrive = true;
                }
            } catch (Exception e) {
                // 5xx ou autre : le serveur a reçu la requête, on ne sait pas ce qu'il en a fait
                peutEtreArrive = true;
            }
            try {
                Thread.sleep(500L * essai);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return peutEtreArrive ? ResultatEnvoi.INCERTAIN : ResultatEnvoi.NON_LIVRE;
    }

    // Vrai seulement si la connexion n'a jamais été établie : la requête n'est pas partie
    private static boolean jamaisArrive(ResourceAccessException e) {
        Throwable cause = e.getCause();
        if (cause instanceof ConnectException) {
            return true;
        }
        return cause instanceof SocketTimeoutException
                && cause.getMessage() != null
                && cause.getMessage().toLowerCase().contains("connect timed out");
    }
}
