FROM eclipse-temurin:17-jre
WORKDIR /app
COPY target/philosopher-service-1.0.jar app.jar
ENV MONITEUR_KAFKA=true SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092
ENTRYPOINT ["java", "-jar", "app.jar"]