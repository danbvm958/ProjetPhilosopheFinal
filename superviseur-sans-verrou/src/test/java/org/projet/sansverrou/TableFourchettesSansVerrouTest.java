package org.projet.sansverrou;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Cas simples, un seul thread : là, la table répond correctement. */
class TableFourchettesSansVerrouTest {

    private final TableFourchettesSansVerrou table =
            new TableFourchettesSansVerrou(5, PointDeCroisement.NONE);

    @Test
    void fourchettesLibresAccordees() {
        assertThat(table.prendre(1)).isTrue();
    }

    @Test
    void voisinRefuseSiFourchetteOccupee() {
        table.prendre(1);

        assertThat(table.prendre(0)).isFalse(); // F1 occupée
        assertThat(table.prendre(2)).isFalse(); // F2 occupée
    }

    @Test
    void nonVoisinsMangentEnMemeTemps() {
        assertThat(table.prendre(0)).isTrue();
        assertThat(table.prendre(2)).isTrue();
    }

    @Test
    void rendreLibereLesFourchettes() {
        table.prendre(1);
        table.rendre(1);

        assertThat(table.prendre(0)).isTrue();
    }

    @Test
    void onNePeutPasRendreLesFourchettesDuVoisin() {
        table.prendre(1);
        table.rendre(0); // P0 ne tient rien, F1 doit rester à P1

        assertThat(table.prendre(0)).isFalse();
    }
}
