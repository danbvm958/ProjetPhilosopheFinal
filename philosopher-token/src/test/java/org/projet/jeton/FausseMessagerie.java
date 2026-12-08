package org.projet.jeton;

import java.util.ArrayList;
import java.util.List;

// Remplace le réseau : on garde juste la trace des messages envoyés
class FausseMessagerie extends Messagerie {

    record Envoi(int destinataire, String chemin, Object message) {
    }

    final List<Envoi> envois = new ArrayList<>();

    FausseMessagerie() {
        super(8080);
    }

    @Override
    public synchronized boolean envoyer(int destinataire, String chemin, Object message) {
        envois.add(new Envoi(destinataire, chemin, message));
        return true;
    }

    @Override
    public synchronized ResultatEnvoi envoyerJeton(int destinataire, MessageJeton message) {
        envois.add(new Envoi(destinataire, "/jeton", message));
        return ResultatEnvoi.LIVRE;
    }

    synchronized List<Envoi> envoisVers(String chemin) {
        return envois.stream().filter(e -> e.chemin().equals(chemin)).toList();
    }
}
