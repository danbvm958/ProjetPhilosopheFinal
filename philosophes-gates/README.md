# Philosophes gâtés

Deux micro-services Spring Boot (Java 17, Maven) :

- `monitor-service` : reçoit les événements sur `POST /evenements` (port 8080) et affiche un tableau de bord toutes les 3 s dans le terminal et dans `moniteur.log`.
- `philosopher-service` : un philosophe qui pense, a faim, mange, en boucle, et envoie HUNGRY / EATING / DONE au moniteur avec son horloge logique.

## Lancer tout d'un coup

```bash
chmod +x lancer.sh
./lancer.sh 5
```

`5` = nombre de philosophes. Ctrl+C arrête tout.

## Lancer à la main

```bash
cd monitor-service && mvn spring-boot:run
```

Puis, dans d'autres terminaux, un philosophe par terminal :

```bash
cd philosopher-service
mvn spring-boot:run -Dspring-boot.run.arguments="--philosophe.id=1"
mvn spring-boot:run -Dspring-boot.run.arguments="--philosophe.id=2"
```

Les durées aléatoires se règlent dans `philosopher-service/src/main/resources/application.properties` (`duree.min`, `duree.max` en ms).
