package org.projet.jeton;

public enum ResultatEnvoi {
    // le destinataire a répondu 200
    LIVRE,
    // aucun essai n'a atteint le destinataire (connexion refusée, 4xx) : on peut reprendre le jeton
    NON_LIVRE,
    // au moins un essai a peut-être atteint le destinataire (réponse trop lente, 5xx) :
    // il ne faut surtout pas reprendre le jeton, sinon il risque d'exister en double
    INCERTAIN
}
