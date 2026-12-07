package org.projet.verrou;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Même API que la partie 3.1 : seule la table (maintenant verrouillée) change. */
@RestController
@RequestMapping("/forks")
public class SuperviseurController {

    private final TableFourchettes table;

    public SuperviseurController(TableFourchettes table) {
        this.table = table;
    }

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
