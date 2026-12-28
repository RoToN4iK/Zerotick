FROM eclipse-temurin:25-jre-alpine
LABEL authors="RoToN4iK"

WORKDIR /app

COPY build/libs/backend-0.0.1-SNAPSHOT.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]
