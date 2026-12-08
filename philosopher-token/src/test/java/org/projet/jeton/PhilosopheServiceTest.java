package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PhilosopheServiceTest {

    private FausseMessagerie messagerie;

    @BeforeEach
    void setUp() {
        messagerie = new FausseMessagerie();
    }

    // Les envois sont faits tout de suite dans le thread du test
    private PhilosopheService philosophe(int id, int nombre) {
        return new PhilosopheService(messagerie, id, nombre, 3, Runnable::run);
    }

    private Set<?> jetons(PhilosopheService p) {
        return (Set<?>) p.resume().get("jetons");
    }

    @Test
    void commenceAvecSonPropreJeton() {
        assertEquals(Set.of(2), jetons(philosophe(2, 5)));
    }

    @Test
    void donneSonJetonAQuiLeDemande() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(1, 1, 0, 1));

        List<FausseMessagerie.Envoi> jetonsEnvoyes = messagerie.envoisVers("/jeton");
        assertEquals(1, jetonsEnvoyes.size());
        assertEquals(1, jetonsEnvoyes.get(0).destinataire());
        assertEquals(new MessageJeton(0, 0, -1, 1), jetonsEnvoyes.get(0).message());
        assertTrue(jetons(p0).isEmpty());
    }

    @Test
    void garderLeJetonSiPersonneNeLeVeut() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(1, 1, 1, 2));

        assertTrue(messagerie.envoisVers("/jeton").isEmpty());
        assertEquals(Set.of(0), jetons(p0));
    }

    @Test
    void ignoreUneDemandeDejaLiberee() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirLiberation(new Liberation(1, 3));
        p0.recevoirDemande(new Demande(1, 3, 0, 1));

        assertTrue(messagerie.envoisVers("/jeton").isEmpty());
    }

    @Test
    void horlogeDeLamport() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(1, 7, 1, 2));
        assertEquals(8, p0.resume().get("horloge"));
    }

    @Test
    void diffuseSaDemandeATousLesAutres() {
        philosophe(0, 5).demanderAManger();

        List<FausseMessagerie.Envoi> demandes = messagerie.envoisVers("/demande");
        assertEquals(4, demandes.size());
        assertEquals(Set.of(1, 2, 3, 4), Set.copyOf(demandes.stream().map(FausseMessagerie.Envoi::destinataire).toList()));
    }

    @Test
    void mangeAvecLesDeuxJetons() {
        // Avec 2 philosophes, la demande porte forcément sur F0 et F1
        PhilosopheService p0 = philosophe(0, 2);
        p0.demanderAManger();
        assertFalse(p0.essayerDeManger(0));

        p0.recevoirJeton(new MessageJeton(1, 1, -1, 1));
        assertTrue(p0.essayerDeManger(0));
        assertEquals("MANGE", p0.resume().get("etat"));
        assertEquals(1, p0.resume().get("repas"));

        p0.finirDeManger();
        assertEquals("PENSE", p0.resume().get("etat"));
        assertEquals(new Liberation(0, 1), messagerie.envoisVers("/liberation").get(0).message());
    }

    @Test
    void garderSonJetonFaceAUneDemandePlusRecente() {
        PhilosopheService p0 = philosophe(0, 2);
        p0.demanderAManger();
        p0.recevoirDemande(new Demande(1, 1, 0, 1));

        assertTrue(messagerie.envoisVers("/jeton").isEmpty());
    }

    @Test
    void cedeSonJetonAUneDemandePlusAncienne() {
        PhilosopheService p1 = philosophe(1, 2);
        p1.demanderAManger();
        p1.recevoirDemande(new Demande(0, 1, 0, 1));

        assertEquals(new MessageJeton(1, 1, -1, 1), messagerie.envoisVers("/jeton").get(0).message());
        assertEquals(0, messagerie.envoisVers("/jeton").get(0).destinataire());
    }

    @Test
    void neDonneRienPendantLeRepasPuisRendLesJetons() {
        PhilosopheService p0 = philosophe(0, 2);
        p0.demanderAManger();
        p0.recevoirJeton(new MessageJeton(1, 1, -1, 1));
        assertTrue(p0.essayerDeManger(0));

        p0.recevoirDemande(new Demande(1, 2, 0, 1));
        assertTrue(messagerie.envoisVers("/jeton").isEmpty());

        p0.finirDeManger();
        assertEquals(2, messagerie.envoisVers("/jeton").size());
        assertTrue(jetons(p0).isEmpty());
    }

    // --- numéro de passage du jeton ---

    @Test
    void chaqueDonDuMemeJetonAUnNumeroPlusGrand() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(1, 1, 0, 1));
        // F0 revient, puis repart chez P2
        p0.recevoirLiberation(new Liberation(1, 1));
        p0.recevoirJeton(new MessageJeton(0, 1, 1, 2));
        p0.recevoirDemande(new Demande(2, 5, 0, 2));

        List<FausseMessagerie.Envoi> envois = messagerie.envoisVers("/jeton");
        assertEquals(1, ((MessageJeton) envois.get(0).message()).sequence());
        assertEquals(3, ((MessageJeton) envois.get(1).message()).sequence());
    }

    @Test
    void uneAncienneCopieDuJetonEstIgnoree() {
        PhilosopheService p1 = philosophe(1, 5);
        p1.recevoirJeton(new MessageJeton(0, 0, -1, 1));
        p1.recevoirDemande(new Demande(2, 1, 0, 2)); // P1 fait suivre F0 (n°2)
        assertEquals(Set.of(1), jetons(p1));

        // la même copie n°1 arrive une deuxième fois (renvoi après un timeout)
        p1.recevoirJeton(new MessageJeton(0, 0, -1, 1));

        assertEquals(Set.of(1), jetons(p1));
        assertEquals(1, messagerie.envoisVers("/jeton").size());
    }

    // --- libération transportée par le jeton (étape 1) ---

    @Test
    void leJetonArriveAvantLaLiberationDeLExpediteur() {
        PhilosopheService p1 = philosophe(1, 3);
        // P1 connaît la demande de P0 (h=1) mais n'a pas reçu sa libération
        p1.recevoirDemande(new Demande(0, 1, 0, 1));
        p1.demanderAManger();
        messagerie.envois.clear();

        // P0 a fini son repas h=1 et donne F0 à P1
        p1.recevoirJeton(new MessageJeton(0, 0, 1, 1));

        // P1 sait que la demande de P0 est finie : il ne lui renvoie pas F0
        assertTrue(messagerie.envoisVers("/jeton").stream().noneMatch(e -> e.destinataire() == 0));
        assertTrue(jetons(p1).contains(0));
    }
}
