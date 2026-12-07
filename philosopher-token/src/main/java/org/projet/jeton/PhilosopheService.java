package org.projet.jeton;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Service
public class PhilosopheService {

    private static final Logger log = LoggerFactory.getLogger(PhilosopheService.class);
    private static final long DELAI_RETRANSMISSION = 5000;

    private final Messagerie messagerie;
    private final int id;
    private final int nombre;
    private final int repasMax;
    private final Executor envois;
    private final Random hasard = new Random();

    private int horloge = 0;
    private String etat = "PENSE";
    private Demande maDemande = null;
    private int nbRepas = 0;
    private final Set<Integer> jetons = new HashSet<>();
    private final Map<Integer, Demande> demandes = new HashMap<>();
    private final Map<Integer, Integer> dernieresLiberations = new HashMap<>();

    @Autowired
    public PhilosopheService(Messagerie messagerie,
                             @Value("${philo.id}") int id,
                             @Value("${philo.nombre}") int nombre,
                             @Value("${philo.repas:3}") int repasMax) {
        this(messagerie, id, nombre, repasMax, Executors.newFixedThreadPool(8));
    }

    PhilosopheService(Messagerie messagerie, int id, int nombre, int repasMax, Executor envois) {
        this.messagerie = messagerie;
        this.id = id;
        this.nombre = nombre;
        this.repasMax = repasMax;
        this.envois = envois;
        // Au départ chaque philosophe possède le jeton de la fourchette qui porte son numéro
        jetons.add(id);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void demarrer() {
        log.info("[P{}] démarré avec le jeton F{}", id, id);
        new Thread(this::vivre, "vie-P" + id).start();
    }

    private void vivre() {
        // On laisse le temps aux autres philosophes de démarrer
        attendre(8000);
        while (repasMax <= 0 || nbRepas < repasMax) {
            attendre(1000 + hasard.nextInt(3000));
            demanderAManger();
            attendreFourchettes();
            attendre(1000 + hasard.nextInt(2000));
            finirDeManger();
        }
        log.info("[P{}] a terminé ({} repas)", id, nbRepas);
    }

    void demanderAManger() {
        Demande demande;
        synchronized (this) {
            horloge++;
            int f1 = hasard.nextInt(nombre);
            int f2 = hasard.nextInt(nombre - 1);
            if (f2 >= f1) {
                f2++;
            }
            demande = new Demande(id, horloge, Math.min(f1, f2), Math.max(f1, f2));
            maDemande = demande;
            etat = "AFFAME";
            demandes.put(id, demande);
            log.info("[P{}] AFFAME demande F{} F{} h={}", id, demande.fourchette1(), demande.fourchette2(), horloge);
        }
        diffuser("/demande", demande);
        redistribuer();
    }

    private void attendreFourchettes() {
        long debut = System.currentTimeMillis();
        long derniereEmission = debut;
        while (!essayerDeManger(debut)) {
            attendre(100);
            if (System.currentTimeMillis() - derniereEmission > DELAI_RETRANSMISSION) {
                log.info("[P{}] attente trop longue, retransmission de la demande h={}", id, maDemande.horodatage());
                diffuser("/demande", maDemande);
                derniereEmission = System.currentTimeMillis();
            }
        }
    }

    // Il faut les deux jetons et que personne n'ait demandé ces fourchettes avant nous
    synchronized boolean essayerDeManger(long debut) {
        int f1 = maDemande.fourchette1();
        int f2 = maDemande.fourchette2();
        boolean jetonsOk = jetons.contains(f1) && jetons.contains(f2);
        boolean prioritaire = plusAnciennePour(f1).idPhilo() == id && plusAnciennePour(f2).idPhilo() == id;
        if (jetonsOk && prioritaire) {
            etat = "MANGE";
            nbRepas++;
            log.info("[P{}] MANGE F{} F{} repas={} attente={}ms", id, f1, f2, nbRepas, System.currentTimeMillis() - debut);
            return true;
        }
        return false;
    }

    void finirDeManger() {
        Liberation liberation;
        synchronized (this) {
            etat = "PENSE";
            demandes.remove(id);
            liberation = new Liberation(id, maDemande.horodatage());
            log.info("[P{}] LIBERE F{} F{}", id, maDemande.fourchette1(), maDemande.fourchette2());
            maDemande = null;
        }
        diffuser("/liberation", liberation);
        redistribuer();
    }

    public void recevoirDemande(Demande demande) {
        synchronized (this) {
            horloge = Math.max(horloge, demande.horodatage()) + 1;
            int derniere = dernieresLiberations.getOrDefault(demande.idPhilo(), -1);
            Demande connue = demandes.get(demande.idPhilo());
            boolean perimee = demande.horodatage() <= derniere;
            boolean dejaConnue = connue != null && connue.horodatage() >= demande.horodatage();
            if (perimee || dejaConnue) {
                return;
            }
            demandes.put(demande.idPhilo(), demande);
            log.info("[P{}] reçoit demande de P{} F{} F{} h={}", id, demande.idPhilo(), demande.fourchette1(), demande.fourchette2(), demande.horodatage());
        }
        redistribuer();
    }

    public synchronized void recevoirLiberation(Liberation liberation) {
        dernieresLiberations.merge(liberation.idPhilo(), liberation.horodatage(), Math::max);
        Demande connue = demandes.get(liberation.idPhilo());
        if (connue != null && connue.horodatage() <= liberation.horodatage()) {
            demandes.remove(liberation.idPhilo());
        }
    }

    public void recevoirJeton(MessageJeton message) {
        synchronized (this) {
            jetons.add(message.fourchette());
            log.info("[P{}] reçoit le jeton F{} de P{}", id, message.fourchette(), message.expediteur());
        }
        redistribuer();
    }

    // Chaque jeton part vers la plus ancienne demande qui en a besoin (sauf si on mange)
    private void redistribuer() {
        List<int[]> aEnvoyer = new ArrayList<>();
        synchronized (this) {
            if (etat.equals("MANGE")) {
                return;
            }
            for (int fourchette : new ArrayList<>(jetons)) {
                Demande prioritaire = plusAnciennePour(fourchette);
                if (prioritaire != null && prioritaire.idPhilo() != id) {
                    jetons.remove(fourchette);
                    aEnvoyer.add(new int[]{fourchette, prioritaire.idPhilo()});
                    log.info("[P{}] donne le jeton F{} à P{} (h={})", id, fourchette, prioritaire.idPhilo(), prioritaire.horodatage());
                }
            }
        }
        for (int[] envoi : aEnvoyer) {
            envoyerJeton(envoi[0], envoi[1]);
        }
    }

    private Demande plusAnciennePour(int fourchette) {
        Demande meilleure = null;
        for (Demande demande : demandes.values()) {
            if (demande.veut(fourchette) && (meilleure == null || demande.estAvant(meilleure))) {
                meilleure = demande;
            }
        }
        return meilleure;
    }

    private void envoyerJeton(int fourchette, int destinataire) {
        envois.execute(() -> {
            boolean ok = messagerie.envoyer(destinataire, "/jeton", new MessageJeton(fourchette, id));
            if (!ok) {
                log.warn("[P{}] P{} injoignable, je reprends le jeton F{}", id, destinataire, fourchette);
                synchronized (this) {
                    jetons.add(fourchette);
                }
                redistribuer();
            }
        });
    }

    private void diffuser(String chemin, Object message) {
        for (int autre = 0; autre < nombre; autre++) {
            if (autre != id) {
                int destinataire = autre;
                envois.execute(() -> {
                    if (!messagerie.envoyer(destinataire, chemin, message)) {
                        log.warn("[P{}] message {} non reçu par P{}", id, chemin, destinataire);
                    }
                });
            }
        }
    }

    public synchronized Map<String, Object> resume() {
        Map<String, Object> resume = new LinkedHashMap<>();
        resume.put("id", id);
        resume.put("etat", etat);
        resume.put("horloge", horloge);
        resume.put("jetons", new TreeSet<>(jetons));
        resume.put("maDemande", maDemande);
        resume.put("demandesConnues", new ArrayList<>(demandes.values()));
        resume.put("repas", nbRepas);
        return resume;
    }

    private void attendre(long millisecondes) {
        try {
            Thread.sleep(millisecondes);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
