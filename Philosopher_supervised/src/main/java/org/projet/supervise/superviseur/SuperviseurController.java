package org.projet.supervise.superviseur;

import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/repas")
@Profile("superviseur")
public class SuperviseurController {

    private final SuperviseurService superviseurService;

    public SuperviseurController(SuperviseurService superviseurService) {
        this.superviseurService = superviseurService;
    }

    @PostMapping("/demander")
    public boolean demander(@RequestBody Map<String, Integer> corps) {
        return superviseurService.demanderBaguettes(corps.get("id"));
    }

    @PostMapping("/liberer")
    public void liberer(@RequestBody Map<String, Integer> corps) {
        superviseurService.libererBaguettes(corps.get("id"));
    }

    @PostMapping("/fin")
    public void fin(@RequestBody Map<String, Integer> corps) {
        superviseurService.enregistrerFin(corps.get("id"));
    }
}
