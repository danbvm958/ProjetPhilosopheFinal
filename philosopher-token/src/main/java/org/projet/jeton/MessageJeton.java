package org.projet.jeton;

// derniereLibe : horodatage du dernier repas fini par l'expéditeur (-1 s'il n'a jamais mangé)
// sequence : numéro de passage du jeton de cette fourchette, augmente de 1 à chaque don (le premier don vaut 1)
public record MessageJeton(int fourchette, int expediteur, int derniereLibe, int sequence) {
}
