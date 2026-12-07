package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ConfigurableApplicationContext;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

// Partie 4.2 : test d'intégration avec de vrais microservices.
// On démarre 4 applications Spring Boot (une par philosophe) dans la même JVM,
// sur des ports qui se suivent, et on les laisse vivre jusqu'à ce que chacun ait mangé 2 fois.
// Les messages passent vraiment par HTTP (diffusion des demandes, jetons, libérations).
//
// Pour vérifier l'exclusion mutuelle on analyse les traces : on récupère les logs
// "MANGE" et "LIBERE" de tous les philosophes et on les rejoue dans l'ordre.
// Ça marche parce qu'un philosophe écrit LIBERE avant de renvoyer ses jetons,
// et que le suivant n'écrit MANGE qu'après les avoir reçus.
class PlusieursPhilosophesIntegrationTest {

    private static final int NOMBRE = 4;
    private static final int REPAS = 2;
    private static final Pattern REPAS_DANS_LES_LOGS = Pattern.compile("\\[P(\\d+)\\] (MANGE|LIBERE) F(\\d+) F(\\d+)");

    private final List<ConfigurableApplicationContext> philosophes = new ArrayList<>();
    private final TestRestTemplate http = new TestRestTemplate();
    private ListAppender<ILoggingEvent> traces;
    private Logger loggerDuService;

    @AfterEach
    void toutArreter() {
        if (loggerDuService != null) {
            loggerDuService.detachAppender(traces);
        }
        philosophes.forEach(ConfigurableApplicationContext::close);
    }

    @Test
    void quatrePhilosophesMangentChacunDeuxFoisSansPartagerDeFourchette() throws Exception {
        int portBase = trouverDesPortsLibres(NOMBRE);

        for (int id = 0; id < NOMBRE; id++) {
            philosophes.add(new SpringApplicationBuilder(PhilosopheApplication.class).run(
                    "--server.port=" + (portBase + id),
                    "--philo.id=" + id,
                    "--philo.nombre=" + NOMBRE,
                    "--philo.port-base=" + portBase,
                    "--philo.repas=" + REPAS,
                    "--spring.main.banner-mode=off"));
            if (id == 0) {
                // Spring Boot réinitialise logback au premier démarrage,
                // donc on branche l'enregistreur juste après (les philosophes attendent 8 s avant de commencer)
                brancherLesTraces();
            }
        }

        attendreQueToutLeMondeAitMange(portBase, 120_000);

        List<ILoggingEvent> copie;
        synchronized (traces) { // logback écrit dans la liste sous ce verrou
            copie = List.copyOf(traces.list);
        }
        List<String> lignes = new ArrayList<>();
        for (ILoggingEvent evenement : copie) {
            lignes.add(evenement.getFormattedMessage());
        }

        verifierQuAucuneFourchetteNEstPartagee(lignes);
        // la diffusion et le transfert de jetons ont bien eu lieu par HTTP
        assertTrue(lignes.stream().anyMatch(l -> l.contains("reçoit demande de P")), "aucune demande reçue");
        assertTrue(lignes.stream().anyMatch(l -> l.contains("reçoit le jeton")), "aucun jeton transféré");
        verifierQueLesJetonsSontTousLaEnUnExemplaire(portBase);
    }

    private void brancherLesTraces() {
        loggerDuService = (Logger) LoggerFactory.getLogger(PhilosopheService.class);
        traces = new ListAppender<>();
        traces.start();
        loggerDuService.addAppender(traces);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> etat(int portBase, int id) {
        return http.getForObject("http://localhost:" + (portBase + id) + "/etat", Map.class);
    }

    private void attendreQueToutLeMondeAitMange(int portBase, long delaiMax) throws InterruptedException {
        long debut = System.currentTimeMillis();
        while (System.currentTimeMillis() - debut < delaiMax) {
            boolean fini = true;
            for (int id = 0; id < NOMBRE; id++) {
                Map<String, Object> etat = etat(portBase, id);
                if ((Integer) etat.get("repas") < REPAS || !"PENSE".equals(etat.get("etat"))) {
                    fini = false;
                }
            }
            if (fini) {
                return;
            }
            Thread.sleep(500);
        }
        List<Map<String, Object>> etats = new ArrayList<>();
        for (int id = 0; id < NOMBRE; id++) {
            etats.add(etat(portBase, id));
        }
        fail("tout le monde n'a pas mangé à temps (interblocage ?) : " + etats);
    }

    // on rejoue les MANGE / LIBERE et on regarde si une fourchette a deux mangeurs à la fois
    private void verifierQuAucuneFourchetteNEstPartagee(List<String> lignes) {
        Map<Integer, Integer> quiMangeAvec = new HashMap<>();
        Map<Integer, Integer> repasParPhilosophe = new HashMap<>();
        for (String ligne : lignes) {
            Matcher m = REPAS_DANS_LES_LOGS.matcher(ligne);
            if (!m.find()) {
                continue;
            }
            int philo = Integer.parseInt(m.group(1));
            int f1 = Integer.parseInt(m.group(3));
            int f2 = Integer.parseInt(m.group(4));
            if (m.group(2).equals("MANGE")) {
                for (int f : new int[]{f1, f2}) {
                    Integer autre = quiMangeAvec.putIfAbsent(f, philo);
                    if (autre != null) {
                        fail("F" + f + " utilisée par P" + philo + " alors que P" + autre + " mange déjà\n"
                                + String.join("\n", lignes));
                    }
                }
                repasParPhilosophe.merge(philo, 1, Integer::sum);
            } else {
                quiMangeAvec.remove(f1, philo);
                quiMangeAvec.remove(f2, philo);
            }
        }
        System.out.println("repas vus dans les traces : " + repasParPhilosophe);
        for (int id = 0; id < NOMBRE; id++) {
            assertEquals(REPAS, repasParPhilosophe.getOrDefault(id, 0), "repas de P" + id);
        }
    }

    // une fois que tout le monde pense, chaque jeton doit être chez exactement un philosophe.
    // Des jetons peuvent encore être "en vol" juste après le dernier repas, d'où les essais.
    private void verifierQueLesJetonsSontTousLaEnUnExemplaire(int portBase) throws InterruptedException {
        String dernierConstat = "";
        for (int essai = 0; essai < 20; essai++) {
            int total = 0;
            Set<Integer> tous = new HashSet<>();
            for (int id = 0; id < NOMBRE; id++) {
                List<?> jetons = (List<?>) etat(portBase, id).get("jetons");
                total += jetons.size();
                jetons.forEach(j -> tous.add((Integer) j));
            }
            if (total == NOMBRE && tous.size() == NOMBRE) {
                return;
            }
            dernierConstat = total + " jetons, distincts : " + tous;
            Thread.sleep(500);
        }
        fail("jetons perdus ou en double : " + dernierConstat);
    }

    // il faut NOMBRE ports libres qui se suivent, car Messagerie calcule port = base + id
    private int trouverDesPortsLibres(int combien) {
        Random hasard = new Random();
        for (int essai = 0; essai < 50; essai++) {
            int base = 20000 + hasard.nextInt(20000);
            boolean tousLibres = true;
            for (int i = 0; i < combien && tousLibres; i++) {
                try (ServerSocket s = new ServerSocket(base + i)) {
                    s.setReuseAddress(true);
                } catch (IOException occupe) {
                    tousLibres = false;
                }
            }
            if (tousLibres) {
                return base;
            }
        }
        throw new IllegalStateException("pas trouvé " + combien + " ports libres à la suite");
    }
}
