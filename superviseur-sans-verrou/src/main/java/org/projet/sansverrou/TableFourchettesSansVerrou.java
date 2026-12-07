package org.projet.sansverrou;

import java.util.Arrays;
import java.util.Objects;

/**
 * État des fourchettes SANS verrou (partie 3.1).
 *
 * <p>Le philosophe i demande F_i et F_(i+1) mod N en une seule requête. On vérifie que les deux
 * sont libres puis on les réserve, mais ces deux étapes ne sont pas atomiques : deux threads Tomcat
 * peuvent faire le test en même temps.
 *
 * <p>Exemple avec P0 et P1 (F1 est partagée) :
 *
 * <pre>
 *   T1 (P0) : F0 et F1 libres -> ok
 *   T2 (P1) : F1 et F2 libres -> ok   (T1 n'a encore rien écrit)
 *   T1 (P0) : prend F0, F1
 *   T2 (P1) : prend F1, F2            -> F1 donnée deux fois
 * </pre>
 */
public final class TableFourchettesSansVerrou {

    private static final int LIBRE = -1;

    private final int[] proprietaires; // proprietaires[f] = philosophe qui tient f, ou LIBRE
    private final PointDeCroisement croisement;

    public TableFourchettesSansVerrou(int nombrePhilosophes, PointDeCroisement croisement) {
        proprietaires = new int[nombrePhilosophes];
        Arrays.fill(proprietaires, LIBRE);
        this.croisement = Objects.requireNonNull(croisement, "croisement");
    }

    public int nombrePhilosophes() {
        return proprietaires.length;
    }

    /** Donne les deux fourchettes au philosophe si elles sont libres. */
    public boolean prendre(int philosophe) {
        int gauche = philosophe;
        int droite = (philosophe + 1) % proprietaires.length;

        // section critique, mais rien ne la protège ici
        if (proprietaires[gauche] == LIBRE && proprietaires[droite] == LIBRE) {
            croisement.entreTestEtReservation(philosophe); // un autre thread peut passer ici
            proprietaires[gauche] = philosophe;
            proprietaires[droite] = philosophe;
            return true;
        }
        return false;
    }

    /** Rend les fourchettes que le philosophe tient. */
    public void rendre(int philosophe) {
        int gauche = philosophe;
        int droite = (philosophe + 1) % proprietaires.length;

        if (proprietaires[gauche] == philosophe) {
            proprietaires[gauche] = LIBRE;
        }
        if (proprietaires[droite] == philosophe) {
            proprietaires[droite] = LIBRE;
        }
    }
}
