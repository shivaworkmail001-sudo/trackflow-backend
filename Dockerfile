FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# tests need a MySQL server, so run them before building the image
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home trackflow
COPY --from=build /app/target/*.jar app.jar
USER trackflow
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
