package fr.philosophes.moniteur;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TableauDeBord {

    private static final Logger log = LoggerFactory.getLogger(TableauDeBord.class);

    @Autowired
    private MoniteurService moniteurService;

    @Value("${tableau.taille-historique}")
    private int tailleHistorique;

    // Affiche toutes les 3 secondes l'état des philosophes dans le terminal et le fichier de log.
    @Scheduled(fixedRate = 3000)
    public void afficher() {
        Map<Integer, String> etats = moniteurService.getEtats();
        Map<Integer, Integer> horloges = moniteurService.getHorloges();
        Map<Integer, Integer> repas = moniteurService.getRepas();

        StringBuilder texte = new StringBuilder();
        texte.append("\n================ TABLEAU DE BORD ================\n");

        if (etats.isEmpty()) {
            texte.append("En attente des philosophes...\n");
            log.info(texte.toString());
            return;
        }

        texte.append(String.format("%-11s| %-8s| %-6s| %-8s| %s%n", "Philosophe", "Etat", "Repas", "Horloge", "Manquants"));
        texte.append("-------------------------------------------------\n");
        for (int id : etats.keySet()) {
            texte.append(String.format("%-11s| %-8s| %-6d| %-8d| %d%n",
                    "P" + id, etats.get(id), repas.getOrDefault(id, 0), horloges.get(id), moniteurService.evenementsManquants(id)));
        }

        texte.append("-------------------------------------------------\n");
        texte.append("Mangent en ce moment     : " + moniteurService.nombreQuiMangent() + " / " + etats.size() + "\n");
        texte.append("Max simultanés observé   : " + moniteurService.getMaxMangeursEnMemeTemps() + "\n");
        texte.append("Evénements reçus         : " + moniteurService.getNombreEvenements() + "\n");

        texte.append("\nHistorique reconstruit (" + tailleHistorique + " derniers par philosophe) :\n");
        for (int id : etats.keySet()) {
            texte.append("P" + id + " : " + derniersEvenements(id) + "\n");
        }

        log.info(texte.toString());
    }

    // Construit une ligne avec les derniers événements d'un philosophe triés par horloge.
    private String derniersEvenements(int id) {
        List<Evenement> liste = moniteurService.historiqueDe(id);
        int debut = Math.max(0, liste.size() - tailleHistorique);
        String ligne = "";
        for (int i = debut; i < liste.size(); i++) {
            Evenement e = liste.get(i);
            ligne = ligne + "[" + e.getHorloge() + "]" + e.getType() + " ";
        }
        return ligne;
    }
}
