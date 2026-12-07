package org.projet.jeton;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DemandeTest {

    @Test
    void laPlusPetiteHorlogePasseAvant() {
        Demande ancienne = new Demande(3, 1, 0, 1);
        Demande recente = new Demande(0, 2, 0, 1);
        assertTrue(ancienne.estAvant(recente));
        assertFalse(recente.estAvant(ancienne));
    }

    @Test
    void egaliteDepartageeParId() {
        Demande p1 = new Demande(1, 4, 0, 1);
        Demande p2 = new Demande(2, 4, 0, 1);
        assertTrue(p1.estAvant(p2));
        assertFalse(p2.estAvant(p1));
    }

    @Test
    void veutSesDeuxFourchettesSeulement() {
        Demande demande = new Demande(0, 1, 2, 4);
        assertTrue(demande.veut(2));
        assertTrue(demande.veut(4));
        assertFalse(demande.veut(3));
    }
}
