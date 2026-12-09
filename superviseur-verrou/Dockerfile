# java
FROM eclipse-temurin:17-jre


WORKDIR /app


COPY target/superviseur-verrou-1.0.jar app.jar


EXPOSE 8091

ENTRYPOINT ["java", "-jar", "app.jar"]