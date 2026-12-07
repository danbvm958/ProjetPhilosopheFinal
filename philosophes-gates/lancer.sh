#!/bin/bash

N=${1:-5}

trap 'kill 0' EXIT

(cd monitor-service && mvn -q package -DskipTests) || exit 1
(cd philosopher-service && mvn -q package -DskipTests) || exit 1

java -jar monitor-service/target/monitor-service-1.0.jar &
sleep 8

for i in $(seq 1 $N); do
    java -jar philosopher-service/target/philosopher-service-1.0.jar --philosophe.id=$i > philosophe-$i.log 2>&1 &
done

wait
