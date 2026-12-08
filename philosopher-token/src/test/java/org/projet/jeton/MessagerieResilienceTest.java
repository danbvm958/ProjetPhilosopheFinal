package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

// Partie 4.4 : la vraie Messagerie (RestTemplate, timeouts, 3 essais) contre un faux
// philosophe HTTP qui répond mal exprès. On utilise le petit serveur HTTP fourni par le JDK.
class MessagerieResilienceTest {

    private HttpServer serveur;
    private final AtomicInteger appelsRecus = new AtomicInteger();
    private volatile String dernierCorps;

    @AfterEach
    void arreterServeur() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    // comportement : ce que le faux philosophe fait du numéro d'appel (1, 2, 3...)
    private interface Comportement {
        void repondre(HttpExchange echange, int numeroAppel) throws Exception;
    }

    private Messagerie messagerieVers(Comportement comportement) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        serveur.setExecutor(Executors.newCachedThreadPool());
        serveur.createContext("/jeton", echange -> {
            int numero = appelsRecus.incrementAndGet();
            dernierCorps = new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                comportement.repondre(echange, numero);
            } catch (Exception e) {
                // le client a déjà abandonné, pas grave
            } finally {
                echange.close();
            }
        });
        serveur.start();
        // le destinataire 0 tombe pile sur le port du serveur
        return new Messagerie(serveur.getAddress().getPort());
    }

    @Test
    void philosopheInjoignable() throws Exception {
        int portLibre;
        try (ServerSocket s = new ServerSocket(0)) {
            portLibre = s.getLocalPort();
        } // fermé tout de suite : personne n'écoute sur ce port
        Messagerie messagerie = new Messagerie(portLibre);

        long debut = System.currentTimeMillis();
        ResultatEnvoi resultat = messagerie.envoyerJeton(0, new MessageJeton(0, 1, -1, 1));
        long duree = System.currentTimeMillis() - debut;

        // connexion refusée : on est sûr que rien n'est arrivé
        assertEquals(ResultatEnvoi.NON_LIVRE, resultat);
        // 3 essais avec 0,5 s + 1 s + 1,5 s de pause : il a bien insisté avant d'abandonner
        assertTrue(duree >= 2500, "abandon trop rapide : " + duree + " ms");
    }

    @Test
    void uneErreurPassagereEstRattrapeeParLeDeuxiemeEssai() throws Exception {
        Messagerie messagerie = messagerieVers((echange, numero) -> {
            int code = numero == 1 ? 500 : 200;
            echange.sendResponseHeaders(code, -1);
        });

        assertEquals(ResultatEnvoi.LIVRE, messagerie.envoyerJeton(0, new MessageJeton(3, 1, -1, 1)));
        assertEquals(2, appelsRecus.get());
        assertTrue(dernierCorps.contains("\"fourchette\":3"), dernierCorps);
    }

    // Le faux philosophe reçoit bien le message mais met 2,5 s à répondre,
    // alors que Messagerie n'attend que 2 s : le message est arrivé 3 fois.
    // Le résultat doit être INCERTAIN (et pas NON_LIVRE), sinon l'expéditeur reprendrait
    // un jeton qui est déjà chez le destinataire (voir ResilienceJetonsTest).
    @Test
    void unPhilosopheTropLentRecoitLeMessageEtLEnvoiEstIncertain() throws Exception {
        Messagerie messagerie = messagerieVers((echange, numero) -> {
            Thread.sleep(2500);
            echange.sendResponseHeaders(200, -1);
        });

        ResultatEnvoi resultat = messagerie.envoyerJeton(0, new MessageJeton(0, 1, -1, 1));

        assertEquals(ResultatEnvoi.INCERTAIN, resultat);
        assertEquals(3, appelsRecus.get());
    }

    // 400 : le contrôleur refuse le message sans appeler le service, le jeton n'est pas arrivé
    @Test
    void unMessageRefuseEstNonLivre() throws Exception {
        Messagerie messagerie = messagerieVers((echange, numero) -> echange.sendResponseHeaders(400, -1));

        assertEquals(ResultatEnvoi.NON_LIVRE, messagerie.envoyerJeton(0, new MessageJeton(0, 1, -1, 1)));
    }
}
