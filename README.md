# Dîner des philosophes


Différentes versions indépendantes du problème, chacune avec une façon différente de faire communiquer les services (Spring Boot 3, Java 17, Maven).

- `Philosopher_supervised` : un superviseur central accorde ou refuse les baguettes (REST).
- `philosopher-token` : pas de serveur central, les philosophes s'échangent des jetons de fourchettes et utilisent des horloges de Lamport.

## Lancer

Depuis le dossier de la version voulue :

```bash
./lancer.sh        # token accepte un nombre de philosophes : ./lancer.sh 7
```

Ctrl+C arrête tout. Les deux versions utilisent le port 8080, il faut donc en lancer une seule à la fois.

## Tests

```bash
mvn test
```

à la racine pour tout tester, ou dans un sous-projet pour ne tester que lui.
