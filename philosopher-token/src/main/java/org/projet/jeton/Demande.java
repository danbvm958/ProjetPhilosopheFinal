package org.projet.jeton;

public record Demande(int idPhilo, int horodatage, int fourchette1, int fourchette2) {

    // A horodatage égal, le plus petit id passe en premier
    public boolean estAvant(Demande autre) {
        if (horodatage != autre.horodatage) {
            return horodatage < autre.horodatage;
        }
        return idPhilo < autre.idPhilo;
    }

    public boolean veut(int fourchette) {
        return fourchette1 == fourchette || fourchette2 == fourchette;
    }
}
