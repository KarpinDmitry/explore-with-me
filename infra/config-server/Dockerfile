FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app

COPY . .
RUN mvn -pl infra/config-server -am -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /app/infra/config-server/target/*.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]
