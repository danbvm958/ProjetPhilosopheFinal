package org.projet.supervise.superviseur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SuperviseurServiceTest {

    private SuperviseurService superviseur;

    @BeforeEach
    void setUp() {
        superviseur = new SuperviseurService();
    }

    @Test
    void unPhilosopheSeulPeutManger() {
        assertTrue(superviseur.demanderBaguettes(0));
        assertEquals("MANGER", superviseur.getEtat(0));
    }

    @Test
    void voisinDeDroiteRefuse() {
        superviseur.demanderBaguettes(0);
        assertFalse(superviseur.demanderBaguettes(1));
        assertEquals("ATTENDRE", superviseur.getEtat(1));
    }

    @Test
    void voisinDeGaucheRefuse() {
        superviseur.demanderBaguettes(1);
        assertFalse(superviseur.demanderBaguettes(0));
    }

    @Test
    void tableRonde() {
        superviseur.demanderBaguettes(4);
        assertFalse(superviseur.demanderBaguettes(0));
        assertFalse(superviseur.demanderBaguettes(3));
    }

    @Test
    void deuxNonVoisinsMangentEnsemble() {
        assertTrue(superviseur.demanderBaguettes(0));
        assertTrue(superviseur.demanderBaguettes(2));
        assertFalse(superviseur.demanderBaguettes(4));
    }

    @Test
    void apresLiberationLeVoisinPeutManger() {
        superviseur.demanderBaguettes(0);
        assertFalse(superviseur.demanderBaguettes(1));
        superviseur.libererBaguettes(0);
        assertTrue(superviseur.demanderBaguettes(1));
    }

    @Test
    void ordreDeService() {
        superviseur.demanderBaguettes(2);
        superviseur.demanderBaguettes(3);
        superviseur.demanderBaguettes(0);
        assertEquals(List.of(2, 0), superviseur.getOrdreService());
    }

    @Test
    void finQuandLesCinqOntTermine() {
        for (int i = 0; i < 4; i++) {
            superviseur.enregistrerFin(i);
        }
        assertFalse(superviseur.tousTermines());
        superviseur.enregistrerFin(4);
        assertTrue(superviseur.tousTermines());
    }
}
