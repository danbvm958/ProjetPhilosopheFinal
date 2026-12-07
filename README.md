# Dîner des philosophes


Différentes versions indépendantes du problème, chacune avec une façon différente de faire communiquer les services (Spring Boot 3, Java 17, Maven).

- `Philosopher_supervised` : un superviseur central accorde ou refuse les baguettes (REST).
- `superviseur-sans-verrou` : le philosophe demande ses deux fourchettes d'un coup, mais la section critique n'est pas protégée (partie 3.1, port 8090).
- `superviseur-verrou` : même superviseur, section critique protégée par un verrou (partie 3.2, port 8091).
- `philosopher-token` : pas de serveur central, les philosophes s'échangent des jetons de fourchettes et utilisent des horloges de Lamport.

## Lancer

Depuis le dossier de la version voulue :

```bash
./lancer.sh        # token accepte un nombre de philosophes : ./lancer.sh 7
```

Ctrl+C arrête tout. Les deux versions utilisent le port 8080, il faut donc en lancer une seule à la fois.

## Parties 3.1 et 3.2 : superviseur sans verrou, puis avec verrou

Le philosophe `i` demande ses **deux** fourchettes en une seule requête : `F_i` et `F_(i+1) mod N` (N = 5 par défaut, propriété `superviseur.philosophes`). Les deux superviseurs ont la même API :

| Requête | Réponse |
|---|---|
| `POST /forks/{i}/acquire` | `true` si les deux fourchettes sont accordées, `false` sinon |
| `POST /forks/{i}/release` | 200, rend les fourchettes de `i` |

Un numéro de philosophe hors de `0..N-1` renvoie 400.

**3.1, sans verrou** (`superviseur-sans-verrou`) : Tomcat traite chaque requête dans un thread. "Vérifier puis réserver" n'est pas atomique : deux voisins (P0 et P1 partagent `F1`) peuvent passer le test avant que l'un des deux réserve, et obtiennent tous les deux `F1`. `TableFourchettesSansVerrouFailleTest` (sans HTTP) et `SuperviseurConcurrenceTest` (en HTTP) le reproduisent à chaque fois : une barrière bloque chaque thread entre le test et la réservation, jusqu'à ce que l'autre arrive.

**3.2, avec verrou** (`superviseur-verrou`) : dans `TableFourchettes`, "vérifier F_i et F_(i+1), puis réserver les deux ou refuser" se fait entre `verrou.lock()` et `verrou.unlock()` (un `ReentrantLock`). Un seul thread à la fois exécute cette section critique, donc deux voisins ne peuvent plus obtenir la même fourchette. `rendre` est aussi verrouillé, car il modifie le même tableau. Tests :

- `TableFourchettesTest` : cas simples, sans concurrence ;
- `TableFourchettesConcurrenceTest` : P0 et P1 demandent en même temps, 1000 fois, et un seul des deux doit manger à chaque tour ;
- `SuperviseurHttpTest` : la même chose en HTTP, plus le cas d'un numéro inconnu (400).

Ces tests montrent que la faille n'est pas apparue sur ces essais, pas qu'elle est impossible : pour ça il faudrait une preuve (le verrou couvre bien tout l'accès au tableau).

## Tests

```bash
mvn test
```

à la racine pour tout tester, ou dans un sous-projet pour ne tester que lui.

## Partie 4 : tests unitaires et tests d'intégration

Les tests de la partie 4 portent sur le protocole par jetons, dans `philosopher-token`. On y trouve :

- des tests unitaires avec JUnit 5 et Mockito ;
- un test d'intégration avec 4 vrais services Spring Boot qui se parlent en HTTP ;
- des tests de concurrence et des tests de résilience (pannes, timeouts, erreurs HTTP).

Tout est expliqué dans [philosopher-token/TESTS.md](philosopher-token/TESTS.md) : ce que fait chaque test, les résultats obtenus et ce que les tests ne peuvent pas prouver.

Les tests ont trouvé une faille dans le protocole : si un jeton arrive mais que la réponse HTTP se perd (timeout), l'expéditeur reprend le jeton, et il existe alors deux exemplaires de la même fourchette (test `failleUnTimeoutApresLivraisonDupliqueLeJeton`).
