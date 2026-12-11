# Zweistufiger Build wie beim Backend: bauen mit Maven, ausliefern nur mit der JRE.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /build/target/*.jar app.jar

# Nur im Compose-Netz erreichbar - in docker-compose.yml ist bewusst kein Port nach aussen freigegeben.
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
