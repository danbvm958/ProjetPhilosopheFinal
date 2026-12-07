#!/bin/bash
# Superviseur de la partie 3.1, sans verrou (port 8090).
trap 'kill 0' EXIT

mvn -q package -DskipTests || exit 1
java -jar target/superviseur-sans-verrou-1.0.jar > superviseur.log 2>&1 &
sleep 8

echo "Superviseur lancé sur le port 8090. Exemple :"
echo "  curl -X POST http://localhost:8090/forks/0/acquire"
echo "  curl -X POST http://localhost:8090/forks/0/release"
echo "Ctrl+C pour arrêter."
wait
