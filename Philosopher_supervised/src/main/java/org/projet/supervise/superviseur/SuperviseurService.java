package org.projet.supervise.superviseur;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("superviseur")
public class SuperviseurService {

    public static final int NB_PHILOSOPHES = 5;

    private final String[] etats = new String[NB_PHILOSOPHES];
    private final List<Integer> ordreService = new ArrayList<>();
    private int philosophesTermines = 0;

    public SuperviseurService() {
        Arrays.fill(etats, "REFLECHIR");
    }

    // Le philosophe peut manger seulement si ses deux voisins ne mangent pas
    public synchronized boolean demanderBaguettes(int id) {
        int gauche = (id + NB_PHILOSOPHES - 1) % NB_PHILOSOPHES;
        int droite = (id + 1) % NB_PHILOSOPHES;
        if (!etats[gauche].equals("MANGER") && !etats[droite].equals("MANGER")) {
            etats[id] = "MANGER";
            ordreService.add(id);
            return true;
        }
        etats[id] = "ATTENDRE";
        return false;
    }

    public synchronized void libererBaguettes(int id) {
        etats[id] = "REFLECHIR";
    }

    public synchronized void enregistrerFin(int id) {
        etats[id] = "FIN";
        philosophesTermines++;
        if (tousTermines()) {
            System.out.println("TOUS LES PHILOSOPHES ONT FINI DE MANGER");
            System.out.println("Ordre d'accès : " + ordreService);
        }
    }

    public synchronized boolean tousTermines() {
        return philosophesTermines == NB_PHILOSOPHES;
    }

    public synchronized String getEtat(int id) {
        return etats[id];
    }

    public synchronized List<Integer> getOrdreService() {
        return new ArrayList<>(ordreService);
    }
}
