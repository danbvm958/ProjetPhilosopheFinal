package org.projet.sansverrou;

import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Barrière de test : chaque thread qui a trouvé ses fourchettes libres attend ici les autres avant
 * de réserver. Tous ont donc fait le test avant que le premier écrive, et la faille se produit à
 * chaque fois au lieu de dépendre du hasard.
 */
final class BarriereCroisement implements PointDeCroisement {

    private final CyclicBarrier barriere;
    private final List<String> threads = new CopyOnWriteArrayList<>();

    BarriereCroisement(int nbThreads) {
        barriere = new CyclicBarrier(nbThreads);
    }

    @Override
    public void entreTestEtReservation(int philosophe) {
        threads.add(Thread.currentThread().getName());
        try {
            barriere.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (BrokenBarrierException | TimeoutException e) {
            throw new IllegalStateException("l'autre requête n'est jamais arrivée", e);
        }
    }

    /** Noms des threads passés par la barrière. */
    List<String> threads() {
        return List.copyOf(threads);
    }
}
