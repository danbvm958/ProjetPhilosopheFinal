package org.projet.sansverrou;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * Ce test passe alors qu'il montre un bug : avec la barrière, P0 et P1 obtiennent tous les deux F1.
 */
class TableFourchettesSansVerrouFailleTest {

    @Test
    void sansVerrouF1DonneeDeuxFois() throws Exception {
        TableFourchettesSansVerrou table =
                new TableFourchettesSansVerrou(5, new BarriereCroisement(2));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            // P0 veut F0 et F1, P1 veut F1 et F2 : F1 est partagée
            Future<Boolean> p0 = pool.submit(() -> table.prendre(0));
            Future<Boolean> p1 = pool.submit(() -> table.prendre(1));

            assertThat(p0.get(10, TimeUnit.SECONDS)).isTrue();
            assertThat(p1.get(10, TimeUnit.SECONDS)).isTrue(); // devrait être false
        } finally {
            pool.shutdownNow();
        }
    }
}
