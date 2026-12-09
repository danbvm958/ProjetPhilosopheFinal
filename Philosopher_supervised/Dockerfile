FROM eclipse-temurin:17-jre
WORKDIR /app
COPY target/philosopher-supervised-1.0.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]