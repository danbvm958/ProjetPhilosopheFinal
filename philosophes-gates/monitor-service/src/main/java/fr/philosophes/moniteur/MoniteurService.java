package fr.philosophes.moniteur;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;

@Service
public class MoniteurService {

    private List<Evenement> historique = new ArrayList<>();
    private Map<Integer, String> etats = new TreeMap<>();
    private Map<Integer, Integer> horloges = new TreeMap<>();
    private Map<Integer, Integer> repas = new TreeMap<>();
    private int maxMangeursEnMemeTemps = 0;

    // Enregistre un événement et met à jour l'état du philosophe s'il est plus récent.
    public synchronized void ajouter(Evenement evenement) {
        evenement.setHeureReception(System.currentTimeMillis());
        historique.add(evenement);

        int id = evenement.getIdPhilosophe();
        if (evenement.getHorloge() > horloges.getOrDefault(id, 0)) {
            etats.put(id, evenement.getType());
            horloges.put(id, evenement.getHorloge());
        }

        if (evenement.getType().equals("DONE")) {
            repas.put(id, repas.getOrDefault(id, 0) + 1);
        }

        int mangeurs = nombreQuiMangent();
        if (mangeurs > maxMangeursEnMemeTemps) {
            maxMangeursEnMemeTemps = mangeurs;
        }
    }

    // Compte combien de philosophes sont actuellement en train de manger.
    public synchronized int nombreQuiMangent() {
        int compteur = 0;
        for (String etat : etats.values()) {
            if (etat.equals("EATING")) {
                compteur++;
            }
        }
        return compteur;
    }

    // Reconstruit l'historique d'un philosophe en triant ses événements par horloge logique.
    public synchronized List<Evenement> historiqueDe(int id) {
        List<Evenement> resultat = new ArrayList<>();
        for (Evenement e : historique) {
            if (e.getIdPhilosophe() == id) {
                resultat.add(e);
            }
        }
        resultat.sort(Comparator.comparingInt(Evenement::getHorloge));
        return resultat;
    }

    // Calcule le nombre d'événements perdus grâce aux trous dans les valeurs d'horloge.
    public synchronized int evenementsManquants(int id) {
        int recus = historiqueDe(id).size();
        int attendus = horloges.getOrDefault(id, 0);
        return attendus - recus;
    }

    public synchronized Map<Integer, String> getEtats() {
        return new TreeMap<>(etats);
    }

    public synchronized Map<Integer, Integer> getHorloges() {
        return new TreeMap<>(horloges);
    }

    public synchronized Map<Integer, Integer> getRepas() {
        return new TreeMap<>(repas);
    }

    public synchronized int getMaxMangeursEnMemeTemps() {
        return maxMangeursEnMemeTemps;
    }

    public synchronized int getNombreEvenements() {
        return historique.size();
    }
}
