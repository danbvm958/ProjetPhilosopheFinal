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
    private int derniereLiberationEmise = -1;
    // fourchette -> dernier numéro de passage vu ou envoyé pour son jeton (0 si aucun)
    private final Map<Integer, Integer> sequences = new HashMap<>();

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
            derniereLiberationEmise = liberation.horodatage();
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
            int fourchette = message.fourchette();
            // Un vieux numéro veut dire une copie déjà reçue (renvoi après un timeout) : on l'ignore
            if (message.sequence() <= sequences.getOrDefault(fourchette, 0)) {
                log.info("[P{}] ignore une ancienne copie du jeton F{} (n°{}) de P{}", id, fourchette, message.sequence(), message.expediteur());
                return;
            }
            sequences.put(fourchette, message.sequence());
            jetons.add(fourchette);
            log.info("[P{}] reçoit le jeton F{} (n°{}) de P{}", id, fourchette, message.sequence(), message.expediteur());
            // le jeton peut arriver avant la libération de l'expéditeur : on la prend en compte tout de suite
            recevoirLiberation(new Liberation(message.expediteur(), message.derniereLibe()));
        }
        redistribuer();
    }

    // Chaque jeton part vers la plus ancienne demande qui en a besoin (sauf si on mange)
    private void redistribuer() {
        List<EnvoiJeton> aEnvoyer = new ArrayList<>();
        synchronized (this) {
            if (etat.equals("MANGE")) {
                return;
            }
            for (int fourchette : new ArrayList<>(jetons)) {
                Demande prioritaire = plusAnciennePour(fourchette);
                if (prioritaire != null && prioritaire.idPhilo() != id) {
                    jetons.remove(fourchette);
                    // le message est entièrement fixé ici, sous le verrou : nouveau numéro de passage
                    // et dernière libération connue au moment du don
                    int sequence = sequences.merge(fourchette, 1, Integer::sum);
                    MessageJeton message = new MessageJeton(fourchette, id, derniereLiberationEmise, sequence);
                    aEnvoyer.add(new EnvoiJeton(prioritaire.idPhilo(), message));
                    log.info("[P{}] donne le jeton F{} (n°{}) à P{} (h={})", id, fourchette, sequence, prioritaire.idPhilo(), prioritaire.horodatage());
                }
            }
        }
        for (EnvoiJeton envoi : aEnvoyer) {
            envoyerJeton(envoi.destinataire(), envoi.message());
        }
    }

    private record EnvoiJeton(int destinataire, MessageJeton message) {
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

    private void envoyerJeton(int destinataire, MessageJeton message) {
        envois.execute(() -> {
            int fourchette = message.fourchette();
            switch (messagerie.envoyerJeton(destinataire, message)) {
                case LIVRE -> {
                }
                case NON_LIVRE -> {
                    // sûr que le message n'est pas arrivé : on peut reprendre le jeton sans créer de doublon
                    log.warn("[P{}] P{} injoignable, je reprends le jeton F{}", id, destinataire, fourchette);
                    synchronized (this) {
                        jetons.add(fourchette);
                    }
                    redistribuer();
                }
                case INCERTAIN -> {
                    // le jeton est peut-être déjà chez le destinataire : on ne le reprend jamais,
                    // on renvoie le même message (même numéro), qu'il ignorera s'il l'a déjà reçu
                    log.warn("[P{}] pas sûr que P{} ait reçu le jeton F{} (n°{}), je le renvoie", id, destinataire, fourchette, message.sequence());
                    envoyerJeton(destinataire, message);
                }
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
