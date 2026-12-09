# Dîner des philosophes


Différentes versions indépendantes du problème, chacune avec une façon différente de faire communiquer les services (Spring Boot 3, Java 17, Maven).

- `philosopher-service` + `monitor-service` : philosophes « gâtés », sans ressource partagée, qui envoient leurs événements (HUNGRY, EATING, DONE) à un moniteur (partie 1).
- `Philosopher_supervised` : un superviseur central accorde ou refuse les baguettes (REST).
- `superviseur-sans-verrou` : le philosophe demande ses deux fourchettes d'un coup, mais la section critique n'est pas protégée (partie 3.1, port 8090).
- `superviseur-verrou` : même superviseur, section critique protégée par un verrou (partie 3.2, port 8091).
- `philosopher-token` : pas de serveur central, les philosophes s'échangent des jetons de fourchettes et utilisent des horloges de Lamport.
- `master-worker` : un Master répartit un graphe entre des Workers, calcul des degrés et accessibilité (partie 5).

## Lancer

Depuis le dossier de la version voulue :

```bash
./lancer.sh        # token accepte un nombre de philosophes : ./lancer.sh 7
```

Ctrl+C arrête tout. Les deux versions utilisent le port 8080, il faut donc en lancer une seule à la fois.

## Partie 1 : philosophes gâtés (tests de démonstration)

Commandes PowerShell, à adapter si besoin : `$racine = "C:\dev\ProjetPhilosopheFinal\philosophes-gates"`. Chaque étape indique le résultat attendu.

<details>
<summary>Afficher les 6 scénarios (0 à 5)</summary>

### 0. Tout arrêter (avant les tests 1 et 4)
```powershell
Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
  Where-Object { $_.CommandLine -match 'philosopher-service|PhilosopheApplication|monitor-service|MoniteurApplication' } |
  ForEach-Object { Stop-Process -Id $_.ProcessId }
```

### 1. Cas nominal : deux philosophes
Terminal A (moniteur)
```powershell
chcp 65001
cd C:\dev\ProjetPhilosopheFinal\philosophes-gates\monitor-service
mvn spring-boot:run
```
Terminal B
```powershell
cd C:\dev\ProjetPhilosopheFinal\philosophes-gates\philosopher-service
mvn spring-boot:run "-Dspring-boot.run.arguments=--philosophe.id=1"
```
Terminal C
```powershell
cd C:\dev\ProjetPhilosopheFinal\philosophes-gates\philosopher-service
mvn spring-boot:run "-Dspring-boot.run.arguments=--philosophe.id=2"
```
Attendu : P1 et P2, 0 manquant, max simultanés = 2.

### 2. Panne d'un philosophe
`Ctrl+C` dans le terminal C.
Attendu : P1 continue, P2 reste figé.

### 3. Panne du moniteur
`Ctrl+C` dans le terminal A, attendre 15 s, puis :
```powershell
mvn spring-boot:run
```
Attendu : « Moniteur injoignable » dans le terminal B, puis des manquants au retour.

### 4. Désordre et perte d'événements
Faire l'étape 0, relancer le moniteur seul (terminal A), puis dans le terminal B :
```powershell
Invoke-RestMethod -Uri http://localhost:8080/evenements -Method Post -ContentType "application/json" -Body '{"idPhilosophe":99,"type":"EATING","horloge":3}'
```
Attendu : P99 `EATING`, 2 manquants.
```powershell
Invoke-RestMethod -Uri http://localhost:8080/evenements -Method Post -ContentType "application/json" -Body '{"idPhilosophe":99,"type":"HUNGRY","horloge":2}'
```
Attendu : P99 toujours `EATING`, 1 manquant.

### 5. Cinq philosophes d'un coup
Moniteur lancé, dans le terminal B (arrêter d'abord son philosophe) :
```powershell
cd C:\dev\ProjetPhilosopheFinal\philosophes-gates\philosopher-service
mvn -q package -DskipTests
1..5 | ForEach-Object { Start-Process java -ArgumentList "-jar","target\philosopher-service-1.0.jar","--philosophe.id=$_" }
```
Attendu : P1 à P5. Terminer avec l'étape 0.

</details>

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

## Partie 5 : Master-Worker (tests de démonstration)

<details>
<summary>Afficher les 5 étapes</summary>

### 0. Préparation et lancement de 3 Workers + le Master
```powershell
cd C:\dev\ProjetPhilosopheFinal\master-worker
mvn -q package -DskipTests
$jar = "philosopher-service\target\philosopher-service-0.1.0-SNAPSHOT.jar"

1..3 | ForEach-Object {
    $env:PHILOSOPHER_ID = "worker-$_"
    $env:SERVER_PORT = 8090 + $_
    $env:PHILOSOPHER_GRAPH_ROLE = "worker"
    Start-Process java -ArgumentList "-jar", $jar
}

$env:PHILOSOPHER_ID = "master"
$env:SERVER_PORT = "8081"
$env:PHILOSOPHER_GRAPH_ROLE = "master"
$env:PHILOSOPHER_GRAPH_WORKERS = "http://localhost:8091,http://localhost:8092,http://localhost:8093"
Start-Process java -ArgumentList "-jar", $jar

Remove-Item Env:PHILOSOPHER_ID, Env:SERVER_PORT, Env:PHILOSOPHER_GRAPH_ROLE, Env:PHILOSOPHER_GRAPH_WORKERS
Start-Sleep 15
```

### 1. Test de correction sur les degrés
```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/graph/benchmark?nodes=1000&edges=10000&seed=42"
```

### 2. Test d'accessibilité
```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8081/graph/reach/benchmark?nodes=1000&edges=10000&seed=42&source=0&target=999"
```

### 3. Test de panne d'un Worker
Fermer la fenêtre d'un Worker (par exemple celle du port 8093), puis relancer le test 1.
Attendu : le Master relance les tâches ailleurs et `degreeSum` vaut toujours 20000, donc la relance se fait sans double comptage.

### 4. Tout arrêter
```powershell
Stop-Process -Name java -Force
```

</details>