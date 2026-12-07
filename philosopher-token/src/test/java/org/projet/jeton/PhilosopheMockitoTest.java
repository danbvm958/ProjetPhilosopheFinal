package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

// Partie 4.1 : tests unitaires d'un philosophe tout seul.
// La messagerie est un mock Mockito, donc aucun réseau : on vérifie juste
// ce que le philosophe essaie d'envoyer, et à qui.
class PhilosopheMockitoTest {

    private Messagerie messagerie;

    @BeforeEach
    void setUp() {
        messagerie = mock(Messagerie.class);
        // par défaut un mock renvoie false, ce qui voudrait dire "envoi raté" :
        // on dit que tout passe, les tests de panne changent ça eux-mêmes
        when(messagerie.envoyer(anyInt(), anyString(), any())).thenReturn(true);
    }

    private PhilosopheService philosophe(int id, int nombre) {
        return new PhilosopheService(messagerie, id, nombre, 3, Runnable::run);
    }

    private Set<?> jetons(PhilosopheService p) {
        return (Set<?>) p.resume().get("jetons");
    }

    private List<?> demandesConnues(PhilosopheService p) {
        return (List<?>) p.resume().get("demandesConnues");
    }

    // --- demandes horodatées ---

    @Test
    void diffuseSaDemandeAuxAutresMaisPasASoiMeme() {
        philosophe(0, 4).demanderAManger();

        for (int autre = 1; autre < 4; autre++) {
            verify(messagerie).envoyer(eq(autre), eq("/demande"), any(Demande.class));
        }
        verify(messagerie, never()).envoyer(eq(0), anyString(), any());
    }

    @Test
    void horlogeAvanceAvecLesMessagesRecus() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(1, 7, 1, 2));
        assertEquals(8, p0.resume().get("horloge"));

        // sa propre demande doit être plus récente que tout ce qu'il a vu
        p0.demanderAManger();
        Demande maDemande = (Demande) p0.resume().get("maDemande");
        assertEquals(9, maDemande.horodatage());
    }

    @Test
    void uneDemandeRetransmiseNEstPasCompteeDeuxFois() {
        PhilosopheService p0 = philosophe(0, 5);
        Demande demande = new Demande(1, 1, 0, 1);

        p0.recevoirDemande(demande);
        p0.recevoirDemande(demande); // la même, renvoyée après un délai

        assertEquals(1, demandesConnues(p0).size());
        verify(messagerie, times(1)).envoyer(eq(1), eq("/jeton"), any());
    }

    @Test
    void garderLaDemandeLaPlusRecenteSiLesMessagesSontMelanges() {
        PhilosopheService p0 = philosophe(0, 5);
        // P1 a déjà mangé une fois (h=3) et redemande (h=10),
        // mais le réseau livre la nouvelle demande avant l'ancienne
        p0.recevoirDemande(new Demande(1, 10, 2, 3));
        p0.recevoirDemande(new Demande(1, 3, 2, 3));

        assertEquals(List.of(new Demande(1, 10, 2, 3)), demandesConnues(p0));
    }

    // --- libération ---

    @Test
    void uneLiberationEffaceLaDemande() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(1, 4, 1, 2));
        p0.recevoirLiberation(new Liberation(1, 4));

        assertTrue(demandesConnues(p0).isEmpty());
    }

    @Test
    void uneVieilleLiberationNEffacePasLaNouvelleDemande() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(1, 6, 1, 2));
        // libération du repas d'avant, arrivée en retard
        p0.recevoirLiberation(new Liberation(1, 3));

        assertEquals(1, demandesConnues(p0).size());
    }

    @Test
    void finirDeMangerPrevientToutLeMonde() {
        PhilosopheService p0 = philosophe(0, 2);
        p0.demanderAManger();
        p0.recevoirJeton(new MessageJeton(1, 1));
        assertTrue(p0.essayerDeManger(0));

        p0.finirDeManger();

        verify(messagerie).envoyer(1, "/liberation", new Liberation(0, 1));
    }

    // --- jetons ---

    @Test
    void leJetonEnvoyeContientLaBonneFourchetteEtLExpediteur() {
        PhilosopheService p2 = philosophe(2, 5);
        p2.recevoirDemande(new Demande(4, 1, 2, 3));

        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(messagerie).envoyer(eq(4), eq("/jeton"), message.capture());
        assertEquals(new MessageJeton(2, 2), message.getValue());
        assertTrue(jetons(p2).isEmpty());
    }

    @Test
    void leJetonVaALaDemandeLaPlusAncienne() {
        // P1 n'a pas F0, il connaît juste deux demandes pour F0 :
        // celle de P3 (h=5) arrivée en premier, puis celle de P2 (h=2)
        PhilosopheService p1 = philosophe(1, 5);
        p1.recevoirDemande(new Demande(3, 5, 0, 4));
        p1.recevoirDemande(new Demande(2, 2, 0, 3));

        // F0 arrive chez lui : il doit le passer à P2, qui a demandé avant P3
        p1.recevoirJeton(new MessageJeton(0, 0));

        verify(messagerie).envoyer(2, "/jeton", new MessageJeton(0, 1));
        verify(messagerie, never()).envoyer(eq(3), eq("/jeton"), any());
    }

    @Test
    void unJetonDejaPartiNEstPasEnvoyeUneDeuxiemeFois() {
        PhilosopheService p0 = philosophe(0, 5);
        p0.recevoirDemande(new Demande(3, 5, 0, 4));
        // une demande plus ancienne arrive trop tard : F0 est déjà chez P3,
        // c'est P3 qui le fera suivre
        p0.recevoirDemande(new Demande(2, 2, 0, 1));

        verify(messagerie, times(1)).envoyer(anyInt(), eq("/jeton"), any());
        verify(messagerie).envoyer(3, "/jeton", new MessageJeton(0, 0));
    }

    // --- erreurs d'envoi ---

    @Test
    void reprendSonJetonSiLeDestinataireNeRepondPas() {
        when(messagerie.envoyer(eq(1), eq("/jeton"), any())).thenReturn(false);
        FileDEnvois file = new FileDEnvois();
        PhilosopheService p0 = new PhilosopheService(messagerie, 0, 5, 3, file);

        p0.recevoirDemande(new Demande(1, 1, 0, 1));
        // le jeton est "en route" : plus chez P0
        assertTrue(jetons(p0).isEmpty());

        file.executerUn(); // l'envoi échoue
        // P1 est toujours le plus ancien à demander F0, donc P0 le reprend et retente aussitôt
        assertEquals(1, file.taille());
        assertTrue(jetons(p0).isEmpty());

        // entre temps la libération de P1 arrive : au prochain échec, P0 garde F0
        p0.recevoirLiberation(new Liberation(1, 1));
        file.executerUn();
        assertEquals(Set.of(0), jetons(p0));
        assertEquals(0, file.taille());
        verify(messagerie, times(2)).envoyer(1, "/jeton", new MessageJeton(0, 0));
    }

    @Test
    void leDeuxiemeEssaiPasseApresUneCoupure() {
        when(messagerie.envoyer(eq(1), eq("/jeton"), any())).thenReturn(false, true);
        FileDEnvois file = new FileDEnvois();
        PhilosopheService p0 = new PhilosopheService(messagerie, 0, 5, 3, file);

        p0.recevoirDemande(new Demande(1, 1, 0, 1));
        file.executerTout();

        verify(messagerie, times(2)).envoyer(1, "/jeton", new MessageJeton(0, 0));
        assertTrue(jetons(p0).isEmpty());
    }
}
