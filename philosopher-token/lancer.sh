#!/bin/bash
N=${1:-5}
mvn -q package -DskipTests || exit 1
mkdir -p traces
rm -f traces/*.log
trap "kill 0" EXIT
for ((i = 0; i < N; i++)); do
    java -jar target/philosopher-token-1.0.jar \
        --philo.id=$i --philo.nombre=$N --server.port=$((8080 + i)) > traces/P$i.log 2>&1 &
done
echo "$N philosophes lancés, traces dans traces/ (Ctrl+C pour tout arrêter)"
wait
