#!/bin/bash
trap 'kill 0' EXIT

mvn -q package -DskipTests || exit 1
JAR=target/philosopher-supervised-1.0.jar

java -jar $JAR --spring.profiles.active=superviseur > superviseur.log 2>&1 &
sleep 8

for i in 0 1 2 3 4; do
    java -jar $JAR --spring.profiles.active=philosophe --philosophe.id=$i > philosophe-$i.log 2>&1 &
done

wait
