package org.projet.sansverrou;

/**
 * Appelé entre le test des fourchettes et leur réservation. En production ça ne fait rien (NONE).
 * Dans les tests on y met une barrière pour forcer deux requêtes à se croiser à cet endroit, sinon
 * la faille n'apparaît que de temps en temps.
 */
@FunctionalInterface
public interface PointDeCroisement {

    PointDeCroisement NONE = philosophe -> {};

    void entreTestEtReservation(int philosophe);
}
