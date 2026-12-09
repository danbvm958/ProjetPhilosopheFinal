FROM eclipse-temurin:17-jre
WORKDIR /app
COPY target/superviseur-sans-verrou-1.0.jar app.jar
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "app.jar"]