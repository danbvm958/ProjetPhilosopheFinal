package org.projet.jeton;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

// Faux réseau qui relie plusieurs PhilosopheService dans la même JVM, sans HTTP.
// On appelle directement les méthodes recevoirXxx du destinataire.
// On peut aussi simuler des pannes :
//  - enPanne : le philosophe ne répond plus, le message est perdu
//  - reponsesPerdues : le message arrive bien, mais l'expéditeur croit que
//    l'envoi a raté (comme un timeout alors que le message est passé) :
//    pour un jeton, envoyerJeton répond alors INCERTAIN
class ReseauLocal extends Messagerie {

    final Map<Integer, PhilosopheService> philosophes = new ConcurrentHashMap<>();
    final Set<Integer> enPanne = ConcurrentHashMap.newKeySet();
    final Set<Integer> reponsesPerdues = ConcurrentHashMap.newKeySet();
    final AtomicInteger messagesLivres = new AtomicInteger();

    // petit retard aléatoire avant chaque livraison, pour mélanger l'ordre des messages
    int retardMaxMs = 0;

    // ce qui se passe ailleurs pendant que l'expéditeur attend une réponse qui ne viendra pas
    // (dans le vrai service, Messagerie réessaie pendant plusieurs secondes)
    volatile Runnable pendantLeTimeout;

    ReseauLocal() {
        super(0);
    }

    void brancher(int id, PhilosopheService philosophe) {
        philosophes.put(id, philosophe);
    }

    @Override
    public boolean envoyer(int destinataire, String chemin, Object message) {
        return livrer(destinataire, chemin, message) == ResultatEnvoi.LIVRE;
    }

    @Override
    public ResultatEnvoi envoyerJeton(int destinataire, MessageJeton message) {
        return livrer(destinataire, "/jeton", message);
    }

    private ResultatEnvoi livrer(int destinataire, String chemin, Object message) {
        if (retardMaxMs > 0) {
            try {
                Thread.sleep(ThreadLocalRandom.current().nextInt(retardMaxMs + 1));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return ResultatEnvoi.NON_LIVRE;
            }
        }
        PhilosopheService p = philosophes.get(destinataire);
        if (p == null || enPanne.contains(destinataire)) {
            return ResultatEnvoi.NON_LIVRE;
        }
        switch (chemin) {
            case "/demande" -> p.recevoirDemande((Demande) message);
            case "/jeton" -> p.recevoirJeton((MessageJeton) message);
            case "/liberation" -> p.recevoirLiberation((Liberation) message);
            default -> throw new IllegalArgumentException("chemin inconnu " + chemin);
        }
        messagesLivres.incrementAndGet();
        // une seule réponse perdue à la fois, sinon le jeton repartirait en boucle
        if (reponsesPerdues.remove(destinataire)) {
            Runnable pendant = pendantLeTimeout;
            pendantLeTimeout = null;
            if (pendant != null) {
                pendant.run();
            }
            return ResultatEnvoi.INCERTAIN;
        }
        return ResultatEnvoi.LIVRE;
    }
}
