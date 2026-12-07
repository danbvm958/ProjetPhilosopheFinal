package org.projet.jeton;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PhilosopheController {

    private final PhilosopheService service;

    public PhilosopheController(PhilosopheService service) {
        this.service = service;
    }

    @PostMapping("/demande")
    public void demande(@RequestBody Demande demande) {
        service.recevoirDemande(demande);
    }

    @PostMapping("/jeton")
    public void jeton(@RequestBody MessageJeton message) {
        service.recevoirJeton(message);
    }

    @PostMapping("/liberation")
    public void liberation(@RequestBody Liberation liberation) {
        service.recevoirLiberation(liberation);
    }

    @GetMapping("/etat")
    public Map<String, Object> etat() {
        return service.resume();
    }
}
