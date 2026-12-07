# Partie 4 : tests du protocole par jetons

Tous les tests sont dans `src/test/java/org/projet/jeton`. Pour les lancer :

```bash
cd philosopher-token
mvn test
```

Ça prend environ 50 s. Le plus long, c'est le test d'intégration (environ 28 s, les philosophes attendent 8 s avant de commencer). Ensuite viennent les tests de timeout HTTP (environ 13 s).

## Ce qu'il y a

| Fichier | Type | Ce qu'on vérifie |
|---|---|---|
| `DemandeTest`, `PhilosopheServiceTest`, `PhilosopheControllerTest` | unitaires (déjà là avec la partie 3.3) | ordre des demandes, cas simples de don de jeton, JSON du contrôleur |
| `PhilosopheMockitoTest` | unitaires, Mockito | demandes horodatées (Lamport, retransmission, messages dans le désordre), libération, contenu des jetons envoyés, jeton donné à la plus ancienne demande, échec d'envoi puis nouvel essai |
| `PhilosopheControllerErreursTest` | unitaires, MockMvc + Mockito | un message mal formé renvoie 400, et le service n'est même pas appelé |
| `PlusieursPhilosophesIntegrationTest` | intégration | 4 vraies applications Spring Boot, messages en HTTP, chacune mange 2 fois, puis analyse des traces |
| `ConcurrenceJetonsTest` | concurrence | 20 demandes simultanées pour le même jeton ; 3, 4 ou 6 philosophes complets qui tournent en parallèle |
| `ResilienceJetonsTest` | résilience (faux réseau) | philosophe en panne puis de retour, destinataire qui tombe pendant l'envoi d'un jeton, philosophe qui tombe avec son jeton, réponse perdue |
| `MessagerieResilienceTest` | résilience (vrai HTTP) | philosophe injoignable, erreur 500 passagère, philosophe trop lent |

Trois petites classes servent d'outils dans les tests :

- `FausseMessagerie` (déjà là) : elle garde la liste des messages au lieu de les envoyer.
- `ReseauLocal` : il relie plusieurs `PhilosopheService` dans la même JVM, sans HTTP. On peut y mettre un philosophe « en panne », perdre une réponse ou ajouter un retard aléatoire.
- `FileDEnvois` : elle remplace le pool de threads des envois. C'est le test qui exécute les envois un par un, ce qui permet de regarder l'état des philosophes entre deux messages.

Pour les scénarios précis, on prend 2 philosophes. C'est voulu : le philosophe tire ses deux fourchettes au hasard, et avec N = 2 sa demande porte forcément sur F0 et F1.

## Comment on vérifie qu'une fourchette n'est jamais à deux philosophes

- **Concurrence** (`ConcurrenceJetonsTest`) : un « arbitre » (`Table`) note qui est assis devant chaque fourchette. Le philosophe s'assoit quand `essayerDeManger` répond oui. Il se lève **avant** `finirDeManger`, car c'est cette méthode qui renvoie les jetons. Si une fourchette a déjà un occupant, c'est un conflit.
- **Intégration** (`PlusieursPhilosophesIntegrationTest`) : on récupère les logs `MANGE` et `LIBERE` des 4 services, puis on les rejoue dans l'ordre. L'ordre des logs est fiable ici, parce qu'un philosophe écrit `LIBERE` avant d'envoyer ses jetons, et que le suivant écrit `MANGE` seulement après les avoir reçus.
- **À la fin**, quand tout le monde pense, on compte les jetons : il doit y en avoir N, tous différents.

## Résultats obtenus

Le module compte 44 tests et ils passent tous. Les tests de concurrence, d'intégration et de résilience ont été relancés 3 fois de plus, sans aucun échec. Les chiffres d'une exécution :

| Scénario | Repas | Messages | Mangent en même temps (max) | Attente max |
|---|---|---|---|---|
| 3 philosophes, retard ≤ 2 ms | 3 × 20 | ~420 | 1 (normal : deux demandes ont toujours une fourchette en commun) | ~30 ms |
| 6 philosophes, retard ≤ 2 ms | 6 × 20 | ~1550 | 2 ou 3 | ~40 ms |
| 4 philosophes, réseau lent (≤ 30 ms) | 4 × 20 | ~720 | 1 ou 2 | ~180 ms |
| intégration HTTP, 4 philosophes | 4 × 2 | - | pas de fourchette partagée dans les traces | - |

**Est-ce que les tests savent vraiment trouver une erreur ?** On a fait l'essai sur une copie du code, sans toucher au vrai. Dans `redistribuer`, on a enlevé la ligne `jetons.remove(fourchette)` : le philosophe donne son jeton mais en garde une copie. Trois tests ont échoué :
- `unJetonNePartQuUneSeuleFois` : le jeton part 20 fois au lieu d'une ;
- le test d'intégration : 13 jetons pour 4 fourchettes ;
- `plusieursPhilosophesAffamesEnMemeTemps` : les philosophes se bloquent et le délai de 20 s saute.

