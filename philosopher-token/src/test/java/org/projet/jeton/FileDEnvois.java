package org.projet.jeton;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

// Remplace le pool de threads des envois : les envois sont mis en attente
// et c'est le test qui décide quand les exécuter, un par un.
// Pratique pour regarder l'état des philosophes "entre deux messages".
class FileDEnvois implements Executor {

    private final List<Runnable> enAttente = new ArrayList<>();

    @Override
    public synchronized void execute(Runnable envoi) {
        enAttente.add(envoi);
    }

    synchronized int taille() {
        return enAttente.size();
    }

    void executerUn() {
        Runnable envoi;
        synchronized (this) {
            envoi = enAttente.remove(0);
        }
        envoi.run();
    }

    // on vide la file, les envois créés pendant ce temps sont aussi exécutés
    void executerTout() {
        int garde = 0;
        while (taille() > 0) {
            executerUn();
            if (++garde > 1000) {
                throw new IllegalStateException("les envois ne s'arrêtent jamais");
            }
        }
    }
}
