package fr.philosophes.moniteur;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MoniteurController {

    @Autowired
    private MoniteurService moniteurService;

    // Reçoit un événement envoyé par un philosophe et le transmet au service.
    @PostMapping("/evenements")
    public String recevoir(@RequestBody Evenement evenement) {
        moniteurService.ajouter(evenement);
        return "ok";
    }
}