## Faille trouvée : le jeton en double

C'est le test `failleUnTimeoutApresLivraisonDupliqueLeJeton`, et `MessagerieResilienceTest` montre d'où ça vient.

1. P0 envoie F0 à P1. Le message arrive, mais P1 répond trop tard (plus de 2 s). `Messagerie` réessaie 3 fois, environ 9 s en tout, puis renvoie `false`.
2. Pendant ce temps, P1 a mangé avec F0 et a libéré ses fourchettes.
3. P0 croit que l'envoi a raté, donc il reprend F0. Comme plus personne ne le demande, il le garde.
4. P1 a toujours F0 lui aussi : il y a maintenant **deux exemplaires du même jeton**.

Avec 2 philosophes, les deux copies finissent par se rejoindre, car les jetons sont rangés dans un `Set`. Avec 3 philosophes ou plus, P0 et P1 peuvent chacun donner leur F0 à quelqu'un de différent, et deux philosophes mangent avec la même fourchette.

Le test est écrit pour **montrer** la faille : il passe tant qu'elle existe. S'il se met à échouer, c'est probablement qu'elle a été corrigée. On n'a pas changé le code de la 3.3, c'est à voir avec la personne qui l'a écrit. Quelques pistes :
- ne reprendre le jeton que si on est sûr qu'il n'est pas parti (connexion refusée). Sur un timeout, on ne sait pas : il faudrait demander au destinataire s'il l'a reçu ;
- numéroter chaque passage de jeton, pour qu'une vieille copie soit reconnue et ignorée.

Une autre limite, connue celle-là : si un philosophe tombe en gardant son jeton, le jeton est perdu. Ceux qui ont besoin de cette fourchette attendent pour toujours (`unPhilosopheQuiTombeAvecSonJetonBloqueLesAutres`). Il n'y a pas de mécanisme pour régénérer un jeton.

## Ce que les tests prouvent, et ce qu'ils ne prouvent pas

**Vérifié par les tests**, mais seulement sur les exécutions qu'on a lancées :
- aucune fourchette n'a été utilisée par deux philosophes en même temps, sur quelques centaines de repas, avec des messages mélangés ;
- à la fin, chaque jeton existe en un seul exemplaire (sans panne) ;
- les règles de base du protocole : horloge de Lamport, demande la plus ancienne servie d'abord, demandes en double ou périmées ignorées, rien n'est donné pendant un repas ;
- un philosophe absent ou une erreur passagère ne fait pas perdre le jeton, et l'envoi repasse quand le destinataire revient ;
- les messages mal formés sont refusés (400).

**Pas prouvé, il faudrait une vérification formelle** (par exemple un modèle TLA+ ou SPIN, ou une preuve par invariant) :
- **l'exclusion mutuelle dans tous les cas**. Les tests n'explorent qu'une petite partie des entrelacements possibles, et c'est l'ordonnanceur qui choisit lesquels. L'invariant à prouver serait : « chaque fourchette a exactement un jeton, chez un philosophe ou dans un message en route ». La faille ci-dessus montre que cet invariant est faux dès qu'on a des timeouts : le modèle devrait donc inclure les pertes et les doublons de messages ;
- **l'absence d'interblocage**. On voit seulement que personne n'a dépassé 20 s (ou 60 s) d'attente pendant nos essais. L'argument théorique : l'ordre (horloge, id) est total, donc la demande la plus ancienne finit par recevoir ses deux jetons. Ça se démontre, ça ne se teste pas ;
- **l'équité et l'absence de famine**. Les temps d'attente mesurés sont courts, mais ce n'est pas une borne garantie.

## Limites de notre stratégie de test

- Le `ReseauLocal` n'est pas un vrai réseau : pas de coupure entre deux groupes de machines, et pas de message dupliqué par le réseau lui-même.
- Le test d'intégration tourne sur une seule machine, avec seulement 4 philosophes × 2 repas, pour que `mvn test` ne dure pas trop longtemps.
- Les fourchettes sont tirées au hasard dans le code, et on ne peut pas fixer la graine du tirage. Une exécution qui échoue ne se rejoue donc pas à l'identique : il faut regarder la trace affichée.
- L'analyse des traces suppose que les logs gardent l'ordre de cause à effet (voir plus haut). C'est vrai pour ce code, mais ça dépend de l'endroit où les logs sont écrits.
- Pas de Testcontainers ni de Docker pour l'instant : ça viendra avec la partie 6.
