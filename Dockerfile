# Used by Render to build and run the app. Nothing to install locally.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
COPY --from=build /app/target/*.jar /app.jar
CMD ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app.jar"]
