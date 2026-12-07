#!/bin/bash
# Superviseur de la partie 3.2, avec verrou (port 8091).
trap 'kill 0' EXIT

mvn -q package -DskipTests || exit 1
java -jar target/superviseur-verrou-1.0.jar > superviseur.log 2>&1 &
sleep 8

echo "Superviseur lancé sur le port 8091. Exemple :"
echo "  curl -X POST http://localhost:8091/forks/0/acquire"
echo "  curl -X POST http://localhost:8091/forks/0/release"
echo "Ctrl+C pour arrêter."
wait
