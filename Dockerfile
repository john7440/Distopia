# ===================== BUILD =====================
# compile l'application avec Maven et Java 17 (tests lancés par la CI, pas ici)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# dépendances téléchargées dans une couche à part pour profiter du cache Docker
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline

COPY src src
RUN mvn -B -q package -DskipTests

# ===================== RUN =====================
# image d'exécution légère, sans JDK ni sources
FROM eclipse-temurin:17-jre
WORKDIR /app

# l'application ne tourne pas en root
RUN groupadd --system distopia && useradd --system --gid distopia distopia
COPY --from=build /workspace/target/*.jar app.jar
USER distopia

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
