package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// Partie 4.3 : tests de concurrence.
// Idée : lancer beaucoup de demandes en même temps et vérifier qu'une fourchette
// n'est jamais à deux philosophes à la fois.
class ConcurrenceJetonsTest {

    private static final int REPAS_PAR_PHILOSOPHE = 20;

    // 20 philosophes réclament F0 au même moment à P0 : le jeton ne doit partir qu'une fois.
    // On le refait 200 fois pour laisser une chance aux mauvais entrelacements.
    @Test
    void unJetonNePartQuUneSeuleFois() throws Exception {
        ExecutorService threads = Executors.newFixedThreadPool(20);
        try {
            for (int tour = 0; tour < 200; tour++) {
                FausseMessagerie messagerie = new FausseMessagerie();
                PhilosopheService p0 = new PhilosopheService(messagerie, 0, 21, 3, Runnable::run);
                CountDownLatch depart = new CountDownLatch(1);
                List<Future<?>> taches = new ArrayList<>();
                for (int demandeur = 1; demandeur <= 20; demandeur++) {
                    Demande demande = new Demande(demandeur, 1, 0, demandeur);
                    taches.add(threads.submit(() -> {
                        depart.await();
                        p0.recevoirDemande(demande);
                        return null;
                    }));
                }
                depart.countDown();
                for (Future<?> tache : taches) {
                    tache.get(5, TimeUnit.SECONDS);
                }

                assertEquals(1, messagerie.envoisVers("/jeton").size(), "tour " + tour);
                assertTrue(((Set<?>) p0.resume().get("jetons")).isEmpty());
            }
        } finally {
            threads.shutdownNow();
        }
    }

    // Plusieurs philosophes complets, chacun dans son thread, reliés par le ReseauLocal.
    // Avec 3 philosophes deux demandes ont toujours une fourchette en commun,
    // donc un seul peut manger à la fois. Avec 6, certains peuvent manger ensemble.
    // Le dernier cas simule un réseau lent (jusqu'à 30 ms par message), donc des messages
    // qui se doublent : une libération peut arriver avant la demande qu'elle termine.
    @ParameterizedTest(name = "{0} philosophes, retard max {1} ms")
    @CsvSource({"3, 2", "6, 2", "4, 30"})
    void plusieursPhilosophesAffamesEnMemeTemps(int nombre, int retardMax) throws Exception {
        ReseauLocal reseau = new ReseauLocal();
        reseau.retardMaxMs = retardMax;
        ThreadPoolExecutor envois = new ThreadPoolExecutor(16, 16, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        List<PhilosopheService> philosophes = new ArrayList<>();
        for (int id = 0; id < nombre; id++) {
            PhilosopheService p = new PhilosopheService(reseau, id, nombre, REPAS_PAR_PHILOSOPHE, envois);
            philosophes.add(p);
            reseau.brancher(id, p);
        }

        Table table = new Table(nombre);
        ExecutorService vies = Executors.newFixedThreadPool(nombre);
        CountDownLatch depart = new CountDownLatch(1);
        List<Future<Long>> resultats = new ArrayList<>();
        for (int id = 0; id < nombre; id++) {
            int moi = id;
            PhilosopheService p = philosophes.get(id);
            resultats.add(vies.submit(() -> {
                depart.await();
                return vivre(moi, p, table);
            }));
        }
        depart.countDown();

        try {
            for (int id = 0; id < nombre; id++) {
                // si ça bloque ici : interblocage ou famine
                long attenteMax = resultats.get(id).get(60, TimeUnit.SECONDS);
                System.out.println("N=" + nombre + " P" + id + " attente max " + attenteMax + " ms");
            }
            System.out.println("N=" + nombre + " au plus " + table.maxEnMemeTemps.get()
                    + " philosophes ont mangé en même temps, " + reseau.messagesLivres.get() + " messages");

            assertEquals(0, table.conflits.get(), "une fourchette a été donnée à deux philosophes");
            for (PhilosopheService p : philosophes) {
                assertEquals(REPAS_PAR_PHILOSOPHE, p.resume().get("repas"));
            }

            attendreLaFinDesMessages(envois);
            verifierQueChaqueJetonExisteUneFois(philosophes, nombre);
        } finally {
            vies.shutdownNow();
            envois.shutdownNow();
        }
    }

    // le cycle d'un philosophe, sans les grandes pauses de PhilosopheService.vivre()
    private long vivre(int id, PhilosopheService p, Table table) throws InterruptedException {
        long attenteMax = 0;
        for (int repas = 0; repas < REPAS_PAR_PHILOSOPHE; repas++) {
            p.demanderAManger();
            Demande maDemande = (Demande) p.resume().get("maDemande");
            long debut = System.currentTimeMillis();
            while (!p.essayerDeManger(debut)) {
                if (System.currentTimeMillis() - debut > 20_000) {
                    throw new AssertionError("P" + id + " attend depuis 20 s " + p.resume());
                }
                Thread.sleep(1);
            }
            attenteMax = Math.max(attenteMax, System.currentTimeMillis() - debut);

            table.sAssoit(id, maDemande.fourchette1(), maDemande.fourchette2());
            Thread.sleep(ThreadLocalRandom.current().nextInt(3));
            // on se lève AVANT finirDeManger, car c'est lui qui renvoie les jetons
            table.seLeve(id, maDemande.fourchette1(), maDemande.fourchette2());
            p.finirDeManger();
        }
        return attenteMax;
    }

    private void attendreLaFinDesMessages(ThreadPoolExecutor envois) throws InterruptedException {
        int calme = 0;
        while (calme < 10) {
            Thread.sleep(20);
            boolean rienEnCours = envois.getActiveCount() == 0 && envois.getQueue().isEmpty();
            calme = rienEnCours ? calme + 1 : 0;
        }
    }

    // une fois tout le monde rassasié, les N jetons doivent toujours être là, en un seul exemplaire
    private void verifierQueChaqueJetonExisteUneFois(List<PhilosopheService> philosophes, int nombre) {
        int total = 0;
        Set<Object> tous = new HashSet<>();
        for (PhilosopheService p : philosophes) {
            Set<?> jetons = (Set<?>) p.resume().get("jetons");
            total += jetons.size();
            tous.addAll(jetons);
        }
        assertEquals(nombre, total, "jeton perdu ou en double");
        assertEquals(nombre, tous.size());
    }

    // L'arbitre du test : il note qui est assis devant chaque fourchette.
    static class Table {
        final AtomicIntegerArray occupant;
        final AtomicInteger conflits = new AtomicInteger();
        final AtomicInteger mangeurs = new AtomicInteger();
        final AtomicInteger maxEnMemeTemps = new AtomicInteger();

        Table(int nombre) {
            occupant = new AtomicIntegerArray(nombre);
            for (int f = 0; f < nombre; f++) {
                occupant.set(f, -1);
            }
        }

        void sAssoit(int philo, int f1, int f2) {
            prendre(philo, f1);
            prendre(philo, f2);
            maxEnMemeTemps.accumulateAndGet(mangeurs.incrementAndGet(), Math::max);
        }

        void seLeve(int philo, int f1, int f2) {
            mangeurs.decrementAndGet();
            occupant.compareAndSet(f1, philo, -1);
            occupant.compareAndSet(f2, philo, -1);
        }

        private void prendre(int philo, int f) {
            if (!occupant.compareAndSet(f, -1, philo)) {
                conflits.incrementAndGet();
                System.out.println("CONFLIT : P" + philo + " mange avec F" + f + " déjà prise par P" + occupant.get(f));
            }
        }
    }
}
