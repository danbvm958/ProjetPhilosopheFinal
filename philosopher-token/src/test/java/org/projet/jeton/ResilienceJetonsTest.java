package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.concurrent.Executor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// Partie 4.4 : tests de résilience, sur le faux réseau (ReseauLocal).
// Avec 2 philosophes, une demande porte forcément sur F0 et F1,
// ce qui permet d'écrire des scénarios précis malgré le tirage au hasard des fourchettes.
class ResilienceJetonsTest {

    private ReseauLocal reseau;

    @BeforeEach
    void setUp() {
        reseau = new ReseauLocal();
    }

    private PhilosopheService brancher(int id, Executor envois) {
        PhilosopheService p = new PhilosopheService(reseau, id, 2, 3, envois);
        reseau.brancher(id, p);
        return p;
    }

    private Set<?> jetons(PhilosopheService p) {
        return (Set<?>) p.resume().get("jetons");
    }

    @Test
    void unPhilosopheEnPannePuisDeRetour() {
        PhilosopheService p0 = brancher(0, Runnable::run);
        PhilosopheService p1 = brancher(1, Runnable::run);
        reseau.enPanne.add(1);

        p0.demanderAManger(); // P1 ne reçoit pas la demande
        assertFalse(p0.essayerDeManger(0));
        assertEquals(Set.of(1), jetons(p1));

        // P1 revient, et la demande est renvoyée (dans le vrai service c'est fait toutes les 5 s)
        reseau.enPanne.remove(1);
        reseau.envoyer(1, "/demande", p0.resume().get("maDemande"));

        assertTrue(p0.essayerDeManger(0));
    }

    @Test
    void leJetonNeSePerdPasSiLeDestinataireTombePendantLEnvoi() {
        FileDEnvois fileP0 = new FileDEnvois();
        PhilosopheService p0 = brancher(0, fileP0);
        PhilosopheService p1 = brancher(1, Runnable::run);

        p1.demanderAManger(); // P0 reçoit la demande et prépare l'envoi de F0
        assertEquals(1, fileP0.taille());

        reseau.enPanne.add(1);
        fileP0.executerUn(); // l'envoi échoue
        // P0 a repris F0 et l'a déjà remis dans la file d'envoi, car P1 le demande toujours :
        // le jeton n'est ni perdu, ni arrivé chez P1
        assertEquals(1, fileP0.taille());
        assertEquals(Set.of(1), jetons(p1));

        // P1 revient : le renvoi automatique finit par passer
        reseau.enPanne.remove(1);
        fileP0.executerTout();
        assertTrue(jetons(p0).isEmpty());
        assertTrue(p1.essayerDeManger(0));
    }

    @Test
    void unPhilosopheQuiTombeAvecSonJetonBloqueLesAutres() {
        PhilosopheService p0 = brancher(0, Runnable::run);
        PhilosopheService p1 = brancher(1, Runnable::run);
        // P0 tombe en gardant F0 : personne d'autre n'a de copie de ce jeton
        reseau.enPanne.add(0);

        p1.demanderAManger();
        for (int renvoi = 0; renvoi < 5; renvoi++) {
            reseau.envoyer(0, "/demande", p1.resume().get("maDemande"));
        }

        // pas de conflit possible, mais P1 attendra pour toujours : c'est une limite connue
        assertFalse(p1.essayerDeManger(0));
        assertEquals(Set.of(0), jetons(p0));
    }

    // FAILLE trouvée par les tests : si le jeton arrive mais que la réponse HTTP se perd
    // (timeout côté expéditeur), l'expéditeur croit que l'envoi a raté et reprend le jeton.
    // Messagerie réessaie pendant ~9 s avant d'abandonner : P1 a largement le temps de manger
    // et de libérer. Quand P0 reprend F0, plus personne ne le demande, il le garde...
    // et P1 a toujours le sien. Il y a deux exemplaires de F0, pour de bon.
    // Si ce test se met à échouer, c'est sans doute que la faille a été corrigée.
    @Test
    void failleUnTimeoutApresLivraisonDupliqueLeJeton() {
        FileDEnvois fileP0 = new FileDEnvois();
        PhilosopheService p0 = brancher(0, fileP0);
        PhilosopheService p1 = brancher(1, Runnable::run);

        p1.demanderAManger();
        reseau.reponsesPerdues.add(1);
        reseau.pendantLeTimeout = () -> {
            assertTrue(p1.essayerDeManger(0), "P1 mange avec le F0 qu'il vient de recevoir");
            p1.finirDeManger(); // sa libération arrive chez P0
        };
        fileP0.executerUn(); // F0 arrive chez P1, mais P0 pense que c'est raté

        assertTrue(jetons(p0).contains(0), "P0 a repris F0");
        assertTrue(jetons(p1).contains(0), "P1 a gardé F0");
        // et rien n'est prévu pour corriger ça
        assertEquals(0, fileP0.taille());
        // Avec 2 philosophes les copies finissent par se rejoindre (les jetons sont un Set),
        // mais avec 3 ou plus, P0 et P1 peuvent donner chacun leur F0 à deux philosophes
        // différents, qui mangeront avec la même fourchette.
    }
}
