package org.projet.sansverrou;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * API du superviseur. Tomcat traite chaque requête dans un thread de son pool, donc des demandes
 * simultanées tournent en parallèle sur la même table.
 */
@RestController
@RequestMapping("/forks")
public class SuperviseurController {

    private final TableFourchettesSansVerrou table;

    public SuperviseurController(TableFourchettesSansVerrou table) {
        this.table = table;
    }

    /** Renvoie true si le philosophe obtient ses deux fourchettes. */
    @PostMapping("/{philosophe}/acquire")
    public boolean prendre(@PathVariable("philosophe") int philosophe) {
        verifier(philosophe);
        return table.prendre(philosophe);
    }

    @PostMapping("/{philosophe}/release")
    public void rendre(@PathVariable("philosophe") int philosophe) {
        verifier(philosophe);
        table.rendre(philosophe);
    }

    // sans ça, un numéro hors du tableau donne une erreur 500
    private void verifier(int philosophe) {
        if (philosophe < 0 || philosophe >= table.nombrePhilosophes()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "philosophe inconnu : " + philosophe);
        }
    }
}
